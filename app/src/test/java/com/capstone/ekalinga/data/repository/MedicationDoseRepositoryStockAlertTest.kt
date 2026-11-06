package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.local.dao.MedicationDao
import com.capstone.ekalinga.data.model.Medication
import com.capstone.ekalinga.data.remote.SOSPushClient
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicationDoseRepositoryStockAlertTest {
    private val firestore = mockk<FirebaseFirestore>()
    private val medicationDao = mockk<MedicationDao>()
    private val firebaseAuth = mockk<FirebaseAuth>()
    private val firebaseUser = mockk<FirebaseUser>()
    private val sosPushClient = mockk<SOSPushClient>(relaxed = true)

    @Test
    fun `marking the final dose notifies linked family`() = runTest {
        val medication = Medication(
            id = "med-1",
            userId = "senior-1",
            name = "Medication",
            quantityRemaining = 1
        )
        configureTransaction(
            medication = medication,
            alreadyTaken = false,
            remoteQuantity = 1
        )
        coEvery { medicationDao.getMedicationById(medication.id) } returns medication
        coEvery { medicationDao.updateMedication(any()) } just runs
        coEvery { sosPushClient.dispatchMedicationOutOfStockAlert(medication.id) } returns 1

        val result = MedicationDoseRepository(
            firestore,
            medicationDao,
            firebaseAuth,
            sosPushClient
        ).markDoseTaken("senior-1", medication, "08:00 AM", "2026-11-07")

        assertTrue(result.isSuccess)
        coVerify {
            sosPushClient.dispatchMedicationOutOfStockAlert(medication.id)
        }
        coVerify {
            medicationDao.updateMedication(match { it.quantityRemaining == 0 })
        }
    }

    @Test
    fun `replaying an already taken dose does not send another stock alert`() = runTest {
        val medication = Medication(id = "med-1", userId = "senior-1", quantityRemaining = 1)
        configureTransaction(medication, alreadyTaken = true, remoteQuantity = 1)
        coEvery { medicationDao.getMedicationById(any()) } returns null

        val result = MedicationDoseRepository(
            firestore,
            medicationDao,
            firebaseAuth,
            sosPushClient
        ).markDoseTaken("senior-1", medication, "08:00 AM", "2026-11-07")

        assertTrue(result.isSuccess)
        coVerify(exactly = 0) {
            sosPushClient.dispatchMedicationOutOfStockAlert(any())
        }
    }

    private fun configureTransaction(
        medication: Medication,
        alreadyTaken: Boolean,
        remoteQuantity: Long
    ) {
        val users = mockk<CollectionReference>()
        val user = mockk<DocumentReference>()
        val doses = mockk<CollectionReference>()
        val dose = mockk<DocumentReference>()
        val medications = mockk<CollectionReference>()
        val remoteMedicationReference = mockk<DocumentReference>()
        val existingDose = mockk<DocumentSnapshot>()
        val remoteMedication = mockk<DocumentSnapshot>()
        every { firebaseAuth.currentUser } returns firebaseUser
        every { firebaseUser.uid } returns medication.userId
        every { firestore.collection("users") } returns users
        every { users.document(medication.userId) } returns user
        every { user.collection("medicationDoseLogs") } returns doses
        every { doses.document(any()) } returns dose
        every { user.collection("medications") } returns medications
        every { medications.document(medication.id) } returns remoteMedicationReference
        every { existingDose.exists() } returns alreadyTaken
        every { remoteMedication.exists() } returns true
        every { remoteMedication.getLong("quantityRemaining") } returns remoteQuantity
        every { firestore.runTransaction(any<Transaction.Function<Unit>>()) } answers {
            val transaction = mockk<Transaction>()
            every { transaction.get(dose) } returns existingDose
            every { transaction.get(remoteMedicationReference) } returns remoteMedication
            every { transaction.set(dose, any<Map<String, Any>>()) } returns transaction
            every {
                transaction.update(remoteMedicationReference, any<Map<String, Any>>())
            } returns transaction
            Tasks.forResult(firstArg<Transaction.Function<Unit>>().apply(transaction))
        }
    }
}
