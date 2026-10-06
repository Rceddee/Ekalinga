package com.capstone.ekalinga.ui.screens.records

import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.controller.RecordsController
import com.capstone.ekalinga.data.model.HealthRecord
import com.capstone.ekalinga.data.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RecordsViewModel @Inject constructor(
    private val recordsController: RecordsController,
    private val notificationController: NotificationController,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val currentUser: StateFlow<User?> = recordsController.currentUserProfile

    val isCaregiverUpload: Boolean = !savedStateHandle.get<String>("targetUserId").isNullOrBlank()

    private val _records = MutableStateFlow<List<HealthRecord>>(emptyList())
    val records: StateFlow<List<HealthRecord>> = _records.asStateFlow()

    // Add Record Form State
    private val _type = MutableStateFlow(savedStateHandle.get<String>("type") ?: "VITALS")
    val type: StateFlow<String> = _type.asStateFlow()

    private val _title = MutableStateFlow(savedStateHandle.get<String>("title") ?: "")
    val title: StateFlow<String> = _title.asStateFlow()

    private val _value = MutableStateFlow("")
    val value: StateFlow<String> = _value.asStateFlow()

    private val _unit = MutableStateFlow(
        when (savedStateHandle.get<String>("title")?.lowercase()) {
            "blood pressure" -> "mmHg"
            "heart rate" -> "bpm"
            "blood sugar" -> "mmol/L"
            "temperature" -> "°C"
            else -> ""
        }
    )
    val unit: StateFlow<String> = _unit.asStateFlow()

    private val _statusBadge = MutableStateFlow("Normal")
    val statusBadge: StateFlow<String> = _statusBadge.asStateFlow()

    private val _notes = MutableStateFlow("")
    val notes: StateFlow<String> = _notes.asStateFlow()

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

    init {
        observeUserAndLoadRecords()
    }

    private fun observeUserAndLoadRecords() {
        viewModelScope.launch {
            recordsController.currentUserProfile.collectLatest { user ->
                val targetId = savedStateHandle.get<String>("targetUserId")?.takeIf { it.isNotEmpty() }
                val uid = targetId ?: user?.id ?: recordsController.currentUserId ?: return@collectLatest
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

    private fun loadRecordsFor(uid: String) {
        recordsJob?.cancel()
        recordsJob = viewModelScope.launch {
            // Launch sync in background, don't block local display
            launch {
                try {
                    Log.d("RecordsVM", "Starting background sync for $uid")
                    recordsController.syncRecords(uid)
                } catch (e: Exception) {
                    Log.e("RecordsVM", "Sync failed: ${e.message}")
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
    fun onValueChanged(value: String) { _value.value = value }
    fun onUnitChanged(value: String) { _unit.value = value }
    fun onNotesChanged(value: String) { _notes.value = value }
    fun onStatusChanged(value: String) { _statusBadge.value = value }
    
    fun onFileSelected(uri: Uri?, name: String?) {
        _selectedFileUri.value = uri
        _selectedFileName.value = name
    }

    fun addRecord(uploaderId: String? = null) {
        val targetId = savedStateHandle.get<String>("targetUserId")?.takeIf { it.isNotEmpty() }
        val uid = targetId ?: recordsController.currentUserId ?: currentUser.value?.id ?: "senior_user"
        val currentLoggedInUid = recordsController.currentUserId ?: currentUser.value?.id ?: uid

        val category = when (_type.value) {
            "VITALS" -> "Vitals"
            "LAB_RESULTS" -> "Lab Results"
            "DOCTOR_VISIT" -> "Doctor Visit"
            else -> "Other"
        }

        viewModelScope.launch {
            _isLoading.value = true
            
            var docUrl: String? = null
            if (_selectedFileUri.value != null && _selectedFileName.value != null) {
                recordsController.uploadDocument(uid, _selectedFileUri.value!!, _selectedFileName.value!!)
                    .onSuccess { docUrl = it }
                    .onFailure { 
                        // Cloudinary upload failed
                    }
            }

            recordsController.addRecord(
                userId = uid,
                type = _type.value,
                title = _title.value,
                value = _value.value,
                unit = _unit.value,
                notes = _notes.value,
                categoryTag = category,
                statusBadge = _statusBadge.value,
                documentUri = docUrl,
                fileType = _selectedFileName.value?.substringAfterLast(".", ""),
                uploadedBy = uploaderId ?: currentLoggedInUid
            ).onSuccess {
                _title.value = ""
                _value.value = ""
                _unit.value = ""
                _notes.value = ""
                _selectedFileUri.value = null
                _selectedFileName.value = null
                _recordEvents.emit(RecordEvent.RecordAddedSuccess)
            }
            _isLoading.value = false
        }
    }

    fun deleteRecord(recordId: String) {
        val uid = recordsController.currentUserId ?: currentUser.value?.id ?: "senior_user"
        viewModelScope.launch {
            recordsController.deleteRecord(uid, recordId)
        }
    }
}

sealed class RecordEvent {
    object RecordAddedSuccess : RecordEvent()
}
