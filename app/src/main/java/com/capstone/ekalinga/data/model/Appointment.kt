package com.capstone.ekalinga.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "appointments")
data class Appointment(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val title: String = "",
    val doctorName: String = "",
    val specialization: String = "", // e.g. "Cardiologist", "General Physician"
    val clinicLocation: String = "", // e.g. "Heart Care Clinic, Rm 204"
    val dayOfMonth: String = "10", // e.g. "10"
    val monthName: String = "JUN", // e.g. "JUN"
    val timeFormatted: String = "10:00 AM", // e.g. "10:00 AM"
    val fullDateFormatted: String = "", // e.g. "May 28, 2026 • 9:00 AM"
    val dateTime: Long = System.currentTimeMillis(),
    val location: String = "", // Address for maps / directions
    val status: String = "UPCOMING", // "UPCOMING" or "DONE"
    val notes: String = "",
    val reminderMinutesBefore: Int = 30,
    val isSynced: Boolean = false
)
