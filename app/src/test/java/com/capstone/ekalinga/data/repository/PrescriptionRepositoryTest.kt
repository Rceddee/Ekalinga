package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.local.dao.PrescriptionDao
import com.capstone.ekalinga.data.model.Prescription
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrescriptionRepositoryTest {

    private val prescriptionDao = mockk<PrescriptionDao>()
    private val firestore = mockk<FirebaseFirestore>()
    private val repository = PrescriptionRepository(prescriptionDao, firestore)

    @Test
    fun `addPrescription keeps local save when Firestore is unavailable`() = runTest {
        configureFirestoreWrite(Tasks.forException<Void>(IllegalStateException("offline")))
        coEvery { prescriptionDao.insertPrescription(any()) } just runs

        val result = repository.addPrescription(
            userId = "user-1",
            doctorName = "Dr Example",
            doctorSpecialty = "General Practitioner",
            clinicName = "Clinic",
            dateFormatted = "Oct 08, 2026",
            medicationsCsv = "Medicine 10 mg"
        )

        assertTrue(result.isSuccess)
        assertFalse(result.getOrThrow().isSynced)
        assertEquals("Medicine 10 mg", result.getOrThrow().medicationsCsv)
        coVerify(exactly = 1) {
            prescriptionDao.insertPrescription(match { !it.isSynced && it.userId == "user-1" })
        }
        coVerify(exactly = 0) {
            prescriptionDao.insertPrescription(match { it.isSynced })
        }
    }

    @Test
    fun `addPrescription reports local storage failure without attempting cloud save`() = runTest {
        coEvery { prescriptionDao.insertPrescription(any()) } throws
            IllegalStateException("database unavailable")

        val result = repository.addPrescription(
            userId = "user-1",
            doctorName = "Dr Example",
            doctorSpecialty = "General Practitioner",
            clinicName = "Clinic",
            dateFormatted = "Oct 08, 2026",
            medicationsCsv = "Medicine 10 mg"
        )

        assertTrue(result.isFailure)
        assertEquals("database unavailable", result.exceptionOrNull()?.message)
        coVerify(exactly = 0) { firestore.collection(any()) }
    }

    @Test
    fun `addPrescription marks prescription synced after Firestore save`() = runTest {
        configureFirestoreWrite(Tasks.forResult<Void>(null))
        coEvery { prescriptionDao.insertPrescription(any()) } just runs

        val result = repository.addPrescription(
            userId = "user-1",
            doctorName = "Dr Example",
            doctorSpecialty = "General Practitioner",
            clinicName = "Clinic",
            dateFormatted = "Oct 08, 2026",
            medicationsCsv = "Medicine 10 mg"
        )

        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isSynced)
        coVerify(exactly = 1) {
            prescriptionDao.insertPrescription(match { !it.isSynced })
        }
        coVerify(exactly = 1) {
            prescriptionDao.insertPrescription(match { it.isSynced })
        }
    }

    private fun configureFirestoreWrite(task: com.google.android.gms.tasks.Task<Void>) {
        val users = mockk<CollectionReference>()
        val user = mockk<DocumentReference>()
        val prescriptions = mockk<CollectionReference>()
        val prescription = mockk<DocumentReference>()
        every { firestore.collection("users") } returns users
        every { users.document("user-1") } returns user
        every { user.collection("prescriptions") } returns prescriptions
        every { prescriptions.document(any()) } returns prescription
        every { prescription.set(any()) } returns task
    }
}
