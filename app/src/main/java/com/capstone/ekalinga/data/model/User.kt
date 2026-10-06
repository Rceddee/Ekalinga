package com.capstone.ekalinga.data.model

data class User(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val dob: String = "",
    val bloodType: String = "",
    val height: Double = 0.0,
    val weight: Double = 0.0,
    val photoUrl: String = "",
    val role: String = "SENIOR", // "SENIOR" or "FAMILY"
    val linkedSeniorId: String = "", // Used if role is "FAMILY" to link to a senior user
    val linkedSeniorName: String = "",
    val linkedSeniorPhotoUrl: String = ""
) {
    fun getInitials(): String {
        val displayName = name.ifBlank { email.substringBefore("@") }.trim()
        if (displayName.isBlank()) return "EK"
        val parts = displayName.split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.size >= 2 -> "${parts[0].first().uppercase()}${parts[1].first().uppercase()}"
            parts.size == 1 && parts[0].isNotEmpty() -> parts[0].take(2).uppercase()
            else -> "EK"
        }
    }
}
