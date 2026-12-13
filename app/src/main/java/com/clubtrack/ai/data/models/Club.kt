package com.clubtrack.ai.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clubs")
data class Club(
    @PrimaryKey val id: String = "c1",
    val name: String = "TechSphere",
    val description: String = "Official Tech & Innovation Society of College",
    val totalMembers: Int = 4,
    val upcomingEventsCount: Int = 2
)
