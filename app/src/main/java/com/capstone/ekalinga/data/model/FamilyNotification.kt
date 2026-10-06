package com.capstone.ekalinga.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "family_notifications")
data class FamilyNotification(
    @PrimaryKey val id: String = "",
    val seniorUserId: String = "",
    val message: String = "",
    val timeAgo: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val iconType: String = "VIEW" // "VIEW", "CONFIRM", "SOS"
)
