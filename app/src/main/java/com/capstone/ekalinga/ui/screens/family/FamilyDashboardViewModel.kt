package com.capstone.ekalinga.ui.screens.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.FamilyController
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.data.model.Appointment
import com.capstone.ekalinga.data.model.HealthRecord
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FamilyDashboardViewModel @Inject constructor(
    private val familyController: FamilyController,
    private val notificationController: NotificationController
) : ViewModel() {

    val currentUser: StateFlow<User?> = familyController.currentUserProfile

    private val _seniorUser = MutableStateFlow<User?>(null)
    val seniorUser: StateFlow<User?> = _seniorUser.asStateFlow()

    private val _records = MutableStateFlow<List<HealthRecord>>(emptyList())
    val records: StateFlow<List<HealthRecord>> = _records.asStateFlow()

    private val _medications = MutableStateFlow<List<Medication>>(emptyList())
    val medications: StateFlow<List<Medication>> = _medications.asStateFlow()

    private val _appointments = MutableStateFlow<List<Appointment>>(emptyList())
    val appointments: StateFlow<List<Appointment>> = _appointments.asStateFlow()

    private val _canAccessPrescriptions = MutableStateFlow(false)
    val canAccessPrescriptions: StateFlow<Boolean> = _canAccessPrescriptions.asStateFlow()

    private val _canAccessHealthRecords = MutableStateFlow(false)
    val canAccessHealthRecords: StateFlow<Boolean> = _canAccessHealthRecords.asStateFlow()

    private val _linkInputId = MutableStateFlow("")
    val linkInputId: StateFlow<String> = _linkInputId.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _unreadNotificationsCount = MutableStateFlow(0)
    val unreadNotificationsCount: StateFlow<Int> = _unreadNotificationsCount.asStateFlow()

    init {
        observeUserAndCheckLinkedSenior()
    }

    fun onLinkInputChanged(value: String) {
        _linkInputId.value = value
    }

    fun refreshData() {
        val linkedId = _seniorUser.value?.id
        if (linkedId != null) {
            loadSeniorData(linkedId)
        }
    }

    private fun observeUserAndCheckLinkedSenior() {
        viewModelScope.launch {
            familyController.currentUserProfile.collectLatest { user ->
                val uid = user?.id ?: familyController.currentUserId
                if (uid != null) {
                    val linkedId = user?.linkedSeniorId?.takeIf { it.isNotEmpty() }
                        ?: familyController.getLinkedSeniorId(uid)
                    if (linkedId != null) {
                        loadSeniorData(linkedId)
                    } else {
                        dataSyncJob?.cancel()
                        _seniorUser.value = null
                        _records.value = emptyList()
                        _medications.value = emptyList()
                        _appointments.value = emptyList()
                        _isLoading.value = false
                    }
                    
                    // Observe unread notifications
                    launch {
                        notificationController.getUnreadCount(uid).collectLatest { count ->
                            _unreadNotificationsCount.value = count
                        }
                    }
                } else {
                    dataSyncJob?.cancel()
                    clearLinkedSeniorData()
                }
            }
        }
    }

    private var dataSyncJob: Job? = null
    private fun loadSeniorData(seniorId: String) {
        dataSyncJob?.cancel()
        dataSyncJob = viewModelScope.launch {
            _isLoading.value = true

            val caregiverId = currentUser.value?.id ?: familyController.currentUserId
            if (caregiverId == null || currentUser.value?.role != "FAMILY") {
                clearLinkedSeniorData()
                _error.value = "A caregiver account is required to view linked health information."
                return@launch
            }

            familyController.syncSeniorData(seniorId)
            val access = familyController.getFamilyMember(seniorId, caregiverId)
            if (access == null) {
                clearLinkedSeniorData()
                _error.value = "Caregiver access is no longer active. Ask the senior to link your account again."
                return@launch
            }
            _canAccessPrescriptions.value = access.canAccessPrescriptions
            _canAccessHealthRecords.value = access.canAccessMessages

            val senior = familyController.loadSeniorProfile(seniorId)
            if (senior != null) {
                _seniorUser.value = senior
                _error.value = null

                // Load records via controller
                if (access.canAccessMessages) {
                    launch {
                        familyController.getSeniorRecords(seniorId).collectLatest { list ->
                            _records.value = list
                        }
                    }
                } else {
                    _records.value = emptyList()
                }

                // Load meds via controller
                if (access.canAccessPrescriptions) {
                    launch {
                        familyController.getSeniorMedications(seniorId).collectLatest { list ->
                            _medications.value = list
                        }
                    }
                } else {
                    _medications.value = emptyList()
                }

                // Load appointments via controller
                launch {
                    familyController.getSeniorAppointments(seniorId).collectLatest { list ->
                        _appointments.value = list
                    }
                }
            } else {
                clearLinkedSeniorData()
                _error.value = "Senior Citizen account not found."
            }
            _isLoading.value = false
        }
    }

    private fun clearLinkedSeniorData() {
        _seniorUser.value = null
        _records.value = emptyList()
        _medications.value = emptyList()
        _appointments.value = emptyList()
        _canAccessPrescriptions.value = false
        _canAccessHealthRecords.value = false
        _isLoading.value = false
    }

    fun linkSenior() {
        val input = _linkInputId.value.trim()
        if (input.isEmpty()) {
            _error.value = "Enter the Senior Citizen ID."
            return
        }

        val uid = familyController.currentUserId ?: familyController.currentUserProfile.value?.id
        if (uid == null) {
            _error.value = "Sign in again before linking a senior profile."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            familyController.linkSenior(uid, input)
                .onSuccess {
                    _linkInputId.value = ""
                    loadSeniorData(input)
                }
                .onFailure { error ->
                    _error.value = error.message ?: "Could not link the senior profile."
                }
            if (_error.value != null) {
                _isLoading.value = false
            }
        }
    }
}
