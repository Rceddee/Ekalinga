package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.local.dao.PrescriptionDao
import com.capstone.ekalinga.data.model.Prescription
import com.google.firebase.firestore.FirebaseFirestore
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PrescriptionRepository @Inject constructor(
    private val prescriptionDao: PrescriptionDao,
    private val firestore: FirebaseFirestore
) {
    fun getPrescriptions(userId: String): Flow<List<Prescription>> {
        return prescriptionDao.getPrescriptionsForUser(userId)
    }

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
        if (userId.isBlank()) {
            return Result.failure(IllegalArgumentException("A signed-in user is required to save a prescription."))
        }
        val prescription = Prescription(
            id = UUID.randomUUID().toString(),
            userId = userId,
            doctorName = doctorName,
            doctorSpecialty = doctorSpecialty,
            clinicName = clinicName,
            dateFormatted = dateFormatted,
            dateTimestamp = System.currentTimeMillis(),
            status = status,
            medicationsCsv = medicationsCsv,
            diagnosis = diagnosis,
            instructions = instructions,
            rawOcrText = rawOcrText,
            isSynced = false
        )

        try {
            prescriptionDao.insertPrescription(prescription)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("PrescriptionRepo", "Failed to save prescription locally for user $userId", e)
            return Result.failure(e)
        }

        // Sync remote
        return try {
            firestore.collection("users")
                .document(userId)
                .collection("prescriptions")
                .document(prescription.id)
                .set(prescription.copy(isSynced = true))
                .await()
            val synced = prescription.copy(isSynced = true)
            prescriptionDao.insertPrescription(synced)
            Result.success(synced)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("PrescriptionRepo", "Firestore sync failed for user $userId", e)
            Result.success(prescription)
        }
    }

    suspend fun deletePrescription(userId: String, prescriptionId: String): Result<Unit> {
        return try {
            firestore.collection("users")
                .document(userId)
                .collection("prescriptions")
                .document(prescriptionId)
                .delete()
                .await()
            prescriptionDao.deletePrescriptionById(prescriptionId)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("PrescriptionRepo", "Failed to delete prescription $prescriptionId for user $userId", e)
            Result.failure(e)
        }
    }

    suspend fun syncPrescriptions(userId: String): Result<Unit> {
        return try {
            prescriptionDao.getUnsyncedPrescriptionsForUser(userId).forEach { prescription ->
                firestore.collection("users")
                    .document(userId)
                    .collection("prescriptions")
                    .document(prescription.id)
                    .set(prescription.copy(isSynced = true))
                    .await()
                prescriptionDao.insertPrescription(prescription.copy(isSynced = true))
            }

            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("prescriptions")
                .get()
                .await()
            val list = snapshot.toObjects(Prescription::class.java)
            if (list.isNotEmpty()) {
                list.forEach { prescriptionDao.insertPrescription(it.copy(isSynced = true)) }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }
}
