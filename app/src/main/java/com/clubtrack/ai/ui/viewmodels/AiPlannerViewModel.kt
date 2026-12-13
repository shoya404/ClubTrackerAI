package com.clubtrack.ai.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.clubtrack.ai.data.ai.AiPlannerEngine
import com.clubtrack.ai.data.models.Event
import com.clubtrack.ai.data.models.EventPlan
import com.clubtrack.ai.data.models.Task
import com.clubtrack.ai.data.repository.ClubRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class AiPlannerUiState(
    val promptInput: String = "Organize a two-day hackathon for 100 students with coding competitions, workshops, mentors, and prize distribution.",
    val isGenerating: Boolean = false,
    val generatedPlan: EventPlan? = null,
    val createdEventId: String? = null,
    val isEventCreated: Boolean = false,
    val isTasksCreated: Boolean = false,
    val statusMessage: String? = null,
    val fallbackReason: String? = null
)

class AiPlannerViewModel(
    private val repository: ClubRepository,
    private val aiEngine: AiPlannerEngine = AiPlannerEngine()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiPlannerUiState())
    val uiState: StateFlow<AiPlannerUiState> = _uiState.asStateFlow()

    fun onPromptChange(newPrompt: String) {
        _uiState.value = _uiState.value.copy(promptInput = newPrompt)
    }

    fun generatePlan() {
        val prompt = _uiState.value.promptInput
        if (prompt.isBlank()) {
            _uiState.value = _uiState.value.copy(statusMessage = "Please enter an event idea first.")
            return
        }

        _uiState.value = _uiState.value.copy(
            isGenerating = true,
            statusMessage = null,
            fallbackReason = null
        )

        viewModelScope.launch {
            val result = aiEngine.generatePlanWithDetails(prompt)
            val status = if (result.plan.isLocalFallback) {
                result.fallbackReason ?: "Generated offline plan."
            } else {
                "Event Plan generated with Gemini AI!"
            }
            _uiState.value = _uiState.value.copy(
                isGenerating = false,
                generatedPlan = result.plan,
                createdEventId = null,
                isEventCreated = false,
                isTasksCreated = false,
                statusMessage = status,
                fallbackReason = result.fallbackReason
            )
        }
    }

    fun createEventFromPlan(onEventCreated: (String) -> Unit) {
        val plan = _uiState.value.generatedPlan ?: return

        viewModelScope.launch {
            val newId = "e_ai_" + UUID.randomUUID().toString().take(8)
            val user = repository.loggedInUser.first()
            val event = Event(
                id = newId,
                title = plan.title,
                description = plan.overview,
                date = LocalDate.now().plusDays(14).toString(),
                time = "10:00 AM",
                venue = "Main Campus Auditorium",
                category = "AI Generated",
                organizer = user?.fullName?.ifBlank { "TechSphere Coordinator" } ?: "TechSphere Coordinator",
                expectedParticipants = 100,
                status = "Upcoming"
            )
            repository.insertEvent(event)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        createdEventId = newId,
                        isEventCreated = true,
                        statusMessage = "Event '${plan.title}' saved to Firestore!"
                    )
                    onEventCreated(newId)
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        statusMessage = error.message ?: "Failed to save event to Firestore."
                    )
                }
        }
    }

    fun createTasksFromPlan(onTasksCreated: () -> Unit) {
        val plan = _uiState.value.generatedPlan ?: return

        viewModelScope.launch {
            val members = repository.allMembers.first()
            val linkedEventId = _uiState.value.createdEventId
            val dueDate = LocalDate.now().plusDays(10).toString()

            val newTasks = plan.preparationTasks.mapIndexed { index, taskTitle ->
                val member = if (members.isNotEmpty()) members[index % members.size] else null
                Task(
                    id = "t_ai_" + UUID.randomUUID().toString().take(8),
                    title = taskTitle,
                    description = "Preparation task generated from AI Event Plan: '${plan.title}'",
                    assignedMemberId = member?.id ?: "unassigned",
                    assignedMemberName = member?.name ?: "Unassigned",
                    dueDate = dueDate,
                    priority = if (index < 2) "High" else "Medium",
                    status = "Pending",
                    eventId = linkedEventId
                )
            }

            repository.insertTasks(newTasks)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isTasksCreated = true,
                        statusMessage = "${newTasks.size} tasks saved to Firestore!"
                    )
                    onTasksCreated()
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        statusMessage = error.message ?: "Failed to create tasks in Firestore."
                    )
                }
        }
    }

    fun clearStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }
}

class AiPlannerViewModelFactory(
    private val repository: ClubRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AiPlannerViewModel(repository) as T
    }
}
