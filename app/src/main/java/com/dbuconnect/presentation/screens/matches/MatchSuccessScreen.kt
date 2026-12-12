package com.dbuconnect.presentation.screens.matches

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.dbuconnect.presentation.theme.*
import com.dbuconnect.presentation.viewmodels.MatchSuccessViewModel

/**
 * Issue #10: celebratory match screen. Loads both avatars via [MatchSuccessViewModel],
 * uses DBU green-and-gold styling and a light spring entrance (pure Compose).
 */
@Composable
fun MatchSuccessScreen(
    onSendMessage: () -> Unit,
    onKeepBrowsing: () -> Unit,
    viewModel: MatchSuccessViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    // System back behaves exactly like "Keep Swiping"
    BackHandler(onBack = onKeepBrowsing)

    // Soft entrance: start small/transparent, spring into place once
    var entered by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val avatarScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.6f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "avatarScale"
    )
    val avatarSpread by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "avatarSpread"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 450, delayMillis = 150),
        label = "contentAlpha"
    )
    val heartScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "heartScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(PrimaryGreenDark, PrimaryGreen, PrimaryGreenDark))),
        contentAlignment = Alignment.Center
    ) {
        // Gold sparkles in the background
        Sparkle(Modifier.align(Alignment.TopStart).padding(start = 36.dp, top = 96.dp), 18.dp, contentAlpha)
        Sparkle(Modifier.align(Alignment.TopEnd).padding(end = 48.dp, top = 140.dp), 12.dp, contentAlpha)
        Sparkle(Modifier.align(Alignment.CenterStart).padding(start = 28.dp), 10.dp, contentAlpha)
        Sparkle(Modifier.align(Alignment.CenterEnd).padding(end = 32.dp, bottom = 120.dp), 16.dp, contentAlpha)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 24.dp)
        ) {
            Text(
                text = "IT'S A",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 6.sp,
                color = AccentGoldLight,
                modifier = Modifier.graphicsLayer { alpha = contentAlpha }
            )
            Text(
                text = "Match!",
                fontSize = 44.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AccentGold,
                modifier = Modifier.graphicsLayer {
                    alpha = contentAlpha
                    scaleX = avatarScale
                    scaleY = avatarScale
                }
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Both avatars, sliding apart and settling with a spring
            Box(
                modifier = Modifier
                    .size(width = 260.dp, height = 170.dp)
                    .graphicsLayer {
                        scaleX = avatarScale
                        scaleY = avatarScale
                    },
                contentAlignment = Alignment.Center
            ) {
                Avatar(
                    url = state.userPhotoUrl,
                    description = "Your photo",
                    modifier = Modifier.graphicsLayer {
                        translationX = -52.dp.toPx() * avatarSpread
                        rotationZ = -8f * avatarSpread
                    }
                )
                Avatar(
                    url = state.matchPhotoUrl,
                    description = "${state.matchName}'s photo",
                    modifier = Modifier.graphicsLayer {
                        translationX = 52.dp.toPx() * avatarSpread
                        rotationZ = 8f * avatarSpread
                    }
                )
                Surface(
                    modifier = Modifier
                        .size(52.dp)
                        .align(Alignment.BottomCenter)
                        .graphicsLayer {
                            scaleX = heartScale
                            scaleY = heartScale
                        },
                    shape = CircleShape,
                    color = AccentGold,
                    border = BorderStroke(3.dp, Color.White),
                    shadowElevation = 6.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = PrimaryGreenDark,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "You and ${state.matchName} liked each other.\nSay hi while it's fresh!",
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center,
                lineHeight = 24.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer { alpha = contentAlpha }
            )

            Spacer(modifier = Modifier.height(40.dp))

            Column(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .graphicsLayer { alpha = contentAlpha },
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Primary CTA
                Button(
                    onClick = onSendMessage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(27.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentGold,
                        contentColor = PrimaryGreenDark
                    )
                ) {
                    // Explicit color: the theme typography hardcodes TextPrimary
                    Text("Send a Message", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = PrimaryGreenDark)
                }
                // Secondary CTA
                OutlinedButton(
                    onClick = onKeepBrowsing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(27.dp),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.8f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Text("Keep Swiping", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun Avatar(url: String, description: String, modifier: Modifier = Modifier) {
    val avatarModifier = modifier
        .size(130.dp)
        .clip(CircleShape)
        .background(PrimaryGreenContainer)
        .border(4.dp, AccentGold, CircleShape)
    // Placeholder icon sits underneath, so a missing or still-loading photo
    // never leaves an empty circle
    Box(modifier = avatarModifier, contentAlignment = Alignment.Center) {
        Icon(
            Icons.Filled.Person,
            contentDescription = null,
            tint = PrimaryGreenDark.copy(alpha = 0.6f),
            modifier = Modifier.size(64.dp)
        )
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = description,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun Sparkle(modifier: Modifier, size: Dp, alpha: Float) {
    Icon(
        imageVector = Icons.Filled.Star,
        contentDescription = null,
        tint = AccentGoldLight.copy(alpha = 0.7f * alpha),
        modifier = modifier.size(size)
    )
}
