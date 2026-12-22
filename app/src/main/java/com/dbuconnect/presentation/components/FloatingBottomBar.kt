package com.dbuconnect.presentation.components

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenContainer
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
 * Rounded pill navigation bar that floats above the bottom edge of the screen.
 * It takes its full height (margins and the system navigation bar included) in the layout,
 * so screen content ends above it instead of sliding underneath.
 */
@Composable
fun FloatingBottomBar(
    items: List<FloatingBarItem>,
    selectedKey: String?,
    onItemClick: (FloatingBarItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(BackgroundPrimary)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = BackgroundWhite,
            border = BorderStroke(1.dp, BorderDefault),
            shadowElevation = if (isAppInDarkTheme) 0.dp else 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    FloatingBarTab(
                        item = item,
                        selected = item.key == selectedKey,
                        onClick = { onItemClick(item) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingBarTab(
    item: FloatingBarItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
    val indicator = if (isAppInDarkTheme) PrimaryGreen.copy(alpha = 0.24f) else PrimaryGreenContainer
    val contentColor by animateColorAsState(
        targetValue = if (selected) accent else TextTertiary,
        label = "floatingBarTabColor"
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) indicator else Color.Transparent,
        label = "floatingBarTabIndicator"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(indicatorColor)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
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
            Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = item.label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
