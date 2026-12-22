package com.dbuconnect.presentation.components

import android.content.res.Configuration
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.DarkBorder
import com.dbuconnect.presentation.theme.DarkCard
import com.dbuconnect.presentation.theme.isAppInDarkTheme

private const val SHIMMER_DURATION_MS = 1100

@Composable
fun rememberShimmerColors(): List<Color> {
    val isDark = isAppInDarkTheme
    return remember(isDark) {
        if (isDark) {
            listOf(
                DarkCard,
                DarkBorder,
                DarkCard
            )
        } else {
            listOf(
                Color(0xFFE5E7EB),
                Color(0xFFF3F4F6),
                Color(0xFFE5E7EB)
            )
        }
    }
}

private fun createShimmerBrush(
    colors: List<Color>,
    startX: Float,
    endX: Float,
    endY: Float
): Brush = Brush.linearGradient(
    colors = colors,
    start = Offset(startX, 0f),
    end = Offset(endX, endY)
)

/**
 * Creates a synchronized animated shimmer [Brush] so multiple skeleton elements
 * inside a card or list sweep together in phase.
 */
@Composable
fun rememberShimmerBrush(
    colors: List<Color> = rememberShimmerColors(),
    sweepWidthPx: Float = 900f
): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer_brush")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = sweepWidthPx * 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SHIMMER_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_translate"
    )
    return createShimmerBrush(
        colors = colors,
        startX = translate - sweepWidthPx,
        endX = translate,
        endY = sweepWidthPx * 0.4f
    )
}

/**
 * Applies a pure Jetpack Compose animated shimmer background clipped to [shape].
 */
fun Modifier.shimmerEffect(shape: Shape = RoundedCornerShape(8.dp)): Modifier = composed {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val colors = rememberShimmerColors()
    val transition = rememberInfiniteTransition(label = "shimmer_modifier")
    val width = size.width.toFloat().coerceAtLeast(300f)
    val startOffsetX by transition.animateFloat(
        initialValue = -2f * width,
        targetValue = 2f * width,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SHIMMER_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset_x"
    )
    val height = size.height.toFloat().coerceAtLeast(120f)

    this
        .onGloballyPositioned { size = it.size }
        .clip(shape)
        .background(
            brush = createShimmerBrush(
                colors = colors,
                startX = startOffsetX,
                endX = startOffsetX + width,
                endY = height
            )
        )
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    brush: Brush? = null
) {
    val resolvedModifier = if (brush != null) {
        modifier
            .clip(shape)
            .background(brush)
    } else {
        modifier.shimmerEffect(shape = shape)
    }
    Box(modifier = resolvedModifier)
}

@Composable
fun SkeletonCircle(
    size: Dp,
    modifier: Modifier = Modifier,
    brush: Brush? = null
) {
    SkeletonBox(
        modifier = modifier.size(size),
        shape = CircleShape,
        brush = brush
    )
}

@Composable
fun SkeletonTextLine(
    modifier: Modifier = Modifier,
    widthFraction: Float = 1f,
    height: Dp = 14.dp,
    brush: Brush? = null
) {
    SkeletonBox(
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(height),
        shape = RoundedCornerShape(6.dp),
        brush = brush
    )
}

@Composable
private fun SkeletonEventInfoRow(brush: Brush) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkeletonCircle(size = 40.dp, brush = brush)
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            SkeletonBox(
                modifier = Modifier
                    .width(52.dp)
                    .height(10.dp),
                shape = RoundedCornerShape(4.dp),
                brush = brush
            )
            Spacer(modifier = Modifier.height(6.dp))
            SkeletonTextLine(widthFraction = 0.55f, height = 14.dp, brush = brush)
        }
    }
}

/**
 * Skeleton preset matching `EventCard` on the Campus Events screen.
 */
