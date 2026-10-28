package com.capstone.ekalinga.controller

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.LocationManager
import android.util.Log
import com.capstone.ekalinga.data.model.EmergencyContact
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.EmergencyRepository
import com.capstone.ekalinga.data.model.SOSIncident
import com.capstone.ekalinga.data.remote.SOSPushClient
import com.capstone.ekalinga.data.repository.SOSIncidentRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class SOSController @Inject constructor(
    private val emergencyRepository: EmergencyRepository,
    private val authRepository: AuthRepository,
    private val fusedLocationClient: FusedLocationProviderClient,
    @param:ApplicationContext private val context: Context,
    private val sosIncidentRepository: SOSIncidentRepository,
    private val sosPushClient: SOSPushClient
) {
    val currentUserId: String?
        get() = authRepository.currentUserId

    val currentUserProfile: StateFlow<User?>
        get() = authRepository.currentUserProfile

    fun getContacts(userId: String): Flow<List<EmergencyContact>> {
        return emergencyRepository.getContacts(userId)
    }

    suspend fun addContact(
        userId: String,
        name: String,
        phoneNumber: String,
        relationship: String,
        isPrimary: Boolean = false
    ): Result<EmergencyContact> {
        if (name.isBlank() || phoneNumber.isBlank()) {
            return Result.failure(IllegalArgumentException("Name and phone number are required"))
        }
        return emergencyRepository.addContact(
            userId = userId,
            name = name.trim(),
            phoneNumber = phoneNumber.trim(),
            relationship = relationship.trim(),
            isPrimary = isPrimary
        )
    }

    suspend fun deleteContact(userId: String, contactId: String): Result<Unit> {
        return emergencyRepository.deleteContact(userId, contactId)
    }

    suspend fun createIncident(
        seniorUserId: String,
        seniorName: String,
        latitude: Double?,
        longitude: Double?,
        locationLabel: String
    ): Result<SOSIncident> = sosIncidentRepository.createIncident(
        seniorUserId,
        seniorName,
        latitude,
        longitude,
        locationLabel
    )

    fun observeActiveIncident(seniorUserId: String): Flow<SOSIncident?> =
        sosIncidentRepository.observeActiveIncident(seniorUserId)

    suspend fun acknowledgeIncident(
        seniorUserId: String,
        incidentId: String,
        familyUserId: String,
        familyName: String
    ): Result<Unit> = sosIncidentRepository.acknowledgeIncident(
        seniorUserId,
        incidentId,
        familyUserId,
        familyName
    )

    suspend fun resolveIncident(seniorUserId: String, incidentId: String): Result<Unit> =
        sosIncidentRepository.resolveIncident(seniorUserId, incidentId)

    suspend fun cancelIncident(seniorUserId: String, incidentId: String): Result<Unit> =
        sosIncidentRepository.cancelIncident(seniorUserId, incidentId)

    suspend fun registerDeviceToken(userId: String, token: String): Result<Unit> =
        sosIncidentRepository.registerDeviceToken(userId, token)

    suspend fun dispatchFamilyAlert(incidentId: String): Result<Int> = try {
        Result.success(sosPushClient.dispatchFamilyAlert(incidentId))
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        Result.failure(error)
    }

    suspend fun dispatchFamilyAcknowledgement(
        seniorUserId: String,
        incidentId: String
    ): Result<Int> = try {
        Result.success(sosPushClient.dispatchFamilyAcknowledgement(seniorUserId, incidentId))
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        Result.failure(error)
    }

    /**
     * Gets the current GPS location. Returns (latitude, longitude) or null if unavailable.
     * Requires ACCESS_FINE_LOCATION permission to be granted at runtime.
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Pair<Double, Double>? {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val isGpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val isNetworkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

        if (!isGpsEnabled && !isNetworkEnabled) {
            Log.e("SOSController", "Location providers are disabled")
            return null
        }

        return try {
            suspendCancellableCoroutine { continuation ->
                val cancellationTokenSource = CancellationTokenSource()
                fusedLocationClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    cancellationTokenSource.token
                ).addOnSuccessListener { location ->
                    if (location != null) {
                        continuation.resume(Pair(location.latitude, location.longitude))
                    } else {
                        // Fallback to last known location if getCurrentLocation returns null
                        fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                            if (lastLoc != null) {
                                continuation.resume(Pair(lastLoc.latitude, lastLoc.longitude))
                            } else {
                                continuation.resume(null)
                            }
                        }.addOnFailureListener {
                            continuation.resume(null)
                        }
                    }
                }.addOnFailureListener { e ->
                    Log.e("SOSController", "Failed to get location: ${e.message}")
                    continuation.resume(null)
                }
                continuation.invokeOnCancellation {
                    cancellationTokenSource.cancel()
                }
            }
        } catch (e: Exception) {
            Log.e("SOSController", "Exception getting location: ${e.message}")
            null
        }
    }

    /**
     * Reverse-geocodes coordinates to a human-readable address.
     */
    @Suppress("DEPRECATION")
    fun getAddressFromCoordinates(lat: Double, lng: Double): String {
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lng, 1)
            if (!addresses.isNullOrEmpty()) {
                val addr = addresses[0]
                // Build a clean address string from available components
                val parts = mutableListOf<String>()
                addr.getAddressLine(0)?.let { parts.add(it) }
                if (parts.isEmpty()) {
                    // Fallback: build from components
                    addr.thoroughfare?.let { parts.add(it) }
                    addr.subLocality?.let { parts.add(it) }
                    addr.locality?.let { parts.add(it) }
                    addr.adminArea?.let { parts.add(it) }
                }
                parts.joinToString(", ").ifBlank { "Location: $lat, $lng" }
            } else {
                "Location: $lat, $lng"
            }
        } catch (e: Exception) {
            "Location: $lat, $lng"
        }
    }

    fun buildSOSMessage(userName: String): String {
        val displayName = userName.trim().take(24).ifBlank { "Someone" }
        return "SOS: $displayName needs urgent help. Please call now."
    }
}
