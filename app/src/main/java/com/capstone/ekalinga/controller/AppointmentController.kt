package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.Appointment
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AppointmentRepository
import com.capstone.ekalinga.data.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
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

    fun parseDateInput(dateInput: String): Long {
        return try {
            val format = SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.getDefault())
            format.parse(dateInput)?.time ?: System.currentTimeMillis()
        } catch (e: Exception) {
            System.currentTimeMillis()
        }
    }

    suspend fun addAppointment(
        userId: String,
        doctorName: String,
        specialization: String,
        clinicLocation: String,
        dateTime: Long,
        notes: String,
        status: String = "UPCOMING"
    ): Result<Appointment> {
        if (doctorName.isBlank()) {
            return Result.failure(IllegalArgumentException("Doctor name is required"))
        }
        return appointmentRepository.addAppointment(
            userId = userId,
            doctorName = doctorName.trim(),
            specialization = specialization.ifBlank { "General Practitioner" },
            clinicLocation = clinicLocation.ifBlank { "City Medical Center" },
            dateTime = dateTime,
            notes = notes.trim(),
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
