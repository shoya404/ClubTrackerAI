package com.clubtrack.ai.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey val id: String = "",
    val title: String = "",
    val description: String = "",
    val assignedMemberId: String = "",
    val assignedMemberName: String = "",
    val dueDate: String = "",
    val priority: String = "Medium", // "High", "Medium", "Low"
    val status: String = "Pending",   // "Pending", "In Progress", "Completed"
    val eventId: String? = null,
    val createdBy: String = ""
)
