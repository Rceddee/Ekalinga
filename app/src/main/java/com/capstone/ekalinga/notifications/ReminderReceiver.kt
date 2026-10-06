package com.capstone.ekalinga.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.capstone.ekalinga.MainActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {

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

        // Reschedule for next scheduled occurrence (Mon-Sun or specific days)
        val scheduler = ReminderScheduler(context)
        if (medicationId != null && timeStr != null) {
            scheduler.scheduleMedicationReminder(
                medicationId = medicationId,
                name = medicationName,
                dosage = dosage,
                timeStr = timeStr,
                frequency = frequency
            )
        }
    }

    private fun showNotificationAndSound(context: Context, id: Int, title: String, message: String) {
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
}
