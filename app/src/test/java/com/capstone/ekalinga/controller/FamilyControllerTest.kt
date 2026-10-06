package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.FamilyMember
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AppointmentRepository
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.FamilyRepository
import com.capstone.ekalinga.data.repository.HealthRecordRepository
import com.capstone.ekalinga.data.repository.MedicationRepository
import com.capstone.ekalinga.data.repository.PrescriptionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyControllerTest {

    private val authRepository = mockk<AuthRepository>(relaxed = true)
    private val familyRepository = mockk<FamilyRepository>(relaxed = true)
    private val controller = FamilyController(
        authRepository = authRepository,
        recordRepository = mockk<HealthRecordRepository>(relaxed = true),
        medicationRepository = mockk<MedicationRepository>(relaxed = true),
        appointmentRepository = mockk<AppointmentRepository>(relaxed = true),
        prescriptionRepository = mockk<PrescriptionRepository>(relaxed = true),
        familyRepository = familyRepository
    )

    @Test
    fun `linkSenior rejects a non-caregiver account`() = runTest {
        coEvery { authRepository.getUserProfile("family-1") } returns User(
            id = "family-1",
            role = "SENIOR"
        )

        val result = controller.linkSenior("family-1", "senior-1")

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { familyRepository.addFamilyMember(any()) }
    }

    @Test
    fun `linkSenior rejects a non-senior target`() = runTest {
        coEvery { authRepository.getUserProfile("family-1") } returns User(
            id = "family-1",
            role = "FAMILY"
        )
        coEvery { authRepository.getUserProfile("senior-1") } returns User(
            id = "senior-1",
            role = "FAMILY"
        )

        val result = controller.linkSenior("family-1", "senior-1")

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { familyRepository.addFamilyMember(any()) }
    }

    @Test
    fun `linkSenior rolls back family member when caregiver profile update fails`() = runTest {
        val family = User(id = "family-1", name = "Care Giver", role = "FAMILY")
        val senior = User(id = "senior-1", name = "Senior", role = "SENIOR")
        coEvery { authRepository.getUserProfile("family-1") } returns family
        coEvery { authRepository.getUserProfile("senior-1") } returns senior
        coEvery { familyRepository.addFamilyMember(any()) } coAnswers {
            Result.success(firstArg<FamilyMember>())
        }
        coEvery {
            authRepository.updateLinkedSeniorId("family-1", "senior-1")
        } returns Result.failure(IllegalStateException("write failed"))
        coEvery {
            familyRepository.deleteFamilyMember("family-1", "senior-1")
        } returns Result.success(Unit)

        val result = controller.linkSenior("family-1", "senior-1")

        assertTrue(result.isFailure)
        coVerify { familyRepository.deleteFamilyMember("family-1", "senior-1") }
    }

    @Test
    fun `deleteFamilyMember removes membership then clears caregiver link`() = runTest {
        coEvery {
            familyRepository.deleteFamilyMember("family-1", "senior-1")
        } returns Result.success(Unit)
        coEvery {
            authRepository.clearLinkedSeniorIfMatches("family-1", "senior-1")
        } returns Result.success(Unit)

        val result = controller.deleteFamilyMember("family-1", "senior-1")

        assertTrue(result.isSuccess)
        coVerify { authRepository.clearLinkedSeniorIfMatches("family-1", "senior-1") }
        coVerify { familyRepository.deleteFamilyMember("family-1", "senior-1") }
    }

    @Test
    fun `deleteFamilyMember keeps membership when remote removal fails`() = runTest {
        val failure = IllegalStateException("network unavailable")
        coEvery {
            familyRepository.deleteFamilyMember("family-1", "senior-1")
        } returns Result.failure(failure)

        val result = controller.deleteFamilyMember("family-1", "senior-1")

        assertEquals(failure, result.exceptionOrNull())
        coVerify(exactly = 1) { familyRepository.deleteFamilyMember("family-1", "senior-1") }
        coVerify(exactly = 0) { authRepository.clearLinkedSeniorIfMatches(any(), any()) }
    }
}
