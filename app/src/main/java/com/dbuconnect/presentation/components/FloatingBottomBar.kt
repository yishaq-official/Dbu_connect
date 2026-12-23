package com.dbuconnect.presentation.components

import android.content.res.Configuration
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.StatusError
import com.dbuconnect.presentation.theme.TextTertiary
import com.dbuconnect.presentation.theme.isAppInDarkTheme

/** One tab of the [FloatingBottomBar]. */
data class FloatingBarItem(
    val key: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

/**
 * Icon-only floating navigation capsule with no background pill on the active tab.
 * Focus is communicated by tinting the icon green, gently scaling it up with a spring,
 * crossfading between outlined/filled icons, and sliding a subtle indicator bar underneath.
 */
@Composable
fun FloatingBottomBar(
    items: List<FloatingBarItem>,
    selectedKey: String?,
    onItemClick: (FloatingBarItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(BackgroundPrimary)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = BackgroundWhite.copy(alpha = if (isAppInDarkTheme) 0.96f else 0.99f),
            border = BorderStroke(
                width = 1.dp,
                color = if (isAppInDarkTheme) BorderDefault.copy(alpha = 0.7f) else BorderDefault.copy(alpha = 0.85f)
            ),
            shadowElevation = if (isAppInDarkTheme) 0.dp else 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp)
            ) {
                val tabCount = items.size.coerceAtLeast(1)
                val tabWidth = maxWidth / tabCount
                val indicatorWidth = 22.dp

                // Sliding green accent indicator gliding smoothly under the active icon
                if (selectedIndex >= 0) {
                    val targetOffset = tabWidth * selectedIndex + (tabWidth - indicatorWidth) / 2
                    val animatedOffset by animateDpAsState(
                        targetValue = targetOffset,
                        animationSpec = spring(
                            dampingRatio = 0.74f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "floatingBarIndicatorOffset"
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = animatedOffset, y = (-6).dp)
                            .width(indicatorWidth)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        FloatingBarTab(
                            item = item,
                            selected = item.key == selectedKey,
                            accentColor = accent,
                            onClick = { onItemClick(item) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingBarTab(
    item: FloatingBarItem,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconColor by animateColorAsState(
        targetValue = if (selected) accentColor else TextTertiary,
        animationSpec = tween(durationMillis = 220),
        label = "floatingBarTabColor"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.14f else 0.96f,
        animationSpec = spring(
            dampingRatio = 0.58f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "floatingBarTabScale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .height(60.dp)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = null
            )
            .padding(bottom = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        BadgedBox(
            badge = {
                if (item.badgeCount > 0) {
                    Badge(containerColor = StatusError, contentColor = Color.White) {
                        Text(
                            text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
                            fontSize = 10.sp,
                            color = Color.White
                        )
                    }
                }
            }
        ) {
            Crossfade(
                targetState = selected,
                animationSpec = tween(durationMillis = 180),
                label = "floatingBarIconCrossfade"
            ) { isSelected ->
                Icon(
                    imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                    tint = iconColor,
                    modifier = Modifier
                        .size(25.dp)
                        .scale(iconScale)
                )
            }
        }
    }
}

private val previewItems = listOf(
    FloatingBarItem("discover", "Discover", Icons.Filled.Explore, Icons.Filled.Explore),
    FloatingBarItem("friends", "Connections", Icons.Outlined.People, Icons.Outlined.People),
    FloatingBarItem("events", "Events", Icons.Outlined.Event, Icons.Outlined.Event, badgeCount = 3),
    FloatingBarItem("profile", "Profile", Icons.Outlined.Person, Icons.Outlined.Person)
)

@Preview(name = "Floating bar light", showBackground = true, widthDp = 380)
@Composable
private fun FloatingBottomBarLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        FloatingBottomBar(items = previewItems, selectedKey = "discover", onItemClick = {})
    }
}

@Preview(
    name = "Floating bar dark",
    showBackground = true,
    widthDp = 380,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun FloatingBottomBarDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        FloatingBottomBar(items = previewItems, selectedKey = "discover", onItemClick = {})
    }
}
