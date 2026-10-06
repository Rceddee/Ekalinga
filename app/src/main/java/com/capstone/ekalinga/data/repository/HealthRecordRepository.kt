package com.capstone.ekalinga.data.repository

import android.net.Uri
import android.util.Log
import com.capstone.ekalinga.data.local.dao.HealthRecordDao
import com.capstone.ekalinga.data.model.HealthRecord
import com.capstone.ekalinga.data.remote.CloudinaryHelper
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HealthRecordRepository @Inject constructor(
    private val healthRecordDao: HealthRecordDao,
    private val firestore: FirebaseFirestore
) {
    fun getRecords(userId: String): Flow<List<HealthRecord>> {
        return healthRecordDao.getRecordsForUser(userId)
    }

    suspend fun addRecord(
        userId: String,
        type: String,
        title: String,
        value: String,
        unit: String,
        notes: String,
        doctorName: String = "Attending Physician",
        categoryTag: String = "Lab Results",
        statusBadge: String = "Normal",
        documentUri: String? = null,
        fileType: String? = null,
        uploadedBy: String? = null
    ): Result<HealthRecord> {
        val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        val record = HealthRecord(
            id = UUID.randomUUID().toString(),
            userId = userId,
            type = type,
            title = title,
            value = value,
            unit = unit,
            doctorName = doctorName,
            categoryTag = categoryTag,
            statusBadge = statusBadge,
            dateFormatted = dateFormat.format(Date()),
            notes = notes,
            date = System.currentTimeMillis(),
            documentUri = documentUri,
            fileType = fileType,
            uploadedBy = uploadedBy,
            isSynced = false
        )

        // Save locally first
        healthRecordDao.insertRecord(record)

        // Try to sync with Firestore
        return try {
            firestore.collection("users")
                .document(userId)
                .collection("healthRecords")
                .document(record.id)
                .set(record.copy(isSynced = true))
                .await()

            val syncedRecord = record.copy(isSynced = true)
            healthRecordDao.insertRecord(syncedRecord)
            Result.success(syncedRecord)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("HealthRecordRepo", "Firestore Sync Failed for user $userId: ${e.message}", e)
            Result.success(record)
        }
    }

    suspend fun syncRecords(userId: String): Result<Unit> {
        return try {
            healthRecordDao.getUnsyncedRecordsForUser(userId).forEach { record ->
                firestore.collection("users")
                    .document(userId)
                    .collection("healthRecords")
                    .document(record.id)
                    .set(record.copy(isSynced = true))
                    .await()
                healthRecordDao.insertRecord(record.copy(isSynced = true))
            }

            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("healthRecords")
                .get()
                .await()
            val records = snapshot.toObjects(HealthRecord::class.java).map { it.copy(isSynced = true) }
            if (records.isNotEmpty()) {
                healthRecordDao.insertRecords(records)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("HealthRecordRepo", "Failed to sync records for user $userId", e)
            Result.failure(e)
        }
    }

    suspend fun deleteRecord(userId: String, recordId: String): Result<Unit> {
        return try {
            firestore.collection("users")
                .document(userId)
                .collection("healthRecords")
                .document(recordId)
                .delete()
                .await()
            healthRecordDao.deleteRecordById(recordId)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("HealthRecordRepo", "Failed to delete record $recordId for user $userId", e)
            Result.failure(e)
        }
    }

    suspend fun uploadDocument(userId: String, fileUri: Uri, fileName: String): Result<String> {
        return CloudinaryHelper.uploadFile(fileUri)
    }
}
