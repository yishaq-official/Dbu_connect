package com.dbuconnect.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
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
