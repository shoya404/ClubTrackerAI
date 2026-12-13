package com.clubtrack.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.clubtrack.ai.ui.navigation.MainAppNavGraph
import com.clubtrack.ai.ui.theme.ClubTrackAITheme
import com.clubtrack.ai.ui.viewmodels.AiPlannerViewModel
import com.clubtrack.ai.ui.viewmodels.AiPlannerViewModelFactory
import com.clubtrack.ai.ui.viewmodels.AuthViewModel
import com.clubtrack.ai.ui.viewmodels.AuthViewModelFactory
import com.clubtrack.ai.ui.viewmodels.DashboardViewModel
import com.clubtrack.ai.ui.viewmodels.DashboardViewModelFactory
import com.clubtrack.ai.ui.viewmodels.EventsViewModel
import com.clubtrack.ai.ui.viewmodels.EventsViewModelFactory
import com.clubtrack.ai.ui.viewmodels.MembersViewModel
import com.clubtrack.ai.ui.viewmodels.MembersViewModelFactory
import com.clubtrack.ai.ui.viewmodels.TasksViewModel
import com.clubtrack.ai.ui.viewmodels.TasksViewModelFactory

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as ClubTrackApplication
        val repository = app.repository
        val authManager = app.authManager

        val authViewModel: AuthViewModel by viewModels {
            AuthViewModelFactory(authManager, repository)
        }
        val dashboardViewModel: DashboardViewModel by viewModels {
            DashboardViewModelFactory(repository)
        }
        val eventsViewModel: EventsViewModel by viewModels {
            EventsViewModelFactory(repository)
        }
        val tasksViewModel: TasksViewModel by viewModels {
            TasksViewModelFactory(repository)
        }
        val membersViewModel: MembersViewModel by viewModels {
            MembersViewModelFactory(repository)
        }
        val aiPlannerViewModel: AiPlannerViewModel by viewModels {
            AiPlannerViewModelFactory(repository)
        }

        setContent {
            ClubTrackAITheme {
                MainAppNavGraph(
                    authViewModel = authViewModel,
                    dashboardViewModel = dashboardViewModel,
                    eventsViewModel = eventsViewModel,
                    tasksViewModel = tasksViewModel,
                    membersViewModel = membersViewModel,
                    aiPlannerViewModel = aiPlannerViewModel
                )
            }
        }
    }
}
