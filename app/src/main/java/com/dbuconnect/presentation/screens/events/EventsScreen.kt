package com.dbuconnect.presentation.screens.events

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.EventFilter
import com.dbuconnect.data.models.RsvpStatus
import com.dbuconnect.data.models.isOngoing
import com.dbuconnect.presentation.common.UiState
import com.dbuconnect.presentation.components.DBUChip
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.DbuCardDefaults
import com.dbuconnect.presentation.components.EmptyStateView
import com.dbuconnect.presentation.components.EventCardSkeleton
import com.dbuconnect.presentation.components.EventPoster
import com.dbuconnect.presentation.components.rememberShimmerBrush
import com.dbuconnect.presentation.theme.*
import com.dbuconnect.presentation.viewmodels.EventsViewModel
import com.dbuconnect.presentation.viewmodels.RsvpFeedback
import com.dbuconnect.presentation.viewmodels.discoverOrganizerLabel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsScreen(
    onNavigateToCreateEvent: () -> Unit,
    onNavigateToEditProfile: () -> Unit = {},
    onEventClick: (String) -> Unit = {},
    viewModel: EventsViewModel = hiltViewModel()
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = PrimaryGreenContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.School,
                                    contentDescription = null,
                                    tint = PrimaryGreen,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            "Campus Events",
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 22.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPrimary),
                modifier = Modifier.shadow(elevation = 2.dp, spotColor = Color.Black.copy(alpha = 0.05f))
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (currentUser?.isAdmin == true) {
                FloatingActionButton(
                    onClick = onNavigateToCreateEvent,
                    containerColor = PrimaryGreen,
                    contentColor = Color.White,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Icon(Icons.Filled.Add, "Create Event")
                }
            }
        },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        EventsContent(
            viewModel = viewModel,
            snackbarHostState = snackbarHostState,
            onNavigateToEditProfile = onNavigateToEditProfile,
            onEventClick = onEventClick,
            modifier = Modifier.padding(paddingValues)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsContent(
    modifier: Modifier = Modifier,
    viewModel: EventsViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onNavigateToEditProfile: () -> Unit = {},
    onEventClick: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val sortedEvents by viewModel.sortedEvents.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val refreshError by viewModel.refreshError.collectAsState()
    val rsvpFeedback by viewModel.rsvpFeedback.collectAsState()
    val pendingRsvpIds by viewModel.pendingRsvpIds.collectAsState()
    val showPastEvents by viewModel.showPastEvents.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val selectedTag by viewModel.selectedTag.collectAsState()
    val allTags by viewModel.allTags.collectAsState()
    val isDepartmentMissing by viewModel.isDepartmentMissing.collectAsState()
    val hasActiveFilters by viewModel.hasActiveFilters.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    LaunchedEffect(refreshError) {
        refreshError?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearRefreshError()
        }
    }

    RsvpFeedbackSnackbarEffect(
        feedback = rsvpFeedback,
        snackbarHostState = snackbarHostState,
        onClear = { viewModel.clearRsvpFeedback() },
        onRetry = { eventId, status -> viewModel.rsvp(eventId, status) }
    )

    val upcomingEvents = sortedEvents.upcoming
    val pastEvents = sortedEvents.past
    val loadingShimmerBrush = if (uiState is UiState.Loading) rememberShimmerBrush() else null

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { viewModel.refreshEvents() },
        modifier = modifier.fillMaxSize()
    ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 20.dp,
                    bottom = ListEndClearanceForFab,
                    start = 20.dp,
                    end = 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Filter chips & category tags
                item(key = "category_tags") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 20.dp)
                    ) {
                        items(EventFilter.entries, key = { "filter_${it.name}" }) { filter ->
                            val isSelected = if (filter == EventFilter.ALL) {
                                selectedFilter == EventFilter.ALL && selectedTag == null
                            } else {
                                selectedFilter == filter
                            }
                            DBUChip(
                                label = filter.label,
                                selected = isSelected,
                                onClick = { viewModel.selectFilter(filter) }
                            )
                        }
                        items(allTags, key = { "tag_$it" }) { tag ->
                            DBUChip(
                                label = tag,
                                selected = selectedTag == tag,
                                onClick = { viewModel.selectTag(tag) }
                            )
                        }
                    }
                }

                when (uiState) {
                    is UiState.Loading -> {
                        items(count = 3, key = { "skeleton_$it" }) {
                            if (loadingShimmerBrush != null) {
                                EventCardSkeleton(brush = loadingShimmerBrush)
                            } else {
                                EventCardSkeleton()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item(key = "error_state") {
                            EmptyStateView(
                                icon = Icons.Outlined.CloudOff,
                                title = "Could not load events",
                                description = "Check your connection and try again.",
                                primaryActionText = "Retry",
                                onPrimaryAction = { viewModel.loadEvents() },
                                compact = true
                            )
                        }
                    }
                    else -> {
                        if (isDepartmentMissing) {
                            item(key = "department_missing_state") {
                                EmptyStateView(
                                    icon = Icons.Outlined.School,
                                    title = "Department not set",
                                    description = "Add your department in your profile to see events tailored to your major.",
                                    primaryActionText = "Set Department",
                                    onPrimaryAction = onNavigateToEditProfile,
                                    secondaryActionText = "Clear Filters",
                                    onSecondaryAction = { viewModel.clearFilters() },
                                    compact = true
                                )
                            }
                        } else if (upcomingEvents.isEmpty() && pastEvents.isEmpty()) {
                            item(key = "empty_state") {
                                if (hasActiveFilters) {
                                    val (icon, title, description) = when (selectedFilter) {
                                        EventFilter.THIS_WEEK -> Triple(
                                            Icons.Outlined.EventBusy,
                                            "Nothing scheduled this week",
                                            "There are no campus events happening within the next 7 days."
                                        )
                                        EventFilter.MY_DEPARTMENT -> Triple(
                                            Icons.Outlined.School,
                                            "No department events",
                                            "No events matched ${currentUser?.department ?: "your department"} right now."
                                        )
                                        EventFilter.GOING -> Triple(
                                            Icons.Outlined.BookmarkBorder,
                                            "No RSVPs yet",
                                            "Tap RSVP Now on upcoming campus events to see them listed here."
                                        )
                                        EventFilter.ALL -> Triple(
                                            Icons.Outlined.FilterAltOff,
                                            "No matching events",
                                            "No events matched the selected tag right now."
                                        )
                                    }
                                    EmptyStateView(
                                        icon = icon,
                                        title = title,
                                        description = description,
                                        primaryActionText = "Clear Filters",
                                        onPrimaryAction = { viewModel.clearFilters() },
                                        compact = true
                                    )
                                } else {
                                    EmptyStateView(
                                        icon = Icons.Outlined.Event,
                                        title = "No events yet",
                                        description = "Check back soon for upcoming campus events.",
                                        primaryActionText = "Refresh",
                                        onPrimaryAction = { viewModel.refreshEvents() },
                                        compact = true
                                    )
                                }
                            }
                        } else {
                            if (upcomingEvents.isEmpty()) {
                                item(key = "no_upcoming_state") {
                                    EmptyStateView(
                                        icon = Icons.Outlined.History,
                                        title = "No upcoming events",
                                        description = "All matching events have ended. Check past events below or clear active filters.",
                                        primaryActionText = if (!showPastEvents) "Show Past Events" else null,
                                        onPrimaryAction = if (!showPastEvents) {
                                            { viewModel.toggleShowPastEvents() }
                                        } else {
                                            null
                                        },
                                        secondaryActionText = if (hasActiveFilters) "Clear Filters" else null,
                                        onSecondaryAction = if (hasActiveFilters) {
                                            { viewModel.clearFilters() }
                                        } else {
                                            null
                                        },
                                        compact = true
                                    )
                                }
                            } else {
                                items(upcomingEvents, key = { it.id }) { event ->
                                    EventCard(
                                        event = event,
                                        isPast = false,
                                        isOngoing = event.isOngoing(),
                                        isRsvpPending = event.id in pendingRsvpIds,
                                        onClick = { onEventClick(event.id) },
                                        onRsvp = { viewModel.toggleRsvp(event) }
                                    )
                                }
                            }

                            if (pastEvents.isNotEmpty()) {
                                item(key = "past_events_header") {
                                    PastEventsHeader(
                                        count = pastEvents.size,
                                        expanded = showPastEvents,
                                        onToggle = { viewModel.toggleShowPastEvents() }
                                    )
                                }

                                if (showPastEvents) {
                                    items(pastEvents, key = { "past_${it.id}" }) { event ->
                                        EventCard(
                                            event = event,
                                            isPast = true,
                                            isOngoing = false,
                                            isRsvpPending = false,
                                            onClick = { onEventClick(event.id) },
                                            onRsvp = {}
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
private fun PastEventsHeader(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = BorderDefault.copy(alpha = 0.6f))
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            onClick = onToggle,
            shape = DbuCardDefaults.Shape,
            color = SurfaceMuted,
            border = DbuCardDefaults.border(isMuted = true),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.History,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Past Events ($count)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Hide past events" else "Show past events",
                    tint = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun EventCard(
    event: Event,
    isPast: Boolean,
    isOngoing: Boolean,
    isRsvpPending: Boolean,
    onClick: () -> Unit,
    onRsvp: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    DbuCard(
        onClick = onClick,
        modifier = Modifier.alpha(if (isPast) 0.78f else 1f),
        containerColor = DbuCardDefaults.containerColor(isMuted = false),
        elevation = if (isPast) DbuCardDefaults.MutedElevation else DbuCardDefaults.FeaturedElevation,
        border = DbuCardDefaults.border(isMuted = isPast),
        contentPadding = PaddingValues(0.dp)
    ) {
        Box {
            // Event poster, or the themed placeholder when there is none or it fails to load
            EventPoster(
                imageUrl = event.imageUrl,
                contentDescription = event.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                placeholderIconSize = 48.dp
            )

            EventStatusBadge(
                isOngoing = isOngoing,
                isPast = isPast,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }

        Column(modifier = Modifier.padding(DbuCardDefaults.FeaturedContentPadding)) {
                // Tags
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    event.tags.take(3).forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isPast) SurfaceMuted else PrimaryGreenContainer
                        ) {
                            Text(
                                text = tag,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isPast) TextSecondary else PrimaryGreenDark
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = event.title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 28.sp
                )

                EventOrganizerLine(
                    organizerName = event.organizerName,
                    modifier = Modifier.padding(top = 8.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Date info
                EventInfoRow(
                    icon = Icons.Outlined.CalendarMonth,
                    label = "Date",
                    value = dateFormat.format(Date(event.dateTime))
                )

                Spacer(modifier = Modifier.height(12.dp))

                EventInfoRow(
                    icon = Icons.Outlined.Schedule,
                    label = "Time",
                    value = timeFormat.format(Date(event.dateTime))
                )

                Spacer(modifier = Modifier.height(12.dp))

                EventInfoRow(
                    icon = Icons.Outlined.LocationOn,
                    label = "Location",
                    value = event.location
                )

                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider(color = BorderDefault.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                // Attendees + RSVP
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EventAttendeeSummary(
                        attendeeCount = event.attendeeCount,
                        attendeesFromDept = event.attendeesFromDept,
                        isPast = isPast,
                        modifier = Modifier.weight(1f)
                    )

                    EventRsvpButton(
                        isGoing = event.rsvpStatus == RsvpStatus.GOING,
                        isPast = isPast,
                        isPending = isRsvpPending,
                        onClick = onRsvp
                    )
                }
            }
        }
    }

@Composable
internal fun RsvpFeedbackSnackbarEffect(
    feedback: RsvpFeedback?,
    snackbarHostState: SnackbarHostState,
    onClear: () -> Unit,
    onRetry: (String, RsvpStatus) -> Unit
) {
    LaunchedEffect(feedback) {
        val current = feedback ?: return@LaunchedEffect
        try {
            val result = snackbarHostState.showSnackbar(
                message = current.message,
                actionLabel = if (current.isError && current.retryEventId != null && current.retryStatus != null) {
                    "Retry"
                } else {
                    null
                },
                duration = SnackbarDuration.Short
            )
            if (
                result == SnackbarResult.ActionPerformed &&
                current.retryEventId != null &&
                current.retryStatus != null
            ) {
                onRetry(current.retryEventId, current.retryStatus)
            }
        } finally {
            onClear()
        }
    }
}

@Composable
internal fun EventStatusBadge(
    isOngoing: Boolean,
    isPast: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isOngoing && !isPast) return
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isOngoing) PrimaryGreen else Color.Black.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Text(
            text = if (isOngoing) "Happening Now" else "Ended",
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}

@Composable
internal fun EventAttendeeSummary(
    attendeeCount: Int,
    attendeesFromDept: Int,
    isPast: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isPast) SurfaceMuted else PrimaryGreenContainer.copy(alpha = 0.65f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Group,
                    contentDescription = "Attendees",
                    tint = if (isPast) TextSecondary else PrimaryGreenDark,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isPast) "$attendeeCount attended" else "$attendeeCount going",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isPast) TextSecondary else PrimaryGreenDark
                )
            }
        }
        if (attendeesFromDept > 0) {
            Text(
                text = "Including $attendeesFromDept from your major",
                fontSize = 12.sp,
                color = TextSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

/**
 * Space at the end of a list that sits under the Create FAB (56dp, plus its 8dp padding and
 * the 16dp Scaffold margin), with a 32dp gap, so the last card's buttons scroll clear of it.
 */
internal val ListEndClearanceForFab = 112.dp

@Composable
internal fun EventRsvpButton(
    isGoing: Boolean,
    isPast: Boolean,
    isPending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = { if (!isPending) onClick() },
        enabled = !isPast,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isGoing) PrimaryGreenContainer else PrimaryGreen,
            contentColor = if (isGoing) PrimaryGreenDark else Color.White,
            disabledContainerColor = SurfaceMuted,
            disabledContentColor = TextSecondary
        ),
        modifier = modifier.height(44.dp)
    ) {
        Text(
            text = when {
                isPast -> "Ended"
                isGoing -> "Going ✓"
                else -> "RSVP Now"
            },
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = LocalContentColor.current
        )
        if (isPending && !isPast) {
            Spacer(modifier = Modifier.width(8.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = if (isGoing) PrimaryGreenDark else Color.White
            )
        }
    }
}

/** "Organized by X" with a person icon. Shows nothing when the event has no organizer. */
@Composable
internal fun EventOrganizerLine(
    organizerName: String,
    modifier: Modifier = Modifier
) {
    val label = discoverOrganizerLabel(organizerName)
    if (label.isEmpty()) return
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Person,
            contentDescription = null,
            tint = PrimaryGreen,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun EventInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = SurfaceMuted
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
