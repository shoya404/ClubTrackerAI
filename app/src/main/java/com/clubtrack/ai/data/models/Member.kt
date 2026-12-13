package com.clubtrack.ai.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "members")
data class Member(
    @PrimaryKey val id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "Member",
    val initials: String = "",
    val status: String = "Active",
    val joinedDate: String = "2026-01-15"
)
