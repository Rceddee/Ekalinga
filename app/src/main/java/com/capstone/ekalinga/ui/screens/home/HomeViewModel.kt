package com.capstone.ekalinga.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.HomeController
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.data.model.Appointment
import com.capstone.ekalinga.data.model.HealthRecord
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val homeController: HomeController,
    private val notificationController: NotificationController
) : ViewModel() {

    val currentUser: StateFlow<User?> = homeController.currentUserProfile

    private val _currentDateFormatted = MutableStateFlow("")
    val currentDateFormatted: StateFlow<String> = _currentDateFormatted.asStateFlow()

    private val _medications = MutableStateFlow<List<Medication>>(emptyList())
    val medications: StateFlow<List<Medication>> = _medications.asStateFlow()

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
                val uid = user?.id ?: homeController.currentUserId ?: return@collectLatest
                loadUserDataFor(uid)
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
                homeController.getMedications(uid).collectLatest { list ->
                    _medications.value = list
                    val total = list.size
                    val taken = list.count { it.isTakenToday }
                    medsTakenCount.value = taken
                    totalMedsToday.value = total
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
        viewModelScope.launch {
            homeController.toggleMedicationTaken(medication.id, !medication.isTakenToday)
        }
    }
}

