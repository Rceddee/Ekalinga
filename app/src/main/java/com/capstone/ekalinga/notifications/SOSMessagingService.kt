package com.capstone.ekalinga.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.capstone.ekalinga.MainActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.firestore.FieldValue
import java.util.UUID

class SOSMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(PENDING_TOKEN, token)
            .apply()
        registerToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val incidentId = message.data["incidentId"].orEmpty()
        if (message.data["type"] == "SOS_ACK") {
            clearAlarm(this, incidentId)
            return
        }
        if (message.data["type"] != "SOS") return

        val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
        val seniorUserId = message.data["seniorUserId"].orEmpty()
        if (!currentUserId.isNullOrBlank() && currentUserId == seniorUserId) {
            Log.d(TAG, "Ignoring SOS push alert on the sender's own device")
            return
        }

        val seniorName = message.data["seniorName"].orEmpty().ifBlank { "Your family member" }
        val location = message.data["locationLabel"].orEmpty()
        if (incidentId.isBlank()) {
            Log.w(TAG, "Received an SOS alert without an incident ID")
            return
        }

        createAlarmChannel()
        val openDashboard = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("OPEN_SCREEN", "family_dashboard")
            putExtra("SOS_INCIDENT_ID", incidentId)
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            incidentId.hashCode(),
            openDashboard,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = buildString {
            append("$seniorName needs help.")
            if (location.isNotBlank()) append(" Location: $location")
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Emergency SOS")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(this)
                .notify(notificationId(incidentId), notification)
        } catch (error: SecurityException) {
            Log.e(TAG, "Notification permission is unavailable for SOS alert", error)
        }
    }

    private fun registerToken(token: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val documentId = UUID.nameUUIDFromBytes(token.toByteArray(Charsets.UTF_8)).toString()
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(user.uid)
            .collection("fcmTokens")
            .document(documentId)
            .set(mapOf("token" to token, "updatedAt" to FieldValue.serverTimestamp()))
            .addOnFailureListener { error ->
                Log.e(TAG, "Failed to save the Family alert token", error)
            }
    }

    private fun createAlarmChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Emergency SOS alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Persistent alerts when a linked senior activates SOS"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 1000, 500, 1000, 500, 1000)
            setSound(sound, attributes)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "SOSMessagingService"
        private const val PREFERENCES = "sos_messaging"
        const val PENDING_TOKEN = "pending_fcm_token"
        const val CHANNEL_ID = "emergency_sos_v1"

        fun notificationId(incidentId: String): Int =
            1_000_000_000 + (incidentId.hashCode() and 0x0fffffff)

        fun clearAlarm(context: Context, incidentId: String) {
            NotificationManagerCompat.from(context).cancel(notificationId(incidentId))
        }
    }
}
