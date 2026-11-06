package com.capstone.ekalinga.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.HomeController
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.data.model.Appointment
import com.capstone.ekalinga.data.model.HealthRecord
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.MedicationDoseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val homeController: HomeController,
    private val notificationController: NotificationController,
    private val medicationDoseRepository: MedicationDoseRepository
) : ViewModel() {

    val currentUser: StateFlow<User?> = homeController.currentUserProfile

    private val _currentDateFormatted = MutableStateFlow("")
    val currentDateFormatted: StateFlow<String> = _currentDateFormatted.asStateFlow()

    private val _medications = MutableStateFlow<List<Medication>>(emptyList())
    val medications: StateFlow<List<Medication>> = _medications.asStateFlow()
    private val _takenDoseIds = MutableStateFlow<Set<String>>(emptySet())
    val takenDoseIds: StateFlow<Set<String>> = _takenDoseIds.asStateFlow()
    private val _doseError = MutableStateFlow<String?>(null)
    val doseError: StateFlow<String?> = _doseError.asStateFlow()

    private val _appointments = MutableStateFlow<List<Appointment>>(emptyList())
    val appointments: StateFlow<List<Appointment>> = _appointments.asStateFlow()

    private val _records = MutableStateFlow<List<HealthRecord>>(emptyList())
    val records: StateFlow<List<HealthRecord>> = _records.asStateFlow()

    // 2x2 Vitals Metric States (Actual user data, starts unrecorded)
    val bloodPressure = MutableStateFlow("--")
    val bpStatus = MutableStateFlow("Not Recorded")

    val heartRate = MutableStateFlow("--")
    val hrStatus = MutableStateFlow("Not Recorded")

    val bloodSugar = MutableStateFlow("--")
    val sugarStatus = MutableStateFlow("Not Recorded")

    val temperature = MutableStateFlow("--")
    val tempStatus = MutableStateFlow("Not Recorded")

    // Stats
    val medsTakenCount = MutableStateFlow(0)
    val totalMedsToday = MutableStateFlow(0)
    val upcomingApptsCount = MutableStateFlow(0)
    val unreadNotificationsCount = MutableStateFlow(0)

    private var userJob: kotlinx.coroutines.Job? = null

    init {
        val dateFormat = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
        _currentDateFormatted.value = dateFormat.format(Date())
        observeUserAndLoadData()
    }

    private fun observeUserAndLoadData() {
        viewModelScope.launch {
            homeController.currentUserProfile.collectLatest { user ->
                val uid = user?.id ?: homeController.currentUserId
                if (uid == null) {
                    userJob?.cancel()
                    _medications.value = emptyList()
                    _appointments.value = emptyList()
                    _records.value = emptyList()
                    _takenDoseIds.value = emptySet()
                    updateDoseCounts(emptyList(), emptySet())
                } else {
                    loadUserDataFor(uid)
                }
            }
        }
    }

    private fun loadUserDataFor(uid: String) {
        userJob?.cancel()
        userJob = viewModelScope.launch {
            homeController.initializeSeedData(uid)
            homeController.syncUserData(uid)
            homeController.loadUserProfile(uid)

            launch {
                homeController.observeMedicationUpdates(uid)
                    .catch { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        android.util.Log.e("HomeVM", "Live medication sync stopped for $uid", error)
                    }
                    .collectLatest { }
            }
            launch {
                homeController.observeAppointmentUpdates(uid)
                    .catch { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        android.util.Log.e("HomeVM", "Live appointment sync stopped for $uid", error)
                    }
                    .collectLatest { }
            }
            launch {
                homeController.observeRecordUpdates(uid)
                    .catch { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        android.util.Log.e("HomeVM", "Live health-record sync stopped for $uid", error)
                    }
                    .collectLatest { }
            }

            launch {
                homeController.getMedications(uid).collectLatest { list ->
                    _medications.value = list
                    updateDoseCounts(list, _takenDoseIds.value)
                    medicationDoseRepository.observeTakenDoseIds(
                        uid,
                        MedicationDoseRepository.todayDoseDate(
                            timeZoneId = list.firstOrNull()?.timeZoneId
                                ?: java.util.TimeZone.getDefault().id
                        )
                    )
                        .catch { error ->
                            if (error is kotlinx.coroutines.CancellationException) throw error
                            android.util.Log.e("HomeVM", "Live dose sync stopped for $uid", error)
                            _doseError.value =
                                "Dose status could not be refreshed. Check your connection and permissions."
                        }
                        .collectLatest {
                            _takenDoseIds.value = it
                            updateDoseCounts(list, it)
                        }
                }
            }

            launch {
                homeController.getAppointments(uid).collectLatest { list ->
                    _appointments.value = list
                    upcomingApptsCount.value = list.count { it.status == "UPCOMING" }
                }
            }

            launch {
                notificationController.getUnreadCount(uid).collectLatest { count ->
                    unreadNotificationsCount.value = count
                }
            }

            launch {
                homeController.getRecords(uid).collectLatest { list ->
                    _records.value = list
                    val bp = list.filter { it.title.contains("Blood Pressure", ignoreCase = true) }.maxByOrNull { it.date }
                    if (bp != null) {
                        bloodPressure.value = bp.value
                        bpStatus.value = bp.statusBadge.ifEmpty { "Recorded" }
                    } else {
                        bloodPressure.value = "--"
                        bpStatus.value = "Not Recorded"
                    }

                    val hr = list.filter { it.title.contains("Heart Rate", ignoreCase = true) }.maxByOrNull { it.date }
                    if (hr != null) {
                        heartRate.value = hr.value
                        hrStatus.value = hr.statusBadge.ifEmpty { "Recorded" }
                    } else {
                        heartRate.value = "--"
                        hrStatus.value = "Not Recorded"
                    }

                    val sugar = list.filter { it.title.contains("Blood Sugar", ignoreCase = true) || it.title.contains("Glucose", ignoreCase = true) }.maxByOrNull { it.date }
                    if (sugar != null) {
                        bloodSugar.value = sugar.value
                        sugarStatus.value = sugar.statusBadge.ifEmpty { "Recorded" }
                    } else {
                        bloodSugar.value = "--"
                        sugarStatus.value = "Not Recorded"
                    }

                    val temp = list.filter { it.title.contains("Temperature", ignoreCase = true) }.maxByOrNull { it.date }
                    if (temp != null) {
                        temperature.value = temp.value
                        tempStatus.value = temp.statusBadge.ifEmpty { "Recorded" }
                    } else {
                        temperature.value = "--"
                        tempStatus.value = "Not Recorded"
                    }
                }
            }
        }
    }

    fun toggleMedication(medication: Medication) {
        medication.timesList.firstOrNull()?.let { markDoseTaken(medication, it) }
    }

    fun isDoseTaken(medication: Medication, scheduledTime: String): Boolean =
        MedicationDoseRepository.doseDocumentId(
            medication.id,
            MedicationDoseRepository.todayDoseDate(timeZoneId = medication.timeZoneId),
            scheduledTime
        ) in _takenDoseIds.value

    private fun updateDoseCounts(medications: List<Medication>, takenIds: Set<String>) {
        val doses = medications
            .filter {
                MedicationDoseRepository.isScheduledToday(
                    it.frequency,
                    timeZoneId = it.timeZoneId
                )
            }
            .flatMap { medication ->
                medication.timesList.ifEmpty { listOf("08:00 AM") }.map { time ->
                    MedicationDoseRepository.doseDocumentId(
                        medication.id,
                        MedicationDoseRepository.todayDoseDate(timeZoneId = medication.timeZoneId),
                        time
                    )
                }
            }
        medsTakenCount.value = doses.count { it in takenIds }
        totalMedsToday.value = doses.size
    }

    fun markDoseTaken(medication: Medication, scheduledTime: String) {
        val uid = homeController.currentUserId ?: currentUser.value?.id ?: return
        viewModelScope.launch {
            homeController.markDoseTaken(
                uid,
                medication,
                scheduledTime,
                MedicationDoseRepository.todayDoseDate(timeZoneId = medication.timeZoneId)
            ).onFailure { error ->
                _doseError.value = error.message
                    ?: "Could not record this dose. Check your connection and retry."
                android.util.Log.e("HomeVM", "Failed to record medication dose", error)
            }.onSuccess {
                _doseError.value = null
            }
        }
    }
}
