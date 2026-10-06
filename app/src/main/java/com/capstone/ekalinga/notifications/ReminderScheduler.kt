package com.capstone.ekalinga.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.capstone.ekalinga.data.model.Medication
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleMedicationReminder(
        medicationId: String,
        name: String,
        dosage: String,
        timeStr: String, // e.g. "08:00 AM"
        frequency: String = "Mon-Sun"
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = "com.capstone.ekalinga.ACTION_REMINDER"
            putExtra("title", "Medication Time: $name")
            putExtra("medicationName", name)
            putExtra("name", name)
            putExtra("dosage", dosage)
            putExtra("message", "Time to take $name ($dosage)")
            putExtra("id", medicationId.hashCode())
            putExtra("medicationId", medicationId)
            putExtra("timeStr", timeStr)
            putExtra("frequency", frequency)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            medicationId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = calculateNextOccurrence(timeStr, frequency)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            }
            Log.d("ReminderScheduler", "Scheduled alarm for $name ($dosage) at ${calendar.time} [Freq: $frequency]")
        } catch (e: Exception) {
            Log.e("ReminderScheduler", "Error scheduling alarm: ${e.message}")
        }
    }

    fun scheduleAllMedications(medications: List<Medication>) {
        medications.filter { it.isNotificationEnabled }.forEach { med ->
            med.timesList.forEach { time ->
                scheduleMedicationReminder(
                    medicationId = med.id + time,
                    name = med.name,
                    dosage = med.dosage,
                    timeStr = time,
                    frequency = med.frequency
                )
            }
        }
    }

    fun scheduleAppointmentReminder(
        appointmentId: String,
        doctorName: String,
        timestamp: Long
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = "com.capstone.ekalinga.ACTION_REMINDER"
            putExtra("title", "Upcoming Appointment")
            putExtra("message", "Consultation with $doctorName in 30 minutes")
            putExtra("id", appointmentId.hashCode())
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            appointmentId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Schedule 30 minutes before
        val reminderTime = timestamp - (30 * 60 * 1000)

        if (reminderTime > System.currentTimeMillis()) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            reminderTime,
                            pendingIntent
                        )
                    } else {
                        alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            reminderTime,
                            pendingIntent
                        )
                    }
                } else {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminderTime,
                        pendingIntent
                    )
                }
                Log.d("ReminderScheduler", "Scheduled appointment reminder for $doctorName at $reminderTime")
            } catch (e: Exception) {
                Log.e("ReminderScheduler", "Error scheduling appointment alarm: ${e.message}")
            }
        }
    }

    fun cancelReminder(id: String) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = "com.capstone.ekalinga.ACTION_REMINDER"
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
            Log.d("ReminderScheduler", "Cancelled reminder for $id")
        }
    }

    fun calculateNextOccurrence(timeStr: String, frequency: String): Calendar {
        val baseCal = parseTimeToCalendar(timeStr)
        val now = System.currentTimeMillis()
        val activeDays = parseDaysOfWeek(frequency)

        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, baseCal.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, baseCal.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Check if today matches activeDays and the time is still in the future
        val todayDayOfWeek = target.get(Calendar.DAY_OF_WEEK)
        if (activeDays.contains(todayDayOfWeek) && target.timeInMillis > now) {
            return target
        }

        // Look forward day by day (up to 7 days) to find the next matching active day
        for (i in 1..7) {
            val candidate = (target.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, i)
            }
            if (activeDays.contains(candidate.get(Calendar.DAY_OF_WEEK))) {
                return candidate
            }
        }

        target.add(Calendar.DAY_OF_YEAR, 1)
        return target
    }

    private fun parseDaysOfWeek(frequency: String): Set<Int> {
        val freqLower = frequency.lowercase(Locale.ROOT).trim()
        val allDays = setOf(
            Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY,
            Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY
        )

        if (freqLower.isEmpty() || freqLower.contains("daily") || freqLower.contains("everyday") ||
            freqLower.contains("mon-sun") || freqLower.contains("mon - sun") || freqLower.contains("every day")
        ) {
            return allDays
        }

        if (freqLower.contains("mon-fri") || freqLower.contains("mon - fri") || freqLower.contains("weekday")) {
            return setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)
        }

        if (freqLower.contains("sat-sun") || freqLower.contains("sat - sun") || freqLower.contains("weekend")) {
            return setOf(Calendar.SATURDAY, Calendar.SUNDAY)
        }

        val matchedDays = mutableSetOf<Int>()
        if (freqLower.contains("sun")) matchedDays.add(Calendar.SUNDAY)
        if (freqLower.contains("mon")) matchedDays.add(Calendar.MONDAY)
        if (freqLower.contains("tue")) matchedDays.add(Calendar.TUESDAY)
        if (freqLower.contains("wed")) matchedDays.add(Calendar.WEDNESDAY)
        if (freqLower.contains("thu")) matchedDays.add(Calendar.THURSDAY)
        if (freqLower.contains("fri")) matchedDays.add(Calendar.FRIDAY)
        if (freqLower.contains("sat")) matchedDays.add(Calendar.SATURDAY)

        return if (matchedDays.isNotEmpty()) matchedDays else allDays
    }

    private fun parseTimeToCalendar(timeStr: String): Calendar {
        val calendar = Calendar.getInstance()
        val cleaned = timeStr.trim().replace("\\s+".toRegex(), " ")
        val formats = listOf(
            java.text.SimpleDateFormat("hh:mm a", Locale.US),
            java.text.SimpleDateFormat("h:mm a", Locale.US),
            java.text.SimpleDateFormat("hh:mma", Locale.US),
            java.text.SimpleDateFormat("h:mma", Locale.US),
            java.text.SimpleDateFormat("HH:mm", Locale.US),
            java.text.SimpleDateFormat("H:mm", Locale.US)
        )
        for (format in formats) {
            try {
                val parsed = format.parse(cleaned)
                if (parsed != null) {
                    val temp = Calendar.getInstance().apply { time = parsed }
                    calendar.set(Calendar.HOUR_OF_DAY, temp.get(Calendar.HOUR_OF_DAY))
                    calendar.set(Calendar.MINUTE, temp.get(Calendar.MINUTE))
                    calendar.set(Calendar.SECOND, 0)
                    calendar.set(Calendar.MILLISECOND, 0)
                    return calendar
                }
            } catch (_: Exception) {}
        }

        // Fallback manual regex
        val match = "(\\d{1,2}):(\\d{2})\\s*(AM|PM|am|pm)?".toRegex().find(cleaned)
        if (match != null) {
            var hour = match.groupValues[1].toIntOrNull() ?: 8
            val minute = match.groupValues[2].toIntOrNull() ?: 0
            val amPm = match.groupValues[3].uppercase(Locale.US)
            if (amPm == "PM" && hour < 12) hour += 12
            if (amPm == "AM" && hour == 12) hour = 0
            calendar.set(Calendar.HOUR_OF_DAY, hour)
            calendar.set(Calendar.MINUTE, minute)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            return calendar
        }
        return calendar
    }
}
