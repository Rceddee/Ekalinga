package com.capstone.ekalinga.controller

import com.capstone.ekalinga.data.model.AppNotification
import com.capstone.ekalinga.data.model.User
import com.capstone.ekalinga.data.repository.AuthRepository
import com.capstone.ekalinga.data.repository.NotificationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationController @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val authRepository: AuthRepository
) {
    val currentUserId: String?
        get() = authRepository.currentUserId

    val currentUserProfile: StateFlow<User?>
        get() = authRepository.currentUserProfile

    fun getNotifications(userId: String): Flow<List<AppNotification>> {
        return notificationRepository.getNotifications(userId)
    }

    fun getUnreadCount(userId: String): Flow<Int> {
        return notificationRepository.getUnreadCount(userId)
    }

    suspend fun syncNotifications(userId: String) {
        notificationRepository.syncNotifications(userId)
    }

    suspend fun markAsRead(id: String) {
        notificationRepository.markAsRead(id)
    }

    suspend fun markAllAsRead(userId: String) {
        notificationRepository.markAllAsRead(userId)
    }

    suspend fun deleteNotification(id: String) {
        notificationRepository.deleteNotification(id)
    }
}
