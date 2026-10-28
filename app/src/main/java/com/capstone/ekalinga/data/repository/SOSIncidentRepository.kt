package com.capstone.ekalinga.data.repository

import android.util.Log
import com.capstone.ekalinga.data.model.SOSIncident
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SOSIncidentRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    suspend fun createIncident(
        seniorUserId: String,
        seniorName: String,
        latitude: Double?,
        longitude: Double?,
        locationLabel: String
    ): Result<SOSIncident> = try {
        require(seniorUserId.isNotBlank()) { "Sign in before starting an SOS." }
        val incident = SOSIncident(
            id = UUID.randomUUID().toString(),
            seniorUserId = seniorUserId,
            seniorName = seniorName,
            latitude = latitude,
            longitude = longitude,
            locationLabel = locationLabel,
            createdAt = System.currentTimeMillis()
        )
        firestore.collection(USERS)
            .document(seniorUserId)
            .collection(SOS_INCIDENTS)
            .document(incident.id)
            .set(
                mapOf(
                    "id" to incident.id,
                    "seniorUserId" to incident.seniorUserId,
                    "seniorName" to incident.seniorName,
                    "status" to incident.status,
                    "latitude" to incident.latitude,
                    "longitude" to incident.longitude,
                    "locationLabel" to incident.locationLabel,
                    "createdAt" to incident.createdAt,
                    "acknowledgedByUid" to "",
                    "acknowledgedByName" to "",
                    "acknowledgedAt" to 0L,
                    "resolvedAt" to 0L
                )
            )
            .await()
        Result.success(incident)
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        Log.e(TAG, "Failed to create SOS incident", error)
        Result.failure(error)
    }

    fun observeActiveIncident(seniorUserId: String): Flow<SOSIncident?> = callbackFlow {
        var registration: ListenerRegistration? = null
        registration = firestore.collection(USERS)
            .document(seniorUserId)
            .collection(SOS_INCIDENTS)
            .whereEqualTo("status", SOSIncident.STATUS_ACTIVE)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Failed to observe active SOS for $seniorUserId", error)
                    close(error)
                } else {
                    trySend(
                        snapshot?.documents
                            ?.mapNotNull { it.toObject(SOSIncident::class.java) }
                            ?.maxByOrNull { it.createdAt }
                    )
                }
            }
        awaitClose { registration?.remove() }
    }

    suspend fun acknowledgeIncident(
        seniorUserId: String,
        incidentId: String,
        familyUserId: String,
        familyName: String
    ): Result<Unit> = updateIncident(
        seniorUserId = seniorUserId,
        incidentId = incidentId,
        fields = mapOf(
            "acknowledgedByUid" to familyUserId,
            "acknowledgedByName" to familyName,
            "acknowledgedAt" to System.currentTimeMillis()
        )
    )

    suspend fun resolveIncident(seniorUserId: String, incidentId: String): Result<Unit> =
        updateIncident(
            seniorUserId = seniorUserId,
            incidentId = incidentId,
            fields = mapOf(
                "status" to SOSIncident.STATUS_RESOLVED,
                "resolvedAt" to System.currentTimeMillis()
            )
        )

    suspend fun cancelIncident(seniorUserId: String, incidentId: String): Result<Unit> =
        updateIncident(
            seniorUserId = seniorUserId,
            incidentId = incidentId,
            fields = mapOf(
                "status" to SOSIncident.STATUS_CANCELLED,
                "resolvedAt" to System.currentTimeMillis()
            )
        )

    suspend fun registerDeviceToken(userId: String, token: String): Result<Unit> = try {
        require(userId.isNotBlank() && token.isNotBlank()) { "A signed-in user and notification token are required." }
        firestore.collection(USERS)
            .document(userId)
            .collection(FCM_TOKENS)
            .document(tokenDocumentId(token))
            .set(
                mapOf(
                    "token" to token,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
        Result.success(Unit)
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        Log.e(TAG, "Failed to register device notifications for $userId", error)
        Result.failure(error)
    }

    private suspend fun updateIncident(
        seniorUserId: String,
        incidentId: String,
        fields: Map<String, Any>
    ): Result<Unit> = try {
        require(seniorUserId.isNotBlank() && incidentId.isNotBlank()) {
            "The SOS incident could not be identified."
        }
        firestore.collection(USERS)
            .document(seniorUserId)
            .collection(SOS_INCIDENTS)
            .document(incidentId)
            .update(fields)
            .await()
        Result.success(Unit)
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        Log.e(TAG, "Failed to update SOS incident $incidentId", error)
        Result.failure(error)
    }

    private fun tokenDocumentId(token: String): String =
        UUID.nameUUIDFromBytes(token.toByteArray(Charsets.UTF_8)).toString()

    private companion object {
        const val TAG = "SOSIncidentRepository"
        const val USERS = "users"
        const val SOS_INCIDENTS = "sosIncidents"
        const val FCM_TOKENS = "fcmTokens"
    }
}
