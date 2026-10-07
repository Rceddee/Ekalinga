package com.capstone.ekalinga.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class MedicationDoseRepositoryDateTest {

    @Test
    fun `dose date uses medication owner's time zone`() {
        val scheduledNearUtcMidnight = Instant.parse("2026-01-01T01:00:00Z").toEpochMilli()

        assertEquals(
            "2025-12-31",
            MedicationDoseRepository.todayDoseDate(
                now = scheduledNearUtcMidnight,
                timeZoneId = "America/Los_Angeles"
            )
        )
    }

    @Test
    fun `unknown or weekly frequency is not treated as scheduled today`() {
        val now = Instant.parse("2026-01-05T12:00:00Z").toEpochMilli()

        assertEquals(
            false,
            MedicationDoseRepository.isScheduledToday("", now, "UTC")
        )
        assertEquals(
            false,
            MedicationDoseRepository.isScheduledToday("Weekly", now, "UTC")
        )
    }

    @Test
    fun `day ranges remain valid when the frequency has a schedule suffix`() {
        val tuesday = Instant.parse("2026-01-06T12:00:00Z").toEpochMilli()
        val saturday = Instant.parse("2026-01-10T12:00:00Z").toEpochMilli()

        assertTrue(
            MedicationDoseRepository.isScheduledToday("Mon-Sun (Nightly)", tuesday, "UTC")
        )
        assertTrue(
            MedicationDoseRepository.isScheduledToday("Mon-Fri (After Meals)", tuesday, "UTC")
        )
        assertFalse(
            MedicationDoseRepository.isScheduledToday("Mon-Fri (After Meals)", saturday, "UTC")
        )
        assertTrue(
            MedicationDoseRepository.isScheduledToday("Sat-Sun (Morning)", saturday, "UTC")
        )
        assertFalse(
            MedicationDoseRepository.isScheduledToday("Sat-Sun (Morning)", tuesday, "UTC")
        )
    }
}
