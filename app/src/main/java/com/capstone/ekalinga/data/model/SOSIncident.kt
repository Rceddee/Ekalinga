package com.capstone.ekalinga.data.model

data class SOSIncident(
    val id: String = "",
    val seniorUserId: String = "",
    val seniorName: String = "",
    val status: String = STATUS_ACTIVE,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String = "",
    val createdAt: Long = 0L,
    val acknowledgedByUid: String = "",
    val acknowledgedByName: String = "",
    val acknowledgedAt: Long = 0L,
    val resolvedAt: Long = 0L
) {
    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_RESOLVED = "RESOLVED"
        const val STATUS_CANCELLED = "CANCELLED"
    }
}
