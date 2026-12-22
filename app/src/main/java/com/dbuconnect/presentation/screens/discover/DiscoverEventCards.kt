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
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenDark
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.discoverEventInfoLine
import com.dbuconnect.presentation.viewmodels.discoverJoinedLabel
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
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.05f),
                            0.35f to Color.Black.copy(alpha = 0.25f),
                            1f to Color.Black.copy(alpha = 0.85f)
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
                                maxLines = 1,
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
