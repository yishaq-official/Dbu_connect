package com.dbuconnect.presentation.screens.messages

import android.content.res.Configuration
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import com.dbuconnect.data.models.Match
import com.dbuconnect.presentation.common.UiState
import com.dbuconnect.presentation.components.DbuMainHeader
import com.dbuconnect.presentation.components.EmptyStateView
import com.dbuconnect.presentation.components.MatchRowSkeleton
import com.dbuconnect.presentation.components.rememberShimmerBrush
import com.dbuconnect.presentation.screens.friends.FriendChatRow
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.BorderFocused
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.TextTertiary
import com.dbuconnect.presentation.viewmodels.MessagesViewModel
import com.dbuconnect.presentation.viewmodels.NotificationsViewModel

/** Messages tab: search box and the list of chats. Tapping a chat opens it. */
@Composable
fun MessagesScreen(
    onChatClick: (String) -> Unit,
    onOpenConnections: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToSettings: () -> Unit,
    viewModel: MessagesViewModel = hiltViewModel(),
    notificationsViewModel: NotificationsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val chats by viewModel.chats.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val unreadNotificationsCount by notificationsViewModel.unreadCount.collectAsState()

    // Refresh only while this screen is visible and the app is in the foreground
    LifecycleStartEffect(viewModel) {
        viewModel.startPolling()
        onStopOrDispose { viewModel.stopPolling() }
    }

    Scaffold(
        topBar = {
            DbuMainHeader(
                title = "Messages",
                unreadNotificationsCount = unreadNotificationsCount,
                onNavigateToNotifications = onNavigateToNotifications,
                onNavigateToSettings = onNavigateToSettings,
                icon = Icons.Outlined.ChatBubbleOutline
            )
        },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        MessagesContent(
            uiState = uiState,
            chats = chats,
            searchQuery = searchQuery,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onChatClick = onChatClick,
            onOpenConnections = onOpenConnections,
            onRetry = viewModel::refreshNow,
            modifier = Modifier.padding(paddingValues)
        )
    }
}

@Composable
internal fun MessagesContent(
    uiState: UiState<Unit>,
    chats: List<Match>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onChatClick: (String) -> Unit,
    onOpenConnections: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item(key = "messages_search") {
            ChatSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        when {
            uiState is UiState.Loading && chats.isEmpty() -> {
                items(count = 5, key = { "chat_skeleton_$it" }) {
                    MatchRowSkeleton(brush = rememberShimmerBrush())
                }
            }

            uiState is UiState.Error && chats.isEmpty() && searchQuery.isBlank() -> {
                item(key = "messages_error") {
                    EmptyStateView(
                        icon = Icons.Outlined.CloudOff,
                        title = "Couldn't load your chats",
                        description = uiState.message,
                        primaryActionText = "Try Again",
                        onPrimaryAction = onRetry
                    )
                }
            }

            chats.isEmpty() && searchQuery.isNotBlank() -> {
                item(key = "messages_no_match") {
                    EmptyStateView(
                        icon = Icons.Outlined.Search,
                        title = "No matching chats",
                        description = "Try another name or clear your search.",
                        primaryActionText = "Clear Search",
                        onPrimaryAction = { onSearchQueryChange("") }
                    )
                }
            }

            chats.isEmpty() -> {
                item(key = "messages_empty") {
                    EmptyStateView(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = "No messages yet",
                        description = "Say hi to one of your connections to start a chat.",
                        primaryActionText = "Open Connections",
                        onPrimaryAction = onOpenConnections
                    )
                }
            }

            else -> {
                items(chats, key = { "chat_${it.id}" }) { chat ->
                    FriendChatRow(
                        friend = chat,
                        onClick = { onChatClick(chat.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text("Search chats or messages...", color = TextTertiary) },
        leadingIcon = {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = TextSecondary)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = TextSecondary)
                }
            }
        },
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BorderFocused,
            unfocusedBorderColor = BorderDefault,
            focusedContainerColor = BackgroundWhite,
            unfocusedContainerColor = BackgroundWhite,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary
        ),
        singleLine = true
    )
}

private val previewChats = listOf(
    Match(
        id = "m1",
        userAId = "me",
        userBId = "u1",
        userName = "Sara Tesfaye",
        userPhotoUrl = "",
        createdAt = 0L,
        lastMessage = "See you at the library at 4?",
        lastMessageTime = 1_700_000_000_000L,
        unreadCount = 2,
        isOnline = true
    ),
    Match(
        id = "m2",
        userAId = "me",
        userBId = "u2",
        userName = "Abel Kebede",
        userPhotoUrl = "",
        createdAt = 0L,
        lastMessage = "Thanks for the notes!",
        lastMessageTime = 1_699_990_000_000L
    )
)

@Preview(name = "Messages light", showBackground = true, widthDp = 380, heightDp = 520)
@Composable
private fun MessagesContentLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        MessagesContent(
            uiState = UiState.Success(Unit),
            chats = previewChats,
            searchQuery = "",
            onSearchQueryChange = {},
            onChatClick = {},
            onOpenConnections = {},
            onRetry = {}
        )
    }
}

@Preview(
    name = "Messages dark",
    showBackground = true,
    widthDp = 380,
    heightDp = 520,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun MessagesContentDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        MessagesContent(
            uiState = UiState.Success(Unit),
            chats = previewChats,
            searchQuery = "",
            onSearchQueryChange = {},
            onChatClick = {},
            onOpenConnections = {},
            onRetry = {}
        )
    }
}
