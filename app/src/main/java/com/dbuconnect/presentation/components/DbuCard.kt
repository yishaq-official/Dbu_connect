package com.dbuconnect.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dbuconnect.presentation.theme.isAppInDarkTheme

/**
 * Shared design tokens for all cards across DBU Connect (Events, Discover, and Matches).
 *
 * Aligns corner radius with [com.dbuconnect.presentation.theme.DBUShapes.large] (`16.dp`)
 * and adds subtle theme-aware borders so card edges stay crisp in both Light and Dark mode.
 */
object DbuCardDefaults {
    val CornerRadius: Dp = 16.dp
    val Shape: Shape = RoundedCornerShape(CornerRadius)

    val Elevation: Dp = 2.dp
    val FeaturedElevation: Dp = 4.dp
    val MutedElevation: Dp = 1.dp

    val ContentPadding: PaddingValues = PaddingValues(16.dp)
    val FeaturedContentPadding: PaddingValues = PaddingValues(20.dp)

    val MinCardHeight: Dp = 72.dp
    val BorderWidth: Dp = 1.dp

    @Composable
    fun border(isMuted: Boolean = false): BorderStroke {
        val alpha = when {
            isAppInDarkTheme && isMuted -> 0.5f
            isAppInDarkTheme -> 0.75f
            isMuted -> 0.35f
            else -> 0.45f
        }
        return BorderStroke(
            width = BorderWidth,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha)
        )
    }

    @Composable
    fun containerColor(isMuted: Boolean = false): Color =
        if (isMuted) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
}

/**
 * Standardized Material 3 card container for DBU Connect screens.
 *
 * Uses [Modifier.defaultMinSize] instead of rigid fixed heights so dynamic text (such as long
 * event titles or user names) wraps or ellipsizes cleanly without clipping.
 *
 * ### Usage Examples
 *
 * **Events (media-first card with edge-to-edge image):**
 * ```kotlin
 * DbuCard(
 *     onClick = { onEventClick(event.id) },
 *     elevation = DbuCardDefaults.FeaturedElevation,
 *     contentPadding = PaddingValues(0.dp)
 * ) {
 *     AsyncImage(...)
 *     Column(modifier = Modifier.padding(DbuCardDefaults.FeaturedContentPadding)) { ... }
 * }
 * ```
 *
 * **Discover (Tsion) — apply [DbuCardDefaults] to swipeable card surface:**
 * ```kotlin
 * Surface(
 *     shape = DbuCardDefaults.Shape,
 *     shadowElevation = DbuCardDefaults.FeaturedElevation,
 *     border = DbuCardDefaults.border()
 * ) { ... }
 * ```
 *
 * **Matches (Yirgalem) — compact clickable row card:**
 * ```kotlin
 * DbuCard(
 *     onClick = { onChatClick(match.id) },
 *     contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
 * ) {
 *     Row(verticalAlignment = Alignment.CenterVertically) { ... }
 * }
 * ```
 */
@Composable
fun DbuCard(
    modifier: Modifier = Modifier,
    shape: Shape = DbuCardDefaults.Shape,
    containerColor: Color = DbuCardDefaults.containerColor(),
    elevation: Dp = DbuCardDefaults.Elevation,
    border: BorderStroke? = DbuCardDefaults.border(),
    minHeight: Dp = DbuCardDefaults.MinCardHeight,
    contentPadding: PaddingValues = DbuCardDefaults.ContentPadding,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = minHeight)

    val cardBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = cardModifier,
            shape = shape,
            color = containerColor,
            shadowElevation = elevation,
            border = border,
            content = cardBody
        )
    } else {
        Surface(
            modifier = cardModifier,
            shape = shape,
            color = containerColor,
            shadowElevation = elevation,
            border = border,
            content = cardBody
        )
    }
}
