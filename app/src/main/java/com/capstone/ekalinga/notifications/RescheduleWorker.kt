package com.capstone.ekalinga.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.capstone.ekalinga.data.local.dao.AppointmentDao
import com.capstone.ekalinga.data.local.dao.FamilyDao
import com.capstone.ekalinga.data.local.dao.MedicationDao
import com.capstone.ekalinga.data.repository.AuthRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class RescheduleWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val medicationDao: MedicationDao,
    private val appointmentDao: AppointmentDao,
    private val familyDao: FamilyDao,
    private val authRepository: AuthRepository,
    private val reminderScheduler: ReminderScheduler
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val uid = authRepository.currentUserId ?: return Result.success()
        val signedInUser = authRepository.getUserProfile(uid) ?: return Result.success()

        // 1. Reschedule Medications
        val medicationOwnerId = if (signedInUser.role == "FAMILY") {
            signedInUser.linkedSeniorId.takeIf { it.isNotBlank() }
        } else {
            uid
        }
        val canScheduleMissedDoseChecks = medicationOwnerId != null &&
            (signedInUser.role != "FAMILY" ||
                familyDao.getFamilyMember(medicationOwnerId, uid)?.canAccessPrescriptions == true)
        if (medicationOwnerId != null && canScheduleMissedDoseChecks) {
            val meds = medicationDao.getMedicationsForUser(medicationOwnerId).first()
            meds.filter { it.isNotificationEnabled }.forEach { med ->
                med.timesList.forEach { time ->
                    if (signedInUser.role == "FAMILY") {
                        reminderScheduler.scheduleMissedDoseCheck(medicationOwnerId, med, time, uid)
                    } else {
                        reminderScheduler.scheduleMedicationReminder(
                            medicationId = med.id + time,
                            name = med.name,
                            dosage = med.dosage,
                            timeStr = time,
                            frequency = med.frequency,
                            userId = med.userId,
                            startDate = med.startDate,
                            endDate = med.endDate,
                            timeZoneId = med.timeZoneId
                        )
                    }
                }
            }
        }

        // 2. Reschedule Appointments
        val appointments = appointmentDao.getAppointmentsForUser(uid).first()
        appointments.filter { it.status == "UPCOMING" }.forEach { appt ->
            reminderScheduler.scheduleAppointmentReminder(
                appointmentId = appt.id,
                doctorName = appt.doctorName,
                timestamp = appt.dateTime,
                reminderMinutesBefore = appt.reminderMinutesBefore,
                userId = appt.userId
            )
        }

        return Result.success()
    }
}
