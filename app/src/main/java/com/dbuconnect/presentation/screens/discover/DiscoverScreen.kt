package com.dbuconnect.presentation.screens.discover

import android.content.ActivityNotFoundException
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.dbuconnect.data.models.ConnectionStatus
import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.FilterSettings
import com.dbuconnect.data.models.ProfileCard
import com.dbuconnect.data.models.RsvpStatus
import com.dbuconnect.data.models.User
import com.dbuconnect.presentation.common.UiState
import com.dbuconnect.presentation.components.DBUChip
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.DbuCardDefaults
import com.dbuconnect.presentation.components.DbuMainHeader
import com.dbuconnect.presentation.components.DiscoverEventsSkeleton
import com.dbuconnect.presentation.components.DiscoverFeedSkeleton
import com.dbuconnect.presentation.components.EmptyStateView
import com.dbuconnect.presentation.components.PrimaryButton
import com.dbuconnect.presentation.components.SecondaryButton
import com.dbuconnect.presentation.components.rememberShimmerBrush
import com.dbuconnect.presentation.theme.AccentPink
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.BorderFocused
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenContainer
import com.dbuconnect.presentation.theme.PrimaryGreenDark
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.SurfaceMuted
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.TextTertiary
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.ConnectionFeedback
import com.dbuconnect.presentation.viewmodels.DiscoverEventSections
import com.dbuconnect.presentation.viewmodels.DiscoverQuickFilter
import com.dbuconnect.presentation.viewmodels.DiscoverSections
import com.dbuconnect.presentation.viewmodels.DiscoverViewModel
import com.dbuconnect.presentation.viewmodels.NotificationsViewModel
import com.dbuconnect.presentation.viewmodels.RsvpFeedback
import com.dbuconnect.presentation.util.buildAddToCalendarIntent
import kotlinx.coroutines.launch
import com.dbuconnect.presentation.viewmodels.buildDiscoverSections
import com.dbuconnect.presentation.viewmodels.countSharedInterests

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    onOpenFilters: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onMessageStudent: (String) -> Unit = {},
    onOpenMessages: () -> Unit = {},
    onNavigateToEditProfile: () -> Unit = {},
    onOpenEvent: (String) -> Unit = {},
    onOpenStudyGroups: () -> Unit = {},
    onOpenEventsHub: () -> Unit = {},
    onOpenAllStudents: () -> Unit = {},
    viewModel: DiscoverViewModel = hiltViewModel(),
    notificationsViewModel: NotificationsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val sections by viewModel.sections.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val quickFilter by viewModel.quickFilter.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val pendingUserIds by viewModel.pendingUserIds.collectAsState()
    val connectionFeedback by viewModel.connectionFeedback.collectAsState()
    val hasActiveFilters by viewModel.hasActiveFilters.collectAsState()
    val friendsByUserId by viewModel.friendsByUserId.collectAsState()
    val eventSections by viewModel.eventSections.collectAsState()
    val isLoadingEvents by viewModel.isLoadingEvents.collectAsState()
    val pendingEventIds by viewModel.pendingEventIds.collectAsState()
    val eventFeedback by viewModel.eventFeedback.collectAsState()
    val unreadNotificationsCount by notificationsViewModel.unreadCount.collectAsState()

    var selectedStudentId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedStudent = remember(selectedStudentId, sections) {
        selectedStudentId?.let { userId ->
            sections.allMatchingStudents.find { it.userId == userId }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    ConnectionFeedbackSnackbarEffect(
        feedback = connectionFeedback,
        snackbarHostState = snackbarHostState,
        onClear = viewModel::clearFeedback,
        onRetry = viewModel::retryConnectRequest
    )

    EventRsvpSnackbarEffect(
        feedback = eventFeedback,
        snackbarHostState = snackbarHostState,
        onClear = viewModel::clearEventFeedback,
        onRetry = viewModel::retryEventRsvp
    )

    Scaffold(
        topBar = {
            DbuMainHeader(
                title = "Discover",
                unreadNotificationsCount = unreadNotificationsCount,
                onNavigateToNotifications = onNavigateToNotifications,
                onNavigateToSettings = onNavigateToSettings,
                icon = Icons.Outlined.School
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        DiscoverFeedBody(
            uiState = uiState,
            sections = sections,
            isRefreshing = isRefreshing,
            searchQuery = searchQuery,
            quickFilter = quickFilter,
            hasActiveFilters = hasActiveFilters,
            currentUser = currentUser,
            pendingUserIds = pendingUserIds,
            onRefresh = viewModel::refreshStudents,
            onRetryLoad = viewModel::loadCards,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onSelectQuickFilter = viewModel::selectQuickFilter,
            onClearAllFilters = viewModel::clearAllFilters,
            onNavigateToEditProfile = onNavigateToEditProfile,
            onStudentClick = { selectedStudentId = it.userId },
            onConnect = { student -> viewModel.sendConnectRequest(student) },
            onCancelRequest = viewModel::cancelConnectRequest,
            onAcceptRequest = { student -> viewModel.respondToStudentRequest(student, accept = true) },
            onDeclineRequest = { student -> viewModel.respondToStudentRequest(student, accept = false) },
            onMessage = { student ->
                val match = friendsByUserId[student.userId]
                if (match != null) {
                    onMessageStudent(match.id)
                } else {
                    onOpenMessages()
                }
            },
            onHideStudent = { student -> viewModel.hideStudent(student.userId) },
            eventSections = eventSections,
            isLoadingEvents = isLoadingEvents,
            onEventClick = { event -> onOpenEvent(event.id) },
            pendingEventIds = pendingEventIds,
            onToggleInterested = viewModel::toggleInterested,
            onToggleGoing = viewModel::toggleGoing,
            onAddToCalendar = { event ->
                val opened = try {
                    context.startActivity(buildAddToCalendarIntent(event))
                    true
                } catch (_: ActivityNotFoundException) {
                    false
                }
                if (!opened) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            message = "No calendar app found to add this event.",
                            duration = SnackbarDuration.Short
                        )
                    }
                }
            },
            onOpenStudyGroups = onOpenStudyGroups,
            onOpenEventsHub = onOpenEventsHub,
            onOpenAllStudents = onOpenAllStudents,
            modifier = Modifier.padding(paddingValues)
        )
    }

    if (selectedStudent != null) {
        StudentProfileSheet(
            student = selectedStudent,
            sharedInterestsCount = countSharedInterests(selectedStudent, currentUser),
            isPending = selectedStudent.userId in pendingUserIds,
            onDismiss = { selectedStudentId = null },
            onSendRequest = { note ->
                viewModel.sendConnectRequest(selectedStudent, note)
            },
            onCancelRequest = {
                viewModel.cancelConnectRequest(selectedStudent)
            },
            onAcceptRequest = {
                viewModel.respondToStudentRequest(selectedStudent, accept = true)
            },
            onDeclineRequest = {
                viewModel.respondToStudentRequest(selectedStudent, accept = false)
                selectedStudentId = null
            },
            onMessage = {
                selectedStudentId = null
                val match = friendsByUserId[selectedStudent.userId]
                if (match != null) {
                    onMessageStudent(match.id)
                } else {
                    onOpenMessages()
                }
            },
            onHideStudent = {
                viewModel.hideStudent(selectedStudent.userId)
                selectedStudentId = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DiscoverFeedBody(
    uiState: UiState<List<ProfileCard>>,
    sections: DiscoverSections,
    isRefreshing: Boolean,
    searchQuery: String,
    quickFilter: DiscoverQuickFilter,
    hasActiveFilters: Boolean,
    currentUser: User?,
    pendingUserIds: Set<String>,
    onRefresh: () -> Unit,
    onRetryLoad: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectQuickFilter: (DiscoverQuickFilter) -> Unit,
    onClearAllFilters: () -> Unit,
    onNavigateToEditProfile: () -> Unit,
    onStudentClick: (ProfileCard) -> Unit,
    onConnect: (ProfileCard) -> Unit,
    onCancelRequest: (ProfileCard) -> Unit,
    onAcceptRequest: (ProfileCard) -> Unit,
    onDeclineRequest: (ProfileCard) -> Unit,
    onMessage: (ProfileCard) -> Unit,
    onHideStudent: (ProfileCard) -> Unit,
    modifier: Modifier = Modifier,
    eventSections: DiscoverEventSections = DiscoverEventSections(),
    isLoadingEvents: Boolean = false,
    onEventClick: (Event) -> Unit = {},
    pendingEventIds: Set<String> = emptySet(),
    onToggleInterested: (Event) -> Unit = {},
    onToggleGoing: (Event) -> Unit = {},
    onAddToCalendar: (Event) -> Unit = {},
    onOpenStudyGroups: () -> Unit = {},
    onOpenEventsHub: () -> Unit = {},
    onOpenAllStudents: () -> Unit = {}
) {
    val loadingShimmerBrush = if (uiState is UiState.Loading) rememberShimmerBrush() else null
    // Search and student filters only apply to students, so events step aside while they are active.
    val showEvents = !hasActiveFilters
    val showEventsSkeleton = showEvents && isLoadingEvents && eventSections.isEmpty
    val headlineEvents = if (showEvents) {
        listOfNotNull(eventSections.trending) + eventSections.featured
    } else {
        emptyList()
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 16.dp, bottom = 100.dp, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "discover_search_bar") {
                DiscoverSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange
                )
            }

            item(key = "discover_quick_filters") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 20.dp)
                ) {
                    items(DiscoverQuickFilter.entries, key = { "quick_${it.name}" }) { filter ->
                        val isSelected = if (filter == DiscoverQuickFilter.ALL) {
                            !hasActiveFilters
                        } else {
                            quickFilter == filter
                        }
                        DBUChip(
                            label = filter.label,
                            selected = isSelected,
                            onClick = {
                                if (filter == DiscoverQuickFilter.ALL) {
                                    onClearAllFilters()
                                } else {
                                    onSelectQuickFilter(filter)
                                }
                            }
                        )
                    }
                    // Shortcuts that open other screens; they never change the student filters.
                    item(key = "nav_study_groups") {
                        DiscoverNavChip(
                            label = "Study Groups",
                            icon = Icons.Outlined.Groups,
                            onClick = onOpenStudyGroups
                        )
                    }
                    item(key = "nav_events_hub") {
                        DiscoverNavChip(
                            label = "Events Hub",
                            icon = Icons.Outlined.Event,
                            onClick = onOpenEventsHub
                        )
                    }
                }
            }

            if (sections.recommended.isNotEmpty()) {
                item(key = "recommended_header") {
                    DiscoverSectionHeader(
                        title = "Recommended Profiles",
                        onSeeAll = onOpenAllStudents
                    )
                }
                item(key = "recommended_row") {
                    DiscoverStudentRow(
                        students = sections.recommended,
                        keyPrefix = "recommended",
                        pendingUserIds = pendingUserIds,
                        onStudentClick = onStudentClick,
                        onConnect = onConnect,
                        onCancelRequest = onCancelRequest,
                        onAcceptRequest = onAcceptRequest,
                        onMessage = onMessage
                    )
                }
            }

            if (showEventsSkeleton) {
                item(key = "discover_events_skeleton") {
                    DiscoverEventsSkeleton()
                }
            } else if (headlineEvents.isNotEmpty()) {
                item(key = "discover_events_header") {
                    DiscoverSectionHeader(title = "Discover Campus Events & Posts")
                }

                eventSections.trending?.let { trending ->
                    item(key = "discover_event_trending_${trending.id}") {
                        val isPending = trending.id in pendingEventIds
                        val isGoing = trending.rsvpStatus == RsvpStatus.GOING
                        TrendingEventCard(
                            event = trending,
                            onClick = { onEventClick(trending) }
                        ) {
                            // Hidden once registered, so tapping it can't cancel a registration.
                            if (!isGoing) {
                                EventInterestedButton(
                                    isInterested = trending.rsvpStatus == RsvpStatus.INTERESTED,
                                    isPending = isPending,
                                    onClick = { onToggleInterested(trending) },
                                    onDarkBackground = true
                                )
                            }
                            EventGoingButton(
                                isGoing = isGoing,
                                isPending = isPending,
                                idleLabel = "Register",
                                onClick = { onToggleGoing(trending) },
                                onDarkBackground = true
                            )
                        }
                    }
                }

                items(
                    items = eventSections.featured,
                    key = { "discover_event_featured_${it.id}" }
                ) { event ->
                    DiscoverEventCard(
                        event = event,
                        onClick = { onEventClick(event) }
                    ) {
                        EventAddToCalendarButton(onClick = { onAddToCalendar(event) })
                    }
                }
            }

            if (showEvents && !showEventsSkeleton && eventSections.upcoming.isNotEmpty()) {
                item(key = "discover_upcoming_header") {
                    DiscoverSectionHeader(title = "Upcoming Event Posts")
                }

                items(
                    items = eventSections.upcoming,
                    key = { "discover_event_upcoming_${it.id}" }
                ) { event ->
                    val isPending = event.id in pendingEventIds
                    UpcomingEventRow(
                        event = event,
                        onClick = { onEventClick(event) }
                    ) {
                        EventInterestedIconButton(
                            isInterested = event.rsvpStatus == RsvpStatus.INTERESTED,
                            isPending = isPending,
                            onClick = { onToggleInterested(event) }
                        )
                        EventGoingButton(
                            isGoing = event.rsvpStatus == RsvpStatus.GOING,
                            isPending = isPending,
                            idleLabel = "Join Event",
                            onClick = { onToggleGoing(event) }
                        )
                    }
                }
            }

            item(key = "discover_students_header") {
                DiscoverSectionHeader(
                    title = "Students on Campus",
                    subtitle = "Find classmates to study, collaborate, or chat with"
                )
            }

            when (uiState) {
                is UiState.Loading -> {
                    item(key = "discover_skeleton") {
                        DiscoverFeedSkeleton(brush = loadingShimmerBrush ?: rememberShimmerBrush())
                    }
                }

                is UiState.Error -> {
                    item(key = "discover_error") {
                        EmptyStateView(
                            icon = Icons.Outlined.CloudOff,
                            title = "Could not load students",
                            description = "Check your connection and try again.",
                            primaryActionText = "Retry",
                            onPrimaryAction = onRetryLoad,
                            compact = true
                        )
                    }
                }

                else -> {
                    val missingDepartment = quickFilter == DiscoverQuickFilter.MY_DEPARTMENT &&
                        currentUser?.department.isNullOrBlank()
                    val missingYear = quickFilter == DiscoverQuickFilter.SAME_YEAR &&
                        (currentUser?.year ?: 0) <= 0

                    if (missingDepartment || missingYear) {
                        item(key = "discover_missing_profile_field") {
                            EmptyStateView(
                                icon = Icons.Outlined.School,
                                title = if (missingDepartment) "Department not set" else "Academic year not set",
                                description = if (missingDepartment) {
                                    "Add your department in Profile to discover classmates from your major."
                                } else {
                                    "Set your year in Profile to discover students in the same year."
                                },
                                primaryActionText = "Edit Profile",
                                onPrimaryAction = onNavigateToEditProfile,
                                secondaryActionText = "Clear Filters",
                                onSecondaryAction = onClearAllFilters,
                                compact = true
                            )
                        }
                    } else if (sections.allMatchingStudents.isEmpty()) {
                        item(key = "discover_empty") {
                            if (hasActiveFilters) {
                                EmptyStateView(
                                    icon = Icons.Outlined.FilterAltOff,
                                    title = "No matching students",
                                    description = "Try broadening your search, quick filter, or department filters.",
                                    primaryActionText = "Clear Filters",
                                    onPrimaryAction = onClearAllFilters,
                                    compact = true
                                )
                            } else {
                                EmptyStateView(
                                    icon = Icons.Outlined.PeopleOutline,
                                    title = "No students to show yet",
                                    description = "Pull to refresh or check back soon as more DBU students join.",
                                    primaryActionText = "Refresh",
                                    onPrimaryAction = onRefresh,
                                    compact = true
                                )
                            }
                        }
                    } else {
                        if (sections.departmentHighlights.isNotEmpty()) {
                            val hasUserDept = !currentUser?.department.isNullOrBlank() &&
                                sections.departmentHighlights.any {
                                    it.department.equals(currentUser?.department, ignoreCase = true)
                                }
                            item(key = "spotlight_header") {
                                DiscoverSectionHeader(
                                    title = if (hasUserDept) "From Your Department" else "Suggested Classmates",
                                    subtitle = "People you may know on campus"
                                )
                            }

                            item(key = "spotlight_carousel") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(end = 8.dp)
                                ) {
                                    items(
                                        sections.departmentHighlights,
                                        key = { "spotlight_${it.userId}" }
                                    ) { student ->
                                        SpotlightStudentCard(
                                            student = student,
                                            sharedInterestsCount = countSharedInterests(student, currentUser),
                                            isPending = student.userId in pendingUserIds,
                                            onClick = { onStudentClick(student) },
                                            onConnect = { onConnect(student) },
                                            onCancelRequest = { onCancelRequest(student) },
                                            onAccept = { onAcceptRequest(student) },
                                            onMessage = { onMessage(student) },
                                            modifier = if (sections.departmentHighlights.size == 1) {
                                                Modifier.fillParentMaxWidth()
                                            } else {
                                                Modifier.width(178.dp)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (sections.gridHighlights.isNotEmpty()) {
                            item(key = "grid_header") {
                                DiscoverSectionHeader(
                                    title = "Explore Campus",
                                    subtitle = "Students across DBU majors"
                                )
                            }

                            val rows = sections.gridHighlights.chunked(2)
                            items(
                                items = rows,
                                key = { row -> "grid_row_${row.joinToString("_") { it.userId }}" }
                            ) { rowStudents ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowStudents.forEach { student ->
                                        DiscoverGridCard(
                                            student = student,
                                            isPending = student.userId in pendingUserIds,
                                            onClick = { onStudentClick(student) },
                                            onConnect = { onConnect(student) },
                                            onCancelRequest = { onCancelRequest(student) },
                                            onAccept = { onAcceptRequest(student) },
                                            onMessage = { onMessage(student) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowStudents.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        if (sections.directoryStudents.isNotEmpty()) {
                            item(key = "directory_header") {
                                val hasAbove = sections.departmentHighlights.isNotEmpty() ||
                                    sections.gridHighlights.isNotEmpty()
                                DiscoverSectionHeader(
                                    title = if (hasAbove) "More Students on Campus" else "DBU Students (${sections.directoryStudents.size})",
                                    subtitle = if (hasAbove) "Connect to study, collaborate, or chat" else "Tap any card for full profile"
                                )
                            }

                            items(
                                items = sections.directoryStudents,
                                key = { "directory_${it.userId}" }
                            ) { student ->
                                DiscoverDirectoryCard(
                                    student = student,
                                    sharedInterestsCount = countSharedInterests(student, currentUser),
                                    isPending = student.userId in pendingUserIds,
                                    onClick = { onStudentClick(student) },
                                    onConnect = { onConnect(student) },
                                    onCancelRequest = { onCancelRequest(student) },
                                    onAccept = { onAcceptRequest(student) },
                                    onDecline = { onDeclineRequest(student) },
                                    onMessage = { onMessage(student) },
                                    onHide = { onHideStudent(student) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverSearchBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = {
            Text(
                text = "Search name, major, or interests...",
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 14.sp
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search students",
                tint = TextSecondary
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear search",
                        tint = TextSecondary
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BorderFocused,
            unfocusedBorderColor = BorderDefault,
            focusedContainerColor = BackgroundWhite,
            unfocusedContainerColor = BackgroundWhite,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            cursorColor = PrimaryGreen
        )
    )
}

@Composable
private fun DiscoverNavChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PrimaryGreen,
                modifier = Modifier.size(18.dp)
            )
        },
        shape = RoundedCornerShape(50),
        // A light green tint keeps TextPrimary readable on both light and dark backgrounds.
        colors = AssistChipDefaults.assistChipColors(
            containerColor = PrimaryGreen.copy(alpha = 0.14f),
            labelColor = TextPrimary
        ),
        border = AssistChipDefaults.assistChipBorder(
            enabled = true,
            borderColor = PrimaryGreen.copy(alpha = 0.5f)
        )
    )
}

@Composable
private fun DiscoverSectionHeader(
    title: String,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }
        if (onSeeAll != null) {
            TextButton(onClick = onSeeAll) {
                Text(
                    text = "See All",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
                )
            }
        }
    }
}

@Composable
private fun SpotlightStudentCard(
    student: ProfileCard,
    sharedInterestsCount: Int,
    isPending: Boolean,
    onClick: () -> Unit,
    onConnect: () -> Unit,
    onCancelRequest: () -> Unit,
    onAccept: () -> Unit,
    onMessage: () -> Unit,
    modifier: Modifier = Modifier.width(178.dp)
) {
    val accentGreen = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen

    DbuCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp)
        ) {
            AsyncImage(
                model = student.photoUrl,
                contentDescription = "${student.name}'s photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                        )
                    )
            )
            if (student.year > 0) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Yr ${student.year}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = formatStudentTitle(student.name, student.age),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = student.department.ifBlank { "DBU Student" },
                fontSize = 12.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when {
                    sharedInterestsCount > 0 -> "$sharedInterestsCount shared interests"
                    student.intent.isNotBlank() -> student.intent
                    else -> "DBU Student"
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (sharedInterestsCount > 0) accentGreen else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
            CompactConnectionButton(
                status = student.connectionStatus,
                isPending = isPending,
                onConnect = onConnect,
                onCancelRequest = onCancelRequest,
                onAccept = onAccept,
                onMessage = onMessage,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DiscoverGridCard(
    student: ProfileCard,
    isPending: Boolean,
    onClick: () -> Unit,
    onConnect: () -> Unit,
    onCancelRequest: () -> Unit,
    onAccept: () -> Unit,
    onMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    DbuCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
        ) {
            AsyncImage(
                model = student.photoUrl,
                contentDescription = "${student.name}'s photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            )
            if (student.intent.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = PrimaryGreen.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = student.intent,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = formatStudentTitle(student.name, student.age),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatDiscoverAcademicInfo(student.department, student.year, shortYear = true),
                fontSize = 12.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
            CompactConnectionButton(
                status = student.connectionStatus,
                isPending = isPending,
                onConnect = onConnect,
                onCancelRequest = onCancelRequest,
                onAccept = onAccept,
                onMessage = onMessage,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun DiscoverDirectoryCard(
    student: ProfileCard,
    sharedInterestsCount: Int,
    isPending: Boolean,
    onClick: () -> Unit,
    onConnect: () -> Unit,
    onCancelRequest: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onMessage: () -> Unit,
    onHide: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val accentGreen = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen

    DbuCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            AsyncImage(
                model = student.photoUrl,
                contentDescription = "${student.name}'s photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(SurfaceMuted)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatStudentTitle(student.name, student.age),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (student.username.isNotBlank()) {
                    Text(
                        text = "@${student.username}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = accentGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = formatDiscoverAcademicInfo(student.department, student.year, shortYear = false),
                    fontSize = 13.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (student.intent.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isAppInDarkTheme) PrimaryGreen.copy(alpha = 0.2f) else PrimaryGreenContainer
                    ) {
                        Text(
                            text = student.intent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreenDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "More options",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Hide suggestion") },
                        leadingIcon = {
                            Icon(Icons.Outlined.VisibilityOff, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onHide()
                        }
                    )
                }
            }
        }

        if (student.bio.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = student.bio,
                fontSize = 13.sp,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 19.sp
            )
        }

        if (student.interests.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                student.interests.take(3).forEach { interest ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SurfaceMuted
                    ) {
                        Text(
                            text = interest,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = BorderDefault.copy(alpha = 0.5f))
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = when {
                    student.connectionStatus == ConnectionStatus.REQUEST_RECEIVED -> "Sent you a request"
                    sharedInterestsCount > 0 -> "$sharedInterestsCount shared interests"
                    else -> "DBU Campus"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (sharedInterestsCount > 0 || student.connectionStatus == ConnectionStatus.REQUEST_RECEIVED) {
                    accentGreen
                } else {
                    TextSecondary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            when (student.connectionStatus) {
                ConnectionStatus.REQUEST_RECEIVED -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { if (!isPending) onDecline() },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BorderDefault),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Decline", fontSize = 13.sp, color = TextSecondary)
                        }
                        Button(
                            onClick = { if (!isPending) onAccept() },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryGreen,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Accept", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LocalContentColor.current)
                            if (isPending) {
                                Spacer(modifier = Modifier.width(6.dp))
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                else -> {
                    CompactConnectionButton(
                        status = student.connectionStatus,
                        isPending = isPending,
                        onConnect = onConnect,
                        onCancelRequest = onCancelRequest,
                        onAccept = onAccept,
                        onMessage = onMessage
                    )
                }
            }
        }
    }
}

@Composable
internal fun CompactConnectionButton(
    status: ConnectionStatus,
    isPending: Boolean,
    onConnect: () -> Unit,
    onCancelRequest: () -> Unit,
    onAccept: () -> Unit,
    onMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeGreenText = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreenDark
    val tonalContainer = if (isAppInDarkTheme) {
        PrimaryGreen.copy(alpha = 0.2f)
    } else {
        PrimaryGreenContainer
    }

    when (status) {
        ConnectionStatus.NONE -> {
            Button(
                onClick = { if (!isPending) onConnect() },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = modifier.height(36.dp)
            ) {
                if (isPending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Connect", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LocalContentColor.current)
                }
            }
        }

        ConnectionStatus.REQUEST_SENT -> {
            OutlinedButton(
                onClick = { if (!isPending) onCancelRequest() },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BorderDefault),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SurfaceMuted.copy(alpha = 0.55f),
                    contentColor = TextSecondary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = modifier.height(36.dp)
            ) {
                if (isPending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = TextSecondary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Requested", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        ConnectionStatus.REQUEST_RECEIVED -> {
            Button(
                onClick = { if (!isPending) onAccept() },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = modifier.height(36.dp)
            ) {
                if (isPending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Text("Accept", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LocalContentColor.current)
                }
            }
        }

        ConnectionStatus.CONNECTED -> {
            OutlinedButton(
                onClick = onMessage,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = tonalContainer,
                    contentColor = activeGreenText
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = modifier.height(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Message", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StudentProfileSheet(
    student: ProfileCard,
    sharedInterestsCount: Int,
    isPending: Boolean,
    onDismiss: () -> Unit,
    onSendRequest: (String) -> Unit,
    onCancelRequest: () -> Unit,
    onAcceptRequest: () -> Unit,
    onDeclineRequest: () -> Unit,
    onMessage: () -> Unit,
    onHideStudent: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var introNote by remember(student.userId) { mutableStateOf("") }
    val gallery = remember(student) {
        student.photos.ifEmpty { listOf(student.photoUrl) }
    }
    val pagerState = rememberPagerState(pageCount = { gallery.size })
    val accentGreen = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BackgroundWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    AsyncImage(
                        model = gallery[page],
                        contentDescription = "${student.name}'s photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (gallery.size > 1) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(gallery.size) { index ->
                            Box(
                                modifier = Modifier
                                    .size(if (pagerState.currentPage == index) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (pagerState.currentPage == index) Color.White else Color.White.copy(alpha = 0.5f)
                                    )
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatStudentTitle(student.name, student.age),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    if (student.username.isNotBlank()) {
                        Text(
                            text = "@${student.username}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentGreen
                        )
                    }
                    Text(
                        text = formatDiscoverAcademicInfo(student.department, student.year, shortYear = false),
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                }
                if (student.intent.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isAppInDarkTheme) PrimaryGreen.copy(alpha = 0.2f) else PrimaryGreenContainer
                    ) {
                        Text(
                            text = student.intent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreenDark,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (sharedInterestsCount > 0) {
                Text(
                    text = "$sharedInterestsCount shared interests with you",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentGreen
                )
            }

            if (student.bio.isNotBlank()) {
                Text(
                    text = student.bio,
                    fontSize = 14.sp,
                    color = TextPrimary,
                    lineHeight = 20.sp
                )
            }

            if (student.interests.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    student.interests.forEach { interest ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SurfaceMuted
                        ) {
                            Text(
                                text = interest,
                                fontSize = 12.sp,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = BorderDefault.copy(alpha = 0.5f))

            when (student.connectionStatus) {
                ConnectionStatus.NONE -> {
                    OutlinedTextField(
                        value = introNote,
                        onValueChange = { if (it.length <= 120) introNote = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Intro Note (Optional)") },
                        placeholder = { Text("e.g. Hey, saw we're both studying CS!", color = TextTertiary) },
                        supportingText = { Text("${introNote.length}/120", color = TextSecondary) },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BorderFocused,
                            unfocusedBorderColor = BorderDefault,
                            focusedContainerColor = BackgroundPrimary,
                            unfocusedContainerColor = BackgroundPrimary,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    PrimaryButton(
                        text = if (isPending) "Sending Request..." else "Send Connection Request",
                        isLoading = isPending,
                        onClick = { onSendRequest(introNote) }
                    )
                }

                ConnectionStatus.REQUEST_SENT -> {
                    SecondaryButton(
                        text = if (isPending) "Canceling..." else "Cancel Connection Request",
                        enabled = !isPending,
                        onClick = onCancelRequest
                    )
                }

                ConnectionStatus.REQUEST_RECEIVED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SecondaryButton(
                            text = "Decline",
                            enabled = !isPending,
                            onClick = onDeclineRequest,
                            modifier = Modifier.weight(1f)
                        )
                        PrimaryButton(
                            text = "Accept",
                            isLoading = isPending,
                            onClick = onAcceptRequest,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                ConnectionStatus.CONNECTED -> {
                    PrimaryButton(
                        text = "Message ${student.name}",
                        onClick = onMessage
                    )
                }
            }

            if (student.connectionStatus != ConnectionStatus.CONNECTED) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = onHideStudent) {
                        Text(
                            text = "Hide from Discover",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ConnectionFeedbackSnackbarEffect(
    feedback: ConnectionFeedback?,
    snackbarHostState: SnackbarHostState,
    onClear: () -> Unit,
    onRetry: (String) -> Unit
) {
    LaunchedEffect(feedback) {
        val current = feedback ?: return@LaunchedEffect
        try {
            val result = snackbarHostState.showSnackbar(
                message = current.message,
                actionLabel = if (current.isError && current.retryUserId != null) "Retry" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && current.retryUserId != null) {
                onRetry(current.retryUserId)
            }
        } finally {
            onClear()
        }
    }
}

@Composable
private fun EventRsvpSnackbarEffect(
    feedback: RsvpFeedback?,
    snackbarHostState: SnackbarHostState,
    onClear: () -> Unit,
    onRetry: (String, RsvpStatus) -> Unit
) {
    LaunchedEffect(feedback) {
        val current = feedback ?: return@LaunchedEffect
        try {
            val canRetry = current.isError && current.retryEventId != null && current.retryStatus != null
            val result = snackbarHostState.showSnackbar(
                message = current.message,
                actionLabel = if (canRetry) "Retry" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && canRetry) {
                onRetry(current.retryEventId!!, current.retryStatus!!)
            }
        } finally {
            onClear()
        }
    }
}

private val previewDiscoverStudents = listOf(
    ProfileCard(
        id = "p0",
        userId = "u0",
        photoUrl = "",
        name = "Kirubel Worku",
        age = 21,
        department = "Computer Science",
        year = 3,
        interests = listOf("Technology", "Coffee", "Algorithms"),
        bio = "CS junior building Android apps and prepping for data structures.",
        intent = "Study Buddy",
        connectionStatus = ConnectionStatus.NONE
    ),
    ProfileCard(
        id = "p1",
        userId = "u1",
        photoUrl = "",
        name = "Abel Tekle",
        age = 22,
        department = "Computer Science",
        year = 3,
        interests = listOf("Technology", "Coffee"),
        bio = "Coding at Computing Lab every afternoon.",
        intent = "Friends",
        connectionStatus = ConnectionStatus.REQUEST_SENT
    ),
    ProfileCard(
        id = "p2",
        userId = "u2",
        photoUrl = "",
        name = "Senait Hailu",
        age = 22,
        department = "Law (LLB)",
        year = 4,
        interests = listOf("Debate", "Reading", "Volunteering"),
        bio = "Future lawyer who loves campus debates.",
        intent = "Friends",
        connectionStatus = ConnectionStatus.REQUEST_RECEIVED,
        pendingRequestId = "req_1"
    ),
    ProfileCard(
        id = "p3",
        userId = "u3",
        photoUrl = "",
        name = "Gelila Birhanu",
        age = 21,
        department = "Medicine (MBBS)",
        year = 3,
        interests = listOf("Music", "Fitness", "Coffee"),
        bio = "Med student at Asrat Woldeyes campus.",
        intent = "Friends",
        connectionStatus = ConnectionStatus.CONNECTED
    ),
    ProfileCard(
        id = "p4",
        userId = "u4",
        photoUrl = "",
        name = "Bethlehem Kassahun",
        age = 20,
        department = "Accounting",
        year = 2,
        interests = listOf("Photography", "Reading"),
        bio = "Photography and Ethiopian literature.",
        intent = "Friends",
        connectionStatus = ConnectionStatus.NONE
    ),
    ProfileCard(
        id = "p5",
        userId = "u5",
        photoUrl = "",
        name = "Naod Kassahun",
        age = 23,
        department = "Civil Engineering",
        year = 5,
        interests = listOf("Sports", "Coffee"),
        bio = "Senior structural design student.",
        intent = "Networking",
        connectionStatus = ConnectionStatus.NONE
    ),
    ProfileCard(
        id = "p6",
        userId = "u6",
        photoUrl = "",
        name = "Kidist Lemma",
        age = 20,
        department = "Environmental Science",
        year = 2,
        interests = listOf("Nature", "Volunteering"),
        bio = "Green campus initiatives and hiking.",
        intent = "Friends",
        connectionStatus = ConnectionStatus.NONE
    ),
    ProfileCard(
        id = "p7",
        userId = "u7",
        photoUrl = "",
        name = "Eyerusalem Negash",
        age = 21,
        department = "Pharmacy",
        year = 4,
        interests = listOf("Studying", "Music"),
        bio = "Always down for library sessions.",
        intent = "Study Buddy",
        connectionStatus = ConnectionStatus.NONE
    )
)

private fun formatStudentTitle(name: String, age: Int): String =
    if (age > 0) "$name, $age" else name

internal fun formatDiscoverAcademicInfo(
    department: String,
    year: Int,
    shortYear: Boolean
): String {
    val cleanDept = department.trim()
    val yearLabel = if (shortYear) "Yr $year" else "Year $year"
    return when {
        cleanDept.isNotEmpty() && year > 0 -> "$cleanDept • $yearLabel"
        cleanDept.isNotEmpty() -> cleanDept
        year > 0 -> yearLabel
        else -> "DBU Student"
    }
}

@Preview(name = "Discover Hybrid Light", showBackground = true, heightDp = 900)
@Composable
private fun DiscoverHybridLightPreview() {
    val currentUser = User(
        id = "me",
        name = "Dani",
        age = 21,
        department = "Computer Science",
        year = 3,
        bio = "",
        photos = emptyList(),
        interests = listOf("Technology", "Coffee", "Music"),
        intent = "Friends"
    )
    val sections = buildDiscoverSections(previewDiscoverStudents, currentUser)
    DBUConnectTheme(darkTheme = false) {
        Surface(color = BackgroundPrimary) {
            DiscoverFeedBody(
                uiState = UiState.Success(previewDiscoverStudents),
                sections = sections,
                isRefreshing = false,
                searchQuery = "",
                quickFilter = DiscoverQuickFilter.ALL,
                hasActiveFilters = false,
                currentUser = currentUser,
                pendingUserIds = emptySet(),
                onRefresh = {},
                onRetryLoad = {},
                onSearchQueryChange = {},
                onSelectQuickFilter = {},
                onClearAllFilters = {},
                onNavigateToEditProfile = {},
                onStudentClick = {},
                onConnect = {},
                onCancelRequest = {},
                onAcceptRequest = {},
                onDeclineRequest = {},
                onMessage = {},
                onHideStudent = {}
            )
        }
    }
}

@Preview(
    name = "Discover Hybrid Dark",
    showBackground = true,
    heightDp = 900,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun DiscoverHybridDarkPreview() {
    val currentUser = User(
        id = "me",
        name = "Dani",
        age = 21,
        department = "Computer Science",
        year = 3,
        bio = "",
        photos = emptyList(),
        interests = listOf("Technology", "Coffee", "Music"),
        intent = "Friends"
    )
    val sections = buildDiscoverSections(previewDiscoverStudents, currentUser)
    DBUConnectTheme(darkTheme = true) {
        Surface(color = BackgroundPrimary) {
            DiscoverFeedBody(
                uiState = UiState.Success(previewDiscoverStudents),
                sections = sections,
                isRefreshing = false,
                searchQuery = "",
                quickFilter = DiscoverQuickFilter.ALL,
                hasActiveFilters = false,
                currentUser = currentUser,
                pendingUserIds = emptySet(),
                onRefresh = {},
                onRetryLoad = {},
                onSearchQueryChange = {},
                onSelectQuickFilter = {},
                onClearAllFilters = {},
                onNavigateToEditProfile = {},
                onStudentClick = {},
                onConnect = {},
                onCancelRequest = {},
                onAcceptRequest = {},
                onDeclineRequest = {},
                onMessage = {},
                onHideStudent = {}
            )
        }
    }
}
