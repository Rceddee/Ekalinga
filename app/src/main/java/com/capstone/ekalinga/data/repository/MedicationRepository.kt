package com.capstone.ekalinga.data.repository

import android.util.Log
import com.capstone.ekalinga.data.local.dao.MedicationDao
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.remote.SOSPushClient
import com.capstone.ekalinga.notifications.ReminderScheduler
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MedicationRepository @Inject constructor(
    private val medicationDao: MedicationDao,
    private val firestore: FirebaseFirestore,
    private val reminderScheduler: ReminderScheduler,
    private val sosPushClient: SOSPushClient
) {
    fun getMedications(userId: String): Flow<List<Medication>> {
        return medicationDao.getMedicationsForUser(userId)
    }

    suspend fun clearLocalMedications(userId: String) {
        medicationDao.getMedicationsSnapshotForUser(userId).forEach { medication ->
            medication.timesList.forEach { time ->
                reminderScheduler.cancelReminder(medication.id + time)
                reminderScheduler.cancelMissedDoseCheck(userId, medication.id, time)
            }
        }
        medicationDao.clearMedicationsForUser(userId)
    }

    fun observeRealtimeUpdates(
        userId: String,
        scheduleLocalReminders: Boolean = true
    ): Flow<Unit> =
        observeUserCollectionSnapshots(firestore, userId, "medications").map { snapshot ->
            val remoteIds = snapshot.documents.mapTo(mutableSetOf()) { it.id }
            snapshot.documents.forEach { document ->
                val medication = document.toObject(Medication::class.java) ?: return@forEach
                val local = medicationDao.getMedicationById(document.id)
                if (local != null && !local.isSynced && !document.metadata.hasPendingWrites()) {
                    return@forEach
                }
                val incoming = medication.copy(
                    isSynced = !document.metadata.hasPendingWrites(),
                    timeZoneId = medication.timeZoneId.ifBlank { local?.timeZoneId.orEmpty() }
                )
                if (scheduleLocalReminders && local != null) {
                    (local.timesList - incoming.timesList.toSet()).forEach { time ->
                        reminderScheduler.cancelReminder(local.id + time)
                    }
                }
                medicationDao.insertMedication(incoming)
                if (scheduleLocalReminders && incoming.isNotificationEnabled) {
                    incoming.timesList.forEach { time ->
                        reminderScheduler.scheduleMedicationReminder(
                            medicationId = incoming.id + time,
                            name = incoming.name,
                            dosage = incoming.dosage,
                            timeStr = time,
                            frequency = incoming.frequency,
                            userId = incoming.userId,
                            startDate = incoming.startDate,
                            endDate = incoming.endDate,
                            timeZoneId = incoming.timeZoneId
                        )
                    }
                } else if (scheduleLocalReminders) {
                    incoming.timesList.forEach { time ->
                        reminderScheduler.cancelReminder(incoming.id + time)
                    }
                }
            }

            if (!snapshot.metadata.isFromCache) {
                medicationDao.getMedicationsSnapshotForUser(userId)
                    .filter { it.isSynced && it.id !in remoteIds }
                    .forEach { medication ->
                        medicationDao.deleteMedicationById(medication.id)
                        medication.timesList.forEach { time ->
                            reminderScheduler.cancelReminder(medication.id + time)
                        }
                    }
            }
            Unit
        }

    suspend fun getMedicationById(medicationId: String): Medication? =
        medicationDao.getMedicationById(medicationId)

    suspend fun syncMedications(
        userId: String,
        scheduleLocalReminders: Boolean = true
    ): Result<Unit> {
        return try {
            medicationDao.getUnsyncedMedicationsForUser(userId).forEach { medication ->
                val medicationRef = firestore.collection("users")
                    .document(userId)
                    .collection("medications")
                    .document(medication.id)
                val wasOutOfStock = medicationRef.get().await().getLong("quantityRemaining") == 0L
                medicationRef.set(medication.copy(isSynced = true)).await()
                medicationDao.updateMedication(medication.copy(isSynced = true))
                if (medication.quantityRemaining == 0) {
                    dispatchOutOfStockAlert(medication)
                } else if (wasOutOfStock) {
                    resetOutOfStockAlert(medication)
                }
            }

            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("medications")
                .get()
                .await()

            val remoteMedications = snapshot.toObjects(Medication::class.java).map { medication ->
                if (scheduleLocalReminders && medication.timeZoneId.isBlank()) {
                    medication.copy(timeZoneId = TimeZone.getDefault().id)
                } else {
                    medication
                }
            }
            if (remoteMedications.isNotEmpty()) {
                medicationDao.insertMedications(remoteMedications.map { it.copy(isSynced = true) })
                if (scheduleLocalReminders) {
                    val missingTimeZoneIds = snapshot.documents
                        .filter { it.getString("timeZoneId").isNullOrBlank() }
                        .mapTo(mutableSetOf()) { it.id }
                    remoteMedications
                        .filter { it.id in missingTimeZoneIds }
                        .forEach { medication ->
                            try {
                                firestore.collection("users")
                                    .document(userId)
                                    .collection("medications")
                                    .document(medication.id)
                                    .set(medication.copy(isSynced = true))
                                    .await()
                            } catch (e: Exception) {
                                if (e is kotlinx.coroutines.CancellationException) throw e
                                Log.e(
                                    "MedicationRepo",
                                    "Could not store time zone for medication ${medication.id}",
                                    e
                                )
                            }
                        }
                    reminderScheduler.scheduleAllMedications(remoteMedications)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(e)
        }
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
        if (userId.isBlank()) {
            return Result.failure(IllegalArgumentException("A signed-in user is required to save a medication."))
        }
        val timesCsv = timesList.joinToString(",")
        val medication = Medication(
            id = UUID.randomUUID().toString(),
            userId = userId,
            name = name,
            rxCui = rxCui,
            dosage = dosage,
            frequency = frequency,
            timesCsv = timesCsv,
            timePeriod = timePeriod,
            isTakenToday = false,
            quantityRemaining = quantityRemaining,
            lowStockThreshold = lowStockThreshold,
            refillByDate = refillByDate,
            colorTag = colorTag,
            startDate = startDate,
            endDate = endDate,
            timeZoneId = TimeZone.getDefault().id,
            isNotificationEnabled = true,
            isSynced = false
        )

        try {
            medicationDao.insertMedication(medication)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("MedicationRepo", "Failed to save medication locally for user $userId", e)
            return Result.failure(e)
        }

        reminderScheduler.scheduleAllMedications(listOf(medication))

        return try {
            firestore.collection("users")
                .document(userId)
                .collection("medications")
                .document(medication.id)
                .set(medication.copy(isSynced = true))
                .await()

            val syncedMed = medication.copy(isSynced = true)
            medicationDao.insertMedication(syncedMed)
            if (syncedMed.quantityRemaining == 0) {
                dispatchOutOfStockAlert(syncedMed)
            }
            Result.success(syncedMed)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("MedicationRepo", "Firestore Sync Failed for user $userId: ${e.message}", e)
            Result.success(medication)
        }
    }

    suspend fun toggleMedicationTaken(medicationId: String, isTaken: Boolean): Result<Unit> {
        val med = medicationDao.getMedicationById(medicationId) ?: return Result.failure(Exception("Medication not found"))
        
        // Accurate inventory logic:
        // 1. Only deduct if isTaken is true and it wasn't already marked as taken today (if it's a single dose)
        // 2. OR if multi-dose, we should ideally track which dose. 
        // For now, let's keep it simple: if toggle to TRUE, deduct 1. If toggle to FALSE, add 1.
        
        val newQuantity = if (isTaken) {
            (med.quantityRemaining - 1).coerceAtLeast(0)
        } else {
            med.quantityRemaining + 1
        }
        
        val updatedMed = med.copy(
            isTakenToday = isTaken,
            quantityRemaining = newQuantity,
            lastTakenTimestamp = if (isTaken) System.currentTimeMillis() else med.lastTakenTimestamp,
            isSynced = false
        )
        
        medicationDao.insertMedication(updatedMed)
        
        // Sync with Firestore
        try {
            firestore.collection("users")
                .document(updatedMed.userId)
                .collection("medications")
                .document(updatedMed.id)
                .set(updatedMed.copy(isSynced = true))
                .await()
            medicationDao.insertMedication(updatedMed.copy(isSynced = true))
            if (med.quantityRemaining > 0 && newQuantity == 0) {
                dispatchOutOfStockAlert(updatedMed)
            } else if (med.quantityRemaining == 0 && newQuantity > 0) {
                resetOutOfStockAlert(updatedMed)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("MedicationRepo", "Sync failed: ${e.message}")
        }

        return Result.success(Unit)
    }

    suspend fun updateMedication(medication: Medication): Result<Unit> {
        val previous = medicationDao.getMedicationById(medication.id)
            ?: return Result.failure(IllegalArgumentException("Medication not found"))
        val unsyncedMedication = medication.copy(isSynced = false)
        medicationDao.updateMedication(unsyncedMedication)

        (previous.timesList - medication.timesList.toSet()).forEach { time ->
            reminderScheduler.cancelReminder(medication.id + time)
        }
        reminderScheduler.scheduleAllMedications(listOf(medication))

        return try {
            firestore.collection("users")
                .document(medication.userId)
                .collection("medications")
                .document(medication.id)
                .set(medication.copy(isSynced = true))
                .await()
            medicationDao.updateMedication(medication.copy(isSynced = true))
            if (previous.quantityRemaining > 0 && medication.quantityRemaining == 0) {
                dispatchOutOfStockAlert(medication)
            } else if (previous.quantityRemaining == 0 && medication.quantityRemaining > 0) {
                resetOutOfStockAlert(medication)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("MedicationRepo", "Update sync failed for medication ${medication.id}", e)
            Result.failure(e)
        }
    }

    suspend fun deleteMedication(userId: String, medicationId: String): Result<Unit> {
        return try {
            firestore.collection("users")
                .document(userId)
                .collection("medications")
                .document(medicationId)
                .delete()
                .await()
            val med = medicationDao.getMedicationById(medicationId)
            medicationDao.deleteMedicationById(medicationId)
            med?.timesList?.forEach { time ->
                reminderScheduler.cancelReminder(medicationId + time)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("MedicationRepo", "Failed to delete medication $medicationId for user $userId", e)
            Result.failure(e)
        }
    }

    private suspend fun dispatchOutOfStockAlert(medication: Medication) {
        try {
            sosPushClient.dispatchMedicationOutOfStockAlert(medication.id)
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            Log.e(
                "MedicationRepo",
                "Could not notify linked family that medication ${medication.id} is out of stock",
                error
            )
        }
    }

    private suspend fun resetOutOfStockAlert(medication: Medication) {
        try {
            sosPushClient.resetMedicationOutOfStockAlert(medication.id)
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            Log.e(
                "MedicationRepo",
                "Could not reset the out-of-stock alert for medication ${medication.id}",
                error
            )
        }
    }
}
