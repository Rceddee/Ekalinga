package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.FamilyMember
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AppointmentRepository
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.FamilyInviteRepository
import com.capstone.ekalinga.data.repository.FamilyRepository
import com.capstone.ekalinga.data.repository.HealthRecordRepository
import com.capstone.ekalinga.data.repository.LinkedSeniorSummary
import com.capstone.ekalinga.data.repository.MedicationRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.capstone.ekalinga.notifications.ReminderScheduler
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyControllerTest {

    private val authRepository = mockk<AuthRepository>(relaxed = true)
    private val familyRepository = mockk<FamilyRepository>(relaxed = true)
    private val familyInviteRepository = mockk<FamilyInviteRepository>(relaxed = true)
    private val medicationRepository = mockk<MedicationRepository>(relaxed = true)
    private val reminderScheduler = mockk<ReminderScheduler>(relaxed = true)
    private val controller = FamilyController(
        authRepository = authRepository,
        recordRepository = mockk<HealthRecordRepository>(relaxed = true),
        medicationRepository = medicationRepository,
        appointmentRepository = mockk<AppointmentRepository>(relaxed = true),
        familyRepository = familyRepository,
        familyInviteRepository = familyInviteRepository,
        reminderScheduler = reminderScheduler
    )

    @Test
    fun `linkSenior redeems a one-time invite and caches granted permissions`() = runTest {
        val caregiver = User(id = "family-1", name = "Care Giver", role = "FAMILY")
        val senior = User(id = "senior-1", name = "Senior User", role = "SENIOR")
        val access = FamilyMember(
            id = caregiver.id,
            seniorUserId = senior.id,
            canAccessSOS = true,
            canAccessPrescriptions = true,
            canAccessMessages = true,
            canAccessAppointments = true,
            isPrimary = true
        )
        coEvery { authRepository.getUserProfileResult("family-1") } returns Result.success(caregiver)
        coEvery {
            familyInviteRepository.redeemInvite(caregiver, "ABCD234567")
        } returns Result.success(LinkedSeniorSummary(senior, access))

        val result = controller.linkSenior("family-1", " ABCD234567 ")

        assertEquals(senior, result.getOrThrow())
        coVerify { familyInviteRepository.redeemInvite(caregiver, "ABCD234567") }
        coVerify { familyRepository.cacheFamilyMember(access) }
        coVerify { authRepository.refreshUserProfile() }
    }

    @Test
    fun `invite codes are generated and normalized as 10-character one-time codes`() {
        val repository = FamilyInviteRepository(mockk<FirebaseFirestore>(relaxed = true))
        val generateMethod = FamilyInviteRepository::class.java.getDeclaredMethod("generateInviteCode")
        val normalizeMethod = FamilyInviteRepository::class.java.getDeclaredMethod(
            "normalizeInviteCode",
            String::class.java
        )
        generateMethod.isAccessible = true
        normalizeMethod.isAccessible = true

        val generated = generateMethod.invoke(repository) as String
        val normalized = normalizeMethod.invoke(repository, generated) as String

        assertEquals(10, generated.length)
        assertEquals(generated, normalized)
        assertEquals("", normalizeMethod.invoke(repository, "SHORT"))
    }

    @Test
    fun `invite codes expire after two minutes`() {
        val field = FamilyInviteRepository::class.java.getDeclaredField("INVITE_TTL_MILLIS")
        field.isAccessible = true

        assertEquals(2 * 60 * 1000L, field.getLong(null))
    }

    @Test
    fun `linkSenior rejects non-caregiver accounts before redeeming`() = runTest {
        coEvery {
            authRepository.getUserProfileResult("family-1")
        } returns Result.success(User(id = "family-1", role = "SENIOR"))

        val result = controller.linkSenior("family-1", "ABCD234567")

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { familyInviteRepository.redeemInvite(any(), any()) }
    }

    @Test
    fun `linkSenior rejects a blank invite code`() = runTest {
        val result = controller.linkSenior("family-1", " ")

        assertEquals("Enter the one-time invite code.", result.exceptionOrNull()?.message)
        coVerify(exactly = 0) { authRepository.getUserProfileResult(any()) }
        coVerify(exactly = 0) { familyInviteRepository.redeemInvite(any(), any()) }
    }

    @Test
    fun `linkSenior returns Firestore redemption failures without caching access`() = runTest {
        val failure = IllegalStateException("The invite code is invalid or expired.")
        val caregiver = User(id = "family-1", name = "Care Giver", role = "FAMILY")
        coEvery { authRepository.getUserProfileResult("family-1") } returns Result.success(caregiver)
        coEvery {
            familyInviteRepository.redeemInvite(caregiver, "BADCODE123")
        } returns Result.failure(failure)

        val result = controller.linkSenior("family-1", "BADCODE123")

        assertEquals(failure, result.exceptionOrNull())
        coVerify(exactly = 0) { familyRepository.cacheFamilyMember(any()) }
    }

    @Test
    fun `deleteFamilyMember revokes remotely before removing local membership`() = runTest {
        coEvery {
            familyInviteRepository.revokeMember("senior-1", "family-1")
        } returns Result.success(Unit)

        val result = controller.deleteFamilyMember("family-1", "senior-1")

        assertTrue(result.isSuccess)
        coVerify { familyInviteRepository.revokeMember("senior-1", "family-1") }
        coVerify { familyRepository.removeFamilyMemberLocally("family-1", "senior-1") }
    }

    @Test
    fun `deleteFamilyMember retains local access when remote revoke fails`() = runTest {
        val failure = IllegalStateException("network unavailable")
        coEvery {
            familyInviteRepository.revokeMember("senior-1", "family-1")
        } returns Result.failure(failure)

        val result = controller.deleteFamilyMember("family-1", "senior-1")

        assertEquals(failure, result.exceptionOrNull())
        coVerify(exactly = 0) { familyRepository.removeFamilyMemberLocally(any(), any()) }
    }

    @Test
    fun `sync schedules missed-dose checks for every shared medication time`() = runTest {
        val medication = Medication(
            id = "med-1",
            userId = "senior-1",
            name = "Medication",
            timesCsv = "08:00 AM, 08:00 PM"
        )
        every { authRepository.currentUserId } returns "family-1"
        coEvery { authRepository.getUserProfile("family-1") } returns User(
            id = "family-1",
            role = "FAMILY",
            linkedSeniorId = "senior-1"
        )
        coEvery {
            familyRepository.getFamilyMember("senior-1", "family-1")
        } returns FamilyMember(
            id = "family-1",
            seniorUserId = "senior-1",
            canAccessPrescriptions = true
        )
        coEvery {
            medicationRepository.syncMedications("senior-1", scheduleLocalReminders = false)
        } returns Result.success(Unit)
        every { medicationRepository.getMedications("senior-1") } returns flowOf(listOf(medication))

        controller.syncSeniorData("senior-1")

        verify {
            reminderScheduler.scheduleMissedDoseCheck("senior-1", medication, "08:00 AM", "family-1")
        }
        verify {
            reminderScheduler.scheduleMissedDoseCheck("senior-1", medication, "08:00 PM", "family-1")
        }
    }

    @Test
    fun `reconcile cancels old alerts and schedules enabled dose times`() {
        val old = Medication(
            id = "med-1",
            userId = "senior-1",
            timesCsv = "08:00 AM,08:00 PM"
        )
        val updated = old.copy(timesCsv = "09:00 AM")

        controller.reconcileMissedDoseChecks(
            seniorId = "senior-1",
            previous = listOf(old),
            current = listOf(updated),
            canAccessPrescriptions = true
        )

        verify { reminderScheduler.cancelMissedDoseCheck("senior-1", "med-1", "08:00 AM") }
        verify { reminderScheduler.cancelMissedDoseCheck("senior-1", "med-1", "08:00 PM") }
        verify {
            reminderScheduler.scheduleMissedDoseCheck("senior-1", updated, "09:00 AM", "")
        }
    }

    @Test
    fun `reconcile cancels all dose alerts when prescription sharing is revoked`() {
        val old = Medication(
            id = "med-1",
            userId = "senior-1",
            timesCsv = "08:00 AM"
        )

        controller.reconcileMissedDoseChecks(
            seniorId = "senior-1",
            previous = listOf(old),
            current = listOf(old),
            canAccessPrescriptions = false
        )

        verify { reminderScheduler.cancelMissedDoseCheck("senior-1", "med-1", "08:00 AM") }
        verify(exactly = 0) { reminderScheduler.scheduleMissedDoseCheck(any(), any(), any()) }
    }
}
