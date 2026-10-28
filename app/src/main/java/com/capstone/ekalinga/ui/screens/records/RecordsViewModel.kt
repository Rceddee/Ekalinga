package com.capstone.ekalinga.ui.screens.records

import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.controller.RecordsController
import com.capstone.ekalinga.controller.FamilyController
import com.capstone.ekalinga.data.model.HealthRecord
import com.capstone.ekalinga.data.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RecordsViewModel @Inject constructor(
    private val recordsController: RecordsController,
    private val notificationController: NotificationController,
    private val familyController: FamilyController,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val currentUser: StateFlow<User?> = recordsController.currentUserProfile

    private val targetUserId = savedStateHandle.get<String>("targetUserId")?.takeIf(String::isNotBlank)
    val isFamilyUpload: Boolean = targetUserId != null

    private val _records = MutableStateFlow<List<HealthRecord>>(emptyList())
    val records: StateFlow<List<HealthRecord>> = _records.asStateFlow()

    private val _recordAccessAllowed = MutableStateFlow(false)
    val recordAccessAllowed: StateFlow<Boolean> = _recordAccessAllowed.asStateFlow()

    // Add Record Form State
    private val _type = MutableStateFlow(savedStateHandle.get<String>("type") ?: "VITALS")
    val type: StateFlow<String> = _type.asStateFlow()

    private val _title = MutableStateFlow(savedStateHandle.get<String>("title") ?: "")
    val title: StateFlow<String> = _title.asStateFlow()

    private val _notes = MutableStateFlow("")
    val notes: StateFlow<String> = _notes.asStateFlow()

    private val _recordDate = MutableStateFlow(
        savedStateHandle.get<Long>("recordDate") ?: System.currentTimeMillis()
    )
    val recordDate: StateFlow<Long> = _recordDate.asStateFlow()

    private val _selectedFileUri = MutableStateFlow<Uri?>(null)
    val selectedFileUri: StateFlow<Uri?> = _selectedFileUri.asStateFlow()

    private val _selectedFileName = MutableStateFlow<String?>(null)
    val selectedFileName: StateFlow<String?> = _selectedFileName.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _unreadNotificationsCount = MutableStateFlow(0)
    val unreadNotificationsCount: StateFlow<Int> = _unreadNotificationsCount.asStateFlow()

    private val _recordEvents = MutableSharedFlow<RecordEvent>()
    val recordEvents: SharedFlow<RecordEvent> = _recordEvents.asSharedFlow()

    // Health Summary conditions — computed dynamically from real records
    data class HealthCondition(
        val name: String,
        val status: String,
        val statusColor: Long
    )

    val healthSummary = MutableStateFlow<List<HealthCondition>>(emptyList())

    private var recordsJob: kotlinx.coroutines.Job? = null
    private var familyAccessJob: kotlinx.coroutines.Job? = null

    init {
        observeUserAndLoadRecords()
    }

    private fun observeUserAndLoadRecords() {
        viewModelScope.launch {
            recordsController.currentUserProfile.collectLatest { user ->
                val targetId = targetUserId
                val signedInUid = recordsController.currentUserId ?: user?.id
                if (targetId != null && user == null) {
                    _recordAccessAllowed.value = false
                    _records.value = emptyList()
                    recordsJob?.cancel()
                    familyAccessJob?.cancel()
                    return@collectLatest
                }
                val uid = targetId ?: user?.id ?: signedInUid ?: return@collectLatest
                if (targetId != null) {
                    val access = verifyFamilyRecordAccess(targetId, signedInUid, user)
                    if (access.isFailure) {
                        _recordAccessAllowed.value = false
                        _records.value = emptyList()
                        recordsJob?.cancel()
                        familyAccessJob?.cancel()
                        _recordEvents.emit(
                            RecordEvent.SaveFailure(
                                access.exceptionOrNull()?.message
                                    ?: "This Family account is not authorized to access these health records."
                            )
                        )
                        return@collectLatest
                    }
                    _recordAccessAllowed.value = true
                    observeFamilyRecordAccess(targetId, signedInUid.orEmpty())
                } else {
                    _recordAccessAllowed.value = true
                }
                loadRecordsFor(uid)
                
                // Observe unread notifications
                launch {
                    notificationController.getUnreadCount(uid).collectLatest { count ->
                        _unreadNotificationsCount.value = count
                    }
                }
            }
        }
    }

    private fun observeFamilyRecordAccess(seniorId: String, familyId: String) {
        familyAccessJob?.cancel()
        familyAccessJob = viewModelScope.launch {
            familyController.observeFamilyAccess(seniorId, familyId)
                .catch { failure ->
                    if (failure is kotlinx.coroutines.CancellationException) throw failure
                    _recordAccessAllowed.value = false
                    _records.value = emptyList()
                    recordsJob?.cancel()
                    Log.e("RecordsVM", "Could not keep Family record access verified", failure)
                    _recordEvents.emit(
                        RecordEvent.SaveFailure(
                            failure.message ?: "Family access to these health records could not be verified."
                        )
                    )
                }
                .collectLatest { access ->
                    if (access?.canAccessMessages != true) {
                        _recordAccessAllowed.value = false
                        _records.value = emptyList()
                        recordsJob?.cancel()
                    }
                }
        }
    }

    private fun loadRecordsFor(uid: String) {
        recordsJob?.cancel()
        recordsJob = viewModelScope.launch {
            // Launch sync in background, don't block local display
            launch {
                val result = recordsController.syncRecords(uid)
                result.onFailure { error ->
                    Log.e("RecordsVM", "Sync failed for user $uid", error)
                }
            }

            // Observe local database immediately
            recordsController.getRecords(uid).collectLatest { records ->
                Log.d("RecordsVM", "Loaded ${records.size} records from Room")
                _records.value = records
                healthSummary.value = computeHealthSummary(records)
            }
        }
    }

    /**
     * Groups records by title, takes the most recent entry for each,
     * and maps status badges to colors.
     */
    private fun computeHealthSummary(records: List<HealthRecord>): List<HealthCondition> {
        if (records.isEmpty()) return emptyList()

        return records
            .groupBy { it.title }
            .mapNotNull { (title, entries) ->
                val latest = entries.maxByOrNull { it.date } ?: return@mapNotNull null
                val status = latest.statusBadge.ifBlank { "Recorded" }
                val color = when (status.lowercase()) {
                    "normal", "controlled", "good", "stable" -> 0xFF16A34A // Green
                    "monitored", "borderline", "slightly elevated" -> 0xFFD97706 // Amber
                    "high", "elevated", "borderline high", "critical" -> 0xFFEA580C // Orange
                    "abnormal", "danger", "severe" -> 0xFFDC2626 // Red
                    else -> 0xFF64748B // Slate gray fallback
                }
                HealthCondition(name = title, status = status, statusColor = color)
            }
            .take(6) // Show at most 6 conditions in the summary
    }

    fun onTypeChanged(value: String) { _type.value = value }
    fun onTitleChanged(value: String) { _title.value = value }
    fun onNotesChanged(value: String) { _notes.value = value }
    fun onRecordDateChanged(value: Long) {
        _recordDate.value = value
        savedStateHandle["recordDate"] = value
    }
    
    fun onFileSelected(uri: Uri?, name: String?) {
        _selectedFileUri.value = uri
        _selectedFileName.value = name
    }

    fun addRecord() {
        val targetId = targetUserId
        val loggedInUid = recordsController.currentUserId ?: currentUser.value?.id
        val uid = targetId ?: loggedInUid
        if (uid.isNullOrBlank() || (targetId != null && loggedInUid.isNullOrBlank())) {
            viewModelScope.launch {
                _recordEvents.emit(RecordEvent.SaveFailure("Sign in again before saving a health record."))
            }
            return
        }
        val currentLoggedInUid = loggedInUid

        val category = when (_type.value) {
            "VITALS" -> "Vitals"
            "LAB_RESULTS" -> "Lab Results"
            "DOCTOR_VISIT" -> "Doctor Visit"
            else -> "Procedure"
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                if (targetId != null) {
                    val access = verifyFamilyRecordAccess(targetId, loggedInUid, currentUser.value)
                    if (access.isFailure) {
                        _recordEvents.emit(
                            RecordEvent.SaveFailure(
                                access.exceptionOrNull()?.message
                                    ?: "This Family account is not authorized to upload health records."
                            )
                        )
                        return@launch
                    }
                }

                var docUrl: String? = null
                val fileUri = _selectedFileUri.value
                val fileName = _selectedFileName.value
                if (fileUri != null && fileName != null) {
                    val uploadResult = recordsController.uploadDocument(uid, fileUri, fileName)
                    if (uploadResult.isFailure) {
                        val error = uploadResult.exceptionOrNull()
                        Log.e("RecordsVM", "Document upload failed", error)
                        _recordEvents.emit(
                            RecordEvent.SaveFailure(error?.message ?: "Document upload failed. Please try again.")
                        )
                        return@launch
                    }
                    docUrl = uploadResult.getOrThrow()
                }

                recordsController.addRecord(
                    userId = uid,
                    type = _type.value,
                    title = _title.value,
                    value = "",
                    unit = "",
                    notes = _notes.value,
                    categoryTag = category,
                    statusBadge = "Normal",
                    documentUri = docUrl,
                    fileType = fileName?.substringAfterLast(".", ""),
                    uploadedBy = currentLoggedInUid,
                    date = _recordDate.value
                ).onSuccess {
                    if (targetId != null) {
                        familyController.logFamilyActivity(
                            seniorId = targetId,
                            activityType = "RECORD_ADDED",
                            itemName = _title.value.trim()
                        ).onFailure {
                            Log.e("RecordsVM", "Health record saved, but Family activity could not be logged", it)
                        }
                    }
                    _title.value = ""
                    _notes.value = ""
                    onRecordDateChanged(System.currentTimeMillis())
                    _selectedFileUri.value = null
                    _selectedFileName.value = null
                    _recordEvents.emit(RecordEvent.RecordAddedSuccess)
                }.onFailure { error ->
                    Log.e("RecordsVM", "Record save failed", error)
                    _recordEvents.emit(
                        RecordEvent.SaveFailure(error.message ?: "Health record could not be saved.")
                    )
                }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                Log.e("RecordsVM", "Unexpected record save failure", error)
                _recordEvents.emit(
                    RecordEvent.SaveFailure(error.message ?: "Health record could not be saved.")
                )
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun canEditRecord(record: HealthRecord): Boolean {
        if (!_recordAccessAllowed.value) return false
        val uid = recordsController.currentUserId ?: currentUser.value?.id ?: return false
        if (record.userId == uid) return true
        val user = currentUser.value ?: return false
        return user.role == "FAMILY" &&
            user.id == uid &&
            user.linkedSeniorId == record.userId &&
            record.uploadedBy == uid
    }

    fun updateRecordMetadata(
        record: HealthRecord,
        title: String,
        type: String,
        dateFormatted: String,
        notes: String
    ) {
        val cleanTitle = title.trim()
        val cleanDate = dateFormatted.trim()
        val allowedTypes = setOf("VITALS", "LAB_RESULTS", "DOCTOR_VISIT", "OTHER")
        if (cleanTitle.isBlank()) {
            viewModelScope.launch {
                _recordEvents.emit(RecordEvent.SaveFailure("Record title is required."))
            }
            return
        }
        if (type !in allowedTypes && type != record.type) {
            viewModelScope.launch {
                _recordEvents.emit(RecordEvent.SaveFailure("Choose a valid record type."))
            }
            return
        }
        if (!canEditRecord(record)) {
            viewModelScope.launch {
                _recordEvents.emit(RecordEvent.SaveFailure("You do not have permission to edit this record."))
            }
            return
        }

        val parsePosition = ParsePosition(0)
        val parsedDate = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).apply {
            isLenient = false
        }.parse(cleanDate, parsePosition)
        if (parsedDate == null || parsePosition.index != cleanDate.length) {
            viewModelScope.launch {
                _recordEvents.emit(RecordEvent.SaveFailure("Enter the date in the format MMM dd, yyyy."))
            }
            return
        }

        val category = if (type == record.type) record.categoryTag else when (type) {
            "VITALS" -> "Vitals"
            "LAB_RESULTS" -> "Lab Results"
            "DOCTOR_VISIT" -> "Doctor Visit"
            else -> "Procedure"
        }
        val updatedRecord = record.copy(
            title = cleanTitle,
            type = type,
            date = parsedDate.time,
            dateFormatted = cleanDate,
            categoryTag = category,
            notes = notes.trim()
        )

        viewModelScope.launch {
            _isLoading.value = true
            try {
                if (targetUserId != null) {
                    val access = verifyFamilyRecordAccess(
                        targetUserId,
                        recordsController.currentUserId,
                        currentUser.value
                    )
                    if (access.isFailure) {
                        _recordEvents.emit(
                            RecordEvent.SaveFailure(
                                access.exceptionOrNull()?.message
                                    ?: "Family access to these health records is no longer active."
                            )
                        )
                        return@launch
                    }
                }
                recordsController.updateRecordMetadata(updatedRecord)
                    .onSuccess { _recordEvents.emit(RecordEvent.MetadataUpdatedSuccess) }
                    .onFailure { error ->
                        Log.e("RecordsVM", "Failed to update metadata for ${record.id}", error)
                        _recordEvents.emit(
                            RecordEvent.SaveFailure(error.message ?: "Health record metadata could not be saved.")
                        )
                    }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                Log.e("RecordsVM", "Unexpected metadata update failure for ${record.id}", error)
                _recordEvents.emit(
                    RecordEvent.SaveFailure(error.message ?: "Health record metadata could not be saved.")
                )
            } finally {
                _isLoading.value = false
            }
        }
    }

    private suspend fun verifyFamilyRecordAccess(
        seniorId: String,
        signedInUid: String?,
        user: User?
    ): Result<Unit> {
        if (signedInUid.isNullOrBlank() || user == null ||
            user.id != signedInUid ||
            user.role != "FAMILY" ||
            user.linkedSeniorId != seniorId
        ) {
            return Result.failure(IllegalStateException("These health records do not belong to your linked Senior Citizen."))
        }

        val seniorResult = familyController.loadSeniorProfile(seniorId)
        if (seniorResult.isFailure) {
            return Result.failure(
                seniorResult.exceptionOrNull()
                    ?: IllegalStateException("Family access to these health records could not be verified.")
            )
        }
        val access = familyController.getFamilyMember(seniorId, signedInUid)
        if (access?.canAccessMessages != true) {
            return Result.failure(IllegalStateException("Health-record sharing is not enabled for this Family account."))
        }
        return Result.success(Unit)
    }

    fun deleteRecord(recordId: String) {
        val uid = recordsController.currentUserId ?: currentUser.value?.id ?: return
        viewModelScope.launch {
            recordsController.deleteRecord(uid, recordId).onFailure { error ->
                Log.e("RecordsVM", "Failed to delete health record $recordId", error)
                _recordEvents.emit(
                    RecordEvent.SaveFailure(error.message ?: "Health record could not be deleted.")
                )
            }
        }
    }
}

sealed class RecordEvent {
    object RecordAddedSuccess : RecordEvent()
    object MetadataUpdatedSuccess : RecordEvent()
    data class SaveFailure(val message: String) : RecordEvent()
}