@Composable
fun EventCardSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush()
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = DbuCardDefaults.Shape,
        color = DbuCardDefaults.containerColor(),
        shadowElevation = DbuCardDefaults.FeaturedElevation,
        border = DbuCardDefaults.border()
    ) {
        Column {
            SkeletonBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                shape = RoundedCornerShape(0.dp),
                brush = brush
            )

            Column(modifier = Modifier.padding(DbuCardDefaults.FeaturedContentPadding)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(
                        modifier = Modifier
                            .width(74.dp)
                            .height(26.dp),
                        shape = RoundedCornerShape(8.dp),
                        brush = brush
                    )
                    SkeletonBox(
                        modifier = Modifier
                            .width(62.dp)
                            .height(26.dp),
                        shape = RoundedCornerShape(8.dp),
                        brush = brush
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                SkeletonTextLine(widthFraction = 0.78f, height = 22.dp, brush = brush)
                Spacer(modifier = Modifier.height(8.dp))
                SkeletonTextLine(widthFraction = 0.48f, height = 22.dp, brush = brush)

                Spacer(modifier = Modifier.height(20.dp))
                SkeletonEventInfoRow(brush = brush)
                Spacer(modifier = Modifier.height(12.dp))
                SkeletonEventInfoRow(brush = brush)
                Spacer(modifier = Modifier.height(12.dp))
                SkeletonEventInfoRow(brush = brush)

                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider(color = BorderDefault.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        SkeletonBox(
                            modifier = Modifier
                                .width(104.dp)
                                .height(28.dp),
                            shape = RoundedCornerShape(10.dp),
                            brush = brush
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SkeletonBox(
                            modifier = Modifier
                                .width(136.dp)
                                .height(11.dp),
                            shape = RoundedCornerShape(4.dp),
                            brush = brush
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    SkeletonBox(
                        modifier = Modifier
                            .width(104.dp)
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        brush = brush
                    )
                }
            }
        }
    }
}

@Composable
fun EventListSkeleton(
    modifier: Modifier = Modifier,
    count: Int = 3
) {
    val brush = rememberShimmerBrush()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 20.dp, bottom = 100.dp, start = 20.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        userScrollEnabled = false
    ) {
        items(count) {
            EventCardSkeleton(brush = brush)
        }
    }
}

/**
 * Skeleton preset matching the hybrid Discover feed (spotlight carousel, 2-column grid,
 * and LinkedIn-style directory list rows).
 */
@Composable
fun DiscoverFeedSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush()
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SkeletonTextLine(widthFraction = 0.48f, height = 18.dp, brush = brush)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(2) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = DbuCardDefaults.Shape,
                    color = DbuCardDefaults.containerColor(),
                    shadowElevation = DbuCardDefaults.Elevation,
                    border = DbuCardDefaults.border()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        SkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp),
                            shape = RoundedCornerShape(12.dp),
                            brush = brush
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SkeletonTextLine(widthFraction = 0.72f, height = 15.dp, brush = brush)
                        Spacer(modifier = Modifier.height(6.dp))
                        SkeletonTextLine(widthFraction = 0.56f, height = 12.dp, brush = brush)
                        Spacer(modifier = Modifier.height(10.dp))
                        SkeletonBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp),
                            shape = RoundedCornerShape(10.dp),
                            brush = brush
                        )
                    }
                }
            }
        }

        SkeletonTextLine(widthFraction = 0.42f, height = 18.dp, brush = brush)

        repeat(2) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = DbuCardDefaults.Shape,
                color = DbuCardDefaults.containerColor(),
                shadowElevation = DbuCardDefaults.Elevation,
                border = DbuCardDefaults.border()
            ) {
                Column(modifier = Modifier.padding(DbuCardDefaults.ContentPadding)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkeletonCircle(size = 52.dp, brush = brush)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            SkeletonTextLine(widthFraction = 0.55f, height = 16.dp, brush = brush)
                            Spacer(modifier = Modifier.height(6.dp))
                            SkeletonTextLine(widthFraction = 0.68f, height = 12.dp, brush = brush)
                        }
                        SkeletonBox(
                            modifier = Modifier
                                .width(84.dp)
                                .height(36.dp),
                            shape = RoundedCornerShape(10.dp),
                            brush = brush
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    SkeletonTextLine(widthFraction = 0.9f, height = 12.dp, brush = brush)
                    Spacer(modifier = Modifier.height(6.dp))
                    SkeletonTextLine(widthFraction = 0.64f, height = 12.dp, brush = brush)
                }
            }
        }
    }
}

/**
 * Skeleton preset matching the Discover events section
 * (one large Trending Event card and one smaller event card).
 */
@Composable
fun DiscoverEventsSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush()
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SkeletonTextLine(widthFraction = 0.62f, height = 18.dp, brush = brush)

        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp),
            shape = DbuCardDefaults.Shape,
            brush = brush
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = DbuCardDefaults.Shape,
            color = DbuCardDefaults.containerColor(),
            shadowElevation = DbuCardDefaults.Elevation,
            border = DbuCardDefaults.border()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeletonBox(
                    modifier = Modifier.size(84.dp),
                    shape = RoundedCornerShape(12.dp),
                    brush = brush
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    SkeletonTextLine(widthFraction = 0.75f, height = 16.dp, brush = brush)
                    Spacer(modifier = Modifier.height(8.dp))
                    SkeletonTextLine(widthFraction = 0.9f, height = 12.dp, brush = brush)
                    Spacer(modifier = Modifier.height(6.dp))
                    SkeletonTextLine(widthFraction = 0.5f, height = 12.dp, brush = brush)
                }
            }
        }
    }
}

