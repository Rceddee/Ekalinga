package com.capstone.ekalinga.data.model

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey

@Entity(tableName = "medications")
data class Medication(
    @PrimaryKey val id: String = "",
    val userId: String = "",
    val name: String = "",
    val rxCui: String = "",
    val dosage: String = "",
    val frequency: String = "Daily", // e.g. "Daily", "Twice Daily", "Weekly", "As Needed"
    val timesCsv: String = "",       // Comma-separated times, e.g. "08:00 AM"
    val timePeriod: String = "Morning", // "Morning", "Evening", "Afternoon", "Night"
    val isTakenToday: Boolean = false,
    val takenCountToday: Int = 0,
    val lastTakenTimestamp: Long = 0L,
    val quantityRemaining: Int = 30, // Inventory remaining
    val lowStockThreshold: Int = 10, // Inventory warning threshold
    val refillByDate: String = "",   // e.g. "Refill by Jun 20"
    val colorTag: String = "Teal",   // Color accent indicator: "Teal", "Yellow", "Purple", "Blue", "Red"
    val startDate: Long = System.currentTimeMillis(),
    val endDate: Long = System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000),
    @ColumnInfo(defaultValue = "''") val timeZoneId: String = "",
    val isNotificationEnabled: Boolean = true,
    val isSynced: Boolean = false
) {
    val timesList: List<String>
        get() = timesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    val isLowStock: Boolean
        get() = quantityRemaining <= lowStockThreshold
}
