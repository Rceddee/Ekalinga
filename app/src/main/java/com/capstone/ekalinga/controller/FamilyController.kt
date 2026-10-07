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
import com.capstone.ekalinga.data.repository.FamilyInvite
import com.capstone.ekalinga.data.repository.FamilyInviteRepository
import com.capstone.ekalinga.data.repository.HealthRecordRepository
import com.capstone.ekalinga.data.repository.MedicationRepository
import com.capstone.ekalinga.notifications.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FamilyController @Inject constructor(
    private val authRepository: AuthRepository,
    private val recordRepository: HealthRecordRepository,
    private val medicationRepository: MedicationRepository,
    private val appointmentRepository: AppointmentRepository,
    private val familyRepository: FamilyRepository,
    private val familyInviteRepository: FamilyInviteRepository,
    private val reminderScheduler: ReminderScheduler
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

    fun observeFamilyAccess(seniorId: String, familyId: String): Flow<FamilyMember?> =
        familyRepository.observeFamilyMember(seniorId, familyId).onEach { access ->
            if (access == null) {
                familyRepository.removeFamilyMemberLocally(familyId, seniorId)
            } else {
                familyRepository.cacheFamilyMember(access)
            }
        }

    fun getFamilyNotifications(seniorId: String): Flow<List<FamilyNotification>> {
        return familyRepository.getFamilyNotifications(seniorId)
    }

    fun observeFamilyNotificationUpdates(seniorId: String): Flow<Unit> =
        familyRepository.observeFamilyNotificationUpdates(seniorId)

    suspend fun logFamilyActivity(
        seniorId: String,
        activityType: String,
        itemName: String = ""
    ): Result<Unit> {
        val familyUserId = currentUserId
            ?: return Result.failure(IllegalStateException("Sign in again to record Family activity."))
        val familyUser = currentUserProfile.value
            ?: return Result.failure(IllegalStateException("Your Family profile could not be verified."))
        if (familyUser.role != "FAMILY" || familyUser.linkedSeniorId != seniorId) {
            return Result.failure(IllegalStateException("Family activity can only be recorded for your linked senior."))
        }
        return familyRepository.logFamilyActivity(seniorId, familyUserId, activityType, itemName)
    }

    suspend fun syncFamilyMembers(seniorId: String): Result<Unit> {
        return familyRepository.syncFamilyMembers(seniorId)
    }

    suspend fun updateFamilyMember(member: FamilyMember): Result<Unit> {
        return familyRepository.updateFamilyMember(member)
    }

    suspend fun deleteFamilyMember(id: String, seniorId: String): Result<Unit> {
        return familyInviteRepository.revokeMember(seniorId, id).mapCatching {
            familyRepository.removeFamilyMemberLocally(id, seniorId)
        }
    }

    suspend fun getLinkedSeniorId(userId: String): String? {
        val currentUser = authRepository.getUserProfile(userId)
        return currentUser?.linkedSeniorId?.takeIf { it.isNotEmpty() }
    }

    suspend fun loadSeniorProfile(seniorId: String): Result<User> {
        val caregiverId = currentUserId
            ?: return Result.failure(IllegalStateException("Sign in again to view family access."))
        return familyInviteRepository.getLinkedSeniorSummary(seniorId, caregiverId).mapCatching { summary ->
            familyRepository.cacheFamilyMember(summary.access)
            summary.senior
        }
    }

    suspend fun createFamilyInvite(
        canAccessSOS: Boolean,
        canAccessPrescriptions: Boolean,
        canAccessMessages: Boolean,
        canAccessAppointments: Boolean
    ): Result<FamilyInvite> {
        val senior = currentUserProfile.value
            ?: return Result.failure(IllegalStateException("Sign in again before creating an invite."))
        return familyInviteRepository.createInvite(
            senior,
            canAccessSOS,
            canAccessPrescriptions,
            canAccessMessages,
            canAccessAppointments
        )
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

    fun observeSeniorRecordUpdates(seniorId: String): Flow<Unit> =
        recordRepository.observeRealtimeUpdates(seniorId)

    fun observeSeniorMedicationUpdates(seniorId: String): Flow<Unit> =
        medicationRepository.observeRealtimeUpdates(seniorId, scheduleLocalReminders = false)

    fun observeSeniorAppointmentUpdates(seniorId: String): Flow<Unit> =
        appointmentRepository.observeRealtimeUpdates(seniorId)

    suspend fun clearLocalSeniorRecords(seniorId: String) =
        recordRepository.clearLocalRecords(seniorId)

    suspend fun clearLocalSeniorMedications(seniorId: String) =
        medicationRepository.clearLocalMedications(seniorId)

    suspend fun clearLocalSeniorAppointments(seniorId: String) =
        appointmentRepository.clearLocalAppointments(seniorId)

    fun reconcileMissedDoseChecks(
        seniorId: String,
        previous: List<Medication>,
        current: List<Medication>,
        canAccessPrescriptions: Boolean
    ) {
        val activeDoseKeys = if (canAccessPrescriptions) {
            current.filter { it.isNotificationEnabled }
                .flatMap { medication ->
                    medication.timesList.map { time -> "${medication.id}|$time" }
                }.toSet()
        } else {
            emptySet()
        }
        previous.forEach { medication ->
            medication.timesList.forEach { time ->
                if ("${medication.id}|$time" !in activeDoseKeys) {
                    reminderScheduler.cancelMissedDoseCheck(seniorId, medication.id, time)
                }
            }
        }
        if (canAccessPrescriptions) {
            current.filter { it.isNotificationEnabled }.forEach { medication ->
                medication.timesList.forEach { time ->
                    reminderScheduler.scheduleMissedDoseCheck(
                        seniorId,
                        medication,
                        time,
                        currentUserId ?: ""
                    )
                }
            }
        }
    }

    suspend fun syncSeniorData(seniorId: String) {
        try {
            val caregiverId = currentUserId ?: return
            val caregiver = authRepository.getUserProfile(caregiverId) ?: return
            if (caregiver.role != "FAMILY" || caregiver.linkedSeniorId != seniorId) {
                Log.w("FamilyController", "Refusing to sync data for an unlinked senior")
                return
            }
            val existingAccess = familyRepository.getFamilyMember(seniorId, caregiverId) ?: return
            val access = existingAccess
            if (access.canAccessMessages) recordRepository.syncRecords(seniorId)
            if (access.canAccessPrescriptions) {
                medicationRepository.syncMedications(seniorId, scheduleLocalReminders = false)
            }
            medicationRepository.getMedications(seniorId).first().forEach { medication ->
                medication.timesList.forEach { time ->
                    if (access.canAccessPrescriptions && medication.isNotificationEnabled) {
                        reminderScheduler.scheduleMissedDoseCheck(
                            seniorId,
                            medication,
                            time,
                            caregiverId
                        )
                    } else {
                        reminderScheduler.cancelMissedDoseCheck(seniorId, medication.id, time)
                    }
                }
            }
            if (access.canAccessAppointments) appointmentRepository.syncAppointments(seniorId)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("FamilyController", "Failed to sync linked senior data", e)
        }
    }

    suspend fun linkSenior(familyUserId: String, inviteCode: String): Result<User> {
        if (inviteCode.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter the one-time invite code."))
        }
        val familyUser = authRepository.getUserProfileResult(familyUserId.trim())
            .getOrElse {
                return Result.failure(
                    IllegalStateException("Could not verify your family account. Check your connection and try again.", it)
                )
            }
            ?: return Result.failure(IllegalStateException("Family profile could not be loaded."))
        if (familyUser.role != "FAMILY") {
            return Result.failure(IllegalStateException("Only family accounts can link a senior profile."))
        }

        return familyInviteRepository.redeemInvite(familyUser, inviteCode.trim()).mapCatching { linked ->
            familyRepository.cacheFamilyMember(linked.access)
            authRepository.refreshUserProfile()
            linked.senior
        }
    }

}
