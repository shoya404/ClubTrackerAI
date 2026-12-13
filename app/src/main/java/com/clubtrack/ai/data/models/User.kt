package com.clubtrack.ai.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class User(
    @PrimaryKey val id: String = "",
    val email: String = "",
    val fullName: String = "",
    val role: String = ROLE_MEMBER,
    val isAdmin: Boolean = false,
    val initials: String = "",
    val isLoggedIn: Boolean = true
) {
    companion object {
        const val ROLE_MEMBER = "member"
        const val ROLE_ORGANIZER = "organizer"

        fun normalizeRole(rawRole: String?): String = when (rawRole?.trim()?.lowercase()) {
            ROLE_ORGANIZER -> ROLE_ORGANIZER
            "coordinator", "club coordinator" -> "coordinator"
            "admin" -> "admin"
            "president" -> "president"
            else -> ROLE_MEMBER
        }
    }

    fun isOrganizer(): Boolean = role.equals(ROLE_ORGANIZER, ignoreCase = true) ||
        role.equals("coordinator", ignoreCase = true) ||
        role.equals("admin", ignoreCase = true) ||
        role.equals("president", ignoreCase = true) || isAdmin

    fun isMemberOnly(): Boolean = !isOrganizer()

    fun isAdministrator(): Boolean = isAdmin

    fun canManageDirectory(): Boolean = isAdmin ||
        role.equals(ROLE_ORGANIZER, ignoreCase = true) ||
        role.equals("admin", ignoreCase = true) ||
        role.equals("president", ignoreCase = true)

    fun isCoordinatorOrAdmin(): Boolean = isOrganizer()
}
