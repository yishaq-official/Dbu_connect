package com.dbuconnect.presentation.screens.friends

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.dbuconnect.data.models.FriendRequest
import com.dbuconnect.data.models.FriendRequestStatus
import com.dbuconnect.data.models.Match
import com.dbuconnect.presentation.common.UiState
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.DbuCardDefaults
import com.dbuconnect.presentation.components.EmptyStateView
import com.dbuconnect.presentation.components.MatchRowSkeleton
import com.dbuconnect.presentation.components.rememberShimmerBrush
import com.dbuconnect.presentation.theme.AccentPink
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.BorderFocused
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenContainer
import com.dbuconnect.presentation.theme.PrimaryGreenDark
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.StatusOnline
import com.dbuconnect.presentation.theme.SurfaceMuted
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.TextTertiary
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.FriendsViewModel
import com.dbuconnect.presentation.viewmodels.NotificationsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FriendsTab {
    FRIENDS,
    REQUESTS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsScreen(
    onChatClick: (String) -> Unit,
    onDiscoverClick: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    initialTab: FriendsTab = FriendsTab.FRIENDS,
    viewModel: FriendsViewModel = hiltViewModel(),
    notificationsViewModel: NotificationsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val newFriends by viewModel.newFriends.collectAsState()
    val chats by viewModel.chats.collectAsState()
    val incomingRequests by viewModel.incomingRequests.collectAsState()
    val sentRequests by viewModel.sentRequests.collectAsState()
    val pendingIncomingCount by viewModel.pendingIncomingCount.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val pendingRequestIds by viewModel.pendingRequestIds.collectAsState()
    val feedback by viewModel.feedback.collectAsState()
    val unreadNotificationsCount by notificationsViewModel.unreadCount.collectAsState()

    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    val snackbarHostState = remember { SnackbarHostState() }
    val pullRefreshState = rememberPullToRefreshState()

    LaunchedEffect(feedback) {
        val message = feedback ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        } finally {
            viewModel.clearFeedback()
        }
    }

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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = PrimaryGreenContainer,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.People,
                                        contentDescription = null,
                                        tint = PrimaryGreen,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Friends",
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 22.sp
                            )
                        }
                    },
                    actions = {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationsCount > 0) {
                                    Badge(
                                        containerColor = AccentPink,
                                        contentColor = Color.White
                                    ) {
                                        Text(text = "$unreadNotificationsCount")
                                    }
                                }
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            IconButton(onClick = onNavigateToNotifications) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = "Notifications",
                                    tint = TextSecondary
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPrimary)
                )

                Surface(color = BackgroundPrimary) {
                    Column {
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
                        ) {
                            FriendsTab.entries.forEachIndexed { index, tab ->
                                val isSelected = selectedTab == tab
                                val label = when (tab) {
                                    FriendsTab.FRIENDS -> "Friends"
                                    FriendsTab.REQUESTS -> if (pendingIncomingCount > 0) {
                                        "Requests ($pendingIncomingCount)"
                                    } else {
                                        "Requests"
                                    }
                                }
                                SegmentedButton(
                                    selected = isSelected,
                                    onClick = { selectedTab = tab },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = FriendsTab.entries.size
                                    ),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = PrimaryGreen,
                                        activeContentColor = Color.White,
                                        activeBorderColor = PrimaryGreen,
                                        inactiveContainerColor = BackgroundWhite,
                                        inactiveContentColor = TextSecondary,
                                        inactiveBorderColor = BorderDefault
                                    )
                                ) {
                                    Text(
                                        text = label,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = BorderDefault.copy(alpha = 0.45f))
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        when (selectedTab) {
            FriendsTab.FRIENDS -> {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = { viewModel.refreshNow() },
                    state = pullRefreshState,
                    modifier = Modifier.padding(paddingValues).fillMaxSize()
                ) {
                    FriendsConnectionsBody(
                        uiState = uiState,
                        newFriends = newFriends,
                        chats = chats,
                        searchQuery = searchQuery,
                        pendingIncomingCount = pendingIncomingCount,
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onChatClick = onChatClick,
                        onDiscoverClick = onDiscoverClick,
                        onViewRequests = { selectedTab = FriendsTab.REQUESTS },
                        modifier = Modifier
                    )
                }
            }

            FriendsTab.REQUESTS -> {
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = { viewModel.refreshNow() },
                    state = pullRefreshState,
                    modifier = Modifier.padding(paddingValues).fillMaxSize()
                ) {
                    FriendRequestsBody(
                        incomingRequests = incomingRequests,
                        sentRequests = sentRequests,
                        pendingRequestIds = pendingRequestIds,
                        onAccept = viewModel::acceptRequest,
                        onDecline = viewModel::declineRequest,
                        onCancelSent = viewModel::cancelSentRequest,
                        onDiscoverClick = onDiscoverClick,
                        modifier = Modifier
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendsConnectionsBody(
    uiState: UiState<Unit>,
    newFriends: List<Match>,
    chats: List<Match>,
    searchQuery: String,
    pendingIncomingCount: Int,
    onSearchQueryChange: (String) -> Unit,
    onChatClick: (String) -> Unit,
    onDiscoverClick: () -> Unit,
    onViewRequests: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shimmerBrush = if (uiState is UiState.Loading) rememberShimmerBrush() else null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
    ) {
        item(key = "friends_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                placeholder = { Text("Search friends or messages...", color = TextTertiary) },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = TextSecondary)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear", tint = TextSecondary)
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

        if (pendingIncomingCount > 0) {
            item(key = "pending_requests_banner") {
                DbuCard(
                    onClick = onViewRequests,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    containerColor = if (isAppInDarkTheme) PrimaryGreen.copy(alpha = 0.2f) else PrimaryGreenContainer,
                    elevation = DbuCardDefaults.MutedElevation,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.MarkEmailUnread,
                                contentDescription = null,
                                tint = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreenDark
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "$pendingIncomingCount pending connection ${if (pendingIncomingCount == 1) "request" else "requests"}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreenDark
                            )
                        }
                        Text(
                            text = "Review",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
                        )
                    }
                }
            }
        }

        when {
            uiState is UiState.Loading && newFriends.isEmpty() && chats.isEmpty() -> {
                items(count = 4, key = { "friend_skeleton_$it" }) {
                    MatchRowSkeleton(brush = shimmerBrush ?: rememberShimmerBrush())
                }
            }

            newFriends.isEmpty() && chats.isEmpty() -> {
                item(key = "friends_empty") {
                    EmptyStateView(
                        icon = Icons.Outlined.PeopleOutline,
                        title = if (searchQuery.isNotBlank()) "No matching friends" else "No friends yet",
                        description = if (searchQuery.isNotBlank()) {
                            "Try another name or clear your search filter."
                        } else {
                            "Connect with classmates on Discover to start chatting and collaborating."
                        },
                        primaryActionText = if (searchQuery.isNotBlank()) "Clear Search" else "Explore Discover",
                        onPrimaryAction = {
                            if (searchQuery.isNotBlank()) onSearchQueryChange("") else onDiscoverClick()
                        }
                    )
                }
            }

            else -> {
                if (newFriends.isNotEmpty()) {
                    item(key = "new_friends_header") {
                        Text(
                            text = "Recently Connected",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                    item(key = "new_friends_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(newFriends, key = { "new_${it.id}" }) { friend ->
                                NewFriendAvatarItem(
                                    friend = friend,
                                    onClick = { onChatClick(friend.id) }
                                )
                            }
                        }
                    }
                }

                if (chats.isNotEmpty()) {
                    item(key = "messages_header") {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Messages",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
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
}

@Composable
private fun FriendRequestsBody(
    incomingRequests: List<FriendRequest>,
    sentRequests: List<FriendRequest>,
    pendingRequestIds: Set<String>,
    onAccept: (FriendRequest) -> Unit,
    onDecline: (FriendRequest) -> Unit,
    onCancelSent: (FriendRequest) -> Unit,
    onDiscoverClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (incomingRequests.isEmpty() && sentRequests.isEmpty()) {
            item(key = "requests_empty") {
                EmptyStateView(
                    icon = Icons.Outlined.PersonAddAlt,
                    title = "No pending requests",
                    description = "Incoming connection requests from classmates and requests you send will appear here.",
                    primaryActionText = "Find Classmates",
                    onPrimaryAction = onDiscoverClick
                )
            }
        } else {
            if (incomingRequests.isNotEmpty()) {
                item(key = "incoming_header") {
                    Text(
                        text = "Incoming Requests (${incomingRequests.size})",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }

                items(incomingRequests, key = { "in_${it.id}" }) { request ->
                    IncomingFriendRequestCard(
                        request = request,
                        isPending = request.id in pendingRequestIds,
                        onAccept = { onAccept(request) },
                        onDecline = { onDecline(request) }
                    )
                }
            }

            if (sentRequests.isNotEmpty()) {
                item(key = "sent_header") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sent Requests (${sentRequests.size})",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }

                items(sentRequests, key = { "out_${it.id}" }) { request ->
                    SentFriendRequestCard(
                        request = request,
                        isPending = request.id in pendingRequestIds,
                        onCancel = { onCancelSent(request) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NewFriendAvatarItem(
    friend: Match,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .width(76.dp)
    ) {
        Box {
            AsyncImage(
                model = friend.userPhotoUrl,
                contentDescription = friend.userName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .border(2.dp, PrimaryGreen, CircleShape)
            )
            if (friend.isOnline) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(StatusOnline)
                        .border(2.dp, BackgroundWhite, CircleShape)
                        .align(Alignment.BottomEnd)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = friend.userName.split(" ").first(),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FriendChatRow(
    friend: Match,
    onClick: () -> Unit
) {
    DbuCard(
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
        elevation = DbuCardDefaults.MutedElevation,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                AsyncImage(
                    model = friend.userPhotoUrl,
                    contentDescription = friend.userName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                )
                if (friend.isOnline) {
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
                    text = friend.userName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (friend.lastMessage != null) {
                    Text(
                        text = formatLastMessagePreview(friend.lastMessage),
                        fontSize = 14.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                friend.lastMessageTime?.let { time ->
                    Text(
                        text = formatFriendTime(time),
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
                if (friend.unreadCount > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = PrimaryGreen,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${friend.unreadCount}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun IncomingFriendRequestCard(
    request: FriendRequest,
    isPending: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    DbuCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = request.otherUserPhotoUrl,
                contentDescription = request.otherUserName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(SurfaceMuted)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.otherUserName,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (request.department.isNotBlank()) {
                    Text(
                        text = "${request.department} • Year ${request.year}",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (request.note.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceMuted
            ) {
                Text(
                    text = "\"${request.note}\"",
                    fontSize = 13.sp,
                    color = TextPrimary,
                    lineHeight = 18.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { if (!isPending) onDecline() },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BorderDefault),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
            ) {
                Text("Decline", fontSize = 14.sp, color = TextSecondary)
            }

            Button(
                onClick = { if (!isPending) onAccept() },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
            ) {
                if (isPending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Text("Accept", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SentFriendRequestCard(
    request: FriendRequest,
    isPending: Boolean,
    onCancel: () -> Unit
) {
    DbuCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = request.otherUserPhotoUrl,
                contentDescription = request.otherUserName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SurfaceMuted)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.otherUserName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (request.department.isNotBlank()) {
                    Text(
                        text = "${request.department} • Year ${request.year}",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = { if (!isPending) onCancel() },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BorderDefault),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.height(36.dp)
            ) {
                if (isPending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = TextSecondary
                    )
                } else {
                    Text("Cancel", fontSize = 13.sp, color = TextSecondary)
                }
            }
        }
    }
}

private fun formatLastMessagePreview(raw: String): String {
    val trimmed = raw.trim()
    val withoutReply = if (trimmed.startsWith("Replying to:\n\"")) {
        trimmed.substringAfter("\"\n\n", trimmed).trim()
    } else {
        trimmed
    }

    val prefix = when {
        withoutReply.startsWith("📷 Image: ") -> "📷 Image: "
        withoutReply.startsWith("🎥 Video: ") -> "🎥 Video: "
        withoutReply.startsWith("📁 File: ") -> "📁 File: "
        else -> return withoutReply
    }

    val parts = withoutReply.removePrefix(prefix).split("\n\n", limit = 2)
    val rawUrl = parts[0].trim()
    val caption = if (parts.size > 1) parts[1].trim() else ""
    val cleanPath = android.net.Uri.parse(rawUrl.substringBefore('#')).path.orEmpty()
    val ext = cleanPath.substringAfterLast('.', "").lowercase()
    val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "rtf", "zip", "rar", "7z", "apk", "json", "xml")
    val isDocUrl = ext in docExts

    val fragment = rawUrl.substringAfter('#', "")
    val embeddedName = fragment.split('&')
        .firstOrNull { it.startsWith("name=") }
        ?.removePrefix("name=")
        ?.let { runCatching { android.net.Uri.decode(it) }.getOrDefault(it) }
        ?.trim()
        .orEmpty()

    return when {
        prefix == "🎥 Video: " -> {
            if (caption.isNotBlank()) "🎥 $caption"
            else if (embeddedName.isNotBlank()) "🎥 $embeddedName"
            else "🎥 Video"
        }
        prefix == "📁 File: " || isDocUrl -> {
            if (embeddedName.isNotBlank()) "📄 $embeddedName"
            else if (caption.isNotBlank()) "📄 $caption"
            else "📄 Document"
        }
        else -> {
            if (caption.isNotBlank()) "📷 $caption" else "📷 Photo"
        }
    }
}

private fun formatFriendTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("h:mm a", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

@Preview(name = "Incoming Request Card Light", showBackground = true)
@Composable
private fun IncomingRequestCardLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        Surface(color = BackgroundPrimary) {
            Box(modifier = Modifier.padding(16.dp)) {
                IncomingFriendRequestCard(
                    request = FriendRequest(
                        id = "req_1",
                        senderId = "u1",
                        receiverId = "me",
                        otherUserId = "u1",
                        otherUserName = "Senait Hailu",
                        department = "Law (LLB)",
                        year = 4,
                        note = "Hey! Would love to connect and grab warm tea near the main library.",
                        status = FriendRequestStatus.PENDING,
                        isIncoming = true
                    ),
                    isPending = false,
                    onAccept = {},
                    onDecline = {}
                )
            }
        }
    }
}

@Preview(
    name = "Incoming Request Card Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun IncomingRequestCardDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        Surface(color = BackgroundPrimary) {
            Box(modifier = Modifier.padding(16.dp)) {
                IncomingFriendRequestCard(
                    request = FriendRequest(
                        id = "req_1",
                        senderId = "u1",
                        receiverId = "me",
                        otherUserId = "u1",
                        otherUserName = "Senait Hailu",
                        department = "Law (LLB)",
                        year = 4,
                        note = "Hey! Would love to connect and grab warm tea near the main library.",
                        status = FriendRequestStatus.PENDING,
                        isIncoming = true
                    ),
                    isPending = false,
                    onAccept = {},
                    onDecline = {}
                )
            }
        }
    }
}
