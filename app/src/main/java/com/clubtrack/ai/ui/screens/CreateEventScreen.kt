package com.clubtrack.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clubtrack.ai.ui.components.CustomTextField
import com.clubtrack.ai.ui.components.ErrorBanner
import com.clubtrack.ai.ui.components.TopHeader
import com.clubtrack.ai.ui.theme.ButtonShape
import com.clubtrack.ai.ui.theme.CardShape
import com.clubtrack.ai.ui.viewmodels.EventsViewModel

@Composable
fun CreateEventScreen(
    eventsViewModel: EventsViewModel,
    onBackClick: () -> Unit,
    onEventCreated: (String) -> Unit
) {
    val uiState by eventsViewModel.uiState.collectAsState()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("2026-04-20") }
    var time by remember { mutableStateOf("11:00 AM") }
    var venue by remember { mutableStateOf("Main Auditorium") }
    var category by remember { mutableStateOf("Workshop") }
    var organizer by remember { mutableStateOf("TechSphere Coordinator") }
    var expectedParticipants by remember { mutableStateOf("100") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopHeader(
                title = "Create New Event",
                subtitle = "Fill in the event details for TechSphere",
                showBackButton = true,
                onBackClick = onBackClick
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {

                    val combinedError = errorMessage ?: uiState.errorMessage
                    if (combinedError != null) {
                        ErrorBanner(
                            message = combinedError,
                            onDismiss = {
                                errorMessage = null
                                eventsViewModel.clearErrorMessage()
                            }
                        )
                    }

                    CustomTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            errorMessage = null
                            eventsViewModel.clearErrorMessage()
                        },
                        label = "Event Title *"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    CustomTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = "Description",
                        isSingleLine = false,
                        minLines = 3
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    CustomTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = "Date (YYYY-MM-DD)"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    CustomTextField(
                        value = time,
                        onValueChange = { time = it },
                        label = "Time (e.g. 10:00 AM)"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    CustomTextField(
                        value = venue,
                        onValueChange = { venue = it },
                        label = "Venue / Location"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    CustomTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = "Category (e.g. Workshop, Hackathon, Fest)"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    CustomTextField(
                        value = organizer,
                        onValueChange = { organizer = it },
                        label = "Organizer Name / Club Lead"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    CustomTextField(
                        value = expectedParticipants,
                        onValueChange = { expectedParticipants = it },
                        label = "Expected Participants Capacity"
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = {
                            if (title.isBlank()) {
                                errorMessage = "Please enter an Event Title"
                                return@Button
                            }
                            val count = expectedParticipants.toIntOrNull() ?: 50
                            eventsViewModel.createEvent(
                                title = title,
                                description = description,
                                date = date,
                                time = time,
                                venue = venue,
                                category = category,
                                organizer = organizer,
                                expectedParticipants = count,
                                onCreated = onEventCreated
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = ButtonShape,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        enabled = !uiState.isSubmitting
                    ) {
                        if (uiState.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text(
                                text = "Save & Publish Event",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
