package com.capstone.ekalinga.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "prescriptions")
data class Prescription(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val doctorName: String = "",
    val doctorSpecialty: String = "",
    val clinicName: String = "",
    val dateFormatted: String = "",
    val dateTimestamp: Long = System.currentTimeMillis(),
    val status: String = "Active", // "Active" or "Expired"
    val medicationsCsv: String = "", // e.g. "Metformin 500mg, Atorvastatin 20mg"
    val diagnosis: String = "",
    val instructions: String = "",
    val scannedImageUrl: String = "",
    val rawOcrText: String = "",
    val isSynced: Boolean = false
) {
    val medicationList: List<String>
        get() = medicationsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}
