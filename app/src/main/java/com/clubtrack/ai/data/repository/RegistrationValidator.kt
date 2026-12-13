package com.clubtrack.ai.data.repository

import com.clubtrack.ai.data.models.Event
import com.clubtrack.ai.data.models.EventRegistration
import java.time.LocalDate

/**
 * Pure validation rules for event registration, cancellation, and capacity/deadline enforcement.
 * Kept free of Android/Firebase dependencies so it is directly unit-tested alongside Firestore rules.
 */
object RegistrationValidator {

    fun validateRegistration(
        isAuthenticated: Boolean,
        event: Event?,
        existingRegistration: EventRegistration?,
        today: LocalDate = LocalDate.now()
    ): Result<Unit> {
        if (!isAuthenticated) {
            return Result.failure(IllegalStateException("You must sign in to register for an event."))
        }
        if (event == null) {
            return Result.failure(IllegalArgumentException("Event no longer exists."))
        }
        if (!event.isPublished) {
            return Result.failure(IllegalStateException("This event is not open for registration."))
        }
        if (!event.status.equals("Upcoming", ignoreCase = true)) {
            return Result.failure(IllegalStateException("Registration is only open for upcoming events."))
        }
        if (isDeadlinePassed(event.registrationDeadline, today)) {
            return Result.failure(
                IllegalStateException("Registration deadline (${event.registrationDeadline}) has passed.")
            )
        }
        if (existingRegistration != null && existingRegistration.isActive()) {
            return Result.failure(IllegalStateException("You are already registered for this event."))
        }
        if (event.expectedParticipants > 0 && event.registeredCount >= event.expectedParticipants) {
            return Result.failure(IllegalStateException("Event has reached full capacity."))
        }
        return Result.success(Unit)
    }

    fun validateCancellation(
        isAuthenticated: Boolean,
        event: Event?,
        existingRegistration: EventRegistration?
    ): Result<Unit> {
        if (!isAuthenticated) {
            return Result.failure(IllegalStateException("You must sign in to cancel a registration."))
        }
        if (existingRegistration == null) {
            return Result.failure(IllegalStateException("No registration found for this event."))
        }
        if (!existingRegistration.status.equals(EventRegistration.STATUS_REGISTERED, ignoreCase = true)) {
            return Result.failure(
                IllegalStateException("Only active 'Registered' bookings can be cancelled.")
            )
        }
        if (event != null && event.status.equals("Completed", ignoreCase = true)) {
            return Result.failure(IllegalStateException("Completed event registrations cannot be cancelled."))
        }
        return Result.success(Unit)
    }

    fun isDeadlinePassed(deadline: String, today: LocalDate = LocalDate.now()): Boolean {
        val trimmed = deadline.trim()
        if (trimmed.isBlank()) return false
        return try {
            val deadlineDate = LocalDate.parse(trimmed)
            today.isAfter(deadlineDate)
        } catch (_: Exception) {
            false
        }
    }
}
