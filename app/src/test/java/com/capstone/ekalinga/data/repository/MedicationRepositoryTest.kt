package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.local.dao.MedicationDao
import com.capstone.ekalinga.data.model.Medication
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicationRepositoryTest {

    private val medicationDao = mockk<MedicationDao>()
    private val firestore = mockk<FirebaseFirestore>()
    private val reminderScheduler = mockk<ReminderScheduler>(relaxed = true)
    private val repository = MedicationRepository(medicationDao, firestore, reminderScheduler)

    @Test
    fun `updateMedication cancels removed reminder and syncs edited medication`() = runTest {
        val existing = Medication(
            id = "med-1",
            userId = "user-1",
            name = "Old name",
            dosage = "10 mg",
            timesCsv = "08:00 AM,08:00 PM"
        )
        val edited = existing.copy(
            name = "Updated name",
            timesCsv = "09:00 AM",
            rxCui = "12345"
        )
        val medicationReference = configureFirestoreWrite(Tasks.forResult<Void>(null))
        coEvery { medicationDao.getMedicationById(existing.id) } returns existing
        coEvery { medicationDao.updateMedication(any()) } just runs

        val result = repository.updateMedication(edited)

        assertTrue(result.isSuccess)
        verify { reminderScheduler.cancelReminder(existing.id + "08:00 AM") }
        verify { reminderScheduler.cancelReminder(existing.id + "08:00 PM") }
        verify {
            reminderScheduler.scheduleMedicationReminder(
                medicationId = existing.id + "09:00 AM",
                name = "Updated name",
                dosage = "10 mg",
                timeStr = "09:00 AM",
                frequency = edited.frequency
            )
        }
        coVerify { medicationDao.updateMedication(match { !it.isSynced && it.rxCui == "12345" }) }
        coVerify { medicationDao.updateMedication(match { it.isSynced && it.name == "Updated name" }) }
        verify { medicationReference.set(match { (it as Medication).rxCui == "12345" }) }
    }

    @Test
    fun `updateMedication reports sync failure and retains unsynced local edit`() = runTest {
        val existing = Medication(id = "med-2", userId = "user-1", timesCsv = "08:00 AM")
        val edited = existing.copy(name = "Updated offline")
        configureFirestoreWrite(Tasks.forException<Void>(IllegalStateException("offline")))
        coEvery { medicationDao.getMedicationById(existing.id) } returns existing
        coEvery { medicationDao.updateMedication(any()) } just runs

        val result = repository.updateMedication(edited)

        assertTrue(result.isFailure)
        assertFalse(result.isSuccess)
        coVerify { medicationDao.updateMedication(match { !it.isSynced && it.name == "Updated offline" }) }
        coVerify(exactly = 0) { medicationDao.updateMedication(match { it.isSynced }) }
    }

    private fun configureFirestoreWrite(task: com.google.android.gms.tasks.Task<Void>): DocumentReference {
        val users = mockk<CollectionReference>()
        val user = mockk<DocumentReference>()
        val medications = mockk<CollectionReference>()
        val medication = mockk<DocumentReference>()
        every { firestore.collection("users") } returns users
        every { users.document("user-1") } returns user
        every { user.collection("medications") } returns medications
        every { medications.document(any()) } returns medication
        every { medication.set(any()) } returns task
        return medication
    }
}
