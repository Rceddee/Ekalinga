package com.capstone.ekalinga.ui.screens.appointments

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.AppointmentController
import com.capstone.ekalinga.controller.FamilyController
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
    data class SaveFailure(val message: String) : AppointmentEvent()
}

@HiltViewModel
class AppointmentViewModel @Inject constructor(
    private val appointmentController: AppointmentController,
    private val notificationController: NotificationController,
    private val familyController: FamilyController,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    val currentUser: StateFlow<User?> = appointmentController.currentUserProfile
    val isSeniorTargeted: Boolean =
        !savedStateHandle.get<String>("targetUserId").isNullOrBlank()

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

    private val _reminderMinutesBefore = MutableStateFlow(30)
    val reminderMinutesBefore: StateFlow<Int> = _reminderMinutesBefore.asStateFlow()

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
                val uid = user?.id ?: appointmentController.currentUserId
                if (uid != null) loadAppointmentsFor(uid) else {
                    appointmentJob?.cancel()
                    _appointments.value = emptyList()
                }
                
                // Observe unread notifications
                if (uid != null) {
                    launch {
                        notificationController.getUnreadCount(uid).collectLatest { count ->
                            _unreadNotificationsCount.value = count
                        }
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
    fun onReminderMinutesBeforeChanged(value: Int) { _reminderMinutesBefore.value = value }

    fun addAppointment() {
        val targetUserId = savedStateHandle.get<String>("targetUserId")?.takeIf(String::isNotBlank)
        val currentUserId = appointmentController.currentUserId ?: currentUser.value?.id
        val uid = targetUserId ?: currentUserId
        val doctor = _doctorName.value.trim()
        if (uid.isNullOrBlank()) {
            viewModelScope.launch {
                _appointmentEvents.emit(AppointmentEvent.SaveFailure("Sign in again before scheduling an appointment."))
            }
            return
        }
        if (doctor.isEmpty()) {
            viewModelScope.launch {
                _appointmentEvents.emit(AppointmentEvent.SaveFailure("Enter the doctor's name."))
            }
            return
        }

        val timestamp = appointmentController.parseDateInput(_dateInput.value.trim())
        if (timestamp == null) {
            viewModelScope.launch {
                _appointmentEvents.emit(AppointmentEvent.SaveFailure("Enter a valid date and time."))
            }
            return
        }
        if (timestamp <= System.currentTimeMillis()) {
            viewModelScope.launch {
                _appointmentEvents.emit(AppointmentEvent.SaveFailure("Choose a future date and time."))
            }
            return
        }
        val reminderTime = timestamp - _reminderMinutesBefore.value * 60_000L
        if (_reminderMinutesBefore.value > 0 && reminderTime <= System.currentTimeMillis()) {
            viewModelScope.launch {
                _appointmentEvents.emit(
                    AppointmentEvent.SaveFailure("The selected reminder time has passed. Choose a shorter reminder or a later appointment.")
                )
            }
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                appointmentController.addAppointment(
                    userId = uid,
                    doctorName = doctor,
                    specialization = _specialization.value.trim(),
                    clinicLocation = _clinicLocation.value.trim(),
                    dateTime = timestamp,
                    notes = _notes.value.trim(),
                    reminderMinutesBefore = _reminderMinutesBefore.value
                ).onSuccess {
                    if (targetUserId != null) {
                        familyController.logFamilyActivity(
                            seniorId = targetUserId,
                            activityType = "APPOINTMENT_ADDED",
                            itemName = doctor
                        ).onFailure {
                            Log.e("AppointmentVM", "Appointment saved, but Family activity could not be logged", it)
                        }
                    }
                    _doctorName.value = ""
                    _specialization.value = ""
                    _clinicLocation.value = ""
                    _notes.value = ""
                    _dateInput.value = ""
                    _reminderMinutesBefore.value = 30
                    _appointmentEvents.emit(AppointmentEvent.AddedSuccess)
                }.onFailure { error ->
                    _appointmentEvents.emit(
                        AppointmentEvent.SaveFailure(error.message ?: "Appointment could not be saved.")
                    )
                }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                Log.e("AppointmentVM", "Failed to save appointment", error)
                _appointmentEvents.emit(
                    AppointmentEvent.SaveFailure(error.message ?: "Appointment could not be saved.")
                )
            } finally {
                _isLoading.value = false
            }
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
        val uid = appointmentController.currentUserId ?: currentUser.value?.id ?: return
        viewModelScope.launch {
            appointmentController.deleteAppointment(uid, id)
        }
    }
}