/**
 * Skeleton preset matching legacy swipeable card on the Discover screen.
 */
@Composable
fun ProfileCardSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush()
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = DbuCardDefaults.Shape,
            color = DbuCardDefaults.containerColor(),
            shadowElevation = DbuCardDefaults.FeaturedElevation,
            border = DbuCardDefaults.border()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                SkeletonBox(
                    modifier = Modifier.fillMaxSize(),
                    shape = DbuCardDefaults.Shape,
                    brush = brush
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    SkeletonTextLine(widthFraction = 0.58f, height = 26.dp, brush = brush)
                    Spacer(modifier = Modifier.height(8.dp))
                    SkeletonTextLine(widthFraction = 0.44f, height = 16.dp, brush = brush)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(3) {
                            SkeletonBox(
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(24.dp),
                                shape = RoundedCornerShape(50),
                                brush = brush
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SkeletonCircle(size = 64.dp, brush = brush)
            SkeletonCircle(size = 52.dp, brush = brush)
            SkeletonCircle(size = 64.dp, brush = brush)
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

/**
 * Skeleton preset matching `NewMatchItem` on the Matches screen.
 */
@Composable
fun NewMatchAvatarSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush()
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.width(80.dp)
    ) {
        SkeletonCircle(size = 72.dp, brush = brush)
        Spacer(modifier = Modifier.height(6.dp))
        SkeletonBox(
            modifier = Modifier
                .width(52.dp)
                .height(12.dp),
            shape = RoundedCornerShape(4.dp),
            brush = brush
        )
    }
}

/**
 * Skeleton preset matching `ChatListItem` on the Matches screen.
 */
@Composable
fun MatchRowSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush()
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkeletonCircle(size = 56.dp, brush = brush)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            SkeletonTextLine(widthFraction = 0.45f, height = 16.dp, brush = brush)
            Spacer(modifier = Modifier.height(8.dp))
            SkeletonTextLine(widthFraction = 0.72f, height = 13.dp, brush = brush)
        }
        Spacer(modifier = Modifier.width(12.dp))
        SkeletonBox(
            modifier = Modifier
                .width(42.dp)
                .height(12.dp),
            shape = RoundedCornerShape(4.dp),
            brush = brush
        )
    }
}

@Composable
fun MatchListSkeleton(
    modifier: Modifier = Modifier,
    newMatchCount: Int = 4,
    chatRowCount: Int = 5
) {
    val brush = rememberShimmerBrush()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        userScrollEnabled = false
    ) {
        item {
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                userScrollEnabled = false
            ) {
                items(newMatchCount) {
                    NewMatchAvatarSkeleton(brush = brush)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = BorderDefault)
        }
        items(chatRowCount) {
            MatchRowSkeleton(brush = brush)
        }
    }
}

/**
 * Skeleton preset matching `NotificationItem` on the Notifications screen.
 */
@Composable
fun NotificationRowSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush()
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        SkeletonCircle(size = 50.dp, brush = brush)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            SkeletonTextLine(widthFraction = 0.55f, height = 15.dp, brush = brush)
            Spacer(modifier = Modifier.height(8.dp))
            SkeletonTextLine(widthFraction = 0.9f, height = 13.dp, brush = brush)
            Spacer(modifier = Modifier.height(6.dp))
            SkeletonTextLine(widthFraction = 0.65f, height = 13.dp, brush = brush)
            Spacer(modifier = Modifier.height(8.dp))
            SkeletonBox(
                modifier = Modifier
                    .width(56.dp)
                    .height(10.dp),
                shape = RoundedCornerShape(4.dp),
                brush = brush
            )
        }
    }
}

@Composable
fun NotificationListSkeleton(
    modifier: Modifier = Modifier,
    count: Int = 6
) {
    val brush = rememberShimmerBrush()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 4.dp),
        userScrollEnabled = false
    ) {
        items(count) {
            NotificationRowSkeleton(brush = brush)
        }
    }
}

/**
 * Skeleton preset matching `StudyGroupCard` on the Study Groups screen.
 */
