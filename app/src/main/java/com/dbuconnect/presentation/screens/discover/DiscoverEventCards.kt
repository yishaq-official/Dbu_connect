package com.dbuconnect.presentation.screens.discover

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenDark
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.isAppInDarkTheme

/** The "Trending Event" badge shown on the trending event's poster. */
@Composable
internal fun TrendingBadge(modifier: Modifier = Modifier) {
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
 * Going button. Filled green with [idleLabel] until the student is going,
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
            Text(
                idleLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                color = LocalContentColor.current
            )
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
            Text(
                "Going",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                color = contentColor
            )
        }
    }
}
