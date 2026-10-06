package com.capstone.ekalinga.controller

import android.util.Log
import com.capstone.ekalinga.data.model.Appointment
import com.capstone.ekalinga.data.model.FamilyMember
import com.capstone.ekalinga.data.model.FamilyNotification
import com.capstone.ekalinga.data.model.HealthRecord
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AppointmentRepository
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.FamilyRepository
import com.capstone.ekalinga.data.repository.HealthRecordRepository
import com.capstone.ekalinga.data.repository.MedicationRepository
import com.capstone.ekalinga.data.repository.PrescriptionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FamilyController @Inject constructor(
    private val authRepository: AuthRepository,
    private val recordRepository: HealthRecordRepository,
    private val medicationRepository: MedicationRepository,
    private val appointmentRepository: AppointmentRepository,
    private val prescriptionRepository: PrescriptionRepository,
    private val familyRepository: FamilyRepository,
) {
    val currentUserId: String?
        get() = authRepository.currentUserId

    val currentUserProfile: StateFlow<User?>
        get() = authRepository.currentUserProfile

    fun getFamilyMembers(seniorId: String): Flow<List<FamilyMember>> {
        return familyRepository.getFamilyMembers(seniorId)
    }

    suspend fun getFamilyMember(seniorId: String, memberId: String): FamilyMember? =
        familyRepository.getFamilyMember(seniorId, memberId)

    fun getFamilyNotifications(seniorId: String): Flow<List<FamilyNotification>> {
        return familyRepository.getFamilyNotifications(seniorId)
    }

    suspend fun syncFamilyMembers(seniorId: String): Result<Unit> {
        return familyRepository.syncFamilyMembers(seniorId)
    }

    suspend fun addFamilyMember(member: FamilyMember): Result<FamilyMember> {
        return familyRepository.addFamilyMember(member)
    }

    suspend fun updateFamilyMember(member: FamilyMember): Result<Unit> {
        return familyRepository.updateFamilyMember(member)
    }

    suspend fun deleteFamilyMember(id: String, seniorId: String): Result<Unit> {
        val deleteResult = familyRepository.deleteFamilyMember(id, seniorId)
        if (deleteResult.isFailure) return deleteResult
        return authRepository.clearLinkedSeniorIfMatches(id, seniorId)
    }

    suspend fun getLinkedSeniorId(userId: String): String? {
        val currentUser = authRepository.getUserProfile(userId)
        return currentUser?.linkedSeniorId?.takeIf { it.isNotEmpty() }
    }

    suspend fun loadSeniorProfile(seniorId: String): User? {
        return authRepository.getUserProfile(seniorId)
    }

    fun getSeniorRecords(seniorId: String): Flow<List<HealthRecord>> {
        return recordRepository.getRecords(seniorId)
    }

    fun getSeniorMedications(seniorId: String): Flow<List<Medication>> {
        return medicationRepository.getMedications(seniorId)
    }

    fun getSeniorAppointments(seniorId: String): Flow<List<Appointment>> {
        return appointmentRepository.getAppointments(seniorId)
    }

    suspend fun syncSeniorData(seniorId: String) {
        try {
            val caregiverId = currentUserId ?: return
            val caregiver = authRepository.getUserProfile(caregiverId) ?: return
            if (caregiver.role != "FAMILY" || caregiver.linkedSeniorId != seniorId) {
                Log.w("FamilyController", "Refusing to sync data for an unlinked senior")
                return
            }
            familyRepository.syncFamilyMembers(seniorId).getOrThrow()
            val existingAccess = familyRepository.getFamilyMember(seniorId, caregiverId) ?: return
            ensureCaregiverPresence(caregiverId, seniorId, existingAccess)
            val access = familyRepository.getFamilyMember(seniorId, caregiverId) ?: return
            if (access.canAccessMessages) recordRepository.syncRecords(seniorId)
            if (access.canAccessPrescriptions) {
                medicationRepository.syncMedications(seniorId)
                prescriptionRepository.syncPrescriptions(seniorId)
            }
            appointmentRepository.syncAppointments(seniorId)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("FamilyController", "Failed to sync linked senior data", e)
        }
    }

    private suspend fun ensureCaregiverPresence(
        caregiverId: String,
        seniorId: String,
        existingMember: FamilyMember
    ) {
        try {
            val caregiverProfile = authRepository.getUserProfile(caregiverId) ?: return
            if (caregiverProfile.role != "FAMILY" || caregiverProfile.linkedSeniorId != seniorId) return
            val memberRecord = existingMember.copy(
                name = caregiverProfile.name,
                lastActive = "Active now",
                avatarInitials = caregiverProfile.name.split(" ")
                    .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
                    .take(2)
                    .joinToString("")
            )
            familyRepository.addFamilyMember(memberRecord).getOrThrow()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("FamilyController", "Failed to ensure caregiver presence: ${e.message}")
        }
    }

    suspend fun linkSenior(familyUserId: String, seniorId: String): Result<User> {
        if (seniorId.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter the Senior Citizen ID."))
        }
        val familyUser = authRepository.getUserProfile(familyUserId)
            ?: return Result.failure(IllegalStateException("Caregiver profile could not be loaded."))
        if (familyUser.role != "FAMILY") {
            return Result.failure(IllegalStateException("Only caregiver accounts can link a senior profile."))
        }
        if (familyUser.linkedSeniorId.isNotBlank() && familyUser.linkedSeniorId != seniorId) {
            return Result.failure(IllegalStateException("Unlink the current senior profile before linking another one."))
        }

        val senior = authRepository.getUserProfile(seniorId)
            ?: return Result.failure(IllegalArgumentException("Senior Citizen account not found."))
        if (senior.role != "SENIOR") {
            return Result.failure(IllegalArgumentException("That ID does not belong to a Senior account."))
        }

        val memberRecord = FamilyMember(
            id = familyUserId,
            seniorUserId = seniorId,
            name = familyUser.name,
            relationship = "Family Caregiver",
            phoneNumber = "",
            accessLevel = "Full Access",
            avatarInitials = familyUser.name.split(" ")
                .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
                .take(2)
                .joinToString(""),
            lastActive = "Linked just now"
        )
        val memberResult = familyRepository.addFamilyMember(memberRecord)
        if (memberResult.isFailure) return Result.failure(
            memberResult.exceptionOrNull() ?: IllegalStateException("Caregiver link could not be saved.")
        )

        val profileResult = authRepository.updateLinkedSeniorId(familyUserId, seniorId)
        if (profileResult.isFailure) {
            familyRepository.deleteFamilyMember(familyUserId, seniorId)
            return Result.failure(
                profileResult.exceptionOrNull() ?: IllegalStateException("Caregiver profile could not be linked.")
            )
        }
        return Result.success(senior)
    }
}
