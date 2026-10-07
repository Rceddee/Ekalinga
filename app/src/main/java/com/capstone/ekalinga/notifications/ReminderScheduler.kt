package com.capstone.ekalinga.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.repository.MedicationDoseRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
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
        frequency: String = "Mon-Sun",
        userId: String = "",
        startDate: Long = 0L,
        endDate: Long = Long.MAX_VALUE,
        timeZoneId: String = ""
    ) {
        val calendar = calculateNextMedicationOccurrence(
            timeStr = timeStr,
            frequency = frequency,
            startDate = startDate,
            endDate = endDate,
            timeZoneId = timeZoneId
        )
        if (calendar == null) {
            cancelReminder(medicationId)
            return
        }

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
            putExtra("userId", userId)
            putExtra("startDate", startDate)
            putExtra("endDate", endDate)
            putExtra("timeZoneId", timeZoneId)
            putExtra("notificationType", "ALERT")
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            medicationId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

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
        medications.forEach { med ->
            med.timesList.forEach { time ->
                val reminderId = med.id + time
                if (med.isNotificationEnabled) {
                    scheduleMedicationReminder(
                        medicationId = reminderId,
                        name = med.name,
                        dosage = med.dosage,
                        timeStr = time,
                        frequency = med.frequency,
                        userId = med.userId,
                        startDate = med.startDate,
                        endDate = med.endDate,
                        timeZoneId = med.timeZoneId
                    )
                } else {
                    cancelReminder(reminderId)
                }
            }
        }
    }

    fun scheduleMissedDoseCheck(
        seniorUid: String,
        medication: Medication,
        timeStr: String,
        notificationUserId: String = ""
    ) {
        if (seniorUid.isBlank() || medication.id.isBlank()) return
        if (parseDaysOfWeek(medication.frequency).isEmpty()) {
            cancelMissedDoseCheck(seniorUid, medication.id, timeStr)
            return
        }
        val requestCode = missedDoseRequestCode(seniorUid, medication.id, timeStr)
        val due = nextDoseOccurrence(
            timeStr,
            medication.frequency,
            medication.startDate,
            medication.timeZoneId
        ) ?: run {
            cancelMissedDoseCheck(seniorUid, medication.id, timeStr)
            Log.e("ReminderScheduler", "Could not schedule missed-dose check for invalid time: $timeStr")
            return
        }
        if (due.timeInMillis < medication.startDate || due.timeInMillis > medication.endDate) {
            cancelMissedDoseCheck(seniorUid, medication.id, timeStr)
            return
        }
        val doseDateFormat = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = resolveTimeZone(medication.timeZoneId)
        }
        val doseDate = doseDateFormat.format(due.time)
        val doseId = MedicationDoseRepository.doseDocumentId(medication.id, doseDate, timeStr)
        val alarmAt = due.timeInMillis + MISSED_DOSE_GRACE_MILLIS
        if (alarmAt <= System.currentTimeMillis()) {
            cancelMissedDoseCheck(seniorUid, medication.id, timeStr)
            return
        }

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_MISSED_DOSE
            putExtra(EXTRA_MISSED_DOSE, true)
            putExtra("seniorUid", seniorUid)
            putExtra("doseId", doseId)
            putExtra("medicationId", medication.id)
            putExtra("medicationName", medication.name)
            putExtra("scheduledTime", timeStr)
            putExtra("scheduledAt", due.timeInMillis)
            putExtra("frequency", medication.frequency)
            putExtra("startDate", medication.startDate)
            putExtra("endDate", medication.endDate)
            putExtra("timeZoneId", medication.timeZoneId)
            putExtra("id", doseId.hashCode())
            putExtra("notificationUserId", notificationUserId)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmAt, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmAt, pendingIntent)
            }
            Log.d("ReminderScheduler", "Scheduled missed-dose check for ${medication.name} at $alarmAt")
        } catch (e: Exception) {
            Log.e("ReminderScheduler", "Could not schedule missed-dose check for ${medication.name}", e)
        }
    }

    fun cancelMissedDoseCheck(seniorUid: String, medicationId: String, timeStr: String) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            missedDoseRequestCode(seniorUid, medicationId, timeStr),
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_MISSED_DOSE
            },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun missedDoseRequestCode(seniorUid: String, medicationId: String, timeStr: String): Int =
        "$seniorUid|$medicationId|$timeStr".hashCode()

    private fun nextDoseOccurrence(
        timeStr: String,
        frequency: String,
        startDate: Long,
        timeZoneId: String
    ): Calendar? {
        val now = System.currentTimeMillis()
        val lowerBound = maxOf(now, startDate)
        val timeZone = resolveTimeZone(timeZoneId)
        val time = parseTimeToCalendar(timeStr, timeZone) ?: return null
        val activeDays = parseDaysOfWeek(frequency)
        val start = Calendar.getInstance(timeZone).apply { timeInMillis = lowerBound }
        for (offset in 0..7) {
            val candidate = (start.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, time.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, time.get(Calendar.MINUTE))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (activeDays.contains(candidate.get(Calendar.DAY_OF_WEEK)) &&
                candidate.timeInMillis >= startDate &&
                candidate.timeInMillis + MISSED_DOSE_GRACE_MILLIS > now
            ) {
                return candidate
            }
        }
        return null
    }

    fun scheduleNextMissedDoseCheck(intent: Intent) {
        val seniorUid = intent.getStringExtra("seniorUid") ?: return
        val medicationId = intent.getStringExtra("medicationId") ?: return
        val name = intent.getStringExtra("medicationName") ?: return
        val time = intent.getStringExtra("scheduledTime") ?: return
        val frequency = intent.getStringExtra("frequency") ?: "Daily"
        val startDate = intent.getLongExtra("startDate", 0L)
        val endDate = intent.getLongExtra("endDate", Long.MAX_VALUE)
        val timeZoneId = intent.getStringExtra("timeZoneId") ?: ""
        val notificationUserId = intent.getStringExtra("notificationUserId") ?: ""
        val medication = Medication(
            id = medicationId,
            userId = seniorUid,
            name = name,
            frequency = frequency,
            timesCsv = time,
            startDate = startDate,
            endDate = endDate,
            timeZoneId = timeZoneId
        )
        scheduleMissedDoseCheck(seniorUid, medication, time, notificationUserId)
    }

    fun scheduleAppointmentReminder(
        appointmentId: String,
        doctorName: String,
        timestamp: Long,
        reminderMinutesBefore: Int = 30,
        userId: String = ""
    ) {
        if (reminderMinutesBefore <= 0) {
            cancelReminder(appointmentId)
            return
        }
        val reminderTime = timestamp - reminderMinutesBefore * 60_000L
        if (reminderTime <= System.currentTimeMillis()) {
            cancelReminder(appointmentId)
            Log.i("ReminderScheduler", "Reminder time has passed for appointment $appointmentId")
            return
        }
        val reminderLabel = when {
            reminderMinutesBefore % (24 * 60) == 0 ->
                "${reminderMinutesBefore / (24 * 60)} day${if (reminderMinutesBefore == 24 * 60) "" else "s"}"
            reminderMinutesBefore % 60 == 0 ->
                "${reminderMinutesBefore / 60} hour${if (reminderMinutesBefore == 60) "" else "s"}"
            else -> "$reminderMinutesBefore minutes"
        }
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = "com.capstone.ekalinga.ACTION_REMINDER"
            putExtra("title", "Upcoming Appointment")
            putExtra("message", "Consultation with $doctorName in $reminderLabel")
            putExtra("id", appointmentId.hashCode())
            putExtra("userId", userId)
            putExtra("notificationType", "APPOINTMENT")
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            appointmentId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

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

    fun calculateNextOccurrence(timeStr: String, frequency: String): Calendar? {
        val baseCal = parseTimeToCalendar(timeStr) ?: return null
        val now = System.currentTimeMillis()
        val activeDays = parseDaysOfWeek(frequency)
        if (activeDays.isEmpty()) return null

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

        return null
    }

    internal fun calculateNextMedicationOccurrence(
        timeStr: String,
        frequency: String,
        startDate: Long,
        endDate: Long,
        timeZoneId: String = "",
        now: Long = System.currentTimeMillis()
    ): Calendar? {
        if (endDate < now || endDate < startDate) return null

        val timeZone = resolveTimeZone(timeZoneId)
        val time = parseTimeToCalendar(timeStr, timeZone) ?: return null
        val activeDays = parseDaysOfWeek(frequency)
        if (activeDays.isEmpty()) return null
        val firstDay = Calendar.getInstance(timeZone).apply {
            timeInMillis = maxOf(now, startDate)
        }
        for (offset in 0..7) {
            val candidate = (firstDay.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, time.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, time.get(Calendar.MINUTE))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (activeDays.contains(candidate.get(Calendar.DAY_OF_WEEK)) &&
                candidate.timeInMillis >= maxOf(now, startDate) &&
                candidate.timeInMillis <= endDate
            ) {
                return candidate
            }
        }
        return null
    }

    internal fun isActiveScheduledDose(
        medication: Medication,
        timeStr: String,
        scheduledAt: Long
    ): Boolean {
        if (!medication.isNotificationEnabled ||
            !medication.timesList.contains(timeStr) ||
            scheduledAt < medication.startDate ||
            scheduledAt > medication.endDate
        ) {
            return false
        }
        val scheduled = Calendar.getInstance(resolveTimeZone(medication.timeZoneId)).apply {
            timeInMillis = scheduledAt
        }
        return parseDaysOfWeek(medication.frequency).contains(scheduled.get(Calendar.DAY_OF_WEEK))
    }

    private fun resolveTimeZone(timeZoneId: String): TimeZone =
        TimeZone.getTimeZone(
            timeZoneId.takeIf { id -> id.isNotBlank() && TimeZone.getAvailableIDs().contains(id) }
                ?: TimeZone.getDefault().id
        )

    private fun parseDaysOfWeek(frequency: String): Set<Int> {
        val freqLower = frequency.lowercase(Locale.ROOT).trim()
        val allDays = setOf(
            Calendar.SUNDAY, Calendar.MONDAY, Calendar.TUESDAY,
            Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY
        )

        if (freqLower.contains("as needed")) return emptySet()

        if (freqLower.contains("daily") || freqLower.contains("everyday") ||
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

        return matchedDays
    }

    private fun parseTimeToCalendar(
        timeStr: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Calendar? {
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
            format.timeZone = timeZone
            format.isLenient = false
            val parsePosition = java.text.ParsePosition(0)
            val parsed = format.parse(cleaned, parsePosition)
            if (parsed != null && parsePosition.index == cleaned.length) {
                return Calendar.getInstance(timeZone).apply {
                    time = parsed
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
            }
        }
        return null
    }

    companion object {
        const val ACTION_MISSED_DOSE = "com.capstone.ekalinga.ACTION_MISSED_DOSE"
        const val EXTRA_MISSED_DOSE = "missedDoseAlert"
        const val MISSED_DOSE_GRACE_MILLIS = 15 * 60 * 1000L
    }
}
