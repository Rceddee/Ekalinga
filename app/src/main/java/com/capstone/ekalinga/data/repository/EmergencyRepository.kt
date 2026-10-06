package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.local.dao.EmergencyContactDao
import com.capstone.ekalinga.data.model.EmergencyContact
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EmergencyRepository @Inject constructor(
    private val emergencyContactDao: EmergencyContactDao,
    private val firestore: FirebaseFirestore
) {
    fun getContacts(userId: String): Flow<List<EmergencyContact>> {
        return emergencyContactDao.getContactsForUser(userId)
    }

    suspend fun addContact(
        userId: String,
        name: String,
        phoneNumber: String,
        relationship: String,
        isPrimary: Boolean = false,
        avatarInitials: String = ""
    ): Result<EmergencyContact> {
        if (userId.isBlank()) {
            return Result.failure(IllegalArgumentException("A signed-in user is required to save an emergency contact."))
        }
        val initials = if (avatarInitials.isNotEmpty()) avatarInitials else {
            name.split(" ").mapNotNull { it.firstOrNull()?.toString() }.take(2).joinToString("")
        }
        val contact = EmergencyContact(
            id = UUID.randomUUID().toString(),
            userId = userId,
            name = name,
            phoneNumber = phoneNumber,
            relationship = relationship,
            isPrimary = isPrimary,
            avatarInitials = initials
        )

        try {
            emergencyContactDao.insertContact(contact)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            android.util.Log.e("EmergencyRepo", "Failed to save contact locally for user $userId", e)
            return Result.failure(e)
        }

        // Sync with Firestore
        return try {
            firestore.collection("users")
                .document(userId)
                .collection("emergencyContacts")
                .document(contact.id)
                .set(contact)
                .await()
            Result.success(contact)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            android.util.Log.e("EmergencyRepo", "Firestore sync failed for user $userId", e)
            Result.success(contact)
        }
    }

    suspend fun deleteContact(userId: String, contactId: String): Result<Unit> {
        return try {
            firestore.collection("users")
                .document(userId)
                .collection("emergencyContacts")
                .document(contactId)
                .delete()
                .await()
            emergencyContactDao.deleteContactById(contactId)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            android.util.Log.e("EmergencyRepo", "Failed to delete emergency contact $contactId", e)
            Result.failure(e)
        }
    }
}
