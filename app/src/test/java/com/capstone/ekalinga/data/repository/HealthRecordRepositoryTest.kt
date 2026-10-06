package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.local.dao.HealthRecordDao
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthRecordRepositoryTest {

    @Test
    fun `syncRecords reports remote read errors instead of success`() = runTest {
        val dao = mockk<HealthRecordDao>()
        val firestore = mockk<FirebaseFirestore>()
        val users = mockk<CollectionReference>()
        val user = mockk<DocumentReference>()
        val records = mockk<CollectionReference>()
        coEvery { dao.getUnsyncedRecordsForUser("user-1") } returns emptyList()
        every { firestore.collection("users") } returns users
        every { users.document("user-1") } returns user
        every { user.collection("healthRecords") } returns records
        every { records.get() } returns Tasks.forException<QuerySnapshot>(
            IllegalStateException("network unavailable")
        )

        val result = HealthRecordRepository(dao, firestore).syncRecords("user-1")

        assertTrue(result.isFailure)
    }
}
