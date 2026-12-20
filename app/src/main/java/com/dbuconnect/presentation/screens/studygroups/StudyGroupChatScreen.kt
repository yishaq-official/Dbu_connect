package com.dbuconnect.presentation.screens.studygroups

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.dbuconnect.data.api.getValidPhotoUrl
import com.dbuconnect.data.models.StudyGroupMember
import com.dbuconnect.data.models.StudyGroupMessage
import com.dbuconnect.presentation.components.EmptyStateView
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.BorderFocused
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenContainer
import com.dbuconnect.presentation.theme.PrimaryGreenDark
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.SurfaceMuted
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.TextTertiary
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.StudyGroupChatViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyGroupChatScreen(
    onBack: () -> Unit,
    viewModel: StudyGroupChatViewModel = hiltViewModel()
) {
    val group by viewModel.group.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val pinnedMessage by viewModel.pinnedMessage.collectAsState()
    val members by viewModel.members.collectAsState()
    val draftText by viewModel.draftText.collectAsState()
    val replyingTo by viewModel.replyingTo.collectAsState()
    val mentionSuggestions by viewModel.mentionSuggestions.collectAsState()
    val isSending by viewModel.isSending.collectAsState()
    val isLoadingInitial by viewModel.isLoadingInitial.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val currentUserId = currentUser?.id.orEmpty()
    val isOwner = group != null && currentUserId.isNotBlank() && group?.creatorId == currentUserId
    val accentGreen = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen

    LaunchedEffect(errorMessage) {
        val message = errorMessage ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(message)
        } finally {
            viewModel.clearError()
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        topBar = {
            Surface(shadowElevation = 1.dp, color = BackgroundWhite) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = group?.title ?: "Group Discussion",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val count = if (members.isNotEmpty()) members.size else group?.memberCount ?: 0
                            val subtitle = buildList {
                                group?.courseCode?.takeIf { it.isNotBlank() }?.let { add(it) }
                                if (count > 0) add("$count members")
                            }.joinToString(" • ")
                            if (subtitle.isNotBlank()) {
                                Text(
                                    text = subtitle,
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundWhite)
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
        ) {
            pinnedMessage?.let { pinned ->
                PinnedMessageBanner(
                    message = pinned,
                    isOwner = isOwner,
                    onClick = {
                        val idx = messages.indexOfFirst { it.id == pinned.id }
                        if (idx >= 0) {
                            coroutineScope.launch { listState.animateScrollToItem(idx) }
                        }
                    },
                    onUnpin = { viewModel.togglePin(pinned) }
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    isLoadingInitial && messages.isEmpty() -> {
                        CircularProgressIndicator(
                            color = accentGreen,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    messages.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                icon = Icons.Outlined.Forum,
                                title = "Start the discussion",
                                description = "Share notes, ask questions, reply to classmates, or @mention members."
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(messages, key = { _, msg -> msg.id }) { index, msg ->
                                val isMine = currentUserId.isNotBlank() && msg.senderId == currentUserId
                                val prev = messages.getOrNull(index - 1)
                                val showSenderHeader = !isMine && (prev == null || prev.senderId != msg.senderId)

                                StudyGroupMessageBubble(
                                    message = msg,
                                    isMine = isMine,
                                    showSenderHeader = showSenderHeader,
                                    canPin = isOwner,
                                    onReply = { viewModel.setReplyingTo(msg) },
                                    onTogglePin = { viewModel.togglePin(msg) },
                                    onQuoteClick = { replyId ->
                                        val targetIdx = messages.indexOfFirst { it.id == replyId }
                                        if (targetIdx >= 0) {
                                            coroutineScope.launch {
                                                listState.animateScrollToItem(targetIdx)
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (mentionSuggestions.isNotEmpty()) {
                MentionSuggestionsPopup(
                    suggestions = mentionSuggestions,
                    onSelect = { member -> viewModel.insertMention(member.username) }
                )
            }

            replyingTo?.let { target ->
                ReplyComposerBanner(
                    target = target,
                    onCancel = { viewModel.setReplyingTo(null) }
                )
            }

            GroupChatComposer(
                text = draftText,
                isSending = isSending,
                onTextChange = { viewModel.updateDraftText(it) },
                onSend = { viewModel.sendMessage() }
            )
        }
    }
}

@Composable
private fun PinnedMessageBanner(
    message: StudyGroupMessage,
    isOwner: Boolean,
    onClick: () -> Unit,
    onUnpin: () -> Unit
) {
    val accentGreen = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
    Surface(
        color = BackgroundWhite,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentGreen)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = Icons.Outlined.PushPin,
                contentDescription = null,
                tint = accentGreen,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pinned Message",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentGreen
                )
                Text(
                    text = message.text,
                    fontSize = 12.sp,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isOwner) {
                IconButton(onClick = onUnpin, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Unpin message",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
    HorizontalDivider(color = BorderDefault.copy(alpha = 0.5f))
}

@Composable
private fun StudyGroupMessageBubble(
    message: StudyGroupMessage,
    isMine: Boolean,
    showSenderHeader: Boolean,
    canPin: Boolean,
    onReply: () -> Unit,
    onTogglePin: () -> Unit,
    onQuoteClick: (String) -> Unit
) {
    val isDark = isAppInDarkTheme
    val accentGreen = if (isDark) PrimaryGreenLight else PrimaryGreen
    val bubbleColor = if (isMine) PrimaryGreen else BackgroundWhite
    val textColor = if (isMine) Color.White else TextPrimary
    val metaColor = if (isMine) Color.White.copy(alpha = 0.78f) else TextTertiary
    val mentionColor = if (isMine) Color(0xFFD9F99D) else accentGreen
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMine) {
            if (showSenderHeader) {
                AsyncImage(
                    model = getValidPhotoUrl(message.senderPhotoUrl, message.senderId, message.senderName),
                    contentDescription = message.senderName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                )
            } else {
                Spacer(modifier = Modifier.width(32.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Box {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (isMine) 16.dp else 4.dp,
                    bottomEnd = if (isMine) 4.dp else 16.dp
                ),
                color = bubbleColor,
                border = if (isMine) null else BorderStroke(1.dp, BorderDefault.copy(alpha = 0.6f)),
                shadowElevation = 0.5.dp,
                modifier = Modifier
                    .widthIn(max = 285.dp)
                    .clickable { menuExpanded = true }
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (showSenderHeader) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 3.dp)
                        ) {
                            Text(
                                text = message.senderName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (message.senderUsername.isNotBlank()) {
                                Text(
                                    text = "@${message.senderUsername}",
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    maxLines = 1
                                )
                            }
                            if (message.senderIsOwner) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = PrimaryGreenContainer
                                ) {
                                    Text(
                                        text = "Owner",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryGreenDark,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (!message.replyToId.isNullOrBlank() && message.replyToText.isNotBlank()) {
                        Surface(
                            color = if (isMine) Color.White.copy(alpha = 0.16f) else SurfaceMuted,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clickable { onQuoteClick(message.replyToId) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(26.dp)
                                        .background(if (isMine) Color.White else accentGreen)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    if (message.replyToSenderName.isNotBlank()) {
                                        Text(
                                            text = message.replyToSenderName,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isMine) Color.White else accentGreen,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = message.replyToText,
                                        fontSize = 11.sp,
                                        color = if (isMine) Color.White.copy(alpha = 0.85f) else TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = highlightMentions(message.text, mentionColor),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = textColor
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (message.isPinned) {
                            Icon(
                                imageVector = Icons.Outlined.PushPin,
                                contentDescription = "Pinned",
                                tint = metaColor,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                        Text(
                            text = formatGroupMessageTime(message.timestamp),
                            fontSize = 10.sp,
                            color = metaColor
                        )
                    }
                }
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Reply") },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null)
                    },
                    onClick = {
                        menuExpanded = false
                        onReply()
                    }
                )
                if (canPin) {
                    DropdownMenuItem(
                        text = { Text(if (message.isPinned) "Unpin" else "Pin Announcement") },
                        leadingIcon = {
                            Icon(Icons.Outlined.PushPin, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onTogglePin()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MentionSuggestionsPopup(
    suggestions: List<StudyGroupMember>,
    onSelect: (StudyGroupMember) -> Unit
) {
    Surface(
        color = BackgroundWhite,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, BorderDefault.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.heightIn(max = 200.dp)) {
            suggestions.forEach { member ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(member) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = getValidPhotoUrl(member.photoUrl, member.userId, member.name),
                        contentDescription = member.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = member.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "@${member.username}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplyComposerBanner(
    target: StudyGroupMessage,
    onCancel: () -> Unit
) {
    val accentGreen = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
    Surface(
        color = BackgroundWhite,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Reply,
                contentDescription = null,
                tint = accentGreen,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Replying to ${target.senderName}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentGreen,
                    maxLines = 1
                )
                Text(
                    text = target.text,
                    fontSize = 12.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onCancel, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cancel reply",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun GroupChatComposer(
    text: String,
    isSending: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit
) {
    HorizontalDivider(color = BorderDefault.copy(alpha = 0.6f))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BackgroundWhite)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier.weight(1f),
            placeholder = {
                Text(
                    text = "Message group... (use @ to mention)",
                    color = TextTertiary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            maxLines = 4,
            shape = RoundedCornerShape(22.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BorderFocused,
                unfocusedBorderColor = BorderDefault,
                focusedContainerColor = BackgroundPrimary,
                unfocusedContainerColor = BackgroundPrimary,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = PrimaryGreen
            )
        )

        Surface(
            shape = CircleShape,
            color = if (text.isNotBlank() && !isSending) PrimaryGreen else SurfaceMuted,
            modifier = Modifier.size(46.dp)
        ) {
            IconButton(
                onClick = onSend,
                enabled = text.isNotBlank() && !isSending
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = PrimaryGreen
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        tint = if (text.isNotBlank()) Color.White else TextTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun highlightMentions(text: String, mentionColor: Color): AnnotatedString {
    val regex = Regex("@[a-zA-Z][a-zA-Z0-9_]{2,23}")
    return buildAnnotatedString {
        append(text)
        regex.findAll(text).forEach { match ->
            addStyle(
                style = SpanStyle(
                    color = mentionColor,
                    fontWeight = FontWeight.SemiBold
                ),
                start = match.range.first,
                end = match.range.last + 1
            )
        }
    }
}

private fun formatGroupMessageTime(timestamp: Long): String {
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
}
