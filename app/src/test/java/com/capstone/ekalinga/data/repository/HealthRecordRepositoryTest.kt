package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.local.dao.HealthRecordDao
import com.capstone.ekalinga.data.model.HealthRecord
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.Runs
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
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

    @Test
    fun `metadata update preserves file URL and uploader`() = runTest {
        val dao = mockk<HealthRecordDao>()
        val firestore = mockk<FirebaseFirestore>()
        val users = mockk<CollectionReference>()
        val user = mockk<DocumentReference>()
        val records = mockk<CollectionReference>()
        val recordDocument = mockk<DocumentReference>()
        val original = HealthRecord(
            id = "record-1",
            userId = "user-1",
            title = "Old title",
            documentUri = "https://example.test/record.pdf",
            fileType = "pdf",
            uploadedBy = "uploader-1",
            isSynced = true
        )
        val edited = original.copy(
            title = "Updated title",
            notes = "Updated note",
            date = 1_800_000_000_000L,
            dateFormatted = "Jan 15, 2027"
        )
        val updateFields = io.mockk.slot<Map<String, Any>>()

        every { firestore.collection("users") } returns users
        every { users.document("user-1") } returns user
        every { user.collection("healthRecords") } returns records
        every { records.document("record-1") } returns recordDocument
        every { recordDocument.update(capture(updateFields)) } returns Tasks.forResult(null)
        coEvery { dao.getRecordById("record-1") } returns original
        coEvery { dao.insertRecord(any()) } just Runs

        val result = HealthRecordRepository(dao, firestore)
            .updateRecordMetadata("user-1", edited)

        assertTrue(result.isSuccess)
        assertEquals("https://example.test/record.pdf", result.getOrThrow().documentUri)
        assertEquals("uploader-1", result.getOrThrow().uploadedBy)
        assertEquals(
            setOf("title", "type", "date", "dateFormatted", "categoryTag", "notes"),
            updateFields.captured.keys
        )
        assertEquals("Updated title", result.getOrThrow().title)
        assertEquals("Updated note", result.getOrThrow().notes)
        coVerify(exactly = 1) { dao.insertRecord(any()) }
    }
}
