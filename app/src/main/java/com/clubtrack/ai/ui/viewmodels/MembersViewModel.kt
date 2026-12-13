package com.clubtrack.ai.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.clubtrack.ai.data.models.Member
import com.clubtrack.ai.data.repository.ClubRepository
import com.clubtrack.ai.data.repository.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class MemberWithTaskCount(
    val member: Member,
    val assignedTaskCount: Int = 0
)

data class MembersUiState(
    val searchQuery: String = "",
    val membersWithCounts: List<MemberWithTaskCount> = emptyList(),
    val currentUserId: String = "",
    val canManageDirectory: Boolean = false,
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val message: String? = null
)

class MembersViewModel(
    private val repository: ClubRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _isSubmitting = MutableStateFlow(false)
    private val _operationError = MutableStateFlow<String?>(null)
    private val _message = MutableStateFlow<String?>(null)

    private val actionState = combine(
        _searchQuery,
        _isSubmitting,
        _operationError,
        _message
    ) { query, submitting, err, msg ->
        MemberActionState(query, submitting, err, msg)
    }

    val uiState: StateFlow<MembersUiState> = combine(
        repository.membersResource,
        repository.tasksResource,
        repository.loggedInUser,
        actionState
    ) { membersRes, tasksRes, user, actions ->
        val members = when (membersRes) {
            is Resource.Success -> membersRes.data
            is Resource.Error -> membersRes.data.orEmpty()
            Resource.Loading -> emptyList()
        }
        val tasks = when (tasksRes) {
            is Resource.Success -> tasksRes.data
            is Resource.Error -> tasksRes.data.orEmpty()
            Resource.Loading -> emptyList()
        }

        val list = members.filter { member ->
            actions.query.isBlank() ||
                member.name.contains(actions.query, ignoreCase = true) ||
                member.role.contains(actions.query, ignoreCase = true) ||
                member.email.contains(actions.query, ignoreCase = true)
        }.map { member ->
            val taskCount = tasks.count {
                it.assignedMemberId == member.id && !it.status.equals("Completed", ignoreCase = true)
            }
            MemberWithTaskCount(member, taskCount)
        }

        val syncError = (membersRes as? Resource.Error)?.message
            ?: (tasksRes as? Resource.Error)?.message

        MembersUiState(
            searchQuery = actions.query,
            membersWithCounts = list,
            currentUserId = user?.id.orEmpty(),
            canManageDirectory = user?.canManageDirectory() == true,
            isLoading = membersRes is Resource.Loading,
            isSubmitting = actions.isSubmitting,
            errorMessage = actions.operationError ?: syncError,
            message = actions.message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MembersUiState()
    )

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun addMember(name: String, email: String, role: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            _operationError.value = null
            val initials = computeInitials(name)
            val newMember = Member(
                id = "m_" + UUID.randomUUID().toString().take(8),
                name = name.trim(),
                email = email.trim().ifEmpty { "${name.trim().lowercase().replace(" ", ".")}@techsphere.edu" },
                role = role.trim().ifEmpty { "Member" },
                initials = initials,
                status = "Active",
                joinedDate = LocalDate.now().toString()
            )
            repository.insertMember(newMember)
                .onSuccess {
                    _isSubmitting.value = false
                    _message.value = "Member added successfully"
                }
                .onFailure { error ->
                    _isSubmitting.value = false
                    _operationError.value = error.message ?: "Failed to add member."
                }
        }
    }

    fun updateMember(member: Member) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _operationError.value = null
            val updated = member.copy(initials = computeInitials(member.name))
            repository.updateMember(updated)
                .onSuccess {
                    _isSubmitting.value = false
                    _message.value = "Member profile updated"
                }
                .onFailure { error ->
                    _isSubmitting.value = false
                    _operationError.value = error.message ?: "Failed to update member."
                }
        }
    }

    fun deleteMember(member: Member) {
        viewModelScope.launch {
            _operationError.value = null
            repository.deleteMember(member)
                .onSuccess {
                    _message.value = "Member removed"
                }
                .onFailure { error ->
                    _operationError.value = error.message ?: "Failed to remove member."
                }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun clearError() {
        _operationError.value = null
    }

    private fun computeInitials(name: String): String =
        name.trim()
            .split(" ")
            .mapNotNull { it.firstOrNull()?.toString() }
            .take(2)
            .joinToString("")
            .uppercase()
            .ifEmpty { "MB" }

    private data class MemberActionState(
        val query: String,
        val isSubmitting: Boolean,
        val operationError: String?,
        val message: String?
    )
}

class MembersViewModelFactory(
    private val repository: ClubRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return MembersViewModel(repository) as T
    }
}
