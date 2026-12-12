package com.dbuconnect.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.dbuconnect.presentation.theme.*
import com.dbuconnect.presentation.viewmodels.ProfileNudgeState
import com.dbuconnect.presentation.viewmodels.ProfileNudgeViewModel

/**
 * Issue #12: non-blocking profile completeness nudge. Renders nothing when the
 * profile is complete or the user dismissed it this session; it never covers or
 * disables anything else on screen.
 *
 * @param onOpenEditProfile opens Edit Profile at the given setup step (first missing field)
 */
@Composable
fun ProfileNudgeBanner(
    onOpenEditProfile: (step: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileNudgeViewModel = hiltViewModel()
) {
    val nudge by viewModel.nudge.collectAsState()
    // Keep the last non-null state so the exit animation still has content to draw
    var lastNudge by remember { mutableStateOf(nudge) }
    LaunchedEffect(nudge) { if (nudge != null) lastNudge = nudge }

    AnimatedVisibility(
        visible = nudge != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        (nudge ?: lastNudge)?.let { state ->
            ProfileNudgeBannerContent(
                state = state,
                onClick = { onOpenEditProfile(state.targetStep) },
                onDismiss = viewModel::dismiss
            )
        }
    }
}

@Composable
fun ProfileNudgeBannerContent(
    state: ProfileNudgeState,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAppInDarkTheme
    // Green-and-gold system: green container + gold progress, tuned per theme
    val container = if (isDark) DarkCard else PrimaryGreenContainer
    val accentText = if (isDark) PrimaryGreenLight else PrimaryGreenDark
    val track = if (isDark) DarkBorder else PrimaryGreen.copy(alpha = 0.15f)

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        color = container,
        border = BorderStroke(1.dp, AccentGold.copy(alpha = if (isDark) 0.6f else 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Profile ${state.percent}% complete",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = state.tip,
                    fontSize = 13.sp,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { state.percent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = AccentGold,
                    trackColor = track,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = accentText,
                modifier = Modifier.padding(start = 8.dp)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Dismiss profile reminder",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
