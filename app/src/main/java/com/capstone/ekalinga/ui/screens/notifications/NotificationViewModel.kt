package com.capstone.ekalinga.ui.screens.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.capstone.ekalinga.controller.NotificationController
import com.capstone.ekalinga.data.model.AppNotification
import com.capstone.ekalinga.data.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationViewModel @Inject constructor(
    private val notificationController: NotificationController
) : ViewModel() {

    val currentUser: StateFlow<User?> = notificationController.currentUserProfile

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var notificationsJob: Job? = null

    init {
        observeUserAndLoadNotifications()
    }

    private fun observeUserAndLoadNotifications() {
        viewModelScope.launch {
            notificationController.currentUserProfile.collectLatest { user ->
                val uid = user?.id ?: notificationController.currentUserId
                notificationsJob?.cancel()
                _notifications.value = emptyList()
                if (uid == null) {
                    _isLoading.value = false
                    return@collectLatest
                }

                notificationsJob = viewModelScope.launch {
                    _isLoading.value = true
                    notificationController.syncNotifications(uid)
                    notificationController.getNotifications(uid).collectLatest { list ->
                        _notifications.value = list
                        _isLoading.value = false
                    }
                }
            }
        }
    }

    fun markAsRead(id: String) {
        viewModelScope.launch {
            notificationController.markAsRead(id)
        }
    }

    fun markAllAsRead() {
        val uid = notificationController.currentUserId ?: return
        viewModelScope.launch {
            notificationController.markAllAsRead(uid)
        }
    }

    fun deleteNotification(id: String) {
        viewModelScope.launch {
            notificationController.deleteNotification(id)
        }
    }
}
