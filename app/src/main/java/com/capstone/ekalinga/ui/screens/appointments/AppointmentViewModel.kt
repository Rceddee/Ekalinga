package com.capstone.ekalinga.ui.screens.appointments

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.AppointmentController
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.data.model.Appointment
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

sealed class AppointmentEvent {
    object AddedSuccess : AppointmentEvent()
}

@HiltViewModel
class AppointmentViewModel @Inject constructor(
    private val appointmentController: AppointmentController,
    private val notificationController: NotificationController
) : ViewModel() {

    val currentUser: StateFlow<User?> = appointmentController.currentUserProfile

    private val _appointments = MutableStateFlow<List<Appointment>>(emptyList())
    val appointments: StateFlow<List<Appointment>> = _appointments.asStateFlow()

    val upcomingAppointments: List<Appointment>
        get() = _appointments.value.filter { it.status == "UPCOMING" }

    val pastAppointments: List<Appointment>
        get() = _appointments.value.filter { it.status == "DONE" || it.status == "CANCELLED" }

    // Form inputs
    private val _doctorName = MutableStateFlow("")
    val doctorName: StateFlow<String> = _doctorName.asStateFlow()

    private val _specialization = MutableStateFlow("")
    val specialization: StateFlow<String> = _specialization.asStateFlow()

    private val _clinicLocation = MutableStateFlow("")
    val clinicLocation: StateFlow<String> = _clinicLocation.asStateFlow()

    private val _notes = MutableStateFlow("")
    val notes: StateFlow<String> = _notes.asStateFlow()

    private val _dateInput = MutableStateFlow("")
    val dateInput: StateFlow<String> = _dateInput.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _unreadNotificationsCount = MutableStateFlow(0)
    val unreadNotificationsCount: StateFlow<Int> = _unreadNotificationsCount.asStateFlow()

    private val _appointmentEvents = MutableSharedFlow<AppointmentEvent>()
    val appointmentEvents: SharedFlow<AppointmentEvent> = _appointmentEvents.asSharedFlow()

    private var appointmentJob: kotlinx.coroutines.Job? = null

    init {
        observeUserAndLoadAppointments()
    }

    private fun observeUserAndLoadAppointments() {
        viewModelScope.launch {
            appointmentController.currentUserProfile.collectLatest { user ->
                val uid = user?.id ?: appointmentController.currentUserId ?: "senior_user"
                loadAppointmentsFor(uid)
                
                // Observe unread notifications
                launch {
                    notificationController.getUnreadCount(uid).collectLatest { count ->
                        _unreadNotificationsCount.value = count
                    }
                }
            }
        }
    }

    private fun loadAppointmentsFor(uid: String) {
        appointmentJob?.cancel()
        appointmentJob = viewModelScope.launch {
            // Background sync (if controller had a sync method, adding logging here for consistency)
            Log.d("AppointmentVM", "Observing appointments for $uid")
            
            appointmentController.getAppointments(uid).collectLatest { list ->
                Log.d("AppointmentVM", "Loaded ${list.size} appointments from Room")
                _appointments.value = list
                _isLoading.value = false
            }
        }
    }

    fun onDoctorNameChanged(value: String) { _doctorName.value = value }
    fun onSpecializationChanged(value: String) { _specialization.value = value }
    fun onClinicLocationChanged(value: String) { _clinicLocation.value = value }
    fun onNotesChanged(value: String) { _notes.value = value }
    fun onDateInputChanged(value: String) { _dateInput.value = value }

    fun addAppointment() {
        val uid = appointmentController.currentUserId ?: currentUser.value?.id ?: "senior_user"
        val doctor = _doctorName.value.trim()
        if (doctor.isEmpty()) return

        val timestamp = appointmentController.parseDateInput(_dateInput.value.trim())

        viewModelScope.launch {
            _isLoading.value = true
            appointmentController.addAppointment(
                userId = uid,
                doctorName = doctor,
                specialization = _specialization.value.trim(),
                clinicLocation = _clinicLocation.value.trim(),
                dateTime = timestamp,
                notes = _notes.value.trim()
            )
            _isLoading.value = false
            _doctorName.value = ""
            _specialization.value = ""
            _clinicLocation.value = ""
            _notes.value = ""
            _dateInput.value = ""
            _appointmentEvents.emit(AppointmentEvent.AddedSuccess)
        }
    }

    fun completeAppointment(id: String) {
        viewModelScope.launch {
            appointmentController.updateAppointmentStatus(id, "DONE")
        }
    }

    fun cancelAppointment(id: String) {
        viewModelScope.launch {
            appointmentController.updateAppointmentStatus(id, "CANCELLED")
        }
    }

    fun deleteAppointment(id: String) {
        val uid = appointmentController.currentUserId ?: currentUser.value?.id ?: "senior_user"
        viewModelScope.launch {
            appointmentController.deleteAppointment(uid, id)
        }
    }
}
