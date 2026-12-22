package com.dbuconnect.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenDark
import com.dbuconnect.presentation.theme.PrimaryGreenLight

/**
 * Event poster with a themed placeholder. The placeholder shows when the event has no
 * poster and stays visible behind the image while it loads or if it fails to load.
 */
@Composable
fun EventPoster(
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
