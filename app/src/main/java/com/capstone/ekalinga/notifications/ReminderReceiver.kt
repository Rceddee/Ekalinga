package com.capstone.ekalinga.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.capstone.ekalinga.data.repository.NotificationRepository
import com.capstone.ekalinga.MainActivity
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {

    @Inject
    lateinit var notificationRepository: NotificationRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
            )
        ) {
            val workRequest = OneTimeWorkRequestBuilder<RescheduleWorker>().build()
            WorkManager.getInstance(context).enqueue(workRequest)
            return
        }

        if (intent.getBooleanExtra(ReminderScheduler.EXTRA_MISSED_DOSE, false)) {
            notifyFamilyIfDoseWasMissed(context, intent)
            return
        }

        val rawTitle = intent.getStringExtra("title") ?: "Medication Reminder"
        val medicationName = intent.getStringExtra("medicationName")
            ?: intent.getStringExtra("name")
            ?: rawTitle.replace("Medication Time:", "").replace("Medication Time", "").trim().ifBlank { "Medication" }
        val dosage = intent.getStringExtra("dosage") ?: ""
        val medicationId = intent.getStringExtra("medicationId")
        val timeStr = intent.getStringExtra("timeStr")
        val frequency = intent.getStringExtra("frequency") ?: "Mon-Sun"
        val doctorName = intent.getStringExtra("doctorName")
        val timestamp = intent.getLongExtra("timestamp", 0L)
        val id = intent.getIntExtra("id", (medicationId ?: rawTitle).hashCode())

        val title = if (medicationId != null) "⏰ Time for your Medication: $medicationName" else rawTitle
        val message = intent.getStringExtra("message")
            ?: if (dosage.isNotBlank()) "Please take your scheduled dose: $medicationName ($dosage)" else "Time to take your medication: $medicationName"

        showNotificationAndSound(context, id, title, message)
        saveInAppNotificationAsync(
            userId = intent.getStringExtra("userId"),
            title = title,
            message = message,
            type = intent.getStringExtra("notificationType") ?: "ALERT"
        )

        // Reschedule for next scheduled occurrence (Mon-Sun or specific days)
        val scheduler = ReminderScheduler(context)
        if (medicationId != null && timeStr != null) {
            scheduler.scheduleMedicationReminder(
                medicationId = medicationId,
                name = medicationName,
                dosage = dosage,
                timeStr = timeStr,
                frequency = frequency,
                userId = intent.getStringExtra("userId") ?: "",
                startDate = intent.getLongExtra("startDate", 0L),
                endDate = intent.getLongExtra("endDate", Long.MAX_VALUE),
                timeZoneId = intent.getStringExtra("timeZoneId") ?: ""
            )
        }
    }

    private fun saveInAppNotificationAsync(
        userId: String?,
        title: String,
        message: String,
        type: String
    ) {
        if (userId.isNullOrBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                saveInAppNotification(userId, title, message, type)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("ReminderReceiver", "Could not save reminder notification for user $userId", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun saveInAppNotification(
        userId: String?,
        title: String,
        message: String,
        type: String
    ) {
        if (userId.isNullOrBlank()) return
        notificationRepository.addNotification(userId, title, message, type)
    }

    private fun notifyFamilyIfDoseWasMissed(context: Context, intent: Intent) {
        val seniorUid = intent.getStringExtra("seniorUid")
        val doseId = intent.getStringExtra("doseId")
        val medicationId = intent.getStringExtra("medicationId")
        val scheduledTime = intent.getStringExtra("scheduledTime")
        val scheduledAt = intent.getLongExtra("scheduledAt", 0L)
        val medicationName = intent.getStringExtra("medicationName") ?: "a scheduled medication"
        if (seniorUid.isNullOrBlank() || doseId.isNullOrBlank() ||
            medicationId.isNullOrBlank() || scheduledTime.isNullOrBlank() || scheduledAt == 0L
        ) {
            Log.e("ReminderReceiver", "Missed-dose alarm is missing its senior, medication, time, or dose identifier")
            return
        }

        val pendingResult = goAsync()
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(seniorUid)
            .collection("medicationDoseLogs")
            .document(doseId)
            .get()
            .addOnCompleteListener { task ->
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        var shouldFallbackReschedule = true
                        if (task.isSuccessful) {
                            val snapshot = task.result
                            if (snapshot == null) {
                                Log.e("ReminderReceiver", "Dose verification returned no Firestore document snapshot")
                            } else {
                                val medicationSnapshot = FirebaseFirestore.getInstance()
                                    .collection("users")
                                    .document(seniorUid)
                                    .collection("medications")
                                    .document(medicationId)
                                    .get()
                                    .await()
                                val medication = medicationSnapshot.toObject(
                                    com.capstone.ekalinga.data.model.Medication::class.java
                                )
                                val scheduler = ReminderScheduler(context)
                                if (medication == null ||
                                    !scheduler.isActiveScheduledDose(medication, scheduledTime, scheduledAt)
                                ) {
                                    ReminderScheduler(context).cancelMissedDoseCheck(
                                        seniorUid,
                                        medicationId,
                                        scheduledTime
                                    )
                                    shouldFallbackReschedule = false
                                } else {
                                    if (!snapshot.exists()) {
                                        val message =
                                            "${medication.name.ifBlank { medicationName }} was not marked taken 15 minutes after its scheduled time."
                                        showMissedDoseNotification(
                                            context,
                                            intent.getIntExtra("id", doseId.hashCode()),
                                            message
                                        )
                                        try {
                                            saveInAppNotification(
                                                userId = intent.getStringExtra("notificationUserId"),
                                                title = "Medication dose may have been missed",
                                                message = message,
                                                type = "ALERT"
                                            )
                                        } catch (e: Exception) {
                                            Log.e("ReminderReceiver", "Could not save missed-dose notification", e)
                                        }
                                    }
                                    scheduler.scheduleMissedDoseCheck(
                                        seniorUid,
                                        medication,
                                        scheduledTime,
                                        intent.getStringExtra("notificationUserId") ?: ""
                                    )
                                    shouldFallbackReschedule = false
                                }
                            }
                        } else {
                            Log.e("ReminderReceiver", "Could not verify whether dose was taken", task.exception)
                        }
                        if (shouldFallbackReschedule) {
                            ReminderScheduler(context).scheduleNextMissedDoseCheck(intent)
                        }
                    } catch (e: Exception) {
                        Log.e("ReminderReceiver", "Failed to process missed-dose alert", e)
                        ReminderScheduler(context).scheduleNextMissedDoseCheck(intent)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
    }

    private fun showMissedDoseNotification(
        context: Context,
        id: Int,
        message: String
    ) {
        if (!canPostNotifications(context)) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "family_missed_dose_alerts"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    "Family medication alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts family when a scheduled medication dose is not marked taken"
                    enableVibration(true)
                }
            )
        }
        val openFamilyDashboard = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("OPEN_SCREEN", "family_dashboard")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.notify(
            id,
            NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("Medication dose may have been missed")
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(openFamilyDashboard)
                .build()
        )
    }

    private fun showNotificationAndSound(context: Context, id: Int, title: String, message: String) {
        if (!canPostNotifications(context)) return

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "medication_alarms_v2"
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setFlags(AudioAttributes.FLAG_AUDIBILITY_ENFORCED)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Medication Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Loud alarms and reminders for medication intake"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
                setSound(soundUri, audioAttributes)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                enableLights(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Play loud audible alarm sound directly to guarantee it rings
        try {
            val ringtone = RingtoneManager.getRingtone(context, soundUri)
            ringtone?.audioAttributes = audioAttributes
            ringtone?.play()
            // Auto-stop ringtone after 12 seconds so it doesn't ring indefinitely
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    if (ringtone?.isPlaying == true) {
                        ringtone.stop()
                    }
                } catch (_: Exception) {}
            }, 12000L)
        } catch (e: Exception) {
            Log.e("ReminderReceiver", "Could not play ringtone directly: ${e.message}")
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("OPEN_SCREEN", "medication")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 800, 400, 800, 400, 800))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_today, "Open Meds", pendingIntent)

        notificationManager.notify(id, builder.build())
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            Log.w("ReminderReceiver", "App notifications are disabled")
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w("ReminderReceiver", "Notification permission is not granted")
            return false
        }
        return true
    }
}
