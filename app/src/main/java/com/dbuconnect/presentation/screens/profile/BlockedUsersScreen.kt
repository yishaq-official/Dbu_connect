package com.dbuconnect.presentation.screens.profile

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.dbuconnect.data.api.getValidPhotoUrl
import com.dbuconnect.data.models.BlockedUser
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.EmptyStateView
import com.dbuconnect.presentation.components.MatchListSkeleton
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.ProfileViewModel

@Composable
fun BlockedUsersScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.loadBlockedUsers()
    }

    LaunchedEffect(state.actionMessage) {
        val message = state.actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearActionMessage()
    }

    BlockedUsersContent(
        blockedUsers = state.blockedUsers,
        isLoading = state.isLoadingBlockedUsers,
        unblockingUserIds = state.unblockingUserIds,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onRefresh = { viewModel.loadBlockedUsers() },
        onUnblock = { userId -> viewModel.unblockUser(userId) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedUsersContent(
    blockedUsers: List<BlockedUser>,
    isLoading: Boolean,
    unblockingUserIds: Set<String>,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onUnblock: (String) -> Unit
) {
    val isDark = isAppInDarkTheme
    val accentGreen = if (isDark) PrimaryGreenLight else PrimaryGreen

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier.shadow(
                    elevation = 2.dp,
                    spotColor = Color.Black.copy(alpha = 0.05f)
                )
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = "Blocked Users",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPrimary)
                )
                HorizontalDivider(color = BorderDefault.copy(alpha = 0.45f))
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = isLoading && blockedUsers.isNotEmpty(),
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                isLoading && blockedUsers.isEmpty() -> {
                    MatchListSkeleton(
                        modifier = Modifier.fillMaxSize()
                    )
                }

                blockedUsers.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateView(
                            icon = Icons.Outlined.Block,
                            title = "No blocked users",
                            description = "Students you block from Discover or Chat appear here. You can unblock them anytime.",
                            secondaryActionText = "Refresh",
                            onSecondaryAction = onRefresh
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(blockedUsers, key = { it.id }) { blocked ->
                            val isUnblocking = blocked.id in unblockingUserIds
                            BlockedUserRowCard(
                                user = blocked,
                                isUnblocking = isUnblocking,
                                accentGreen = accentGreen,
                                onUnblock = { onUnblock(blocked.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockedUserRowCard(
    user: BlockedUser,
    isUnblocking: Boolean,
    accentGreen: Color,
    onUnblock: () -> Unit
) {
    val academicDetails = when {
        user.department.isNotBlank() && user.year > 0 -> "${user.department} • Year ${user.year}"
        user.department.isNotBlank() -> user.department
        user.year > 0 -> "Year ${user.year}"
        else -> "DBU Student"
    }

    DbuCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = getValidPhotoUrl(user.photoUrl, user.id, user.name),
                contentDescription = "${user.name}'s photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.name.ifBlank { "Student" },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = academicDetails,
                    fontSize = 12.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            OutlinedButton(
                onClick = onUnblock,
                enabled = !isUnblocking,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accentGreen.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = accentGreen),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                if (isUnblocking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accentGreen
                    )
                } else {
                    Text(
                        text = "Unblock",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun sampleBlockedUsers(): List<BlockedUser> = listOf(
    BlockedUser(
        id = "u-10",
        name = "Dawit Tadesse",
        department = "Mechanical Engineering",
        year = 3
    ),
    BlockedUser(
        id = "u-11",
        name = "Hanna Solomon",
        department = "Computer Science",
        year = 2
    )
)

@Preview(name = "Blocked Users List Light", showBackground = true)
@Composable
private fun BlockedUsersLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        BlockedUsersContent(
            blockedUsers = sampleBlockedUsers(),
            isLoading = false,
            unblockingUserIds = emptySet(),
            onBack = {},
            onRefresh = {},
            onUnblock = {}
        )
    }
}

@Preview(
    name = "Blocked Users Empty Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun BlockedUsersEmptyDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        BlockedUsersContent(
            blockedUsers = emptyList(),
            isLoading = false,
            unblockingUserIds = emptySet(),
            onBack = {},
            onRefresh = {},
            onUnblock = {}
        )
    }
}
