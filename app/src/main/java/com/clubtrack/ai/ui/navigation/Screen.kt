package com.clubtrack.ai.ui.navigation

sealed class Screen(val route: String) {
    object Login : Screen("login")
    object Register : Screen("register")
    object MainDashboard : Screen("main_dashboard")
    object CreateEvent : Screen("create_event")
    object EventDetail : Screen("event_detail/{eventId}") {
        fun createRoute(eventId: String) = "event_detail/$eventId"
    }
    object AiPlanner : Screen("ai_planner")
}

sealed class BottomTab(val route: String, val title: String, val iconName: String) {
    object Home : BottomTab("tab_home", "Home", "Home")
    object Events : BottomTab("tab_events", "Events", "Event")
    object Tasks : BottomTab("tab_tasks", "Tasks", "Task")
    object Members : BottomTab("tab_members", "Members", "Group")
}
