package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.local.dao.NotificationDao
import com.capstone.ekalinga.data.model.AppNotification
import android.util.Log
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
        
        try {
            firestore.collection("users")
                .document(userId)
                .collection("notifications")
                .document(notification.id)
                .set(notification)
                .await()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("NotificationRepo", "Failed to sync notification for user $userId", e)
        }
    }

    suspend fun markAsRead(id: String) {
        val notification = notificationDao.getNotificationById(id)
        notificationDao.markAsRead(id)
        if (notification != null) {
            try {
                firestore.collection("users")
                    .document(notification.userId)
                    .collection("notifications")
                    .document(id)
                    .update("isRead", true)
                    .await()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("NotificationRepo", "Failed to sync read state for notification $id", e)
            }
        }
    }

    suspend fun markAllAsRead(userId: String) {
        notificationDao.markAllAsRead(userId)
        try {
            val unread = firestore.collection("users")
                .document(userId)
                .collection("notifications")
                .whereEqualTo("isRead", false)
                .get()
                .await()
            if (!unread.isEmpty) {
                val batch = firestore.batch()
                unread.documents.forEach { document ->
                    batch.update(document.reference, "isRead", true)
                }
                batch.commit().await()
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("NotificationRepo", "Failed to sync read state for user $userId", e)
        }
    }

    suspend fun deleteNotification(id: String) {
        val notification = notificationDao.getNotificationById(id)
        notificationDao.deleteNotification(id)
        if (notification != null) {
            try {
                firestore.collection("users")
                    .document(notification.userId)
                    .collection("notifications")
                    .document(id)
                    .delete()
                    .await()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("NotificationRepo", "Failed to sync deletion of notification $id", e)
            }
        }
    }

    suspend fun syncNotifications(userId: String) {
        try {
            val snapshot = firestore.collection("users").document(userId).collection("notifications").get().await()
            val list = snapshot.toObjects(AppNotification::class.java)
            list.forEach { remoteNotification ->
                val localNotification = notificationDao.getNotificationById(remoteNotification.id)
                val notification = if (localNotification?.isRead == true && !remoteNotification.isRead) {
                    remoteNotification.copy(isRead = true)
                } else {
                    remoteNotification
                }
                notificationDao.insertNotification(notification)

                if (localNotification?.isRead == true && !remoteNotification.isRead) {
                    try {
                        firestore.collection("users")
                            .document(userId)
                            .collection("notifications")
                            .document(remoteNotification.id)
                            .update("isRead", true)
                            .await()
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        Log.e(
                            "NotificationRepo",
                            "Failed to restore read state for notification ${remoteNotification.id}",
                            e
                        )
                    }
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("NotificationRepo", "Failed to sync notifications for user $userId", e)
        }
    }
}
