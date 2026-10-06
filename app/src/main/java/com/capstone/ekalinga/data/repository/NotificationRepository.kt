package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.local.dao.NotificationDao
import com.capstone.ekalinga.data.model.AppNotification
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepository @Inject constructor(
    private val notificationDao: NotificationDao,
    private val firestore: FirebaseFirestore
) {
    fun getNotifications(userId: String): Flow<List<AppNotification>> {
        return notificationDao.getNotificationsForUser(userId)
    }

    fun getUnreadCount(userId: String): Flow<Int> {
        return notificationDao.getUnreadCount(userId)
    }

    suspend fun addNotification(userId: String, title: String, message: String, type: String = "INFO") {
        val notification = AppNotification(
            id = UUID.randomUUID().toString(),
            userId = userId,
            title = title,
            message = message,
            type = type,
            timestamp = System.currentTimeMillis(),
            isRead = false
        )
        notificationDao.insertNotification(notification)
        
        // Also sync to firestore for family members to see if needed
        try {
            firestore.collection("users").document(userId).collection("notifications").document(notification.id).set(notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun markAsRead(id: String) {
        notificationDao.markAsRead(id)
    }

    suspend fun markAllAsRead(userId: String) {
        notificationDao.markAllAsRead(userId)
    }

    suspend fun deleteNotification(id: String) {
        notificationDao.deleteNotification(id)
    }

    suspend fun syncNotifications(userId: String) {
        try {
            val snapshot = firestore.collection("users").document(userId).collection("notifications").get().await()
            val list = snapshot.toObjects(AppNotification::class.java)
            if (list.isNotEmpty()) {
                list.forEach { notificationDao.insertNotification(it) }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
