package com.capstone.ekalinga.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "health_records")
data class HealthRecord(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val type: String = "VITALS", // VITALS, LAB_RESULTS, PROCEDURE, OTHER
    val title: String = "", // e.g. "Complete Blood Count", "ECG / EKG", "Blood Pressure"
    val date: Long = System.currentTimeMillis(),
    val dateFormatted: String = "",
    val doctorName: String = "",
    val categoryTag: String = "Lab Results", // "Lab Results", "Procedure", "Vitals"
    val statusBadge: String = "Normal", // "Normal", "Slightly Elevated", "Controlled"
    val value: String = "", // e.g. "128/82"
    val unit: String = "", // e.g. "mmHg", "mmol/L", "bpm"
    val notes: String = "",
    val documentUri: String? = null, // Cloud storage URL
    val fileType: String? = null, // PDF, IMAGE, etc.
    val uploadedBy: String? = null, // UID of uploader (for family support)
    val isSynced: Boolean = false
)
