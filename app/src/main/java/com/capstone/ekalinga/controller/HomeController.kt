package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.local.DataSeeder
import com.capstone.ekalinga.data.model.Appointment
import com.capstone.ekalinga.data.model.HealthRecord
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AppointmentRepository
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.HealthRecordRepository
import com.capstone.ekalinga.data.repository.MedicationRepository
import com.capstone.ekalinga.data.repository.MedicationDoseRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HomeController @Inject constructor(
    private val authRepository: AuthRepository,
    private val healthRecordRepository: HealthRecordRepository,
    private val medicationRepository: MedicationRepository,
    private val medicationDoseRepository: MedicationDoseRepository,
    private val appointmentRepository: AppointmentRepository,
    private val dataSeeder: DataSeeder,
) {
    val currentUserId: String?
        get() = authRepository.currentUserId

    val currentUserProfile: StateFlow<User?>
        get() = authRepository.currentUserProfile

    suspend fun initializeSeedData(userId: String) {
        dataSeeder.purgeSeedData()
    }

    suspend fun loadUserProfile(userId: String): User {
        authRepository.getUserProfile(userId)?.let { return it }
        
        val fbUser = FirebaseAuth.getInstance().currentUser
        val fallbackName = fbUser?.displayName?.takeIf { it.isNotBlank() }
            ?: fbUser?.email?.substringBefore("@")?.replaceFirstChar { it.uppercase() }
            ?: "User"
        return User(
            id = userId,
            name = fallbackName,
            email = fbUser?.email ?: "",
            role = "SENIOR",
            bloodType = "--"
        )
    }

    fun getRecords(userId: String): Flow<List<HealthRecord>> {
        return healthRecordRepository.getRecords(userId)
    }

    fun getMedications(userId: String): Flow<List<Medication>> {
        return medicationRepository.getMedications(userId)
    }

    fun getAppointments(userId: String): Flow<List<Appointment>> {
        return appointmentRepository.getAppointments(userId)
    }

    fun observeMedicationUpdates(userId: String): Flow<Unit> =
        medicationRepository.observeRealtimeUpdates(userId)

    fun observeAppointmentUpdates(userId: String): Flow<Unit> =
        appointmentRepository.observeRealtimeUpdates(userId)

    fun observeRecordUpdates(userId: String): Flow<Unit> =
        healthRecordRepository.observeRealtimeUpdates(userId)

    suspend fun toggleMedicationTaken(medicationId: String, isTaken: Boolean): Result<Unit> {
        return medicationRepository.toggleMedicationTaken(medicationId, isTaken)
    }

    fun observeTakenDoseIds(userId: String, doseDate: String): Flow<Set<String>> =
        medicationDoseRepository.observeTakenDoseIds(userId, doseDate)

    suspend fun markDoseTaken(
        userId: String,
        medication: Medication,
        scheduledTime: String,
        doseDate: String
    ): Result<Unit> =
        medicationDoseRepository.markDoseTaken(userId, medication, scheduledTime, doseDate)

    suspend fun syncUserData(userId: String) {
        try {
            healthRecordRepository.syncRecords(userId)
            medicationRepository.syncMedications(userId)
            appointmentRepository.syncAppointments(userId)
        } catch (e: Exception) {
            android.util.Log.e("HomeController", "Failed to synchronize dashboard data for $userId", e)
        }
    }
}
