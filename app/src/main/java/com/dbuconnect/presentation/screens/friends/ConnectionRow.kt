package com.dbuconnect.presentation.screens.friends

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.DbuCardDefaults
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.StatusOnline
import com.dbuconnect.presentation.theme.SurfaceMuted
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.viewmodels.ConnectionEntry

/** A friend in the Connections list: photo, name, department and a Message button. */
@Composable
internal fun ConnectionRow(
    connection: ConnectionEntry,
    onClick: () -> Unit,
    onMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    DbuCard(
        onClick = onClick,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 5.dp),
        elevation = DbuCardDefaults.MutedElevation,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                AsyncImage(
                    model = connection.photoUrl,
                    contentDescription = connection.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(SurfaceMuted)
                )
                if (connection.isOnline) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(StatusOnline)
                            .border(2.dp, BackgroundWhite, CircleShape)
                            .align(Alignment.BottomEnd)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = connection.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (connection.department.isNotBlank()) {
                    Text(
                        text = connection.department,
                        fontSize = 13.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onMessage,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Chat,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Message",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LocalContentColor.current
                )
            }
        }
    }
}

private val previewConnections = listOf(
    ConnectionEntry(
        chatId = "match_0",
        userId = "u1",
        name = "Gelila Birhanu",
        photoUrl = "",
        department = "Software Engineering",
        isOnline = true,
        card = null
    ),
    ConnectionEntry(
        chatId = "match_1",
        userId = "u2",
        name = "Abel Tekle",
        photoUrl = "",
        department = "",
        isOnline = false,
        card = null
    )
)

@Preview(name = "Connection rows - light", showBackground = true)
@Composable
private fun ConnectionRowLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        Column(
            modifier = Modifier.background(BackgroundPrimary).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            previewConnections.forEach { ConnectionRow(it, onClick = {}, onMessage = {}) }
        }
    }
}

@Preview(name = "Connection rows - dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ConnectionRowDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        Column(
            modifier = Modifier.background(BackgroundPrimary).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            previewConnections.forEach { ConnectionRow(it, onClick = {}, onMessage = {}) }
        }
    }
}
