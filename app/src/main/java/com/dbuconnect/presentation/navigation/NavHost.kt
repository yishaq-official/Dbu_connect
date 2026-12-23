package com.dbuconnect.presentation.navigation

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dbuconnect.presentation.components.FloatingBarItem
import com.dbuconnect.presentation.components.FloatingBottomBar
import com.dbuconnect.presentation.components.NetworkStatusViewModel
import com.dbuconnect.presentation.components.OfflineBanner
import com.dbuconnect.presentation.screens.auth.LoginScreen
import com.dbuconnect.presentation.screens.auth.SignUpScreen
import com.dbuconnect.presentation.screens.chat.ChatScreen
import com.dbuconnect.presentation.screens.discover.DiscoverScreen
import com.dbuconnect.presentation.screens.discover.AllStudentsScreen
import com.dbuconnect.presentation.screens.discover.FiltersScreen
import com.dbuconnect.presentation.screens.campus.CampusHubScreen
import com.dbuconnect.presentation.screens.events.EventDetailScreen
import com.dbuconnect.presentation.screens.friends.FriendsScreen
import com.dbuconnect.presentation.screens.messages.MessagesScreen
import com.dbuconnect.presentation.screens.studygroups.CreateStudyGroupScreen
import com.dbuconnect.presentation.screens.studygroups.StudyGroupsScreen
import com.dbuconnect.presentation.viewmodels.EventsViewModel
import com.dbuconnect.presentation.screens.onboarding.OnboardingScreen
import com.dbuconnect.presentation.screens.profile.BlockedUsersScreen
import com.dbuconnect.presentation.screens.profile.EditProfileScreen
import com.dbuconnect.presentation.screens.profile.HelpSupportScreen
import com.dbuconnect.presentation.screens.profile.ProfileScreen
import com.dbuconnect.presentation.screens.profile.SettingsScreen
import com.dbuconnect.presentation.screens.setup.ProfileSetupScreen
import com.dbuconnect.presentation.screens.notifications.NotificationsScreen
import com.dbuconnect.data.models.NotificationType
import com.dbuconnect.presentation.theme.*
import com.dbuconnect.presentation.viewmodels.DiscoverViewModel
import com.dbuconnect.presentation.viewmodels.FriendsViewModel
import com.dbuconnect.presentation.viewmodels.MessagesViewModel
import com.dbuconnect.presentation.viewmodels.StartupViewModel

@Composable
private fun StartupRouterScreen(
    navController: NavHostController,
    viewModel: StartupViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state) {
        if (!state.isReady) return@LaunchedEffect

        val destination = when {
            !state.onboardingCompleted -> Screen.Onboarding.route
            !state.isLoggedIn -> Screen.Login.route
            !state.isProfileComplete -> Screen.ProfileSetup.route
            else -> Screen.Discover.route
        }

        navController.navigate(destination) {
            popUpTo(Screen.Splash.route) { inclusive = true }
            launchSingleTop = true
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = PrimaryGreen)
    }
}

