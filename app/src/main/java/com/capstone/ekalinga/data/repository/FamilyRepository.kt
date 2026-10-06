package com.capstone.ekalinga.data.repository

import android.util.Log
import com.capstone.ekalinga.data.local.dao.FamilyDao
import com.capstone.ekalinga.data.model.FamilyMember
import com.capstone.ekalinga.data.model.FamilyNotification
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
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

    fun observeFamilyMember(seniorId: String, memberId: String): Flow<FamilyMember?> = callbackFlow {
        val registration = firestore.collection("users")
            .document(seniorId)
            .collection("familyMembers")
            .document(memberId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("FamilyRepo", "Failed to observe family access for $memberId", error)
                    close(error)
                } else {
                    trySend(snapshot?.toObject(FamilyMember::class.java))
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun cacheFamilyMember(member: FamilyMember) {
        familyDao.insertFamilyMember(member)
    }

    suspend fun removeFamilyMemberLocally(id: String, seniorId: String) {
        familyDao.deleteFamilyMember(id, seniorId)
    }

    fun getFamilyNotifications(seniorId: String): Flow<List<FamilyNotification>> {
        return familyDao.getFamilyNotifications(seniorId)
    }

    fun observeFamilyNotificationUpdates(seniorId: String): Flow<Unit> =
        observeUserCollectionSnapshots(firestore, seniorId, FAMILY_ACTIVITY).map { snapshot ->
            val notifications = snapshot.documents.mapNotNull { document ->
                val timestamp = when (val value = document.get("timestamp")) {
                    is Timestamp -> value.toDate().time
                    is Number -> value.toLong()
                    else -> null
                } ?: return@mapNotNull null
                FamilyNotification(
                    id = document.id,
                    seniorUserId = seniorId,
                    message = document.getString("message").orEmpty(),
                    timeAgo = formatTimeAgo(timestamp),
                    timestamp = timestamp,
                    iconType = document.getString("iconType") ?: "VIEW"
                )
            }.sortedByDescending { it.timestamp }

            if (snapshot.metadata.isFromCache) {
                if (notifications.isNotEmpty()) {
                    familyDao.insertNotifications(notifications)
                }
            } else {
                familyDao.replaceFamilyNotificationsForSenior(seniorId, notifications)
            }
            Unit
        }

    suspend fun updateFamilyMember(member: FamilyMember): Result<Unit> {
        return try {
            firestore.collection("users")
                .document(member.seniorUserId)
                .collection("familyMembers")
                .document(member.id)
                .update(
                    mapOf(
                        "canAccessSOS" to member.canAccessSOS,
                        "canAccessPrescriptions" to member.canAccessPrescriptions,
                        "canAccessMessages" to member.canAccessMessages,
                        "canAccessAppointments" to member.canAccessAppointments
                    )
                )
                .await()
            familyDao.updateFamilyMember(member)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("FamilyRepo", "Error updating family member ${member.id}", e)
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

    suspend fun logFamilyActivity(
        seniorId: String,
        familyUserId: String,
        activityType: String,
        itemName: String = ""
    ): Result<Unit> {
        if (seniorId.isBlank() || familyUserId.isBlank()) {
            return Result.failure(IllegalArgumentException("A linked senior and Family account are required to log activity."))
        }
        if (activityType !in ACTIVITY_TYPES) {
            return Result.failure(IllegalArgumentException("Unsupported Family activity type: $activityType"))
        }
        val activityId = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()
        val message = activityMessage(activityType, itemName)
        val notification = FamilyNotification(
            id = activityId,
            seniorUserId = seniorId,
            message = message,
            timeAgo = "Just now",
            timestamp = timestamp,
            iconType = if (activityType == DASHBOARD_VIEW_TYPE) "VIEW" else "CONFIRM"
        )
        return try {
            firestore.collection(USERS)
                .document(seniorId)
                .collection(FAMILY_ACTIVITY)
                .document(activityId)
                .set(
                    mapOf(
                        "id" to activityId,
                        "seniorUserId" to seniorId,
                        "actorUid" to familyUserId,
                        "activityType" to activityType,
                        "message" to message,
                        "iconType" to notification.iconType,
                        "timestamp" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            familyDao.insertNotification(notification)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("FamilyRepo", "Failed to log Family activity $activityType for $seniorId", e)
            Result.failure(e)
        }
    }

    private fun activityMessage(activityType: String, itemName: String): String {
        val details = itemName.trim().take(MAX_ITEM_NAME_LENGTH)
        return when (activityType) {
            DASHBOARD_VIEW_TYPE -> DASHBOARD_VIEW_MESSAGE
            RECORD_ADDED_TYPE -> details.takeIf(String::isNotBlank)
                ?.let { "Family member added a health record: $it." }
                ?: "Family member added a health record."
            APPOINTMENT_ADDED_TYPE -> details.takeIf(String::isNotBlank)
                ?.let { "Family member added an appointment: $it." }
                ?: "Family member added an appointment."
            MEDICATION_ADDED_TYPE -> details.takeIf(String::isNotBlank)
                ?.let { "Family member added a medication: $it." }
                ?: "Family member added a medication."
            MEDICATION_UPDATED_TYPE -> details.takeIf(String::isNotBlank)
                ?.let { "Family member updated a medication: $it." }
                ?: "Family member updated a medication."
            else -> error("Activity type was validated before formatting.")
        }
    }

    private fun formatTimeAgo(timestamp: Long): String {
        val elapsedMillis = (System.currentTimeMillis() - timestamp).coerceAtLeast(0)
        val minutes = elapsedMillis / 60_000
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            minutes < 24 * 60 -> "${minutes / 60}h ago"
            else -> "${minutes / (24 * 60)}d ago"
        }
    }

    private companion object {
        const val USERS = "users"
        const val FAMILY_ACTIVITY = "familyActivity"
        const val DASHBOARD_VIEW_TYPE = "DASHBOARD_VIEW"
        const val DASHBOARD_VIEW_MESSAGE = "A Family member opened your shared dashboard."
        const val RECORD_ADDED_TYPE = "RECORD_ADDED"
        const val APPOINTMENT_ADDED_TYPE = "APPOINTMENT_ADDED"
        const val MEDICATION_ADDED_TYPE = "MEDICATION_ADDED"
        const val MEDICATION_UPDATED_TYPE = "MEDICATION_UPDATED"
        const val MAX_ITEM_NAME_LENGTH = 100
        val ACTIVITY_TYPES = setOf(
            DASHBOARD_VIEW_TYPE,
            RECORD_ADDED_TYPE,
            APPOINTMENT_ADDED_TYPE,
            MEDICATION_ADDED_TYPE,
            MEDICATION_UPDATED_TYPE
        )
    }
}
