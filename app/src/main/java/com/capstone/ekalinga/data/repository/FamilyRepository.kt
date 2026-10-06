package com.capstone.ekalinga.data.repository

import android.util.Log
import com.capstone.ekalinga.data.local.dao.FamilyDao
import com.capstone.ekalinga.data.model.FamilyMember
import com.capstone.ekalinga.data.model.FamilyNotification
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FamilyRepository @Inject constructor(
    private val familyDao: FamilyDao,
    private val firestore: FirebaseFirestore
) {
    fun getFamilyMembers(seniorId: String): Flow<List<FamilyMember>> {
        return familyDao.getFamilyMembers(seniorId)
    }

    suspend fun getFamilyMember(seniorId: String, memberId: String): FamilyMember? =
        familyDao.getFamilyMember(seniorId, memberId)

    fun getFamilyNotifications(seniorId: String): Flow<List<FamilyNotification>> {
        return familyDao.getFamilyNotifications(seniorId)
    }

    suspend fun addFamilyMember(member: FamilyMember): Result<FamilyMember> {
        val finalMember = if (member.id.isEmpty()) member.copy(id = UUID.randomUUID().toString()) else member
        return try {
            firestore.collection("users")
                .document(finalMember.seniorUserId)
                .collection("familyMembers")
                .document(finalMember.id)
                .set(finalMember)
                .await()
            familyDao.insertFamilyMember(finalMember)
            Result.success(finalMember)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("FamilyRepo", "Error adding family member to Firestore: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun updateFamilyMember(member: FamilyMember): Result<Unit> {
        return try {
            firestore.collection("users")
                .document(member.seniorUserId)
                .collection("familyMembers")
                .document(member.id)
                .set(member)
                .await()
            familyDao.updateFamilyMember(member)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("FamilyRepo", "Error updating family member ${member.id}", e)
            Result.failure(e)
        }
    }

    suspend fun deleteFamilyMember(id: String, seniorId: String): Result<Unit> {
        return try {
            firestore.collection("users")
                .document(seniorId)
                .collection("familyMembers")
                .document(id)
                .delete()
                .await()
            familyDao.deleteFamilyMember(id, seniorId)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("FamilyRepo", "Error removing family member $id from senior $seniorId", e)
            Result.failure(e)
        }
    }

    suspend fun syncFamilyMembers(seniorId: String): Result<Unit> {
        return try {
            val snapshot = firestore.collection("users")
                .document(seniorId)
                .collection("familyMembers")
                .get()
                .await()
            val list = snapshot.toObjects(FamilyMember::class.java)
            familyDao.replaceFamilyMembersForSenior(seniorId, list)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun addNotification(notification: FamilyNotification): Result<Unit> {
        val finalNotif = if (notification.id.isEmpty()) notification.copy(id = UUID.randomUUID().toString()) else notification
        familyDao.insertNotification(finalNotif)
        return Result.success(Unit)
    }
}
