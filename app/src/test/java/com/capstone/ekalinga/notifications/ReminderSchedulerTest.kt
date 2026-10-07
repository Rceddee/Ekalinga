package com.capstone.ekalinga.notifications

import android.app.AlarmManager
import android.content.Context
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReminderSchedulerTest {

    private val alarmManager = mockk<AlarmManager>(relaxed = true)
    private val context = mockk<Context> {
        every { getSystemService(Context.ALARM_SERVICE) } returns alarmManager
    }
    private val scheduler = ReminderScheduler(context)

    @Test
    fun `next occurrence is not scheduled before medication start time`() {
        val now = calendar(2026, Calendar.JANUARY, 5, 7, 0).timeInMillis
        val startDate = calendar(2026, Calendar.JANUARY, 6, 9, 0).timeInMillis
        val endDate = calendar(2026, Calendar.JANUARY, 10, 23, 59).timeInMillis

        val next = scheduler.calculateNextMedicationOccurrence(
            timeStr = "08:00 AM",
            frequency = "Mon-Sun",
            startDate = startDate,
            endDate = endDate,
            now = now
        )

        assertNotNull(next)
        val due = requireNotNull(next)
        assertEquals(Calendar.WEDNESDAY, due.get(Calendar.DAY_OF_WEEK))
        assertEquals(8, due.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun `next occurrence is not scheduled past medication end date`() {
        val now = calendar(2026, Calendar.JANUARY, 5, 9, 0).timeInMillis
        val startDate = calendar(2026, Calendar.JANUARY, 1, 0, 0).timeInMillis
        val endDate = calendar(2026, Calendar.JANUARY, 5, 8, 30).timeInMillis

        val next = scheduler.calculateNextMedicationOccurrence(
            timeStr = "08:00 AM",
            frequency = "Mon-Fri",
            startDate = startDate,
            endDate = endDate,
            now = now
        )

        assertNull(next)
    }

    @Test
    fun `as needed medication has no scheduled reminder`() {
        val now = calendar(2026, Calendar.JANUARY, 5, 7, 0).timeInMillis

        val next = scheduler.calculateNextMedicationOccurrence(
            timeStr = "08:00 AM",
            frequency = "As Needed",
            startDate = now,
            endDate = calendar(2026, Calendar.JANUARY, 10, 23, 59).timeInMillis,
            now = now
        )

        assertNull(next)
    }

    @Test
    fun `unsupported or blank frequency does not schedule a daily reminder`() {
        val now = calendar(2026, Calendar.JANUARY, 5, 7, 0).timeInMillis
        val endDate = calendar(2026, Calendar.JANUARY, 10, 23, 59).timeInMillis

        assertNull(
            scheduler.calculateNextMedicationOccurrence(
                timeStr = "08:00 AM",
                frequency = "Weekly",
                startDate = now,
                endDate = endDate,
                now = now
            )
        )
        assertNull(
            scheduler.calculateNextMedicationOccurrence(
                timeStr = "08:00 AM",
                frequency = "",
                startDate = now,
                endDate = endDate,
                now = now
            )
        )
    }

    @Test
    fun `invalid time is not replaced by the current time`() {
        val now = calendar(2026, Calendar.JANUARY, 5, 7, 0).timeInMillis

        assertNull(
            scheduler.calculateNextMedicationOccurrence(
                timeStr = "not a time",
                frequency = "Mon-Sun",
                startDate = now,
                endDate = calendar(2026, Calendar.JANUARY, 10, 23, 59).timeInMillis,
                now = now
            )
        )
    }

    @Test
    fun `medication reminder uses the medication owner's time zone`() {
        val timeZone = TimeZone.getTimeZone("America/Los_Angeles")
        val now = calendar(2026, Calendar.JANUARY, 5, 7, 0, timeZone).timeInMillis
        val startDate = calendar(2026, Calendar.JANUARY, 1, 0, 0, timeZone).timeInMillis
        val endDate = calendar(2026, Calendar.JANUARY, 5, 23, 59, timeZone).timeInMillis

        val next = scheduler.calculateNextMedicationOccurrence(
            timeStr = "08:00 AM",
            frequency = "Mon-Fri",
            startDate = startDate,
            endDate = endDate,
            timeZoneId = timeZone.id,
            now = now
        )

        assertNotNull(next)
        val due = requireNotNull(next)
        assertEquals(8, due.get(Calendar.HOUR_OF_DAY))
        assertEquals(timeZone.id, due.timeZone.id)
    }

    private fun calendar(year: Int, month: Int, day: Int, hour: Int, minute: Int): Calendar =
        Calendar.getInstance().apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }

    private fun calendar(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        timeZone: TimeZone
    ): Calendar =
        Calendar.getInstance(timeZone).apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }
}
