package com.capstone.ekalinga.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.capstone.ekalinga.MainActivity
import com.capstone.ekalinga.R
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.firestore.FirebaseFirestore

class SOSLocationService : Service() {
    private var currentIncidentId: String? = null
    private var currentSeniorId: String? = null
    private val locationClient by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            val seniorId = currentSeniorId ?: return
            val incidentId = currentIncidentId ?: return
            FirebaseFirestore.getInstance()
                .collection("users")
                .document(seniorId)
                .collection("sosIncidents")
                .document(incidentId)
                .update(
                    mapOf(
                        "latitude" to location.latitude,
                        "longitude" to location.longitude,
                        "locationLabel" to "Updated location: ${location.latitude}, ${location.longitude}"
                    )
                )
                .addOnFailureListener { error ->
                    Log.e(TAG, "Failed to update active SOS location", error)
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopLocationUpdates()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val seniorId = intent?.getStringExtra(EXTRA_SENIOR_ID).orEmpty()
        val incidentId = intent?.getStringExtra(EXTRA_INCIDENT_ID).orEmpty()
        if (seniorId.isBlank() || incidentId.isBlank() || !hasLocationPermission()) {
            Log.w(TAG, "Location permission or IDs unavailable; safely stopping service")
            try {
                startForeground(NOTIFICATION_ID, buildNotification(incidentId))
                stopForeground(STOP_FOREGROUND_REMOVE)
            } catch (_: Exception) {}
            stopSelf()
            return START_NOT_STICKY
        }

        currentSeniorId = seniorId
        currentIncidentId = incidentId
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                androidx.core.app.ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    buildNotification(incidentId),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(NOTIFICATION_ID, buildNotification(incidentId))
            }
        } catch (error: Exception) {
            Log.e(TAG, "Could not start SOS location foreground service", error)
            try {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } catch (_: Exception) {}
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            locationClient.requestLocationUpdates(
                LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL_MS)
                    .setMinUpdateIntervalMillis(MIN_UPDATE_INTERVAL_MS)
                    .build(),
                locationCallback,
                mainLooper
            )
        } catch (error: SecurityException) {
            Log.e(TAG, "Could not start active SOS location updates", error)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopLocationUpdates()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun hasLocationPermission(): Boolean = hasPermission(this)

    private fun stopLocationUpdates() {
        locationClient.removeLocationUpdates(locationCallback)
    }

    private fun buildNotification(incidentId: String) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("SOS active")
            .setContentText("Sharing your location with linked family")
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    incidentId.hashCode(),
                    Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        putExtra("OPEN_SCREEN", "sos")
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

    companion object {
        private const val TAG = "SOSLocationService"
        private const val ACTION_START = "com.capstone.ekalinga.action.START_SOS_LOCATION"
        private const val ACTION_STOP = "com.capstone.ekalinga.action.STOP_SOS_LOCATION"
        private const val EXTRA_SENIOR_ID = "sos_senior_id"
        private const val EXTRA_INCIDENT_ID = "sos_incident_id"
        private const val CHANNEL_ID = "sos_location_sharing"
        private const val NOTIFICATION_ID = 8312
        private const val UPDATE_INTERVAL_MS = 15_000L
        private const val MIN_UPDATE_INTERVAL_MS = 5_000L

        fun hasPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

        fun start(context: Context, seniorId: String, incidentId: String) {
            if (!hasPermission(context)) {
                Log.w(TAG, "Location permission unavailable; not starting SOSLocationService")
                return
            }
            createChannel(context)
            val intent = Intent(context, SOSLocationService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SENIOR_ID, seniorId)
                putExtra(EXTRA_INCIDENT_ID, incidentId)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (error: Exception) {
                Log.e(TAG, "Failed to start foreground service", error)
            }
        }

        fun stop(context: Context) {
            try {
                context.startService(
                    Intent(context, SOSLocationService::class.java).apply {
                        action = ACTION_STOP
                    }
                )
            } catch (error: Exception) {
                Log.e(TAG, "Failed to stop service", error)
            }
        }

        private fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Active SOS location sharing",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when E-KALINGA is sharing your location during an SOS"
                setSound(null, null)
                enableVibration(false)
            }
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }
}