@Composable
fun DBUConnectNavHost(
    navController: NavHostController = rememberNavController(),
    startDestination: String = Screen.Splash.route
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // Show bottom bar only on main tabs
    val showBottomBar = currentDestination?.route in listOf(
        Screen.Discover.route,
        Screen.Friends.route,
        Screen.Messages.route,
        Screen.Events.route,
        Screen.Profile.route
    )

    // Global network connectivity monitor for offline awareness banner (#20)
    val networkStatusViewModel: NetworkStatusViewModel = hiltViewModel()
    val isOnline by networkStatusViewModel.isOnline.collectAsState()

    // Activity-scoped, so the Messages & Friends tab badges stay current on every main tab
    val messagesBadgeViewModel: MessagesViewModel = hiltViewModel()
    val unreadMessages by messagesBadgeViewModel.totalUnread.collectAsState()
    val friendsBadgeViewModel: FriendsViewModel = hiltViewModel()
    val pendingFriendRequests by friendsBadgeViewModel.pendingIncomingCount.collectAsState()
    // Refresh the badge only while a main tab is showing and the app is in the foreground
    LifecycleStartEffect(showBottomBar) {
        if (showBottomBar) {
            messagesBadgeViewModel.startPolling(MessagesViewModel.BADGE_POLL_INTERVAL_MS)
        }
        onStopOrDispose { messagesBadgeViewModel.stopPolling() }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                val selectedRoute = BottomNavItem.entries.firstOrNull { item ->
                    currentDestination?.hierarchy?.any { it.route == item.route } == true
                }?.route
                FloatingBottomBar(
                    items = BottomNavItem.entries.map { item ->
                        val badge = when (item) {
                            BottomNavItem.MESSAGES -> unreadMessages
                            BottomNavItem.FRIENDS -> pendingFriendRequests
                            else -> 0
                        }
                        FloatingBarItem(
                            key = item.route,
                            label = item.label,
                            selectedIcon = item.selectedIcon,
                            unselectedIcon = item.unselectedIcon,
                            badgeCount = badge
                        )
                    },
                    selectedKey = selectedRoute,
                    onItemClick = { item ->
                        navController.navigate(item.key) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                // The pill bar already sits above the system navigation bar, so the tab
                // screens must not add that space again (it left an empty band above the bar)
                .then(
                    if (showBottomBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier
                )
        ) {
            OfflineBanner(isOffline = !isOnline)
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.weight(1f)
            ) {
            // Startup router
            composable(Screen.Splash.route) {
                StartupRouterScreen(navController = navController)
            }

            // Onboarding
            composable(Screen.Onboarding.route) {
                OnboardingScreen(
                    onComplete = {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(Screen.Onboarding.route) { inclusive = true }
                        }
                    }
                )
            }

            // Login
            composable(Screen.Login.route) {
                LoginScreen(
                    onLoginSuccess = { isProfileComplete ->
                        val destination = if (isProfileComplete) {
                            Screen.Discover.route
                        } else {
                            Screen.ProfileSetup.route
                        }

                        navController.navigate(destination) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onNavigateToSignUp = {
                        navController.navigate(Screen.SignUp.route)
                    }
                )
            }

            // Sign Up
            composable(Screen.SignUp.route) {
                SignUpScreen(
                    onSignUpSuccess = {
                        navController.navigate(Screen.ProfileSetup.route) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            // Profile Setup
            composable(Screen.ProfileSetup.route) {
                ProfileSetupScreen(
                    onComplete = {
                        navController.navigate(Screen.Discover.route) {
                            popUpTo(Screen.ProfileSetup.route) { inclusive = true }
                        }
                    }
                )
            }

            // Discover
            composable(Screen.Discover.route) {
                // Issue #12: Scope DiscoverViewModel to the parent back stack entry
                // so Filters and Discover share the same instance
                val parentEntry = remember(it) {
                    navController.getBackStackEntry(Screen.Discover.route)
                }
                val discoverViewModel: DiscoverViewModel = hiltViewModel(parentEntry)

                DiscoverScreen(
                    viewModel = discoverViewModel,
                    onOpenFilters = { navController.navigate(Screen.Filters.route) },
                    onNavigateToNotifications = { navController.navigate(Screen.Notifications.route) },
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                    onMessageStudent = { matchId ->
                        navController.navigate(Screen.Chat.createRoute(matchId))
                    },
                    onOpenMessages = { navigateToMainTab(navController, Screen.Messages.route) },
                    onNavigateToEditProfile = { navController.navigate(Screen.EditProfile.route) },
                    onOpenEvent = { eventId ->
                        navController.navigate(Screen.EventDetail.createRoute(eventId))
                    },
                    onOpenStudyGroups = { navController.navigate(Screen.StudyGroups.route) },
                    onOpenEventsHub = { navigateToMainTab(navController, Screen.Events.route) },
                    onOpenAllStudents = { navController.navigate(Screen.AllStudents.route) }
                )
            }

            // Filters - Issue #12: share DiscoverViewModel with Discover screen
            composable(Screen.Filters.route) {
                val parentEntry = remember(it) {
                    navController.getBackStackEntry(Screen.Discover.route)
                }
                val discoverViewModel: DiscoverViewModel = hiltViewModel(parentEntry)

                FiltersScreen(
                    viewModel = discoverViewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            // All Students ("See All" on the Discover rows): shares DiscoverViewModel with Discover
            composable(Screen.AllStudents.route) {
                val parentEntry = remember(it) {
                    navController.getBackStackEntry(Screen.Discover.route)
                }
                val discoverViewModel: DiscoverViewModel = hiltViewModel(parentEntry)

                AllStudentsScreen(
                    viewModel = discoverViewModel,
                    onBack = { navController.popBackStack() },
                    onMessageStudent = { matchId ->
                        navController.navigate(Screen.Chat.createRoute(matchId))
                    },
                    onOpenMessages = { navigateToMainTab(navController, Screen.Messages.route) }
                )
            }

            // Friends & Requests
            composable(Screen.Friends.route) {
                FriendsScreen(
                    onChatClick = { matchId ->
                        navController.navigate(Screen.Chat.createRoute(matchId))
                    },
                    onDiscoverClick = {
                        navController.navigate(Screen.Discover.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToNotifications = { navController.navigate(Screen.Notifications.route) },
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) }
                )
            }

            // Messages
            composable(Screen.Messages.route) {
                MessagesScreen(
                    onChatClick = { matchId ->
                        navController.navigate(Screen.Chat.createRoute(matchId))
                    },
                    onOpenConnections = { navigateToMainTab(navController, Screen.Friends.route) },
                    onNavigateToNotifications = { navController.navigate(Screen.Notifications.route) },
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) }
                )
            }

            // Notifications
            composable(Screen.Notifications.route) {
                NotificationsScreen(
                    onNotificationClick = { notification ->
                        when (notification.type) {
                            NotificationType.REQUEST_ACCEPTED,
                            NotificationType.MUTUAL_LIKE,
                            NotificationType.NEW_MESSAGE -> {
                                val chatId = notification.relatedId
                                if (chatId.isNotBlank()) {
                                    navController.navigate(Screen.Chat.createRoute(chatId))
                                } else {
                                    navigateToMainTab(navController, Screen.Messages.route)
                                }
                            }
                            NotificationType.STUDY_GROUP_MENTION -> {
                                val groupId = notification.relatedId
                                if (groupId.isNotBlank()) {
                                    navController.navigate(Screen.StudyGroupChat.createRoute(groupId))
                                }
                            }
                            NotificationType.FRIEND_REQUEST -> {
                                navController.navigate(Screen.Friends.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                            else -> Unit
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            // Chat
            composable(
                route = Screen.Chat.route,
                arguments = listOf(navArgument("matchId") { type = NavType.StringType })
            ) { backStackEntry ->
                ChatScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            // Events & Study Groups Campus Hub
            composable(Screen.Events.route) { backStackEntry ->
                val createdStudyGroupMessage by backStackEntry.savedStateHandle
                    .getStateFlow<String?>(KEY_CREATED_STUDY_GROUP_MESSAGE, null)
                    .collectAsState()

                CampusHubScreen(
                    onNavigateToCreateEvent = {
                        navController.navigate(Screen.CreateEvent.route)
                    },
                    onNavigateToEditProfile = {
                        navController.navigate(Screen.EditProfile.route)
                    },
                    onEventClick = { eventId ->
                        navController.navigate(Screen.EventDetail.createRoute(eventId))
                    },
                    onNavigateToCreateStudyGroup = {
                        navController.navigate(Screen.CreateStudyGroup.route)
                    },
                    onOpenStudyGroupChat = { groupId ->
                        navController.navigate(Screen.StudyGroupChat.createRoute(groupId))
                    },
                    onNavigateToNotifications = {
                        navController.navigate(Screen.Notifications.route)
                    },
                    onNavigateToSettings = {
                        navController.navigate(Screen.Settings.route)
                    },
                    createdStudyGroupMessage = createdStudyGroupMessage,
                    onClearCreatedStudyGroupMessage = {
                        backStackEntry.savedStateHandle.remove<String>(KEY_CREATED_STUDY_GROUP_MESSAGE)
                    }
                )
            }

            // Direct Study Groups route
            composable(Screen.StudyGroups.route) { backStackEntry ->
                val createdStudyGroupMessage by backStackEntry.savedStateHandle
                    .getStateFlow<String?>(KEY_CREATED_STUDY_GROUP_MESSAGE, null)
                    .collectAsState()

                StudyGroupsScreen(
                    onBack = { navController.popBackStack() },
                    onNavigateToEditProfile = {
                        navController.navigate(Screen.EditProfile.route)
                    },
                    onNavigateToCreateStudyGroup = {
                        navController.navigate(Screen.CreateStudyGroup.route)
                    },
                    onOpenStudyGroupChat = { groupId ->
                        navController.navigate(Screen.StudyGroupChat.createRoute(groupId))
                    },
                    createdGroupMessage = createdStudyGroupMessage,
                    onClearCreatedGroupMessage = {
                        backStackEntry.savedStateHandle.remove<String>(KEY_CREATED_STUDY_GROUP_MESSAGE)
                    }
                )
            }

            composable(
                route = Screen.StudyGroupChat.route,
                arguments = listOf(navArgument("groupId") { type = NavType.StringType })
            ) {
                com.dbuconnect.presentation.screens.studygroups.StudyGroupChatScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Screen.CreateStudyGroup.route) {
                CreateStudyGroupScreen(
                    onBack = { navController.popBackStack() },
                    onGroupCreated = { created ->
                        val label = if (created.courseCode.isNotBlank()) {
                            "${created.courseCode} • ${created.title}"
                        } else {
                            created.title
                        }
                        navController.previousBackStackEntry?.savedStateHandle?.set(
                            KEY_CREATED_STUDY_GROUP_MESSAGE,
                            "Created $label — you're a member!"
                        )
                        navController.popBackStack()
                    }
                )
            }

            composable(
                route = Screen.EventDetail.route,
                arguments = listOf(navArgument("eventId") { type = NavType.StringType })
            ) { backStackEntry ->
                val eventId = backStackEntry.arguments?.getString("eventId") ?: ""
                val parentEntry = remember(backStackEntry) {
                    runCatching { navController.getBackStackEntry(Screen.Events.route) }.getOrNull()
                }
                val eventsViewModel: EventsViewModel = if (parentEntry != null) {
                    hiltViewModel(parentEntry)
                } else {
                    hiltViewModel()
                }

                EventDetailScreen(
                    eventId = eventId,
                    onBack = { navController.popBackStack() },
                    viewModel = eventsViewModel
                )
            }

            composable(Screen.CreateEvent.route) {
                com.dbuconnect.presentation.screens.events.CreateEventScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            // Profile
            composable(Screen.Profile.route) { backStackEntry ->
                val profileUpdatedMessage by backStackEntry.savedStateHandle
                    .getStateFlow<String?>(KEY_PROFILE_UPDATED_MESSAGE, null)
                    .collectAsState()

                ProfileScreen(
                    onNavigateToEditProfile = { navController.navigate(Screen.EditProfile.route) },
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                    onNavigateToHelpSupport = { navController.navigate(Screen.HelpSupport.route) },
                    onNavigateToFriends = { navigateToMainTab(navController, Screen.Friends.route) },
                    onNavigateToStudyGroups = { navController.navigate(Screen.StudyGroups.route) },
                    onNavigateToEvents = { navigateToMainTab(navController, Screen.Events.route) },
                    profileUpdatedMessage = profileUpdatedMessage,
                    onClearProfileUpdatedMessage = {
                        backStackEntry.savedStateHandle.remove<String>(KEY_PROFILE_UPDATED_MESSAGE)
                    },
                    onLogout = {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.EditProfile.route) {
                EditProfileScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.previousBackStackEntry?.savedStateHandle?.set(
                            KEY_PROFILE_UPDATED_MESSAGE,
                            "Profile updated"
                        )
                        navController.popBackStack()
                    }
                )
            }

            // Settings
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onNavigateToBlockedUsers = { navController.navigate(Screen.BlockedUsers.route) },
                    onLogout = {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.BlockedUsers.route) {
                BlockedUsersScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Screen.HelpSupport.route) {
                HelpSupportScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }
        }
    }
}

private fun navigateToMainTab(
    navController: NavHostController,
    route: String
) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

private const val KEY_CREATED_STUDY_GROUP_MESSAGE = "created_study_group_message"
private const val KEY_PROFILE_UPDATED_MESSAGE = "profile_updated_message"
