package com.dbuconnect.presentation.screens.discover

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.RsvpStatus
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.EventPoster
import com.dbuconnect.presentation.theme.AccentPink
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenContainer
import com.dbuconnect.presentation.theme.PrimaryGreenDark
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.formatDiscoverEventTime

/** Share of the row width an event post card takes, so the next card peeks in. */
internal const val EventPostCardWidthFraction = 0.86f

/**
 * An event post in the Upcoming Events row: the organizer, the poster, the title, date and
 * place, a short description, then a heart with the real Interested count, Share and Going.
 * Add to Calendar is in the three-dot menu. The trending event shows its badge on the poster.
 */
@Composable
internal fun EventPostCard(
    event: Event,
    isTrending: Boolean,
    isPending: Boolean,
    onClick: () -> Unit,
    onToggleInterested: () -> Unit,
    onToggleGoing: () -> Unit,
    onShare: () -> Unit,
    onAddToCalendar: () -> Unit,
    modifier: Modifier = Modifier,
    nowMillis: Long = System.currentTimeMillis()
) {
    val isGoing = event.rsvpStatus == RsvpStatus.GOING
    val isInterested = event.rsvpStatus == RsvpStatus.INTERESTED
    val organizer = event.organizerName.trim()
    var menuExpanded by remember { mutableStateOf(false) }

    DbuCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OrganizerAvatar(name = organizer)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = organizer.ifEmpty { "DBU Campus" },
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "More options for ${event.title}",
                        tint = TextSecondary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Add to Calendar") },
                        leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onAddToCalendar()
                        }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        ) {
            EventPoster(
                imageUrl = event.imageUrl,
                contentDescription = "${event.title} poster",
                modifier = Modifier.matchParentSize()
            )
            if (isTrending) {
                TrendingBadge(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }
        }

        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
            // Fixed line counts keep the cards in one row the same height.
            Text(
                text = event.title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 22.sp,
                color = TextPrimary,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            EventInfoLine(
                icon = Icons.Outlined.Schedule,
                text = formatDiscoverEventTime(event.dateTime, event.endTime, nowMillis)
            )
            Spacer(modifier = Modifier.height(2.dp))
            EventInfoLine(
                icon = Icons.Outlined.Place,
                text = event.location.trim().ifEmpty { "Place to be announced" }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = event.description.trim(),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = TextSecondary,
                maxLines = 3,
                minLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(top = 10.dp),
            color = BorderDefault.copy(alpha = 0.5f)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Registered students can't tap the heart: one RSVP holds either Going or Interested,
            // so marking interest would cancel the registration.
            IconButton(
                onClick = { if (!isPending) onToggleInterested() },
                enabled = !isGoing,
                modifier = Modifier.semantics {
                    stateDescription = if (isInterested) "Interested" else "Not interested"
                }
            ) {
                if (isPending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = AccentPink
                    )
                } else {
                    Icon(
                        imageVector = if (isInterested) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isInterested) "Remove interest" else "Mark as interested",
                        tint = if (isInterested) AccentPink else TextSecondary
                    )
                }
            }
            Text(
                text = "${event.interestedCount.coerceAtLeast(0)} interested",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onShare) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = "Share ${event.title}",
                    tint = TextSecondary
                )
            }
            EventGoingButton(
                isGoing = isGoing,
                isPending = isPending,
                idleLabel = "I'm Going",
                onClick = onToggleGoing
            )
        }
    }
}

@Composable
private fun OrganizerAvatar(name: String) {
    val initial = name.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "D"
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (isAppInDarkTheme) PrimaryGreen.copy(alpha = 0.3f) else PrimaryGreenContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreenDark
        )
    }
}

@Composable
private fun EventInfoLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val previewPostNow = 1_766_390_400_000L

private val previewPostEvent = Event(
    id = "preview_post",
    title = "Campus Tech & Innovation Summit",
    description = "Talks from alumni engineers, a student project expo and a hands-on Android workshop.",
    dateTime = previewPostNow + 26 * 60 * 60 * 1000L,
    endTime = previewPostNow + 30 * 60 * 60 * 1000L,
    location = "Main Auditorium",
    tags = listOf("Tech"),
    attendeeCount = 12,
    organizerName = "Engineering & Tech Club",
    interestedCount = 8
)

@Composable
private fun EventPostCardPreviewContent(darkTheme: Boolean) {
    DBUConnectTheme(darkTheme = darkTheme) {
        Surface(color = BackgroundPrimary) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EventPostCard(
                    event = previewPostEvent,
                    isTrending = true,
                    isPending = false,
                    onClick = {},
                    onToggleInterested = {},
                    onToggleGoing = {},
                    onShare = {},
                    onAddToCalendar = {},
                    nowMillis = previewPostNow,
                    modifier = Modifier.width(320.dp)
                )
                EventPostCard(
                    event = previewPostEvent.copy(
                        id = "preview_post_2",
                        title = "Library Hall Study Night",
                        description = "",
                        organizerName = "",
                        rsvpStatus = RsvpStatus.GOING,
                        interestedCount = 0
                    ),
                    isTrending = false,
                    isPending = false,
                    onClick = {},
                    onToggleInterested = {},
                    onToggleGoing = {},
                    onShare = {},
                    onAddToCalendar = {},
                    nowMillis = previewPostNow,
                    modifier = Modifier.width(320.dp)
                )
            }
        }
    }
}

@Preview(name = "Event post card - light", showBackground = true, widthDp = 700)
@Composable
private fun EventPostCardLightPreview() {
    EventPostCardPreviewContent(darkTheme = false)
}

@Preview(
    name = "Event post card - dark",
    showBackground = true,
    widthDp = 700,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun EventPostCardDarkPreview() {
    EventPostCardPreviewContent(darkTheme = true)
}
