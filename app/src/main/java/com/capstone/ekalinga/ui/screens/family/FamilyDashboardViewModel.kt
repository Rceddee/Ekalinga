package com.capstone.ekalinga.ui.screens.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.capstone.ekalinga.controller.FamilyController
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.controller.SOSController
import com.capstone.ekalinga.data.model.Appointment
import com.capstone.ekalinga.data.model.HealthRecord
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.model.SOSIncident
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.MedicationDoseRepository
import com.capstone.ekalinga.notifications.SOSMessagingService
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class FamilyDashboardViewModel @Inject constructor(
    private val familyController: FamilyController,
    private val notificationController: NotificationController,
    private val medicationDoseRepository: MedicationDoseRepository,
    private val sosController: SOSController,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val currentUser: StateFlow<User?> = familyController.currentUserProfile

    private val _seniorUser = MutableStateFlow<User?>(null)
    val seniorUser: StateFlow<User?> = _seniorUser.asStateFlow()

    private val _records = MutableStateFlow<List<HealthRecord>>(emptyList())
    val records: StateFlow<List<HealthRecord>> = _records.asStateFlow()

    private val _medications = MutableStateFlow<List<Medication>>(emptyList())
    val medications: StateFlow<List<Medication>> = _medications.asStateFlow()

    private val _takenDoseIds = MutableStateFlow<Set<String>>(emptySet())
    val takenDoseIds: StateFlow<Set<String>> = _takenDoseIds.asStateFlow()

    private val _appointments = MutableStateFlow<List<Appointment>>(emptyList())
    val appointments: StateFlow<List<Appointment>> = _appointments.asStateFlow()

    private val _canAccessPrescriptions = MutableStateFlow(false)
    val canAccessPrescriptions: StateFlow<Boolean> = _canAccessPrescriptions.asStateFlow()

    private val _canAccessHealthRecords = MutableStateFlow(false)
    val canAccessHealthRecords: StateFlow<Boolean> = _canAccessHealthRecords.asStateFlow()

    private val _canAccessAppointments = MutableStateFlow(false)
    val canAccessAppointments: StateFlow<Boolean> = _canAccessAppointments.asStateFlow()

    private val _canAccessSOS = MutableStateFlow(false)
    val canAccessSOS: StateFlow<Boolean> = _canAccessSOS.asStateFlow()

    private val _activeSOS = MutableStateFlow<SOSIncident?>(null)
    val activeSOS: StateFlow<SOSIncident?> = _activeSOS.asStateFlow()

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
        _linkInputId.value = value.uppercase()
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
                        registerFamilyPushToken(uid)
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
    private val loggedDashboardViews = mutableSetOf<String>()

    private fun loadSeniorData(seniorId: String) {
        dataSyncJob?.cancel()
        dataSyncJob = viewModelScope.launch {
            _isLoading.value = true

            val caregiverId = currentUser.value?.id ?: familyController.currentUserId
            if (caregiverId == null || currentUser.value?.role != "FAMILY") {
                clearLinkedSeniorData()
                _error.value = "A family account is required to view linked health information."
                return@launch
            }

            familyController.loadSeniorProfile(seniorId)
                .onSuccess { senior ->
                    val access = familyController.getFamilyMember(seniorId, caregiverId)
                    if (access == null) {
                        clearLinkedSeniorData()
                        _error.value = "Family access is no longer active. Ask the senior to link your account again."
                        return@onSuccess
                    }
                    _seniorUser.value = senior
                    _error.value = null
                    if (loggedDashboardViews.add(seniorId)) {
                        launch {
                            familyController.logFamilyActivity(
                                seniorId = seniorId,
                                activityType = "DASHBOARD_VIEW"
                            )
                                .onFailure {
                                    android.util.Log.e(
                                        "FamilyDashboardVM",
                                        "Failed to record Family dashboard activity",
                                        it
                                    )
                                }
                        }
                    }

                    launch {
                        familyController.observeFamilyAccess(seniorId, caregiverId)
                            .catch { failure ->
                                if (failure is CancellationException) throw failure
                                familyController.clearLocalSeniorRecords(seniorId)
                                familyController.clearLocalSeniorMedications(seniorId)
                                familyController.clearLocalSeniorAppointments(seniorId)
                                clearLinkedSeniorData()
                                _error.value = failure.message
                                    ?: "Could not keep Family access in sync. Refresh and try again."
                            }
                            .collectLatest { latestAccess ->
                                if (latestAccess == null) {
                                    familyController.clearLocalSeniorRecords(seniorId)
                                    familyController.clearLocalSeniorMedications(seniorId)
                                    familyController.clearLocalSeniorAppointments(seniorId)
                                    clearLinkedSeniorData()
                                    _error.value = "Family access is no longer active. Ask the senior to link your account again."
                                    return@collectLatest
                                }

                                _canAccessPrescriptions.value = latestAccess.canAccessPrescriptions
                                _canAccessHealthRecords.value = latestAccess.canAccessMessages
                                _canAccessAppointments.value = latestAccess.canAccessAppointments
                                _canAccessSOS.value = latestAccess.canAccessSOS
                                _error.value = null
                                familyController.syncSeniorData(seniorId)

                                coroutineScope {
                                    if (latestAccess.canAccessSOS) {
                                        launch {
                                            sosController.observeActiveIncident(seniorId)
                                                .catch { failure ->
                                                    if (failure is CancellationException) throw failure
                                                    _error.value = failure.message
                                                        ?: "Live SOS updates are temporarily unavailable."
                                                }
                                                .collectLatest { incident ->
                                                    val previousIncidentId = _activeSOS.value?.id
                                                    _activeSOS.value = incident
                                                    if (previousIncidentId != null &&
                                                        (incident == null || incident.acknowledgedByUid.isNotBlank())) {
                                                        SOSMessagingService.clearAlarm(
                                                            context,
                                                            previousIncidentId
                                                        )
                                                    }
                                                }
                                        }
                                    } else {
                                        val previousIncidentId = _activeSOS.value?.id
                                        _activeSOS.value = null
                                        if (previousIncidentId != null) {
                                            SOSMessagingService.clearAlarm(context, previousIncidentId)
                                        }
                                    }
                                    if (latestAccess.canAccessMessages) {
                                        launch {
                                            familyController.observeSeniorRecordUpdates(seniorId)
                                                .catch { logLiveSyncFailure("health records", it) }
                                                .collectLatest { }
                                        }
                                        launch {
                                            familyController.getSeniorRecords(seniorId).collectLatest { list ->
                                                _records.value = list
                                            }
                                        }
                                    } else {
                                        familyController.clearLocalSeniorRecords(seniorId)
                                        _records.value = emptyList()
                                    }

                                    if (latestAccess.canAccessPrescriptions) {
                                        launch {
                                            familyController.observeSeniorMedicationUpdates(seniorId)
                                                .catch { logLiveSyncFailure("medications", it) }
                                                .collectLatest { }
                                        }
                                        launch {
                                            var previous = emptyList<com.capstone.ekalinga.data.model.Medication>()
                                            familyController.getSeniorMedications(seniorId).collectLatest { list ->
                                                _medications.value = list
                                                familyController.reconcileMissedDoseChecks(
                                                    seniorId,
                                                    previous,
                                                    list,
                                                    canAccessPrescriptions = true
                                                )
                                                previous = list
                                                val doseDate = MedicationDoseRepository.todayDoseDate(
                                                    timeZoneId = list.firstOrNull()?.timeZoneId
                                                        ?: java.util.TimeZone.getDefault().id
                                                )
                                                medicationDoseRepository.observeTakenDoseIds(
                                                    seniorId,
                                                    doseDate
                                                )
                                                    .catch { failure ->
                                                        if (failure is CancellationException) throw failure
                                                        android.util.Log.e(
                                                            "FamilyDashboardVM",
                                                            "Live dose sync stopped for $seniorId",
                                                            failure
                                                        )
                                                        _error.value =
                                                            failure.message
                                                                ?: "Live medication-dose updates are unavailable."
                                                    }
                                                    .collectLatest { ids ->
                                                        _takenDoseIds.value = ids
                                                    }
                                            }
                                        }
                                    } else {
                                        familyController.reconcileMissedDoseChecks(
                                            seniorId,
                                            _medications.value,
                                            emptyList(),
                                            canAccessPrescriptions = false
                                        )
                                        familyController.clearLocalSeniorMedications(seniorId)
                                        _medications.value = emptyList()
                                        _takenDoseIds.value = emptySet()
                                    }

                                    if (latestAccess.canAccessAppointments) {
                                        launch {
                                            familyController.observeSeniorAppointmentUpdates(seniorId)
                                                .catch { logLiveSyncFailure("appointments", it) }
                                                .collectLatest { }
                                        }
                                        launch {
                                            familyController.getSeniorAppointments(seniorId).collectLatest { list ->
                                                _appointments.value = list
                                            }
                                        }
                                    } else {
                                        familyController.clearLocalSeniorAppointments(seniorId)
                                        _appointments.value = emptyList()
                                    }
                                    _isLoading.value = false
                                }
                            }
                    }
                }
                .onFailure { failure ->
                    clearLinkedSeniorData()
                    _error.value = failure.message
                        ?: "Could not verify linked family access. Refresh and try again."
                }
        }
    }

    private fun logLiveSyncFailure(dataType: String, error: Throwable) {
        if (error is CancellationException) throw error
        android.util.Log.e("FamilyDashboardVM", "Live $dataType sync stopped", error)
        _error.value = "Live updates for $dataType are temporarily unavailable. Refresh to retry."
    }

    private fun clearLinkedSeniorData() {
        _seniorUser.value = null
        _records.value = emptyList()
        _medications.value = emptyList()
        _takenDoseIds.value = emptySet()
        _appointments.value = emptyList()
        _canAccessPrescriptions.value = false
        _canAccessHealthRecords.value = false
        _canAccessAppointments.value = false
        _canAccessSOS.value = false
        _activeSOS.value = null
        _isLoading.value = false
    }

    private fun registerFamilyPushToken(userId: String) {
        viewModelScope.launch {
            try {
                val token = FirebaseMessaging.getInstance().token.await()
                sosController.registerDeviceToken(userId, token).onFailure { failure ->
                    android.util.Log.e("FamilyDashboardVM", "Could not register SOS push token", failure)
                }
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                android.util.Log.e("FamilyDashboardVM", "Could not retrieve SOS push token", failure)
            }
        }
    }

    fun acknowledgeActiveSOS() {
        val incident = _activeSOS.value ?: return
        val family = currentUser.value
        val familyUid = family?.id?.takeIf(String::isNotBlank)
            ?: familyController.currentUserId
            ?: return
        if (!_canAccessSOS.value) {
            _error.value = "This Family account does not have permission to view this SOS."
            return
        }
        viewModelScope.launch {
            sosController.acknowledgeIncident(
                seniorUserId = incident.seniorUserId,
                incidentId = incident.id,
                familyUserId = familyUid,
                familyName = family?.name?.ifBlank { "Family member" } ?: "Family member"
            ).onSuccess {
                SOSMessagingService.clearAlarm(context, incident.id)
                sosController.dispatchFamilyAcknowledgement(incident.seniorUserId, incident.id)
                    .onFailure { failure ->
                        android.util.Log.e(
                            "FamilyDashboardVM",
                            "Could not notify other devices that SOS was acknowledged",
                            failure
                        )
                    }
            }.onFailure { failure ->
                _error.value = failure.message ?: "Could not acknowledge the SOS. Try again."
            }
        }
    }

    fun takenDoseCount(medication: Medication, takenDoseIds: Set<String>): Int =
        medication.timesList.count { time ->
            MedicationDoseRepository.doseDocumentId(
                medication.id,
                MedicationDoseRepository.todayDoseDate(timeZoneId = medication.timeZoneId),
                time
            ) in takenDoseIds
        }

    fun linkSenior() {
        val input = _linkInputId.value.trim()
        if (input.isEmpty()) {
            _error.value = "Enter the one-time invite code shared by the senior."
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
                .onSuccess { senior ->
                    _linkInputId.value = ""
                    loadSeniorData(senior.id)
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
