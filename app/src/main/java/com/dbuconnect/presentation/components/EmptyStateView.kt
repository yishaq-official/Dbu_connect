package com.dbuconnect.presentation.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dbuconnect.presentation.theme.DBUConnectTheme

/**
 * Standardized empty- and error-state view for DBU Connect screens.
 *
 * Displays a circular [icon] badge (or custom [illustration]), a centered [title], a short
 * [description], and optional primary/secondary action buttons styled with the Material 3 theme.
 *
 * ### Adoption Examples
 *
 * **Discover (Tsion):**
 * ```kotlin
 * EmptyStateView(
 *     icon = Icons.Outlined.ExploreOff,
 *     title = "No more profiles",
 *     description = "Check back later or adjust your filters to discover more people.",
 *     primaryActionText = "Adjust Filters",
 *     onPrimaryAction = onOpenFilters,
 *     secondaryActionText = "Refresh",
 *     onSecondaryAction = { viewModel.loadCards() }
 * )
 * ```
 *
 * **Matches / Notifications (Yirgalem):**
 * ```kotlin
 * EmptyStateView(
 *     icon = Icons.Outlined.NotificationsOff,
 *     title = "No notifications yet",
 *     description = "When someone likes your profile or you get a match, you'll see it here."
 * )
 * ```
 *
 * @param title Short headline explaining the current state.
 * @param description Helpful context or next step for the user.
 * @param modifier Modifier applied to the outer container.
 * @param icon Material icon rendered inside the circular badge when [illustration] is null.
 * @param iconTint Tint applied to [icon]; defaults to `MaterialTheme.colorScheme.primary`.
 * @param illustration Optional custom composable graphic replacing the default [icon] badge.
 * @param primaryActionText Label for the primary [PrimaryButton]; shown only when [onPrimaryAction] is also provided.
 * @param onPrimaryAction Callback invoked when the primary button is tapped.
 * @param secondaryActionText Label for the optional [SecondaryButton]; shown only when [onSecondaryAction] is also provided.
 * @param onSecondaryAction Callback invoked when the secondary button is tapped.
 * @param compact Reduces vertical padding when embedded inline inside a scrolling list below headers or chips.
 */
@Composable
fun EmptyStateView(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Search,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    illustration: (@Composable () -> Unit)? = null,
    primaryActionText: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionText: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    compact: Boolean = false
) {
    val verticalPadding = if (compact) 20.dp else 32.dp
    val topSpacing = if (compact) 12.dp else 40.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = verticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.height(topSpacing))

        if (illustration != null) {
            illustration()
        } else {
            Surface(
                modifier = Modifier.size(96.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = iconTint
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (primaryActionText != null && onPrimaryAction != null) {
            Spacer(modifier = Modifier.height(24.dp))
            PrimaryButton(
                text = primaryActionText,
                onClick = onPrimaryAction,
                modifier = Modifier.widthIn(min = 180.dp, max = 260.dp)
            )
        }

        if (secondaryActionText != null && onSecondaryAction != null) {
            Spacer(modifier = Modifier.height(if (primaryActionText != null && onPrimaryAction != null) 12.dp else 24.dp))
            SecondaryButton(
                text = secondaryActionText,
                onClick = onSecondaryAction,
                modifier = Modifier.widthIn(min = 180.dp, max = 260.dp)
            )
        }
    }
}

@Preview(name = "EmptyStateView Light Single Action", showBackground = true)
@Composable
private fun EmptyStateViewSingleActionPreview() {
    DBUConnectTheme(darkTheme = false) {
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            EmptyStateView(
                icon = Icons.Outlined.EventBusy,
                title = "Nothing scheduled this week",
                description = "There are no campus events happening within the next 7 days.",
                primaryActionText = "Clear Filters",
                onPrimaryAction = {}
            )
        }
    }
}

@Preview(
    name = "EmptyStateView Dark Dual Action",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun EmptyStateViewDualActionDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            EmptyStateView(
                icon = Icons.Outlined.School,
                title = "Department not set",
                description = "Add your department in your profile to see events tailored to your major.",
                primaryActionText = "Set Department",
                onPrimaryAction = {},
                secondaryActionText = "Clear Filters",
                onSecondaryAction = {}
            )
        }
    }
}

@Preview(name = "EmptyStateView Custom Illustration", showBackground = true)
@Composable
private fun EmptyStateViewIllustrationPreview() {
    DBUConnectTheme(darkTheme = false) {
        Box(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            EmptyStateView(
                title = "No matching events",
                description = "Try clearing your active filters to browse all campus events.",
                illustration = {
                    Surface(
                        modifier = Modifier.size(88.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                },
                primaryActionText = "Clear Filters",
                onPrimaryAction = {},
                compact = true
            )
        }
    }
}
