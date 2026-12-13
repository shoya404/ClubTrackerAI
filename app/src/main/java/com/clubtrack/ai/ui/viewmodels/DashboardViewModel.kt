package com.clubtrack.ai.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.clubtrack.ai.data.models.Event
import com.clubtrack.ai.data.repository.ClubRepository
import com.clubtrack.ai.data.repository.Resource
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DashboardStats(
    val clubName: String = "TechSphere",
    val currentUserName: String = "",
    val currentUserRole: String = "",
    val totalMembers: Int = 0,
    val upcomingEventsCount: Int = 0,
    val pendingTasksCount: Int = 0,
    val completedTasksCount: Int = 0,
    val upcomingEvents: List<Event> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class DashboardViewModel(
    private val repository: ClubRepository
) : ViewModel() {

    val statsState: StateFlow<DashboardStats> = combine(
        repository.clubName,
        repository.loggedInUser,
        repository.membersResource,
        repository.eventsResource,
        repository.tasksResource
    ) { clubName, user, membersRes, eventsRes, tasksRes ->
        val isLoading = membersRes is Resource.Loading ||
            eventsRes is Resource.Loading ||
            tasksRes is Resource.Loading

        val error = listOfNotNull(
            (membersRes as? Resource.Error)?.message,
            (eventsRes as? Resource.Error)?.message,
            (tasksRes as? Resource.Error)?.message
        ).firstOrNull()

        val members = (membersRes as? Resource.Success)?.data
            ?: (membersRes as? Resource.Error)?.data.orEmpty()
        val events = (eventsRes as? Resource.Success)?.data
            ?: (eventsRes as? Resource.Error)?.data.orEmpty()
        val tasks = (tasksRes as? Resource.Success)?.data
            ?: (tasksRes as? Resource.Error)?.data.orEmpty()

        val upcoming = events
            .filter { it.status.equals("Upcoming", ignoreCase = true) }
            .sortedBy { it.date }

        val pendingCount = tasks.count { it.status.equals("Pending", ignoreCase = true) }
        val completedCount = tasks.count { it.status.equals("Completed", ignoreCase = true) }

        DashboardStats(
            clubName = clubName,
            currentUserName = user?.fullName.orEmpty(),
            currentUserRole = user?.role.orEmpty(),
            totalMembers = members.size,
            upcomingEventsCount = upcoming.size,
            pendingTasksCount = pendingCount,
            completedTasksCount = completedCount,
            upcomingEvents = upcoming.take(3),
            isLoading = isLoading,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardStats()
    )
}

class DashboardViewModelFactory(
    private val repository: ClubRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return DashboardViewModel(repository) as T
    }
}
