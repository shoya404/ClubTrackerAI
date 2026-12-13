package com.clubtrack.ai.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "events")
data class Event(
    @PrimaryKey val id: String = "",
    val title: String = "",
    val description: String = "",
    val date: String = "",
    val time: String = "",
    val venue: String = "",
    val category: String = "",
    val organizer: String = "",
    val expectedParticipants: Int = 0,
    val status: String = "Upcoming", // "Upcoming", "Past", "In Progress", "Completed"
    val createdBy: String = "",
    val clubId: String = "c1",
    val registeredCount: Int = 0,
    val registrationDeadline: String = "",
    val isPublished: Boolean = true
) {
    fun remainingSeats(): Int = (expectedParticipants - registeredCount).coerceAtLeast(0)

    fun isFull(): Boolean = expectedParticipants > 0 && registeredCount >= expectedParticipants
}
