package com.capstone.ekalinga.data.repository

import android.util.Log
import com.capstone.ekalinga.data.local.dao.AppointmentDao
import com.capstone.ekalinga.data.model.Appointment
import com.capstone.ekalinga.notifications.ReminderScheduler
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppointmentRepository @Inject constructor(
    private val appointmentDao: AppointmentDao,
    private val firestore: FirebaseFirestore,
    private val reminderScheduler: ReminderScheduler
) {
    fun getAppointments(userId: String): Flow<List<Appointment>> {
        return appointmentDao.getAppointmentsForUser(userId)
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
        val date = Date(dateTime)
        val dayFormat = SimpleDateFormat("dd", Locale.getDefault())
        val monthFormat = SimpleDateFormat("MMM", Locale.getDefault())
        val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val fullFormat = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())

        val appointment = Appointment(
            id = UUID.randomUUID().toString(),
            userId = userId,
            title = doctorName,
            doctorName = doctorName,
            specialization = specialization,
            clinicLocation = clinicLocation,
            dayOfMonth = dayFormat.format(date),
            monthName = monthFormat.format(date).uppercase(Locale.getDefault()),
            timeFormatted = timeFormat.format(date),
            fullDateFormatted = fullFormat.format(date),
            dateTime = dateTime,
            location = clinicLocation,
            status = status,
            notes = notes,
            isSynced = false
        )

        // Save locally
        appointmentDao.insertAppointment(appointment)

        // Schedule reminder
        reminderScheduler.scheduleAppointmentReminder(
            appointmentId = appointment.id,
            doctorName = appointment.doctorName,
            timestamp = appointment.dateTime
        )

        // Sync with Firestore
        return try {
            firestore.collection("users")
                .document(userId)
                .collection("appointments")
                .document(appointment.id)
                .set(appointment.copy(isSynced = true))
                .await()

            val syncedAppointment = appointment.copy(isSynced = true)
            appointmentDao.insertAppointment(syncedAppointment)
            Result.success(syncedAppointment)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("AppointmentRepo", "Firestore Sync Failed for user $userId: ${e.message}", e)
            Result.success(appointment)
        }
    }

    suspend fun updateAppointmentStatus(appointmentId: String, status: String): Result<Unit> {
        val appt = appointmentDao.getAppointmentById(appointmentId)
            ?: return Result.failure(IllegalArgumentException("Appointment not found"))
        val updated = appt.copy(status = status, isSynced = false)
        appointmentDao.insertAppointment(updated)

        if (status == "DONE" || status == "CANCELLED") {
            reminderScheduler.cancelReminder(appointmentId)
        }

        return try {
            firestore.collection("users")
                .document(updated.userId)
                .collection("appointments")
                .document(updated.id)
                .set(updated.copy(isSynced = true))
                .await()
            appointmentDao.insertAppointment(updated.copy(isSynced = true))
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("AppointmentRepo", "Status sync failed for appointment $appointmentId", e)
            Result.failure(e)
        }
    }

    suspend fun deleteAppointment(userId: String, appointmentId: String): Result<Unit> {
        return try {
            firestore.collection("users")
                .document(userId)
                .collection("appointments")
                .document(appointmentId)
                .delete()
                .await()
            appointmentDao.deleteAppointmentById(appointmentId)
            reminderScheduler.cancelReminder(appointmentId)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("AppointmentRepo", "Failed to delete appointment $appointmentId for user $userId", e)
            Result.failure(e)
        }
    }

    suspend fun syncAppointments(userId: String): Result<Unit> {
        return try {
            appointmentDao.getUnsyncedAppointmentsForUser(userId).forEach { appointment ->
                firestore.collection("users")
                    .document(userId)
                    .collection("appointments")
                    .document(appointment.id)
                    .set(appointment.copy(isSynced = true))
                    .await()
                appointmentDao.insertAppointment(appointment.copy(isSynced = true))
            }

            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("appointments")
                .get()
                .await()
            val list = snapshot.toObjects(Appointment::class.java)
            if (list.isNotEmpty()) {
                list.forEach { appointment ->
                    appointmentDao.insertAppointment(appointment.copy(isSynced = true))
                    if (appointment.status == "UPCOMING") {
                        reminderScheduler.scheduleAppointmentReminder(
                            appointmentId = appointment.id,
                            doctorName = appointment.doctorName,
                            timestamp = appointment.dateTime
                        )
                    } else {
                        reminderScheduler.cancelReminder(appointment.id)
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(e)
        }
    }
}
