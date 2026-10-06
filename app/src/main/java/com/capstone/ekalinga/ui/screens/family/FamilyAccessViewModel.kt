package com.capstone.ekalinga.ui.screens.family

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.FamilyController
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.data.model.FamilyMember
import com.capstone.ekalinga.data.model.FamilyNotification
import com.capstone.ekalinga.data.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FamilyAccessViewModel @Inject constructor(
    private val familyController: FamilyController,
    private val notificationController: NotificationController
) : ViewModel() {

    val currentUser: StateFlow<User?> = familyController.currentUserProfile

    private val _familyMembers = MutableStateFlow<List<FamilyMember>>(emptyList())
    val familyMembers: StateFlow<List<FamilyMember>> = _familyMembers.asStateFlow()

    private val _activityLogs = MutableStateFlow<List<FamilyNotification>>(emptyList())
    val activityLogs: StateFlow<List<FamilyNotification>> = _activityLogs.asStateFlow()

    // Permissions toggles
    val sosAlertsPermission = MutableStateFlow(true)
    val prescriptionUpdatesPermission = MutableStateFlow(true)
    val personalNotesPermission = MutableStateFlow(false)
    val appointmentsPermission = MutableStateFlow(false)

    private val _unreadNotificationsCount = MutableStateFlow(0)
    val unreadNotificationsCount: StateFlow<Int> = _unreadNotificationsCount.asStateFlow()

    private val _events = MutableSharedFlow<FamilyAccessEvent>()
    val events = _events.asSharedFlow()

    private val _inviteCode = MutableStateFlow("")
    val inviteCode: StateFlow<String> = _inviteCode.asStateFlow()

    private val _inviteExpiresAtMillis = MutableStateFlow(0L)
    val inviteExpiresAtMillis: StateFlow<Long> = _inviteExpiresAtMillis.asStateFlow()

    private val _isCreatingInvite = MutableStateFlow(false)
    val isCreatingInvite: StateFlow<Boolean> = _isCreatingInvite.asStateFlow()

    private var dataJob: kotlinx.coroutines.Job? = null
    private var permissionOwnerId: String? = null

    init {
        observeUserAndLoadData()
    }

    private fun observeUserAndLoadData() {
        viewModelScope.launch {
            familyController.currentUserProfile.collectLatest { user ->
                val uid = user?.id ?: familyController.currentUserId ?: return@collectLatest
                if (permissionOwnerId != uid) {
                    permissionOwnerId = uid
                    sosAlertsPermission.value = true
                    prescriptionUpdatesPermission.value = true
                    personalNotesPermission.value = false
                    appointmentsPermission.value = false
                }
                loadDataFor(uid)
                
                // Observe unread notifications
                launch {
                    notificationController.getUnreadCount(uid).collectLatest { count ->
                        _unreadNotificationsCount.value = count
                    }
                }
            }
        }
    }

    private fun loadDataFor(uid: String) {
        dataJob?.cancel()
        _familyMembers.value = emptyList()
        dataJob = viewModelScope.launch {
            launch {
                Log.d("FamilyAccessVM", "Starting background sync for family members of $uid")
                familyController.syncFamilyMembers(uid)
                    .onFailure {
                        Log.e("FamilyAccessVM", "Failed to sync family members for $uid", it)
                        _events.emit(
                            FamilyAccessEvent.Error(
                                "Could not refresh Family access. Check your connection and try again."
                            )
                        )
                    }
            }
            
            launch {
                familyController.getFamilyMembers(uid).collectLatest {
                    Log.d("FamilyAccessVM", "Loaded ${it.size} family members from Room")
                    _familyMembers.value = it
                    it.firstOrNull()?.let { member ->
                        sosAlertsPermission.value = member.canAccessSOS
                        prescriptionUpdatesPermission.value = member.canAccessPrescriptions
                        personalNotesPermission.value = member.canAccessMessages
                        appointmentsPermission.value = member.canAccessAppointments
                    }
                }
            }
            launch {
                familyController.getFamilyNotifications(uid).collectLatest {
                    _activityLogs.value = it
                }
            }
            launch {
                familyController.observeFamilyNotificationUpdates(uid)
                    .catch { failure ->
                        if (failure is kotlinx.coroutines.CancellationException) throw failure
                        Log.e("FamilyAccessVM", "Failed to observe Family activity for $uid", failure)
                        _events.emit(
                            FamilyAccessEvent.Error(
                                "Could not refresh Family activity. Check your connection and try again."
                            )
                        )
                    }
                    .collectLatest { }
            }
        }
    }

    fun refreshData() {
        val uid = familyController.currentUserId ?: currentUser.value?.id ?: return
        loadDataFor(uid)
    }

    fun createInvite() {
        if (currentUser.value?.role != "SENIOR") {
            viewModelScope.launch {
                _events.emit(FamilyAccessEvent.Error("Only a senior account can create a family invite."))
            }
            return
        }
        if (_isCreatingInvite.value) return
        viewModelScope.launch {
            _isCreatingInvite.value = true
            _inviteCode.value = ""
            _inviteExpiresAtMillis.value = 0L
            try {
                familyController.createFamilyInvite(
                    canAccessSOS = sosAlertsPermission.value,
                    canAccessPrescriptions = prescriptionUpdatesPermission.value,
                    canAccessMessages = personalNotesPermission.value,
                    canAccessAppointments = appointmentsPermission.value
                )
                    .onSuccess { invite ->
                        _inviteCode.value = invite.code
                        _inviteExpiresAtMillis.value = invite.expiresAtMillis
                    }
                    .onFailure { error ->
                        Log.e("FamilyAccessVM", "Failed to create family invite", error)
                        _events.emit(
                            FamilyAccessEvent.Error(
                                error.message ?: "Could not create a secure invite. Check your connection and try again."
                            )
                        )
                    }
            } finally {
                _isCreatingInvite.value = false
            }
        }
    }

    fun toggleSosAlerts(enabled: Boolean) {
        sosAlertsPermission.value = enabled
        persistPermissions()
    }

    fun togglePrescriptionUpdates(enabled: Boolean) {
        prescriptionUpdatesPermission.value = enabled
        persistPermissions()
    }

    fun togglePersonalNotes(enabled: Boolean) {
        personalNotesPermission.value = enabled
        persistPermissions()
    }

    fun toggleAppointments(enabled: Boolean) {
        appointmentsPermission.value = enabled
        persistPermissions()
    }

    private fun persistPermissions() {
        val members = _familyMembers.value
        if (members.isEmpty()) return
        viewModelScope.launch {
            for (member in members) {
                val result = familyController.updateFamilyMember(
                    member.copy(
                        canAccessSOS = sosAlertsPermission.value,
                        canAccessPrescriptions = prescriptionUpdatesPermission.value,
                        canAccessMessages = personalNotesPermission.value,
                        canAccessAppointments = appointmentsPermission.value
                    )
                )
                if (result.isFailure) {
                    _events.emit(
                        FamilyAccessEvent.Error(
                            "Could not save sharing permissions. Check your connection and try again."
                        )
                    )
                    return@launch
                }
            }
        }
    }

    fun removeFamilyMember(id: String) {
        val uid = familyController.currentUserId ?: currentUser.value?.id ?: return
        viewModelScope.launch {
            familyController.deleteFamilyMember(id, uid)
                .onSuccess { _events.emit(FamilyAccessEvent.Success("Family access removed.")) }
                .onFailure {
                    Log.e("FamilyAccessVM", "Failed to remove family member $id", it)
                    _events.emit(FamilyAccessEvent.Error("Could not remove Family access. Check your connection and try again."))
                }
        }
    }
}

sealed class FamilyAccessEvent {
    data class Success(val message: String) : FamilyAccessEvent()
    data class Error(val message: String) : FamilyAccessEvent()
}
