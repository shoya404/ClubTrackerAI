package com.clubtrack.ai.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.clubtrack.ai.data.models.Member
import com.clubtrack.ai.data.models.Task
import com.clubtrack.ai.data.repository.ClubRepository
import com.clubtrack.ai.data.repository.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class TasksUiState(
    val selectedStatusFilter: String = "All", // "All", "Pending", "In Progress", "Completed"
    val searchQuery: String = "",
    val tasksList: List<Task> = emptyList(),
    val membersList: List<Member> = emptyList(),
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val message: String? = null
)

class TasksViewModel(
    private val repository: ClubRepository
) : ViewModel() {

    private val _selectedStatusFilter = MutableStateFlow("All")
    private val _searchQuery = MutableStateFlow("")
    private val _isSubmitting = MutableStateFlow(false)
    private val _operationError = MutableStateFlow<String?>(null)
    private val _message = MutableStateFlow<String?>(null)

    private val actionState = combine(
        _selectedStatusFilter,
        _searchQuery,
        _isSubmitting,
        _operationError,
        _message
    ) { filter, query, submitting, err, msg ->
        TaskActionState(filter, query, submitting, err, msg)
    }

    val uiState: StateFlow<TasksUiState> = combine(
        repository.tasksResource,
        repository.membersResource,
        actionState
    ) { tasksRes, membersRes, actions ->
        val tasks = when (tasksRes) {
            is Resource.Success -> tasksRes.data
            is Resource.Error -> tasksRes.data.orEmpty()
            Resource.Loading -> emptyList()
        }
        val members = when (membersRes) {
            is Resource.Success -> membersRes.data
            is Resource.Error -> membersRes.data.orEmpty()
            Resource.Loading -> emptyList()
        }

        val filtered = tasks.filter { task ->
            val matchesFilter = actions.statusFilter == "All" ||
                task.status.equals(actions.statusFilter, ignoreCase = true)
            val matchesQuery = actions.query.isBlank() ||
                task.title.contains(actions.query, ignoreCase = true) ||
                task.description.contains(actions.query, ignoreCase = true) ||
                task.assignedMemberName.contains(actions.query, ignoreCase = true)
            matchesFilter && matchesQuery
        }

        val syncError = (tasksRes as? Resource.Error)?.message
            ?: (membersRes as? Resource.Error)?.message

        TasksUiState(
            selectedStatusFilter = actions.statusFilter,
            searchQuery = actions.query,
            tasksList = filtered,
            membersList = members,
            isLoading = tasksRes is Resource.Loading,
            isSubmitting = actions.isSubmitting,
            errorMessage = actions.operationError ?: syncError,
            message = actions.message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TasksUiState()
    )

    fun onStatusFilterChange(filter: String) {
        _selectedStatusFilter.value = filter
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun createTask(
        title: String,
        description: String,
        assignedMember: Member?,
        dueDate: String,
        priority: String,
        eventId: String? = null
    ) {
        if (title.isBlank()) return

        viewModelScope.launch {
            _isSubmitting.value = true
            _operationError.value = null
            val newId = "t_" + UUID.randomUUID().toString().take(8)
            val newTask = Task(
                id = newId,
                title = title.trim(),
                description = description.trim(),
                assignedMemberId = assignedMember?.id ?: "unassigned",
                assignedMemberName = assignedMember?.name ?: "Unassigned",
                dueDate = dueDate.ifBlank { "2026-03-30" },
                priority = priority,
                status = "Pending",
                eventId = eventId
            )
            repository.insertTask(newTask)
                .onSuccess {
                    _isSubmitting.value = false
                    _message.value = "Task created successfully"
                }
                .onFailure { error ->
                    _isSubmitting.value = false
                    _operationError.value = error.message ?: "Failed to create task."
                }
        }
    }

    fun updateTaskStatus(task: Task, newStatus: String) {
        viewModelScope.launch {
            _operationError.value = null
            val updated = task.copy(status = newStatus)
            repository.updateTask(updated)
                .onSuccess {
                    _message.value = "Task marked as $newStatus"
                }
                .onFailure { error ->
                    _operationError.value = error.message ?: "Failed to update task status."
                }
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _operationError.value = null
            repository.updateTask(task)
                .onSuccess {
                    _isSubmitting.value = false
                    _message.value = "Task updated"
                }
                .onFailure { error ->
                    _isSubmitting.value = false
                    _operationError.value = error.message ?: "Failed to update task."
                }
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            _operationError.value = null
            repository.deleteTask(task)
                .onSuccess {
                    _message.value = "Task deleted"
                }
                .onFailure { error ->
                    _operationError.value = error.message ?: "Failed to delete task."
                }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun clearError() {
        _operationError.value = null
    }

    private data class TaskActionState(
        val statusFilter: String,
        val query: String,
        val isSubmitting: Boolean,
        val operationError: String?,
        val message: String?
    )
}

class TasksViewModelFactory(
    private val repository: ClubRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return TasksViewModel(repository) as T
    }
}
