package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.Appointment
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AppointmentRepository
import com.capstone.ekalinga.data.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppointmentController @Inject constructor(
    private val appointmentRepository: AppointmentRepository,
    private val authRepository: AuthRepository,
) {
    val currentUserId: String?
        get() = authRepository.currentUserId

    val currentUserProfile: StateFlow<User?>
        get() = authRepository.currentUserProfile

    fun getAppointments(userId: String): Flow<List<Appointment>> {
        return appointmentRepository.getAppointments(userId)
    }

    fun parseDateInput(dateInput: String): Long? {
        return try {
            val format = SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.getDefault()).apply {
                isLenient = false
            }
            val position = ParsePosition(0)
            val parsed = format.parse(dateInput, position)
            parsed?.takeIf { position.index == dateInput.length }?.time
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    suspend fun addAppointment(
        userId: String,
        doctorName: String,
        specialization: String,
        clinicLocation: String,
        dateTime: Long,
        notes: String,
        reminderMinutesBefore: Int = 30,
        status: String = "UPCOMING"
    ): Result<Appointment> {
        if (userId.isBlank() || doctorName.isBlank()) {
            return Result.failure(IllegalArgumentException("A signed-in user and doctor name are required"))
        }
        return appointmentRepository.addAppointment(
            userId = userId,
            doctorName = doctorName.trim(),
            specialization = specialization.ifBlank { "General Practitioner" },
            clinicLocation = clinicLocation.ifBlank { "City Medical Center" },
            dateTime = dateTime,
            notes = notes.trim(),
            reminderMinutesBefore = reminderMinutesBefore,
            status = status
        )
    }

    suspend fun updateAppointmentStatus(appointmentId: String, status: String): Result<Unit> {
        return appointmentRepository.updateAppointmentStatus(appointmentId, status)
    }

    suspend fun deleteAppointment(userId: String, appointmentId: String): Result<Unit> {
        return appointmentRepository.deleteAppointment(userId, appointmentId)
    }
}
