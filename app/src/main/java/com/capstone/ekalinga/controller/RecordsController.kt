package com.capstone.ekalinga.controller

import android.net.Uri
import com.capstone.ekalinga.data.model.HealthRecord
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.HealthRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordsController @Inject constructor(
    private val healthRecordRepository: HealthRecordRepository,
    private val authRepository: AuthRepository,
) {
    val currentUserId: String?
        get() = authRepository.currentUserId

    val currentUserProfile: StateFlow<User?>
        get() = authRepository.currentUserProfile

    fun getRecords(userId: String): Flow<List<HealthRecord>> {
        return healthRecordRepository.getRecords(userId)
    }

    suspend fun syncRecords(userId: String): Result<Unit> {
        return healthRecordRepository.syncRecords(userId)
    }

    suspend fun addRecord(
        userId: String,
        type: String,
        title: String,
        value: String,
        unit: String,
        notes: String,
        doctorName: String = "",
        categoryTag: String = "Lab Results",
        statusBadge: String = "Normal",
        documentUri: String? = null,
        fileType: String? = null,
        uploadedBy: String? = null,
        date: Long = System.currentTimeMillis()
    ): Result<HealthRecord> {
        if (title.isBlank()) {
            return Result.failure(IllegalArgumentException("Title is required"))
        }
        val resolvedValue = if (value.isBlank()) {
            if (documentUri != null) "Document Attached" else "Recorded"
        } else {
            value.trim()
        }
        return healthRecordRepository.addRecord(
            userId = userId,
            type = type,
            title = title.trim(),
            value = resolvedValue,
            unit = unit.trim(),
            notes = notes.trim(),
            doctorName = doctorName,
            categoryTag = categoryTag,
            statusBadge = statusBadge,
            documentUri = documentUri,
            fileType = fileType,
            uploadedBy = uploadedBy,
            date = date
        )
    }

    suspend fun updateRecordMetadata(record: HealthRecord): Result<HealthRecord> {
        val uid = currentUserId
            ?: return Result.failure(IllegalStateException("Sign in again before editing this record."))
        val user = currentUserProfile.value
            ?: return Result.failure(IllegalStateException("Your account could not be verified."))
        val ownsRecord = uid == record.userId && user.id == uid
        val uploadedLinkedRecord = user.role == "FAMILY" &&
            user.id == uid &&
            user.linkedSeniorId == record.userId &&
            record.uploadedBy == uid
        if (!ownsRecord && !uploadedLinkedRecord) {
            return Result.failure(IllegalStateException("You do not have permission to edit this record."))
        }

        return healthRecordRepository.updateRecordMetadata(record.userId, record)
    }

    suspend fun uploadDocument(userId: String, fileUri: Uri, fileName: String): Result<String> {
        return healthRecordRepository.uploadDocument(userId, fileUri, fileName)
    }

    suspend fun deleteRecord(userId: String, recordId: String): Result<Unit> {
        return healthRecordRepository.deleteRecord(userId, recordId)
    }
}