@Composable
fun StudyGroupCardSkeleton(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush()
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = DbuCardDefaults.Shape,
        color = DbuCardDefaults.containerColor(),
        shadowElevation = DbuCardDefaults.Elevation,
        border = DbuCardDefaults.border()
    ) {
        Column(modifier = Modifier.padding(DbuCardDefaults.ContentPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(
                        modifier = Modifier
                            .width(68.dp)
                            .height(24.dp),
                        shape = RoundedCornerShape(8.dp),
                        brush = brush
                    )
                    SkeletonBox(
                        modifier = Modifier
                            .width(120.dp)
                            .height(24.dp),
                        shape = RoundedCornerShape(8.dp),
                        brush = brush
                    )
                }
                SkeletonBox(
                    modifier = Modifier
                        .width(56.dp)
                        .height(22.dp),
                    shape = RoundedCornerShape(999.dp),
                    brush = brush
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            SkeletonTextLine(widthFraction = 0.78f, height = 20.dp, brush = brush)
            Spacer(modifier = Modifier.height(10.dp))
            SkeletonTextLine(widthFraction = 0.92f, height = 13.dp, brush = brush)
            Spacer(modifier = Modifier.height(6.dp))
            SkeletonTextLine(widthFraction = 0.62f, height = 13.dp, brush = brush)

            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SkeletonBox(
                    modifier = Modifier
                        .width(128.dp)
                        .height(14.dp),
                    shape = RoundedCornerShape(4.dp),
                    brush = brush
                )
                SkeletonBox(
                    modifier = Modifier
                        .width(116.dp)
                        .height(14.dp),
                    shape = RoundedCornerShape(4.dp),
                    brush = brush
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = BorderDefault.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SkeletonBox(
                    modifier = Modifier
                        .width(114.dp)
                        .height(28.dp),
                    shape = RoundedCornerShape(10.dp),
                    brush = brush
                )
                SkeletonBox(
                    modifier = Modifier
                        .width(92.dp)
                        .height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    brush = brush
                )
            }
        }
    }
}

@Preview(name = "Study Group Skeleton Light", showBackground = true)
@Composable
private fun StudyGroupCardSkeletonLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .background(BackgroundPrimary)
                .padding(16.dp)
        ) {
            StudyGroupCardSkeleton()
        }
    }
}

@Preview(
    name = "Study Group Skeleton Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun StudyGroupCardSkeletonDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(BackgroundPrimary)
                .padding(16.dp)
        ) {
            StudyGroupCardSkeleton()
        }
    }
}

@Preview(name = "Event Skeleton Light", showBackground = true)
@Composable
private fun EventCardSkeletonLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .background(BackgroundPrimary)
                .padding(16.dp)
        ) {
            EventCardSkeleton()
        }
    }
}

@Preview(name = "Event Skeleton Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EventCardSkeletonDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(BackgroundPrimary)
                .padding(16.dp)
        ) {
            EventCardSkeleton()
        }
    }
}

@Preview(name = "Discover Feed Skeleton Light", showBackground = true)
@Composable
private fun DiscoverFeedSkeletonLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .background(BackgroundPrimary)
                .padding(16.dp)
        ) {
            DiscoverFeedSkeleton()
        }
    }
}

@Preview(
    name = "Discover Feed Skeleton Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun DiscoverFeedSkeletonDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(BackgroundPrimary)
                .padding(16.dp)
        ) {
            DiscoverFeedSkeleton()
        }
    }
}

@Preview(name = "Discover Events Skeleton Light", showBackground = true)
@Composable
private fun DiscoverEventsSkeletonLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .background(BackgroundPrimary)
                .padding(16.dp)
        ) {
            DiscoverEventsSkeleton()
        }
    }
}

@Preview(
    name = "Discover Events Skeleton Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun DiscoverEventsSkeletonDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(BackgroundPrimary)
                .padding(16.dp)
        ) {
            DiscoverEventsSkeleton()
        }
    }
}

@Preview(name = "Profile Skeleton Light", showBackground = true, heightDp = 640)
@Composable
private fun ProfileCardSkeletonPreview() {
    DBUConnectTheme(darkTheme = false) {
        Box(modifier = Modifier.background(BackgroundPrimary)) {
            ProfileCardSkeleton()
        }
    }
}

@Preview(name = "Rows Skeleton Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RowsSkeletonDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        Column(modifier = Modifier.background(BackgroundWhite)) {
            MatchRowSkeleton()
            HorizontalDivider(color = BorderDefault)
            NotificationRowSkeleton()
        }
    }
}
