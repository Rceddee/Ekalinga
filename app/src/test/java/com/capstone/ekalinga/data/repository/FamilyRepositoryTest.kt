package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.local.dao.FamilyDao
import com.capstone.ekalinga.data.model.FamilyMember
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyRepositoryTest {

    @Test
    fun `addFamilyMember returns failure and does not cache unsynced access when remote write fails`() = runTest {
        val dao = mockk<FamilyDao>(relaxed = true)
        val firestore = mockk<FirebaseFirestore>()
        val (memberDocument, _) = configureMemberDocument(firestore, "senior-1", "caregiver-1")
        every { memberDocument.set(any()) } returns Tasks.forException(
            IllegalStateException("network unavailable")
        )

        val result = FamilyRepository(dao, firestore).addFamilyMember(
            FamilyMember(id = "caregiver-1", seniorUserId = "senior-1")
        )

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { dao.insertFamilyMember(any()) }
    }

    @Test
    fun `deleteFamilyMember preserves local access when remote revoke fails`() = runTest {
        val dao = mockk<FamilyDao>(relaxed = true)
        val firestore = mockk<FirebaseFirestore>()
        val (memberDocument, _) = configureMemberDocument(firestore, "senior-1", "caregiver-1")
        every { memberDocument.delete() } returns Tasks.forException(
            IllegalStateException("network unavailable")
        )

        val result = FamilyRepository(dao, firestore)
            .deleteFamilyMember("caregiver-1", "senior-1")

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { dao.deleteFamilyMember("caregiver-1", "senior-1") }
    }

    @Test
    fun `syncFamilyMembers removes stale local links when remote collection is empty`() = runTest {
        val dao = mockk<FamilyDao>(relaxed = true)
        val firestore = mockk<FirebaseFirestore>()
        val (_, collection) = configureMemberDocument(firestore, "senior-1", "caregiver-1")
        val snapshot = mockk<QuerySnapshot>()
        every { collection.get() } returns Tasks.forResult(snapshot)
        every { snapshot.toObjects(FamilyMember::class.java) } returns emptyList()

        val result = FamilyRepository(dao, firestore).syncFamilyMembers("senior-1")

        assertTrue(result.isSuccess)
        coVerify { dao.replaceFamilyMembersForSenior("senior-1", emptyList()) }
    }

    private fun configureMemberDocument(
        firestore: FirebaseFirestore,
        seniorId: String,
        caregiverId: String
    ): Pair<DocumentReference, CollectionReference> {
        val users = mockk<CollectionReference>()
        val senior = mockk<DocumentReference>()
        val members = mockk<CollectionReference>()
        val member = mockk<DocumentReference>()
        every { firestore.collection("users") } returns users
        every { users.document(seniorId) } returns senior
        every { senior.collection("familyMembers") } returns members
        every { members.document(caregiverId) } returns member
        return member to members
    }
}
