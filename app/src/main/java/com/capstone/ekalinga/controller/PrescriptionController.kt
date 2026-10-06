package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.Prescription
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.PrescriptionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PrescriptionController @Inject constructor(
    private val prescriptionRepository: PrescriptionRepository,
    private val authRepository: AuthRepository,
) {
    val currentUserId: String?
        get() = authRepository.currentUserId

    val currentUserProfile: StateFlow<User?>
        get() = authRepository.currentUserProfile

    fun getPrescriptions(userId: String): Flow<List<Prescription>> {
        return prescriptionRepository.getPrescriptions(userId)
    }

    suspend fun syncPrescriptions(userId: String): Result<Unit> =
        prescriptionRepository.syncPrescriptions(userId)

    suspend fun addPrescription(
        userId: String,
        doctorName: String,
        doctorSpecialty: String,
        clinicName: String,
        dateFormatted: String,
        medicationsCsv: String,
        status: String = "Active",
        diagnosis: String = "",
        instructions: String = "",
        rawOcrText: String = ""
    ): Result<Prescription> {
        return prescriptionRepository.addPrescription(
            userId = userId,
            doctorName = doctorName,
            doctorSpecialty = doctorSpecialty,
            clinicName = clinicName,
            dateFormatted = dateFormatted,
            medicationsCsv = medicationsCsv,
            status = status,
            diagnosis = diagnosis,
            instructions = instructions,
            rawOcrText = rawOcrText
        )
    }

    suspend fun deletePrescription(userId: String, prescriptionId: String): Result<Unit> {
        return prescriptionRepository.deletePrescription(userId, prescriptionId)
    }
}
