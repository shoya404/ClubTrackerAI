package com.clubtrack.ai.data.models

data class EventPlan(
    val title: String,
    val overview: String,
    val objectives: List<String>,
    val structure: String,
    val timeline: List<String>,
    val preparationTasks: List<String>,
    val suggestedRoles: List<String>,
    val requiredResources: List<String>,
    val milestones: List<String>,
    val isLocalFallback: Boolean = false
)
