package com.clubtrack.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clubtrack.ai.data.models.Member
import com.clubtrack.ai.data.models.Task
import com.clubtrack.ai.ui.components.CustomTextField
import com.clubtrack.ai.ui.components.EmptyStateCard
import com.clubtrack.ai.ui.components.ErrorBanner
import com.clubtrack.ai.ui.components.LoadingStateBox
import com.clubtrack.ai.ui.components.PriorityBadge
import com.clubtrack.ai.ui.components.StatusBadge
import com.clubtrack.ai.ui.components.TopHeader
import com.clubtrack.ai.ui.theme.ButtonShape
import com.clubtrack.ai.ui.theme.CardShape
import com.clubtrack.ai.ui.theme.InputShape
import com.clubtrack.ai.ui.viewmodels.TasksViewModel

@Composable
fun TasksScreen(
    tasksViewModel: TasksViewModel
) {
    val uiState by tasksViewModel.uiState.collectAsState()
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<Task?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.message) {
        val msg = uiState.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            tasksViewModel.clearMessage()
        }
    }

    val statusFilters = listOf("All", "Pending", "In Progress", "Completed")

    Scaffold(
        topBar = {
            TopHeader(
                title = "Task Management",
                subtitle = "Assign and track coordinator tasks"
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Task")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            // Search Input
            CustomTextField(
                value = uiState.searchQuery,
                onValueChange = { tasksViewModel.onSearchQueryChange(it) },
                label = "Search tasks or assigned members...",
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Filter Tabs
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(statusFilters) { filter ->
                    val isSelected = uiState.selectedStatusFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { tasksViewModel.onStatusFilterChange(filter) },
                        label = { Text(filter) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (uiState.errorMessage != null) {
                ErrorBanner(
                    message = uiState.errorMessage!!,
                    onDismiss = { tasksViewModel.clearError() }
                )
            }

            when {
                uiState.isLoading && uiState.tasksList.isEmpty() -> {
                    LoadingStateBox(message = "Loading club tasks...")
                }
                uiState.tasksList.isEmpty() -> {
                    EmptyStateCard(
                        message = "No Tasks Found",
                        subMessage = "Tap '+' to create a task and assign it to a member."
                    )
                }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(bottom = 80.dp)
                    ) {
                        items(uiState.tasksList, key = { it.id }) { task ->
                            TaskCardItem(
                                task = task,
                                onStatusAdvance = {
                                    val nextStatus = when (task.status) {
                                        "Pending" -> "In Progress"
                                        "In Progress" -> "Completed"
                                        else -> "Pending"
                                    }
                                    tasksViewModel.updateTaskStatus(task, nextStatus)
                                },
                                onEdit = { editingTask = task },
                                onDelete = { tasksViewModel.deleteTask(task) }
                            )
                        }
                    }
                }
            }
        }

        if (showCreateDialog) {
            TaskFormDialog(
                dialogTitle = "Assign New Task",
                confirmLabel = "Create Task",
                initialTask = null,
                membersList = uiState.membersList,
                onDismiss = { showCreateDialog = false },
                onSubmit = { title, desc, assignedMember, dueDate, priority, _ ->
                    tasksViewModel.createTask(title, desc, assignedMember, dueDate, priority)
                    showCreateDialog = false
                }
            )
        }

        val taskToEdit = editingTask
        if (taskToEdit != null) {
            TaskFormDialog(
                dialogTitle = "Edit Task",
                confirmLabel = "Save Changes",
                initialTask = taskToEdit,
                membersList = uiState.membersList,
                onDismiss = { editingTask = null },
                onSubmit = { title, desc, assignedMember, dueDate, priority, status ->
                    tasksViewModel.updateTask(
                        taskToEdit.copy(
                            title = title.trim(),
                            description = desc.trim(),
                            assignedMemberId = assignedMember?.id ?: taskToEdit.assignedMemberId,
                            assignedMemberName = assignedMember?.name ?: taskToEdit.assignedMemberName,
                            dueDate = dueDate.ifBlank { taskToEdit.dueDate },
                            priority = priority,
                            status = status
                        )
                    )
                    editingTask = null
                }
            )
        }
    }
}

@Composable
fun TaskCardItem(
    task: Task,
    onStatusAdvance: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PriorityBadge(priority = task.priority)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(status = task.status)
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (task.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = task.assignedMemberName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Due: ${task.dueDate}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onStatusAdvance,
                modifier = Modifier.fillMaxWidth(),
                shape = ButtonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = when (task.status) {
                        "Pending" -> MaterialTheme.colorScheme.primary
                        "In Progress" -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (task.status == "Completed") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when (task.status) {
                        "Pending" -> "Start Task (In Progress)"
                        "In Progress" -> "Mark Task Completed"
                        else -> "Reopen Task (Pending)"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskFormDialog(
    dialogTitle: String,
    confirmLabel: String,
    initialTask: Task?,
    membersList: List<Member>,
    onDismiss: () -> Unit,
    onSubmit: (title: String, desc: String, assignedMember: Member?, dueDate: String, priority: String, status: String) -> Unit
) {
    var title by remember { mutableStateOf(initialTask?.title.orEmpty()) }
    var description by remember { mutableStateOf(initialTask?.description.orEmpty()) }
    var dueDate by remember { mutableStateOf(initialTask?.dueDate ?: "2026-04-15") }
    var priority by remember { mutableStateOf(initialTask?.priority ?: "High") }
    var status by remember { mutableStateOf(initialTask?.status ?: "Pending") }
    var selectedMember by remember {
        mutableStateOf(
            membersList.firstOrNull { it.id == initialTask?.assignedMemberId }
                ?: membersList.firstOrNull()
        )
    }

    var expandedMemberDropdown by remember { mutableStateOf(false) }
    var expandedPriorityDropdown by remember { mutableStateOf(false) }
    var expandedStatusDropdown by remember { mutableStateOf(false) }

    val priorities = listOf("High", "Medium", "Low")
    val statuses = listOf("Pending", "In Progress", "Completed")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column {
                CustomTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Task Title *"
                )

                Spacer(modifier = Modifier.height(8.dp))

                CustomTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Description"
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Assigned Member Dropdown
                ExposedDropdownMenuBox(
                    expanded = expandedMemberDropdown,
                    onExpandedChange = { expandedMemberDropdown = !expandedMemberDropdown }
                ) {
                    OutlinedTextField(
                        value = selectedMember?.name ?: initialTask?.assignedMemberName ?: "Unassigned",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Assign To") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedMemberDropdown) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                        shape = InputShape
                    )

                    ExposedDropdownMenu(
                        expanded = expandedMemberDropdown,
                        onDismissRequest = { expandedMemberDropdown = false }
                    ) {
                        membersList.forEach { member ->
                            DropdownMenuItem(
                                text = { Text("${member.name} (${member.role})") },
                                onClick = {
                                    selectedMember = member
                                    expandedMemberDropdown = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Priority Dropdown
                ExposedDropdownMenuBox(
                    expanded = expandedPriorityDropdown,
                    onExpandedChange = { expandedPriorityDropdown = !expandedPriorityDropdown }
                ) {
                    OutlinedTextField(
                        value = priority,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Priority") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedPriorityDropdown) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                        shape = InputShape
                    )

                    ExposedDropdownMenu(
                        expanded = expandedPriorityDropdown,
                        onDismissRequest = { expandedPriorityDropdown = false }
                    ) {
                        priorities.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p) },
                                onClick = {
                                    priority = p
                                    expandedPriorityDropdown = false
                                }
                            )
                        }
                    }
                }

                if (initialTask != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ExposedDropdownMenuBox(
                        expanded = expandedStatusDropdown,
                        onExpandedChange = { expandedStatusDropdown = !expandedStatusDropdown }
                    ) {
                        OutlinedTextField(
                            value = status,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Status") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedStatusDropdown) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                            shape = InputShape
                        )

                        ExposedDropdownMenu(
                            expanded = expandedStatusDropdown,
                            onDismissRequest = { expandedStatusDropdown = false }
                        ) {
                            statuses.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s) },
                                    onClick = {
                                        status = s
                                        expandedStatusDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                CustomTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = "Due Date (YYYY-MM-DD)"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSubmit(title, description, selectedMember, dueDate, priority, status)
                    }
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
