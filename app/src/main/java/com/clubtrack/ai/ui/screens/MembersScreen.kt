package com.clubtrack.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clubtrack.ai.data.models.Member
import com.clubtrack.ai.ui.components.CustomTextField
import com.clubtrack.ai.ui.components.EmptyStateCard
import com.clubtrack.ai.ui.components.ErrorBanner
import com.clubtrack.ai.ui.components.LoadingStateBox
import com.clubtrack.ai.ui.components.StatusBadge
import com.clubtrack.ai.ui.components.TopHeader
import com.clubtrack.ai.ui.theme.CardShape
import com.clubtrack.ai.ui.viewmodels.MemberWithTaskCount
import com.clubtrack.ai.ui.viewmodels.MembersViewModel

@Composable
fun MembersScreen(
    membersViewModel: MembersViewModel
) {
    val uiState by membersViewModel.uiState.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<Member?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.message) {
        val msg = uiState.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            membersViewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopHeader(
                title = "Club Members",
                subtitle = "TechSphere member roster and task allocation"
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (uiState.canManageDirectory) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Member")
                }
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
            // Search Bar
            CustomTextField(
                value = uiState.searchQuery,
                onValueChange = { membersViewModel.onSearchQueryChange(it) },
                label = "Search members by name or role...",
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (uiState.errorMessage != null) {
                ErrorBanner(
                    message = uiState.errorMessage!!,
                    onDismiss = { membersViewModel.clearError() }
                )
            }

            when {
                uiState.isLoading && uiState.membersWithCounts.isEmpty() -> {
                    LoadingStateBox(message = "Loading club members...")
                }
                uiState.membersWithCounts.isEmpty() -> {
                    EmptyStateCard(
                        message = "No Members Found",
                        subMessage = if (uiState.canManageDirectory) {
                            "Tap '+' to add a member to TechSphere."
                        } else {
                            "Registered members will appear here."
                        }
                    )
                }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(bottom = 80.dp)
                    ) {
                        items(uiState.membersWithCounts, key = { it.member.id }) { item ->
                            val isSelf = item.member.id == uiState.currentUserId
                            MemberCardItem(
                                item = item,
                                canEdit = uiState.canManageDirectory || isSelf,
                                canDelete = uiState.canManageDirectory && !isSelf,
                                onEdit = { editingMember = item.member },
                                onDelete = { membersViewModel.deleteMember(item.member) }
                            )
                        }
                    }
                }
            }
        }

        if (showAddDialog) {
            MemberFormDialog(
                dialogTitle = "Add Club Member",
                confirmLabel = "Add Member",
                initialMember = null,
                allowRoleEdit = uiState.canManageDirectory,
                onDismiss = { showAddDialog = false },
                onSubmit = { name, email, role ->
                    membersViewModel.addMember(name, email, role)
                    showAddDialog = false
                }
            )
        }

        val memberToEdit = editingMember
        if (memberToEdit != null) {
            val isSelf = memberToEdit.id == uiState.currentUserId
            MemberFormDialog(
                dialogTitle = "Edit Member Profile",
                confirmLabel = "Save Changes",
                initialMember = memberToEdit,
                allowRoleEdit = uiState.canManageDirectory && !isSelf,
                onDismiss = { editingMember = null },
                onSubmit = { name, email, role ->
                    membersViewModel.updateMember(
                        memberToEdit.copy(
                            name = name.trim(),
                            email = email.trim().ifBlank { memberToEdit.email },
                            role = if (uiState.canManageDirectory && !isSelf) role.trim() else memberToEdit.role
                        )
                    )
                    editingMember = null
                }
            )
        }
    }
}

@Composable
fun MemberCardItem(
    item: MemberWithTaskCount,
    canEdit: Boolean = false,
    canDelete: Boolean = true,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit
) {
    val member = item.member

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Initials Circle
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = member.initials,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusBadge(status = member.status)
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = member.role,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = member.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Assignment,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${item.assignedTaskCount} Active Tasks Assigned",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (canEdit) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Member",
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Remove Member",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MemberFormDialog(
    dialogTitle: String,
    confirmLabel: String,
    initialMember: Member?,
    allowRoleEdit: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (name: String, email: String, role: String) -> Unit
) {
    var name by remember { mutableStateOf(initialMember?.name.orEmpty()) }
    var email by remember { mutableStateOf(initialMember?.email.orEmpty()) }
    var role by remember { mutableStateOf(initialMember?.role ?: "Coordinator") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column {
                CustomTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Full Name *"
                )

                Spacer(modifier = Modifier.height(8.dp))

                CustomTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "College Email"
                )

                if (allowRoleEdit) {
                    Spacer(modifier = Modifier.height(8.dp))
                    CustomTextField(
                        value = role,
                        onValueChange = { role = it },
                        label = "Club Role (e.g. Admin, Coordinator, Member)"
                    )
                } else if (initialMember != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Role (${initialMember.role}) can only be modified by another Admin.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSubmit(name, email, role)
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
