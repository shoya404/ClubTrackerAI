package com.clubtrack.ai.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.clubtrack.ai.data.models.Event
import com.clubtrack.ai.data.repository.ClubRepository
import com.clubtrack.ai.data.repository.Resource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class EventsUiState(
    val searchQuery: String = "",
    val selectedCategoryFilter: String = "All",
    val eventsList: List<Event> = emptyList(),
    val selectedEvent: Event? = null,
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class EventsViewModel(
    private val repository: ClubRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategoryFilter = MutableStateFlow("All")
    private val _selectedEventId = MutableStateFlow<String?>(null)
    private val _isSubmitting = MutableStateFlow(false)
    private val _operationError = MutableStateFlow<String?>(null)
    private val _successMessage = MutableStateFlow<String?>(null)

    private val selectedEventFlow = _selectedEventId.flatMapLatest { id ->
        if (id.isNullOrBlank()) flowOf(Resource.Success(null))
        else repository.observeEventById(id)
    }

    private val filterState = combine(
        _searchQuery,
        _selectedCategoryFilter,
        _isSubmitting,
        _operationError,
        _successMessage
    ) { query, category, submitting, opError, msg ->
        FilterAndActionState(query, category, submitting, opError, msg)
    }

    val uiState: StateFlow<EventsUiState> = combine(
        repository.eventsResource,
        selectedEventFlow,
        filterState
    ) { eventsRes, selectedRes, actions ->
        val allEvents = when (eventsRes) {
            is Resource.Success -> eventsRes.data
            is Resource.Error -> eventsRes.data.orEmpty()
            Resource.Loading -> emptyList()
        }

        val filtered = allEvents.filter { event ->
            val matchesQuery = actions.query.isBlank() ||
                event.title.contains(actions.query, ignoreCase = true) ||
                event.description.contains(actions.query, ignoreCase = true) ||
                event.venue.contains(actions.query, ignoreCase = true)
            val matchesCategory = actions.category == "All" ||
                (actions.category == "Upcoming" && event.status.equals("Upcoming", ignoreCase = true)) ||
                (actions.category == "Past" && event.status.equals("Completed", ignoreCase = true))
            matchesQuery && matchesCategory
        }

        val selectedEvent = when (selectedRes) {
            is Resource.Success -> selectedRes.data
            is Resource.Error -> selectedRes.data
            Resource.Loading -> allEvents.firstOrNull { it.id == _selectedEventId.value }
        }

        val syncError = (eventsRes as? Resource.Error)?.message
            ?: (selectedRes as? Resource.Error)?.message

        EventsUiState(
            searchQuery = actions.query,
            selectedCategoryFilter = actions.category,
            eventsList = filtered,
            selectedEvent = selectedEvent,
            isLoading = eventsRes is Resource.Loading || selectedRes is Resource.Loading,
            isSubmitting = actions.isSubmitting,
            errorMessage = actions.operationError ?: syncError,
            successMessage = actions.successMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EventsUiState()
    )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onFilterCategoryChange(category: String) {
        _selectedCategoryFilter.value = category
    }

    fun selectEvent(event: Event?) {
        _selectedEventId.value = event?.id
    }

    fun loadEventById(id: String) {
        _selectedEventId.value = id
    }

    fun createEvent(
        title: String,
        description: String,
        date: String,
        time: String,
        venue: String,
        category: String,
        organizer: String,
        expectedParticipants: Int,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _operationError.value = null
            val newId = "e_" + UUID.randomUUID().toString().take(8)
            val newEvent = Event(
                id = newId,
                title = title.trim().ifBlank { "Untitled Event" },
                description = description.trim(),
                date = date.trim(),
                time = time.trim(),
                venue = venue.trim(),
                category = category.trim(),
                organizer = organizer.trim().ifBlank { "TechSphere Coordinator" },
                expectedParticipants = expectedParticipants,
                status = "Upcoming"
            )
            repository.insertEvent(newEvent)
                .onSuccess {
                    _isSubmitting.value = false
                    _selectedEventId.value = newId
                    _successMessage.value = "Event created successfully!"
                    onCreated(newId)
                }
                .onFailure { error ->
                    _isSubmitting.value = false
                    _operationError.value = error.message ?: "Failed to create event."
                }
        }
    }

    fun updateEvent(event: Event) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _operationError.value = null
            repository.updateEvent(event)
                .onSuccess {
                    _isSubmitting.value = false
                    _successMessage.value = "Event updated!"
                }
                .onFailure { error ->
                    _isSubmitting.value = false
                    _operationError.value = error.message ?: "Failed to update event."
                }
        }
    }

    fun deleteEvent(event: Event, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _operationError.value = null
            repository.deleteEvent(event)
                .onSuccess {
                    _isSubmitting.value = false
                    _selectedEventId.value = null
                    _successMessage.value = "Event deleted."
                    onDeleted()
                }
                .onFailure { error ->
                    _isSubmitting.value = false
                    _operationError.value = error.message ?: "Failed to delete event."
                }
        }
    }

    fun clearSuccessMessage() {
        _successMessage.value = null
    }

    fun clearErrorMessage() {
        _operationError.value = null
    }

    private data class FilterAndActionState(
        val query: String,
        val category: String,
        val isSubmitting: Boolean,
        val operationError: String?,
        val successMessage: String?
    )
}

class EventsViewModelFactory(
    private val repository: ClubRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return EventsViewModel(repository) as T
    }
}
