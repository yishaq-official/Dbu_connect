package com.dbuconnect.presentation.screens.events

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.dbuconnect.data.models.RsvpStatus
import com.dbuconnect.data.models.isOngoing
import com.dbuconnect.data.models.isPast
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.DbuCardDefaults
import com.dbuconnect.presentation.components.EmptyStateView
import com.dbuconnect.presentation.theme.*
import com.dbuconnect.presentation.viewmodels.EventsViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailScreen(
    eventId: String,
    onBack: () -> Unit,
    viewModel: EventsViewModel = hiltViewModel()
) {
    val event by remember(eventId) {
        viewModel.observeEvent(eventId)
    }.collectAsState(initial = null)
    val rsvpFeedback by viewModel.rsvpFeedback.collectAsState()
    val pendingRsvpIds by viewModel.pendingRsvpIds.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    RsvpFeedbackSnackbarEffect(
        feedback = rsvpFeedback,
        snackbarHostState = snackbarHostState,
        onClear = { viewModel.clearRsvpFeedback() },
        onRetry = { id, status -> viewModel.rsvp(id, status) }
    )

    val dateFormat = remember { SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Event Details",
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 19.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundWhite),
                modifier = Modifier.shadow(elevation = 2.dp, spotColor = Color.Black.copy(alpha = 0.05f))
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            val currentEvent = event
            if (currentEvent != null) {
                val isPast = currentEvent.isPast()
                Surface(
                    color = BackgroundWhite,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EventAttendeeSummary(
                            attendeeCount = currentEvent.attendeeCount,
                            attendeesFromDept = currentEvent.attendeesFromDept,
                            isPast = isPast,
                            modifier = Modifier.weight(1f)
                        )
                        EventRsvpButton(
                            isGoing = currentEvent.rsvpStatus == RsvpStatus.GOING,
                            isPast = isPast,
                            isPending = currentEvent.id in pendingRsvpIds,
                            onClick = { viewModel.toggleRsvp(currentEvent) }
                        )
                    }
                }
            }
        },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        val currentEvent = event
        if (currentEvent == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    icon = Icons.Outlined.EventBusy,
                    title = "Event not found",
                    description = "This event may have been removed or is still loading.",
                    primaryActionText = "Go Back",
                    onPrimaryAction = onBack
                )
            }
        } else {
            val isPast = currentEvent.isPast()
            val isOngoing = currentEvent.isOngoing()
            val timeRange = remember(currentEvent.dateTime, currentEvent.endTime) {
                val start = timeFormat.format(Date(currentEvent.dateTime))
                val end = currentEvent.endTime?.let { timeFormat.format(Date(it)) }
                if (end != null) "$start – $end" else start
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
            ) {
                Box {
                    AsyncImage(
                        model = currentEvent.imageUrl,
                        contentDescription = currentEvent.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                    )
                    EventStatusBadge(
                        isOngoing = isOngoing,
                        isPast = isPast,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BackgroundPrimary)
                        .padding(20.dp)
                ) {
                    if (currentEvent.tags.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            currentEvent.tags.forEach { tag ->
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
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    Text(
                        text = currentEvent.title,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        lineHeight = 32.sp
                    )

                    EventOrganizerLine(
                        organizerName = currentEvent.organizerName,
                        modifier = Modifier.padding(top = 10.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Prominent attendee count card
                    DbuCard(
                        elevation = DbuCardDefaults.Elevation,
                        border = DbuCardDefaults.border(isMuted = isPast),
                        contentPadding = DbuCardDefaults.ContentPadding
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isPast) SurfaceMuted else PrimaryGreenContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Group,
                                        contentDescription = "Attendees",
                                        tint = if (isPast) TextSecondary else PrimaryGreenDark,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = if (isPast) {
                                        "${currentEvent.attendeeCount} attended"
                                    } else {
                                        "${currentEvent.attendeeCount} going"
                                    },
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                if (currentEvent.attendeesFromDept > 0) {
                                    Text(
                                        text = "${currentEvent.attendeesFromDept} from your major",
                                        fontSize = 13.sp,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    DbuCard(
                        elevation = DbuCardDefaults.Elevation,
                        border = DbuCardDefaults.border(isMuted = isPast),
                        contentPadding = DbuCardDefaults.FeaturedContentPadding
                    ) {
                        EventInfoRow(
                            icon = Icons.Outlined.CalendarMonth,
                            label = "Date",
                            value = dateFormat.format(Date(currentEvent.dateTime))
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        EventInfoRow(
                            icon = Icons.Outlined.Schedule,
                            label = "Time",
                            value = timeRange
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        EventInfoRow(
                            icon = Icons.Outlined.LocationOn,
                            label = "Location",
                            value = currentEvent.location
                        )
                    }

                    if (currentEvent.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "About this event",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = currentEvent.description,
                            fontSize = 15.sp,
                            color = TextSecondary,
                            lineHeight = 22.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
