package com.clubtrack.ai.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.clubtrack.ai.ui.screens.AiPlannerScreen
import com.clubtrack.ai.ui.screens.CreateEventScreen
import com.clubtrack.ai.ui.screens.DashboardScreen
import com.clubtrack.ai.ui.screens.EventDetailScreen
import com.clubtrack.ai.ui.screens.EventsScreen
import com.clubtrack.ai.ui.screens.LoginScreen
import com.clubtrack.ai.ui.screens.MembersScreen
import com.clubtrack.ai.ui.screens.RegisterScreen
import com.clubtrack.ai.ui.screens.TasksScreen
import com.clubtrack.ai.ui.viewmodels.AiPlannerViewModel
import com.clubtrack.ai.ui.viewmodels.AuthViewModel
import com.clubtrack.ai.ui.viewmodels.DashboardViewModel
import com.clubtrack.ai.ui.viewmodels.EventsViewModel
import com.clubtrack.ai.ui.viewmodels.MembersViewModel
import com.clubtrack.ai.ui.viewmodels.TasksViewModel

@Composable
fun MainAppNavGraph(
    navController: NavHostController = rememberNavController(),
    authViewModel: AuthViewModel,
    dashboardViewModel: DashboardViewModel,
    eventsViewModel: EventsViewModel,
    tasksViewModel: TasksViewModel,
    membersViewModel: MembersViewModel,
    aiPlannerViewModel: AiPlannerViewModel
) {
    val authState by authViewModel.uiState.collectAsState()
    val startDestination = remember {
        if (authState.currentUser != null) Screen.MainDashboard.route else Screen.Login.route
    }

    LaunchedEffect(authState.currentUser) {
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        if (authState.currentUser == null &&
            currentRoute != null &&
            currentRoute != Screen.Login.route &&
            currentRoute != Screen.Register.route
        ) {
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Login.route) {
            LoginScreen(
                authViewModel = authViewModel,
                onLoginSuccess = {
                    navController.navigate(Screen.MainDashboard.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onNavigateToRegister = {
                    authViewModel.clearError()
                    navController.navigate(Screen.Register.route)
                }
            )
        }

        composable(Screen.Register.route) {
            RegisterScreen(
                authViewModel = authViewModel,
                onRegisterSuccess = {
                    navController.navigate(Screen.MainDashboard.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateToLogin = {
                    authViewModel.clearError()
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.MainDashboard.route) {
            MainContainerScreen(
                dashboardViewModel = dashboardViewModel,
                eventsViewModel = eventsViewModel,
                tasksViewModel = tasksViewModel,
                membersViewModel = membersViewModel,
                aiPlannerViewModel = aiPlannerViewModel,
                authViewModel = authViewModel,
                onNavigateToCreateEvent = { navController.navigate(Screen.CreateEvent.route) },
                onNavigateToAiPlanner = { navController.navigate(Screen.AiPlanner.route) },
                onNavigateToEventDetail = { eventId ->
                    navController.navigate(Screen.EventDetail.createRoute(eventId))
                },
                onLogout = {
                    authViewModel.logout {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
            )
        }

        composable(Screen.CreateEvent.route) {
            CreateEventScreen(
                eventsViewModel = eventsViewModel,
                onBackClick = { navController.popBackStack() },
                onEventCreated = { eventId ->
                    navController.popBackStack()
                    navController.navigate(Screen.EventDetail.createRoute(eventId))
                }
            )
        }

        composable(
            route = Screen.EventDetail.route,
            arguments = listOf(navArgument("eventId") { type = NavType.StringType })
        ) { backStackEntry ->
            val eventId = backStackEntry.arguments?.getString("eventId") ?: ""
            EventDetailScreen(
                eventId = eventId,
                eventsViewModel = eventsViewModel,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(Screen.AiPlanner.route) {
            AiPlannerScreen(
                aiPlannerViewModel = aiPlannerViewModel,
                onBackClick = { navController.popBackStack() },
                onNavigateToEvents = {
                    navController.navigate(Screen.MainDashboard.route)
                },
                onNavigateToTasks = {
                    navController.navigate(Screen.MainDashboard.route)
                }
            )
        }
    }
}

@Composable
fun MainContainerScreen(
    dashboardViewModel: DashboardViewModel,
    eventsViewModel: EventsViewModel,
    tasksViewModel: TasksViewModel,
    membersViewModel: MembersViewModel,
    aiPlannerViewModel: AiPlannerViewModel,
    authViewModel: AuthViewModel,
    onNavigateToCreateEvent: () -> Unit,
    onNavigateToAiPlanner: () -> Unit,
    onNavigateToEventDetail: (String) -> Unit,
    onLogout: () -> Unit
) {
    var selectedTab by remember { mutableStateOf<BottomTab>(BottomTab.Home) }

    Scaffold(
        bottomBar = {
            AppBottomNavigationBar(
                currentRoute = selectedTab.route,
                onTabSelected = { tab -> selectedTab = tab }
            )
        }
    ) { paddingValues ->
        androidx.compose.foundation.layout.Box(modifier = Modifier.padding(paddingValues)) {
            when (selectedTab) {
                BottomTab.Home -> DashboardScreen(
                    dashboardViewModel = dashboardViewModel,
                    onNavigateToCreateEvent = onNavigateToCreateEvent,
                    onNavigateToEvents = { selectedTab = BottomTab.Events },
                    onNavigateToTasks = { selectedTab = BottomTab.Tasks },
                    onNavigateToMembers = { selectedTab = BottomTab.Members },
                    onNavigateToAiPlanner = onNavigateToAiPlanner,
                    onNavigateToEventDetail = onNavigateToEventDetail,
                    onLogout = onLogout
                )
                BottomTab.Events -> EventsScreen(
                    eventsViewModel = eventsViewModel,
                    onNavigateToCreateEvent = onNavigateToCreateEvent,
                    onNavigateToEventDetail = onNavigateToEventDetail
                )
                BottomTab.Tasks -> TasksScreen(
                    tasksViewModel = tasksViewModel
                )
                BottomTab.Members -> MembersScreen(
                    membersViewModel = membersViewModel
                )
            }
        }
    }
}
