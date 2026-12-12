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
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dbuconnect.presentation.screens.auth.LoginScreen
import com.dbuconnect.presentation.screens.auth.SignUpScreen
import com.dbuconnect.presentation.screens.chat.ChatScreen
import com.dbuconnect.presentation.screens.chat.VideoCallScreen
import com.dbuconnect.presentation.screens.discover.DiscoverScreen
import com.dbuconnect.presentation.screens.discover.FiltersScreen
import com.dbuconnect.presentation.screens.campus.CampusHubScreen
import com.dbuconnect.presentation.screens.events.EventDetailScreen
import com.dbuconnect.presentation.screens.studygroups.CreateStudyGroupScreen
import com.dbuconnect.presentation.screens.studygroups.StudyGroupsScreen
import com.dbuconnect.presentation.viewmodels.EventsViewModel
import com.dbuconnect.presentation.screens.matches.MatchSuccessScreen
import com.dbuconnect.presentation.screens.matches.MatchesScreen
import com.dbuconnect.presentation.screens.onboarding.OnboardingScreen
import com.dbuconnect.presentation.screens.profile.ProfileScreen
import com.dbuconnect.presentation.screens.profile.SettingsScreen
import com.dbuconnect.presentation.screens.setup.ProfileSetupScreen
import com.dbuconnect.presentation.screens.notifications.NotificationsScreen
import com.dbuconnect.data.models.NotificationType
import com.dbuconnect.presentation.theme.*
import com.dbuconnect.presentation.viewmodels.DiscoverViewModel
import com.dbuconnect.presentation.viewmodels.StartupViewModel
import com.dbuconnect.presentation.viewmodels.EDIT_PROFILE_STEP_ARG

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
            // Issue #8: "Browse first" users go straight to Discover (limited mode)
            !state.isProfileComplete && !state.isLimitedBrowsing -> Screen.ProfileSetup.route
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
        Screen.Matches.route,
        Screen.Events.route,
        Screen.Profile.route
    )

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = BackgroundWhite,
                    contentColor = PrimaryGreen,
                    tonalElevation = 0.dp
                ) {
                    BottomNavItem.entries.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = PrimaryGreen,
                                selectedTextColor = PrimaryGreen,
                                unselectedIconColor = TextTertiary,
                                unselectedTextColor = TextTertiary,
                                indicatorColor = PrimaryGreenContainer
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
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
                    },
                    // Issue #8: limited browsing before full profile setup
                    onBrowseFirst = {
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
                    onMatchFound = { matchId ->
                        navController.navigate(Screen.MatchSuccess.createRoute(matchId))
                    },
                    onNavigateToNotifications = { navController.navigate(Screen.Notifications.route) },
                    onCompleteProfile = { navController.navigate(Screen.EditProfile.route) },
                    onImproveProfile = { step -> navController.navigate(Screen.EditProfile.createRoute(step)) }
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

            // Matches
            composable(Screen.Matches.route) {
                MatchesScreen(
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
                    onNavigateToNotifications = { navController.navigate(Screen.Notifications.route) }
                )
            }

            // Notifications
            composable(Screen.Notifications.route) {
                NotificationsScreen(
                    onNotificationClick = { notification ->
                        if (notification.type == NotificationType.MUTUAL_LIKE || notification.type == NotificationType.NEW_MESSAGE) {
                            notification.relatedId?.let { matchId ->
                                navController.navigate(Screen.Chat.createRoute(matchId))
                            }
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
                    onBack = { navController.popBackStack() },
                    onStartVideoCall = { matchId ->
                        navController.navigate(Screen.VideoCall.createRoute(matchId, true))
                    },
                    onCompleteProfile = { navController.navigate(Screen.EditProfile.route) }
                )
            }

            // Video Call
            composable(
                route = Screen.VideoCall.route,
                arguments = listOf(
                    navArgument("matchId") { type = NavType.StringType },
                    navArgument("isOutgoing") { type = NavType.BoolType }
                )
            ) {
                VideoCallScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            // Match Success - Issue #13: pass real match data via nav args
            composable(
                route = Screen.MatchSuccess.route,
                arguments = listOf(navArgument("matchId") { type = NavType.StringType })
            ) { backStackEntry ->
                val matchId = backStackEntry.arguments?.getString("matchId") ?: ""
                // Issue #10: MatchSuccessViewModel loads both avatars from Room by matchId.
                // Both actions land on Discover-or-Chat idempotently, so a double tap or
                // back press can never pop Discover itself or reopen the celebration.
                MatchSuccessScreen(
                    onSendMessage = {
                        navController.navigate(Screen.Chat.createRoute(matchId)) {
                            popUpTo(Screen.Discover.route)
                            launchSingleTop = true
                        }
                    },
                    onKeepBrowsing = { navController.popBackStack(Screen.Discover.route, inclusive = false) }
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
                    createdGroupMessage = createdStudyGroupMessage,
                    onClearCreatedGroupMessage = {
                        backStackEntry.savedStateHandle.remove<String>(KEY_CREATED_STUDY_GROUP_MESSAGE)
                    }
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
            composable(Screen.Profile.route) {
                ProfileScreen(
                    onNavigateToEditProfile = { navController.navigate(Screen.EditProfile.route) },
                    onImproveProfile = { step -> navController.navigate(Screen.EditProfile.createRoute(step)) },
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                    onLogout = {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            // Issue #12: optional "step" argument (defaults to 0) so the nudge can open the first missing field
            composable(
                route = Screen.EditProfile.ROUTE_PATTERN,
                arguments = listOf(
                    navArgument(EDIT_PROFILE_STEP_ARG) {
                        type = NavType.IntType
                        defaultValue = 0
                    }
                )
            ) {
                ProfileSetupScreen(
                    onComplete = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }

            // Settings
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onLogout = {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
        }
    }
}

private const val KEY_CREATED_STUDY_GROUP_MESSAGE = "created_study_group_message"
