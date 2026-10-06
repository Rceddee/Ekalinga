package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.local.dao.AppointmentDao
import com.capstone.ekalinga.data.model.Appointment
import com.capstone.ekalinga.notifications.ReminderScheduler
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class AppointmentRepositoryTest {

    private val appointmentDao = mockk<AppointmentDao>()
    private val firestore = mockk<FirebaseFirestore>()
    private val reminderScheduler = mockk<ReminderScheduler>(relaxed = true)
    private val repository = AppointmentRepository(appointmentDao, firestore, reminderScheduler)

    @Test
    fun `updateAppointmentStatus syncs status and cancels reminder`() = runTest {
        val appointment = Appointment(
            id = "appt-1",
            userId = "user-1",
            status = "UPCOMING"
        )
        val appointmentDocument = configureFirestoreWrite()
        coEvery { appointmentDao.getAppointmentById(appointment.id) } returns appointment
        coEvery { appointmentDao.insertAppointment(any()) } just runs

        val result = repository.updateAppointmentStatus(appointment.id, "DONE")

        assertTrue(result.isSuccess)
        verify { reminderScheduler.cancelReminder(appointment.id) }
        coVerify { appointmentDao.insertAppointment(match { it.status == "DONE" && !it.isSynced }) }
        coVerify { appointmentDao.insertAppointment(match { it.status == "DONE" && it.isSynced }) }
        verify {
            appointmentDocument.set(match {
                (it as Appointment).status == "DONE" && it.isSynced
            })
        }
    }

    private fun configureFirestoreWrite(): DocumentReference {
        val users = mockk<CollectionReference>()
        val user = mockk<DocumentReference>()
        val appointments = mockk<CollectionReference>()
        val appointment = mockk<DocumentReference>()
        every { firestore.collection("users") } returns users
        every { users.document("user-1") } returns user
        every { user.collection("appointments") } returns appointments
        every { appointments.document("appt-1") } returns appointment
        every { appointment.set(any()) } returns Tasks.forResult<Void>(null)
        return appointment
    }
}
