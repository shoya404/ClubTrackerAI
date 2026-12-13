package com.clubtrack.ai.data.models

data class EventRegistration(
    val id: String = "",
    val clubId: String = "c1",
    val eventId: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val registeredAt: Long = 0L,
    val status: String = STATUS_REGISTERED
) {
    companion object {
        const val STATUS_REGISTERED = "Registered"
        const val STATUS_CANCELLED = "Cancelled"
        const val STATUS_CHECKED_IN = "Checked In"
    }

    fun isActive(): Boolean =
        status.equals(STATUS_REGISTERED, ignoreCase = true) ||
            status.equals(STATUS_CHECKED_IN, ignoreCase = true)
}
