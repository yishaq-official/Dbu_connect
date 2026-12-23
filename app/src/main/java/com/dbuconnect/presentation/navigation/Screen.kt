package com.dbuconnect.presentation.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Onboarding : Screen("onboarding")
    data object Login : Screen("login")
    data object SignUp : Screen("signup")
    data object ProfileSetup : Screen("profile_setup")
    data object Home : Screen("home")
    data object Discover : Screen("discover")
    data object Filters : Screen("filters")
    data object AllStudents : Screen("discover/students")
    data object Friends : Screen("friends")
    data object Messages : Screen("messages")
    data object Chat : Screen("chat/{matchId}") {
        fun createRoute(matchId: String) = "chat/$matchId"
    }
    data object Events : Screen("events")
    data object StudyGroups : Screen("study_groups")
    data object StudyGroupChat : Screen("study_group_chat/{groupId}") {
        fun createRoute(groupId: String) = "study_group_chat/$groupId"
    }
    data object CreateStudyGroup : Screen("create_study_group")
    data object CreateEvent : Screen("create_event")
    data object EventDetail : Screen("event/{eventId}") {
        fun createRoute(eventId: String) = "event/$eventId"
    }
    data object Profile : Screen("profile")
    data object EditProfile : Screen("edit_profile")
    data object Settings : Screen("settings")
    data object BlockedUsers : Screen("blocked_users")
    data object HelpSupport : Screen("help_support")
    data object Notifications : Screen("notifications")
    data object VideoCall : Screen("video_call/{matchId}/{isOutgoing}") {
        fun createRoute(matchId: String, isOutgoing: Boolean) = "video_call/$matchId/$isOutgoing"
    }
}

enum class BottomNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DISCOVER("discover", "Discover", Icons.Filled.Explore, Icons.Outlined.Explore),
    FRIENDS("friends", "Friends", Icons.Filled.People, Icons.Outlined.People),
    MESSAGES("messages", "Messages", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    EVENTS("events", "Events", Icons.Filled.Event, Icons.Outlined.Event),
    PROFILE("profile", "Profile", Icons.Filled.Person, Icons.Outlined.Person)
}
