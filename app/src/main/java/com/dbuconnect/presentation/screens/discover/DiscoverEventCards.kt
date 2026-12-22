package com.dbuconnect.presentation.screens.discover

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dbuconnect.data.models.Event
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.DbuCardDefaults
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenDark
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.SurfaceMuted
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.discoverEventInfoLine
import com.dbuconnect.presentation.viewmodels.discoverJoinedLabel
import com.dbuconnect.presentation.viewmodels.discoverOrganizerLabel
import com.dbuconnect.presentation.viewmodels.discoverUpcomingInfoLine
import com.dbuconnect.presentation.viewmodels.formatDiscoverEventTime

private val TrendingCardHeight = 260.dp

/**
 * The large "Trending Event" card at the top of Discover.
 *
 * The poster fills the card under a dark gradient, so the white text stays readable
 * in both light and dark mode. [actions] holds the card's buttons (Interested, Register).
 */
@Composable
internal fun TrendingEventCard(
    event: Event,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    nowMillis: Long = System.currentTimeMillis(),
    actions: @Composable RowScope.() -> Unit = {}
) {
    val accent = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
    val infoLine = discoverEventInfoLine(
        organizerName = event.organizerName,
        timeLabel = formatDiscoverEventTime(event.dateTime, event.endTime, nowMillis),
        location = event.location
    )
    val joinedLabel = discoverJoinedLabel(event.attendeeCount)

    DbuCard(
        onClick = onClick,
        modifier = modifier,
        elevation = DbuCardDefaults.FeaturedElevation,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.8f)),
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = TrendingCardHeight)
        ) {
            EventPoster(
                imageUrl = event.imageUrl,
                contentDescription = "${event.title} poster",
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        // Darkest behind the title, info line and buttons, so white text
                        // stays readable on bright posters.
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.15f),
                            0.3f to Color.Black.copy(alpha = 0.4f),
                            0.55f to Color.Black.copy(alpha = 0.72f),
                            1f to Color.Black.copy(alpha = 0.92f)
                        )
                    )
            )

            TrendingBadge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 56.dp, bottom = 16.dp)
            ) {
                Text(
                    text = event.title,
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 26.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (infoLine.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = infoLine,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (joinedLabel.isNotEmpty()) {
                            if (event.attendeePhotos.isNotEmpty()) {
                                AttendeeAvatars(photos = event.attendeePhotos)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = joinedLabel,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendingBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = PrimaryGreen.copy(alpha = 0.92f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.LocalFireDepartment,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Trending Event",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Event poster with a themed placeholder. The placeholder shows when the event has no
 * poster and stays visible behind the image while it loads or if it fails to load.
 */
@Composable
internal fun EventPoster(
    imageUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    placeholderIconSize: Dp = 40.dp
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(PrimaryGreenDark, PrimaryGreen, PrimaryGreenLight))
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Event,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(placeholderIconSize)
        )
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** Up to 3 overlapping attendee photos, as returned by the events RPC. */
@Composable
internal fun AttendeeAvatars(
    photos: List<String>,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 26.dp,
    overlap: Dp = 9.dp,
    ringColor: Color = Color.White
) {
    val shown = photos.take(3)
    if (shown.isEmpty()) return
    val step = avatarSize - overlap
    Box(
        modifier = modifier
            .height(avatarSize)
            .width(avatarSize + step * (shown.size - 1))
    ) {
        shown.forEachIndexed { index, photo ->
            AsyncImage(
                model = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .padding(start = step * index)
                    .size(avatarSize)
                    .clip(CircleShape)
                    .border(1.5.dp, ringColor, CircleShape)
                    .background(PrimaryGreenDark)
            )
        }
    }
}

/**
 * The smaller event card shown under the Trending Event card: poster thumbnail on the left,
 * title, organizer • date • location and up to 2 tag chips on the right.
 * [actions] holds the card's button (Add to Calendar), placed bottom-right.
 */
@Composable
internal fun DiscoverEventCard(
    event: Event,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    nowMillis: Long = System.currentTimeMillis(),
    actions: @Composable RowScope.() -> Unit = {}
) {
    val organizerLabel = discoverOrganizerLabel(event.organizerName)
    // Time and location share their own line (no organizer), and may wrap to 2 lines,
    // so the location is never cut off by a long organizer name.
    val timeAndLocation = discoverEventInfoLine(
        organizerName = "",
        timeLabel = formatDiscoverEventTime(event.dateTime, event.endTime, nowMillis),
        location = event.location
    )
    val tags = event.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(2)

    DbuCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            EventPoster(
                imageUrl = event.imageUrl,
                contentDescription = "${event.title} poster",
                placeholderIconSize = 28.dp,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 21.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (organizerLabel.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = organizerLabel,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (timeAndLocation.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = timeAndLocation,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tags.forEach { tag -> EventTagChip(tag) }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

/**
 * One row of the compact "Upcoming Event Posts" list: title and
 * "<category> • <time> • <location>" on the left, [actions] (Join Event / Interested) on the right.
 */
@Composable
internal fun UpcomingEventRow(
    event: Event,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    nowMillis: Long = System.currentTimeMillis(),
    actions: @Composable RowScope.() -> Unit = {}
) {
    val infoLine = discoverUpcomingInfoLine(
        tags = event.tags,
        timeLabel = formatDiscoverEventTime(event.dateTime, event.endTime, nowMillis),
        location = event.location
    )

    DbuCard(
        onClick = onClick,
        modifier = modifier,
        minHeight = 64.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (infoLine.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = infoLine,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

/**
 * "Interested" toggle button (outlined star / filled star).
 * [onDarkBackground] switches to white outline and text for use on top of a poster.
 */
@Composable
internal fun EventInterestedButton(
    isInterested: Boolean,
    isPending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDarkBackground: Boolean = false
) {
    val accent = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
    val contentColor = when {
        onDarkBackground -> Color.White
        isInterested -> accent
        else -> TextPrimary
    }
    val borderColor = when {
        onDarkBackground -> Color.White.copy(alpha = if (isInterested) 1f else 0.75f)
        isInterested -> accent
        else -> BorderDefault
    }
    val containerColor = when {
        onDarkBackground && isInterested -> Color.White.copy(alpha = 0.2f)
        onDarkBackground -> Color.Black.copy(alpha = 0.25f)
        isInterested -> accent.copy(alpha = 0.12f)
        else -> Color.Transparent
    }

    OutlinedButton(
        onClick = { if (!isPending) onClick() },
        modifier = modifier
            .height(36.dp)
            .semantics { stateDescription = if (isInterested) "Interested" else "Not interested" },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        if (isPending) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = contentColor
            )
        } else {
            Icon(
                imageVector = if (isInterested) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text("Interested", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/**
 * Register / Join Event button. Filled green with [idleLabel] until the student is going,
 * then a tonal "Going" button with a check; tapping it again cancels.
 */
@Composable
internal fun EventGoingButton(
    isGoing: Boolean,
    isPending: Boolean,
    idleLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDarkBackground: Boolean = false
) {
    val buttonModifier = modifier
        .height(36.dp)
        .semantics { stateDescription = if (isGoing) "Going" else "Not going" }
    val padding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)

    if (!isGoing) {
        Button(
            onClick = { if (!isPending) onClick() },
            modifier = buttonModifier,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryGreen,
                contentColor = Color.White
            ),
            contentPadding = padding
        ) {
            if (isPending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(idleLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    } else {
        val accent = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
        val contentColor = when {
            onDarkBackground -> Color.White
            isAppInDarkTheme -> PrimaryGreenLight
            else -> PrimaryGreenDark
        }
        OutlinedButton(
            onClick = { if (!isPending) onClick() },
            modifier = buttonModifier,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, if (onDarkBackground) Color.White else accent),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (onDarkBackground) PrimaryGreen.copy(alpha = 0.85f) else accent.copy(alpha = 0.14f),
                contentColor = contentColor
            ),
            contentPadding = padding
        ) {
            if (isPending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text("Going", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Outlined "Add to Calendar" button for the smaller event cards. */
@Composable
internal fun EventAddToCalendarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BorderDefault),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.CalendarMonth,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Add to Calendar", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Compact star toggle for Interested, used in the Upcoming Event Posts rows. */
@Composable
internal fun EventInterestedIconButton(
    isInterested: Boolean,
    isPending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
    IconButton(
        onClick = { if (!isPending) onClick() },
        modifier = modifier.size(36.dp)
    ) {
        if (isPending) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = accent
            )
        } else {
            Icon(
                imageVector = if (isInterested) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = if (isInterested) "Remove interest" else "Mark as interested",
                tint = if (isInterested) accent else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun EventTagChip(label: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = SurfaceMuted.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, BorderDefault)
    ) {
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Previews (sample data for the Android Studio preview only)
// ─────────────────────────────────────────────────────────────────────────────

private val previewNow = 1_766_390_400_000L

private val previewTrendingEvent = Event(
    id = "preview_trending",
    title = "Campus Tech & Innovation Summit",
    description = "",
    dateTime = previewNow + 26 * 60 * 60 * 1000L,
    endTime = previewNow + 30 * 60 * 60 * 1000L,
    location = "Main Auditorium",
    tags = listOf("Tech"),
    attendeeCount = 12,
    organizerName = "Engineering & Tech Club",
    attendeePhotos = listOf("a", "b", "c")
)

@Composable
private fun TrendingEventCardPreviewContent(darkTheme: Boolean) {
    DBUConnectTheme(darkTheme = darkTheme) {
        Surface(color = BackgroundPrimary) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TrendingEventCard(
                    event = previewTrendingEvent,
                    onClick = {},
                    nowMillis = previewNow
                )
                TrendingEventCard(
                    event = previewTrendingEvent.copy(
                        organizerName = "",
                        attendeePhotos = emptyList(),
                        attendeeCount = 1
                    ),
                    onClick = {},
                    nowMillis = previewNow
                )
            }
        }
    }
}

private val previewCompactEvent = Event(
    id = "preview_compact",
    title = "Annual Cultural Food Festival",
    description = "",
    dateTime = previewNow + 4 * 24 * 60 * 60 * 1000L,
    location = "Quad Lawn",
    tags = listOf("Culture", "Food & Music", "Social"),
    organizerName = "International Student Association"
)

@Composable
private fun DiscoverEventCardPreviewContent(darkTheme: Boolean) {
    DBUConnectTheme(darkTheme = darkTheme) {
        Surface(color = BackgroundPrimary) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DiscoverEventCard(
                    event = previewCompactEvent,
                    onClick = {},
                    nowMillis = previewNow
                )
                DiscoverEventCard(
                    event = previewCompactEvent.copy(
                        title = "Library Hall Study Night with a Long Title That Wraps",
                        organizerName = "",
                        tags = emptyList()
                    ),
                    onClick = {},
                    nowMillis = previewNow
                )
            }
        }
    }
}

@Composable
private fun UpcomingEventRowPreviewContent(darkTheme: Boolean) {
    DBUConnectTheme(darkTheme = darkTheme) {
        Surface(color = BackgroundPrimary) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UpcomingEventRow(
                    event = previewCompactEvent.copy(
                        title = "Bio-Chemistry Lab Meetup & Discussion",
                        dateTime = previewNow + 6 * 60 * 60 * 1000L,
                        location = "Library Hall",
                        tags = listOf("Study")
                    ),
                    onClick = {},
                    nowMillis = previewNow
                )
                UpcomingEventRow(
                    event = previewCompactEvent.copy(
                        title = "Campus Quiz Night & Trivia",
                        location = "Events Hub",
                        tags = listOf("Social")
                    ),
                    onClick = {},
                    nowMillis = previewNow
                )
            }
        }
    }
}

@Preview(name = "Upcoming Event Row Light", showBackground = true, widthDp = 380)
@Composable
private fun UpcomingEventRowLightPreview() {
    UpcomingEventRowPreviewContent(darkTheme = false)
}

@Preview(
    name = "Upcoming Event Row Dark",
    showBackground = true,
    widthDp = 380,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun UpcomingEventRowDarkPreview() {
    UpcomingEventRowPreviewContent(darkTheme = true)
}

@Preview(name = "Compact Event Light", showBackground = true, widthDp = 380)
@Composable
private fun DiscoverEventCardLightPreview() {
    DiscoverEventCardPreviewContent(darkTheme = false)
}

@Preview(
    name = "Compact Event Dark",
    showBackground = true,
    widthDp = 380,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun DiscoverEventCardDarkPreview() {
    DiscoverEventCardPreviewContent(darkTheme = true)
}

@Preview(name = "Trending Event Light", showBackground = true, widthDp = 380)
@Composable
private fun TrendingEventCardLightPreview() {
    TrendingEventCardPreviewContent(darkTheme = false)
}

@Preview(
    name = "Trending Event Dark",
    showBackground = true,
    widthDp = 380,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun TrendingEventCardDarkPreview() {
    TrendingEventCardPreviewContent(darkTheme = true)
}
