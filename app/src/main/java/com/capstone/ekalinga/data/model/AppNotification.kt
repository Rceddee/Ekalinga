package com.capstone.ekalinga.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_notifications")
data class AppNotification(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "INFO", // INFO, ALERT, EMERGENCY, APPOINTMENT
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)
