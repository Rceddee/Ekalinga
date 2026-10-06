package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.MedicationRepository
import com.capstone.ekalinga.data.repository.MedicationDoseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MedicationController @Inject constructor(
    private val medicationRepository: MedicationRepository,
    private val medicationDoseRepository: MedicationDoseRepository,
    private val authRepository: AuthRepository,
) {
    val currentUserId: String?
        get() = authRepository.currentUserId

    val currentUserProfile: StateFlow<User?>
        get() = authRepository.currentUserProfile

    fun getMedications(userId: String): Flow<List<Medication>> {
        return medicationRepository.getMedications(userId)
    }

    suspend fun getMedicationById(medicationId: String): Medication? =
        medicationRepository.getMedicationById(medicationId)

    suspend fun syncMedications(userId: String): Result<Unit> {
        return medicationRepository.syncMedications(userId)
    }

    suspend fun addMedication(
        userId: String,
        name: String,
        dosage: String,
        frequency: String,
        timesList: List<String>,
        timePeriod: String = "Morning",
        quantityRemaining: Int = 30,
        lowStockThreshold: Int = 10,
        refillByDate: String = "Refill in 30 days",
        colorTag: String = "Teal",
        startDate: Long = System.currentTimeMillis(),
        endDate: Long = System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000),
        rxCui: String = ""
    ): Result<Medication> {
        if (name.isBlank() || dosage.isBlank()) {
            return Result.failure(IllegalArgumentException("Name and dosage are required"))
        }
        return medicationRepository.addMedication(
            userId = userId,
            name = name.trim(),
            rxCui = rxCui.trim(),
            dosage = dosage.trim(),
            frequency = frequency,
            timesList = timesList,
            timePeriod = timePeriod,
            quantityRemaining = quantityRemaining,
            lowStockThreshold = lowStockThreshold,
            refillByDate = refillByDate,
            colorTag = colorTag,
            startDate = startDate,
            endDate = endDate
        )
    }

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

    suspend fun updateMedication(medication: Medication): Result<Unit> {
        return medicationRepository.updateMedication(medication)
    }

    suspend fun deleteMedication(userId: String, medicationId: String): Result<Unit> {
        return medicationRepository.deleteMedication(userId, medicationId)
    }
}
