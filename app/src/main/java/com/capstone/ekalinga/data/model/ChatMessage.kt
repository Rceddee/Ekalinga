package com.capstone.ekalinga.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val role: String = "", // "user" or "model"
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
