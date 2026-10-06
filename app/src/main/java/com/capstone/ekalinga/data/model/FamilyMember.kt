package com.capstone.ekalinga.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "family_members")
data class FamilyMember(
    @PrimaryKey val id: String = "",
    val seniorUserId: String = "",
    val name: String = "",
    val relationship: String = "", // "Daughter", "Son", "Granddaughter", etc.
    val phoneNumber: String = "",
    val lastActive: String = "Active: Recently",
    val accessLevel: String = "View Only", // "Full Access" or "View Only"
    val avatarInitials: String = "",
    val canAccessSOS: Boolean = true,
    val canAccessPrescriptions: Boolean = true,
    val canAccessMessages: Boolean = false,
    val canAccessAppointments: Boolean = false,
    val isPrimary: Boolean = false
)
