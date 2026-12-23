package com.dbuconnect.presentation.screens.chat

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.dbuconnect.data.models.Message
import com.dbuconnect.presentation.theme.*
import com.dbuconnect.presentation.viewmodels.ChatViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    onBack: () -> Unit,
    viewModel: ChatViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    
    var showMenu by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<Message?>(null) }
    var replyingToMessage by remember { mutableStateOf<Message?>(null) }
    var messageToDelete by remember { mutableStateOf<Message?>(null) }
    var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState()

    fullScreenImageUrl?.let { imageUrl ->
        FullScreenImageViewer(
            imageUrl = imageUrl,
            onDismiss = { fullScreenImageUrl = null }
        )
    }
    
    if (selectedMessage != null) {
        val msg = selectedMessage!!
        val isMe = msg.senderId == state.currentUserId || msg.senderId == "current_user"
        
        ModalBottomSheet(
            onDismissRequest = { selectedMessage = null },
            sheetState = sheetState,
            containerColor = BackgroundWhite
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                if (!isMe) {
                    BottomSheetItem(
                        icon = Icons.AutoMirrored.Filled.Reply, 
                        title = "Reply",
                        onClick = {
                            replyingToMessage = msg
                            selectedMessage = null
                        }
                    )
                }
                BottomSheetItem(
                    icon = Icons.Filled.ContentCopy, 
                    title = "Copy",
                    onClick = {
                        var textToCopy = msg.text
                        if (textToCopy.startsWith("Replying to:\n\"")) textToCopy = textToCopy.substringAfter("\"\n\n")
                        if (textToCopy.startsWith("📷 Image: ")) textToCopy = textToCopy.substringAfter("📷 Image: ").substringAfter("\n\n")
                        if (textToCopy.startsWith("🎥 Video: ")) textToCopy = textToCopy.substringAfter("🎥 Video: ").substringAfter("\n\n")
                        if (textToCopy.startsWith("📁 File: ")) textToCopy = textToCopy.substringAfter("📁 File: ").substringAfter("\n\n")
                        
                        clipboardManager.setText(AnnotatedString(textToCopy))
                        Toast.makeText(context, "Message copied", Toast.LENGTH_SHORT).show()
                        selectedMessage = null
                    }
                )
                if (isMe && !msg.text.startsWith("📷 Image: ") && !msg.text.startsWith("🎥 Video: ") && !msg.text.startsWith("📁 File: ")) {
                    BottomSheetItem(
                        icon = Icons.Filled.Edit, 
                        title = "Edit",
                        onClick = {
                            viewModel.setEditingMessage(msg)
                            selectedMessage = null
                        }
                    )
                }
                val rawAttachmentForDownload = extractRawAttachmentUrl(msg.text)
                val attachmentUrlForDownload = stripUrlFragment(rawAttachmentForDownload)
                if (attachmentUrlForDownload.startsWith("http")) {
                    BottomSheetItem(
                        icon = Icons.Filled.Download,
                        title = "Save to Downloads",
                        onClick = {
                            val isVid = msg.text.startsWith("🎥 Video: ")
                            val isImg = msg.text.startsWith("📷 Image: ") && !isDocumentUrl(attachmentUrlForDownload)
                            val fileName = extractEmbeddedFileName(rawAttachmentForDownload)
                                .ifBlank { extractDisplayFileName(attachmentUrlForDownload, isVid, isImg) }
                            downloadToDeviceDownloads(context, attachmentUrlForDownload, fileName, isVid, isImg)
                            selectedMessage = null
                        }
                    )
                }
                if (msg.status == com.dbuconnect.data.models.MessageStatus.FAILED) {
                    BottomSheetItem(
                        icon = Icons.Filled.Refresh,
                        title = "Retry / Resend",
                        tint = PrimaryGreen,
                        onClick = {
                            viewModel.retryMessage(msg)
                            selectedMessage = null
                        }
                    )
                }
                BottomSheetItem(
                    icon = Icons.Filled.Delete, 
                    title = "Delete",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = {
                        messageToDelete = msg
                        selectedMessage = null
                    }
                )
            }
        }
    }
    
    messageToDelete?.let { msg ->
        val isMe = msg.senderId == state.currentUserId || msg.senderId == "current_user"
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            title = { Text("Delete Message") },
            text = { Text("Do you want to delete this message?") },
            confirmButton = {
                if (isMe) {
                    TextButton(
                        onClick = {
                            viewModel.deleteMessage(msg.id, deleteForBoth = true)
                            messageToDelete = null
                        }
                    ) {
                        Text("Delete for everyone", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteMessage(msg.id, deleteForBoth = false)
                        messageToDelete = null
                    }
                ) {
                    Text("Delete for me", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.setAttachedFile(it.toString()) }
    }

    val quickPrompts = listOf("Coffee soon?", "Study together?", "Meet at library?")

    val lastMessageId = messages.lastOrNull()?.id
    LaunchedEffect(lastMessageId) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    LaunchedEffect(state.actionMessage, state.error) {
        val message = state.actionMessage ?: state.error
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearTransientMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = state.matchPhotoUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = state.matchName.ifEmpty { "Chat" },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                                color = TextPrimary
                            )
                            if (state.isOnline) {
                                Text(
                                    text = "Online",
                                    fontSize = 12.sp,
                                    color = PrimaryGreen,
                                    fontWeight = FontWeight.Medium
                                )
                            } else if (state.matchId.isNotEmpty()) {
                                Text(
                                    text = "Last seen recently",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = TextPrimary)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Report") },
                                onClick = {
                                    showMenu = false
                                    viewModel.reportMatch()
                                },
                                leadingIcon = { Icon(Icons.Outlined.Flag, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text("Block") },
                                onClick = {
                                    showMenu = false
                                    viewModel.blockMatch()
                                },
                                leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null) }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundWhite)
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier.background(BackgroundWhite)
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(quickPrompts) { prompt ->
                        Surface(
                            onClick = { viewModel.sendQuickPrompt(prompt) },
                            shape = RoundedCornerShape(50),
                            color = PrimaryGreen
                        ) {
                            Text(
                                text = prompt,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                fontSize = 13.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                HorizontalDivider(color = BorderDefault)

                // Replying banner
                if (replyingToMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceMuted)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Replying to ${state.matchName}", fontSize = 12.sp, color = PrimaryGreen, fontWeight = FontWeight.Bold)
                            var preview = replyingToMessage!!.text
                            if (preview.startsWith("Replying to:\n\"")) preview = preview.substringAfter("\"\n\n")
                            if (preview.startsWith("📷 Image: ")) preview = "Image"
                            if (preview.startsWith("🎥 Video: ")) preview = "Video"
                            if (preview.startsWith("📁 File: ")) preview = "Document"
                            Text(preview, maxLines = 1, fontSize = 13.sp, color = TextSecondary)
                        }
                        IconButton(onClick = { replyingToMessage = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel reply", modifier = Modifier.size(20.dp), tint = TextSecondary)
                        }
                    }
                    HorizontalDivider(color = BorderDefault)
                }

                // Edit banner
                if (state.editingMessageId != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceMuted)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Edit Message", fontSize = 12.sp, color = PrimaryGreen, fontWeight = FontWeight.Bold)
                            Text(state.editingMessagePreview ?: "", maxLines = 1, fontSize = 13.sp, color = TextSecondary)
                        }
                        IconButton(onClick = { viewModel.setEditingMessage(null) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel edit", modifier = Modifier.size(20.dp), tint = TextSecondary)
                        }
                    }
                    HorizontalDivider(color = BorderDefault)
                }

                // Attachment banner
                if (state.attachedFileUri != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceMuted)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.InsertDriveFile, contentDescription = "File", tint = PrimaryGreen, modifier = Modifier.size(30.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("File attached", fontSize = 14.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text("Add an optional caption", fontSize = 12.sp, color = TextSecondary)
                        }
                        IconButton(onClick = { viewModel.setAttachedFile(null) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel attachment", modifier = Modifier.size(20.dp), tint = TextSecondary)
                        }
                    }
                    HorizontalDivider(color = BorderDefault)
                }

                // Input row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .navigationBarsPadding()
                        .imePadding(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { fileLauncher.launch("*/*") }) {
                        Icon(
                            Icons.Outlined.AttachFile,
                            contentDescription = "Attach",
                            tint = TextSecondary
                        )
                    }

                    OutlinedTextField(
                        value = state.messageText,
                        onValueChange = { viewModel.updateMessageText(it) },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Type a message...", color = TextTertiary) },
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BorderDefault,
                            unfocusedBorderColor = BorderDefault,
                            focusedContainerColor = SurfaceMuted,
                            unfocusedContainerColor = SurfaceMuted
                        ),
                        maxLines = 4
                    )

                    IconButton(onClick = { 
                        if (state.messageText.isNotBlank() || state.attachedFileUri != null) {
                            if (replyingToMessage != null) {
                                var qText = replyingToMessage!!.text
                                if (qText.startsWith("Replying to:\n\"")) qText = qText.substringAfter("\"\n\n")
                                if (qText.startsWith("📷 Image: ")) qText = "Image"
                                if (qText.startsWith("🎥 Video: ")) qText = "Video"
                                if (qText.startsWith("📁 File: ")) qText = "Document"
                                
                                val replyContext = "Replying to:\n\"${qText.take(40)}\"\n\n"
                                val finalMessage = replyContext + state.messageText
                                viewModel.updateMessageText(finalMessage)
                                viewModel.sendMessage()
                                replyingToMessage = null
                            } else {
                                viewModel.sendMessage()
                            }
                        }
                    }) {
                        Icon(
                            if (state.editingMessageId != null) Icons.Filled.Check else Icons.Filled.Send,
                            contentDescription = "Send",
                            tint = PrimaryGreen
                        )
                    }
                }
            }
        },
        containerColor = BackgroundWhite
    ) { paddingValues ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PrimaryGreen)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 12.dp),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(messages.size, key = { messages[it].id }) { index ->
                    val message = messages[index]
                    MessageBubble(
                        message = message,
                        currentUserId = state.currentUserId,
                        isHighlighted = message.id == highlightedMessageId,
                        onLongClick = { selectedMessage = message },
                        onImageClick = { url -> fullScreenImageUrl = url },
                        onRetry = { viewModel.retryMessage(message) },
                        onReplyQuoteClick = { quotedText ->
                            val targetIndex = findRepliedMessageIndex(messages, index, quotedText)
                            if (targetIndex >= 0) {
                                val targetId = messages[targetIndex].id
                                coroutineScope.launch {
                                    listState.animateScrollToItem(targetIndex)
                                    highlightedMessageId = targetId
                                    delay(1500)
                                    if (highlightedMessageId == targetId) {
                                        highlightedMessageId = null
                                    }
                                }
                            } else {
                                Toast.makeText(context, "Original message not found", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: Message,
    currentUserId: String,
    isHighlighted: Boolean = false,
    onLongClick: () -> Unit = {},
    onImageClick: (String) -> Unit = {},
    onRetry: () -> Unit = {},
    onReplyQuoteClick: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val isMe = message.senderId == currentUserId || message.senderId == "current_user"
    
    val timeString = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
        .format(java.util.Date(message.timestamp))

    val highlightColor = if (isHighlighted) {
        if (isAppInDarkTheme) AccentGoldLight.copy(alpha = 0.22f) else PrimaryGreen.copy(alpha = 0.16f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(highlightColor, RoundedCornerShape(12.dp))
            .padding(vertical = if (isHighlighted) 2.dp else 0.dp),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMe) 16.dp else 4.dp,
                bottomEnd = if (isMe) 4.dp else 16.dp
            ),
            color = if (isMe) PrimaryGreen else SurfaceMuted,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongClick
                )
        ) {
            val text = message.text
            val hasImagePrefix = text.startsWith("📷 Image: ")
            val hasFilePrefix = text.startsWith("📁 File: ") || text.startsWith("🎥 Video: ")
            val rawAttachmentUrl = when {
                hasImagePrefix -> text.removePrefix("📷 Image: ").split("\n\n", limit = 2)[0].trim()
                text.startsWith("🎥 Video: ") -> text.removePrefix("🎥 Video: ").split("\n\n", limit = 2)[0].trim()
                text.startsWith("📁 File: ") -> text.removePrefix("📁 File: ").split("\n\n", limit = 2)[0].trim()
                else -> ""
            }
            // Also treat already-sent PDFs/documents labeled as Image by Cloudinary as files.
            val isDocLabeledAsImage = hasImagePrefix && isDocumentUrl(rawAttachmentUrl)
            val isImage = hasImagePrefix && !isDocLabeledAsImage
            val isFile = hasFilePrefix || isDocLabeledAsImage
            
            if (isImage) {
                val parts = text.removePrefix("📷 Image: ").split("\n\n", limit = 2)
                val url = parts[0].trim()
                val caption = if (parts.size > 1) parts[1].trim() else ""
                
                Column(modifier = Modifier.padding(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 80.dp, max = 250.dp)
                            .clickable(enabled = url.isNotBlank() || message.status == com.dbuconnect.data.models.MessageStatus.FAILED) {
                                if (message.status == com.dbuconnect.data.models.MessageStatus.FAILED) {
                                    onRetry()
                                } else {
                                    onImageClick(url)
                                }
                            }
                    ) {
                        AsyncImage(
                            model = url,
                            contentDescription = "Attached Image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 250.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        if (message.status == com.dbuconnect.data.models.MessageStatus.SENDING) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(32.dp))
                            }
                        } else if (message.status == com.dbuconnect.data.models.MessageStatus.FAILED) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Retry",
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Tap to retry",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    
                    if (caption.isNotBlank()) {
                        Text(
                            text = caption,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            fontSize = 15.sp,
                            color = if (isMe) Color.White else TextPrimary,
                            lineHeight = 22.sp
                        )
                    }
                    
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(end = 6.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = timeString,
                            fontSize = 10.sp,
                            color = if (isMe) Color.White.copy(alpha = 0.8f) else TextSecondary,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        if (isMe) {
                            MessageStatusIcon(status = message.status)
                        }
                    }
                }
            } else if (isFile) {
                val isVideo = text.startsWith("🎥 Video: ")
                val rawWithoutPrefix = when {
                    text.startsWith("🎥 Video: ") -> text.removePrefix("🎥 Video: ")
                    text.startsWith("📁 File: ") -> text.removePrefix("📁 File: ")
                    else -> text.removePrefix("📷 Image: ")
                }
                val parts = rawWithoutPrefix.split("\n\n", limit = 2)
                val rawUrl = parts[0].trim()
                val url = stripUrlFragment(rawUrl)
                val embeddedSize = extractEmbeddedFileSize(rawUrl)
                val embeddedName = extractEmbeddedFileName(rawUrl)
                val caption = if (parts.size > 1) parts[1].trim() else ""
                val displayName = embeddedName.ifBlank { extractDisplayFileName(url, isVideo) }
                val extBadge = extractFileBadge(displayName.ifBlank { url }, isVideo)
                val scope = rememberCoroutineScope()
                var isOpening by remember(url) { mutableStateOf(false) }
                var resolvedSizeBytes by remember(rawUrl) { mutableStateOf(embeddedSize) }
                LaunchedEffect(url, embeddedSize) {
                    if (resolvedSizeBytes <= 0L && url.startsWith("http")) {
                        resolvedSizeBytes = fetchRemoteFileSize(context, url, displayName)
                    }
                }
                val sizeLabel = if (resolvedSizeBytes > 0L) formatFileSize(resolvedSizeBytes) else ""
                val subtitle = when {
                    message.status == com.dbuconnect.data.models.MessageStatus.SENDING ->
                        if (sizeLabel.isNotEmpty()) "$sizeLabel • Uploading..." else "Uploading..."
                    message.status == com.dbuconnect.data.models.MessageStatus.FAILED -> "Upload failed • Tap to retry"
                    isOpening -> "Opening..."
                    sizeLabel.isNotEmpty() -> "$extBadge • $sizeLabel"
                    else -> "$extBadge • Tap to open"
                }
                
                Column(modifier = Modifier.padding(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isMe) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.05f))
                            .clickable(enabled = !isOpening) {
                                if (message.status == com.dbuconnect.data.models.MessageStatus.FAILED) {
                                    onRetry()
                                } else if (url.startsWith("http")) {
                                    isOpening = true
                                    scope.launch {
                                        openFileWithLocalApps(context, url, displayName, isVideo)
                                        isOpening = false
                                    }
                                } else {
                                    Toast.makeText(context, "File is not available yet", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isMe) Color.White.copy(alpha = 0.24f) else PrimaryGreen.copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (message.status == com.dbuconnect.data.models.MessageStatus.SENDING || isOpening) {
                                CircularProgressIndicator(
                                    color = if (isMe) Color.White else PrimaryGreen,
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp
                                )
                            } else if (message.status == com.dbuconnect.data.models.MessageStatus.FAILED) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Retry",
                                    tint = if (isMe) Color.White else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else if (isVideo) {
                                Icon(
                                    imageVector = Icons.Filled.Videocam,
                                    contentDescription = "Video",
                                    tint = if (isMe) Color.White else PrimaryGreen,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Filled.InsertDriveFile,
                                        contentDescription = "Document",
                                        tint = if (isMe) Color.White else PrimaryGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = extBadge.take(4),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isMe) Color.White else PrimaryGreen,
                                        lineHeight = 9.sp
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = if (isMe) Color.White else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                fontSize = 12.sp,
                                color = if (isMe) Color.White.copy(alpha = 0.8f) else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (url.startsWith("http") && message.status != com.dbuconnect.data.models.MessageStatus.SENDING && message.status != com.dbuconnect.data.models.MessageStatus.FAILED) {
                            IconButton(
                                onClick = {
                                    downloadToDeviceDownloads(context, url, displayName, isVideo, isImage = false)
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = "Save to Downloads",
                                    tint = if (isMe) Color.White else PrimaryGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    
                    if (caption.isNotBlank()) {
                        Text(
                            text = caption,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            fontSize = 15.sp,
                            color = if (isMe) Color.White else TextPrimary,
                            lineHeight = 22.sp
                        )
                    }
                    
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(end = 6.dp, bottom = 4.dp, top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = timeString,
                            fontSize = 10.sp,
                            color = if (isMe) Color.White.copy(alpha = 0.8f) else TextSecondary,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        if (isMe) {
                            MessageStatusIcon(status = message.status)
                        }
                    }
                }
            } else if (text.startsWith("Replying to:\n\"")) {
                val parts = text.split("\"\n\n", limit = 2)
                if (parts.size == 2) {
                    val quotedText = parts[0].removePrefix("Replying to:\n\"")
                    val replyText = parts[1]
                    Column(modifier = Modifier.padding(8.dp)) {
                        Surface(
                            color = if (isMe) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clickable { onReplyQuoteClick(quotedText) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(IntrinsicSize.Min)
                                    .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .fillMaxHeight()
                                        .background(if (isMe) Color.White else PrimaryGreen)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = quotedText + if (quotedText.length == 40) "..." else "",
                                    fontSize = 13.sp,
                                    color = if (isMe) Color.White.copy(alpha = 0.9f) else TextSecondary,
                                    fontStyle = FontStyle.Italic
                                )
                            }
                        }
                        Text(
                            text = replyText,
                            fontSize = 15.sp,
                            color = if (isMe) Color.White else TextPrimary,
                            lineHeight = 22.sp
                        )
                        
                        Row(
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(end = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = timeString,
                                fontSize = 10.sp,
                                color = if (isMe) Color.White.copy(alpha = 0.8f) else TextSecondary,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                            if (isMe) {
                                MessageStatusIcon(status = message.status)
                            }
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
                ) {
                    Text(
                        text = text,
                        fontSize = 15.sp,
                        color = if (isMe) Color.White else TextPrimary,
                        lineHeight = 22.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = timeString,
                        fontSize = 10.sp,
                        color = if (isMe) Color.White.copy(alpha = 0.8f) else TextSecondary,
                        modifier = Modifier.padding(bottom = 1.dp, end = if (isMe) 2.dp else 0.dp)
                    )
                    if (isMe) {
                        MessageStatusIcon(status = message.status, modifier = Modifier.padding(bottom = 2.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun MessageStatusIcon(status: com.dbuconnect.data.models.MessageStatus, modifier: Modifier = Modifier) {
    val icon = when (status) {
        com.dbuconnect.data.models.MessageStatus.SENDING -> Icons.Outlined.Schedule
        com.dbuconnect.data.models.MessageStatus.SENT -> Icons.Filled.Check
        com.dbuconnect.data.models.MessageStatus.DELIVERED -> Icons.Filled.DoneAll
        com.dbuconnect.data.models.MessageStatus.READ -> Icons.Filled.DoneAll
        com.dbuconnect.data.models.MessageStatus.FAILED -> Icons.Outlined.ErrorOutline
    }
    
    val tint = when (status) {
        com.dbuconnect.data.models.MessageStatus.READ -> Color(0xFF80D8FF) // Bright double blue check when read
        com.dbuconnect.data.models.MessageStatus.FAILED -> MaterialTheme.colorScheme.error
        com.dbuconnect.data.models.MessageStatus.SENDING -> Color.White.copy(alpha = 0.6f)
        else -> Color.White.copy(alpha = 0.85f) // Single check (SENT) or white double check (DELIVERED)
    }

    Icon(
        imageVector = icon,
        contentDescription = status.name,
        tint = tint,
        modifier = modifier.size(if (status == com.dbuconnect.data.models.MessageStatus.READ || status == com.dbuconnect.data.models.MessageStatus.DELIVERED) 16.dp else 14.dp)
    )
}

@Composable
private fun FullScreenImageViewer(
    imageUrl: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onDismiss)
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "Full screen image",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .align(Alignment.Center)
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (imageUrl.startsWith("http")) {
                    IconButton(
                        onClick = {
                            val fileName = extractDisplayFileName(imageUrl, isVideo = false, isImage = true)
                            downloadToDeviceDownloads(context, imageUrl, fileName, isVideo = false, isImage = true)
                        },
                        modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Save to Downloads",
                            tint = Color.White
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

private val chatFileDownloadClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
}

private val DOCUMENT_EXTENSIONS = setOf(
    "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
    "txt", "csv", "rtf", "zip", "rar", "7z", "apk", "json", "xml"
)

private fun findRepliedMessageIndex(
    messages: List<Message>,
    replyIndex: Int,
    quotedText: String
): Int {
    val needle = quotedText.trim()
    if (needle.isEmpty()) return -1

    for (i in (replyIndex - 1) downTo 0) {
        val candidateText = messages[i].text.trim()
        val hasImagePrefix = candidateText.startsWith("📷 Image: ")
        val hasVideoPrefix = candidateText.startsWith("🎥 Video: ")
        val hasFilePrefix = candidateText.startsWith("📁 File: ")
        val rawUrl = when {
            hasImagePrefix -> candidateText.removePrefix("📷 Image: ").split("\n\n", limit = 2)[0].trim()
            hasVideoPrefix -> candidateText.removePrefix("🎥 Video: ").split("\n\n", limit = 2)[0].trim()
            hasFilePrefix -> candidateText.removePrefix("📁 File: ").split("\n\n", limit = 2)[0].trim()
            else -> ""
        }
        val isDocUrl = hasImagePrefix && isDocumentUrl(stripUrlFragment(rawUrl))

        val matches = when (needle) {
            "Image" -> hasImagePrefix && !isDocUrl
            "Video" -> hasVideoPrefix
            "Document" -> hasFilePrefix || isDocUrl
            else -> {
                val plain = if (candidateText.startsWith("Replying to:\n\"")) {
                    candidateText.substringAfter("\"\n\n", candidateText).trim()
                } else {
                    candidateText
                }
                plain.startsWith(needle, ignoreCase = true) ||
                    plain.contains(needle, ignoreCase = true)
            }
        }
        if (matches) return i
    }
    return -1
}

private fun extractRawAttachmentUrl(text: String): String {
    return when {
        text.startsWith("📷 Image: ") -> text.removePrefix("📷 Image: ").split("\n\n", limit = 2)[0].trim()
        text.startsWith("🎥 Video: ") -> text.removePrefix("🎥 Video: ").split("\n\n", limit = 2)[0].trim()
        text.startsWith("📁 File: ") -> text.removePrefix("📁 File: ").split("\n\n", limit = 2)[0].trim()
        else -> ""
    }
}

private fun stripUrlFragment(url: String): String {
    return url.substringBefore('#').trim()
}

private fun parseUrlFragmentParams(rawUrl: String): Map<String, String> {
    val fragment = rawUrl.substringAfter('#', missingDelimiterValue = "")
    if (fragment.isBlank()) return emptyMap()
    return fragment.split('&')
        .mapNotNull { entry ->
            val idx = entry.indexOf('=')
            if (idx <= 0) null else entry.substring(0, idx) to entry.substring(idx + 1)
        }
        .toMap()
}

private fun extractEmbeddedFileSize(rawUrl: String): Long {
    return parseUrlFragmentParams(rawUrl)["size"]?.toLongOrNull() ?: 0L
}

private fun extractEmbeddedFileName(rawUrl: String): String {
    val encoded = parseUrlFragmentParams(rawUrl)["name"].orEmpty()
    if (encoded.isBlank()) return ""
    return runCatching { Uri.decode(encoded) }.getOrDefault(encoded).trim()
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = 1024.0
    val mb = kb * 1024.0
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(java.util.Locale.getDefault(), "%.1f KB", bytes / kb)
        else -> String.format(java.util.Locale.getDefault(), "%.1f MB", bytes / mb)
    }
}

private suspend fun fetchRemoteFileSize(
    context: Context,
    cleanUrl: String,
    displayName: String
): Long = withContext(Dispatchers.IO) {
    runCatching {
        val safeName = displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val uniquePrefix = cleanUrl.hashCode().toUInt().toString(16)
        val cachedFile = File(File(context.cacheDir, "chat_files"), "${uniquePrefix}_$safeName")
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            return@withContext cachedFile.length()
        }
        val request = Request.Builder().url(cleanUrl).head().build()
        chatFileDownloadClient.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                response.header("Content-Length")?.toLongOrNull() ?: 0L
            } else {
                0L
            }
        }
    }.getOrDefault(0L)
}

private fun extractExtension(url: String): String {
    val cleanPath = Uri.parse(url).path.orEmpty()
    val dot = cleanPath.lastIndexOf('.')
    if (dot < 0 || dot == cleanPath.lastIndex) return ""
    return cleanPath.substring(dot + 1).lowercase()
}

private fun isDocumentUrl(url: String): Boolean {
    return extractExtension(url) in DOCUMENT_EXTENSIONS
}

private fun extractFileBadge(url: String, isVideo: Boolean): String {
    if (isVideo) return "VIDEO"
    val ext = extractExtension(url)
    return if (ext.isNotBlank()) ext.uppercase() else "FILE"
}

private fun extractDisplayFileName(url: String, isVideo: Boolean, isImage: Boolean = false): String {
    val segment = runCatching { Uri.parse(url).lastPathSegment }.getOrNull().orEmpty()
    if (segment.isNotBlank() && segment != "upload") {
        val decoded = runCatching { Uri.decode(segment) }.getOrDefault(segment)
        if (decoded.isNotBlank()) return decoded
    }
    return when {
        isImage -> "image_${System.currentTimeMillis()}.jpg"
        isVideo -> "video_${System.currentTimeMillis()}.mp4"
        else -> "document_${System.currentTimeMillis()}"
    }
}

private fun inferMimeType(url: String, isVideo: Boolean, isImage: Boolean = false): String {
    val ext = extractExtension(url)
    if (ext.isNotBlank()) {
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
    }
    return when {
        isImage -> "image/*"
        isVideo -> "video/*"
        else -> "*/*"
    }
}

private fun downloadToDeviceDownloads(
    context: Context,
    url: String,
    fileName: String,
    isVideo: Boolean,
    isImage: Boolean
) {
    runCatching {
        val safeName = fileName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val mimeType = inferMimeType(url, isVideo, isImage)
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(safeName)
            setDescription("Saving to Downloads...")
            setMimeType(mimeType)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
        }
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
        Toast.makeText(context, "Downloading $safeName to Downloads", Toast.LENGTH_SHORT).show()
    }.onFailure { error ->
        Toast.makeText(context, error.message ?: "Failed to start download", Toast.LENGTH_SHORT).show()
    }
}

private suspend fun openFileWithLocalApps(
    context: Context,
    url: String,
    displayName: String,
    isVideo: Boolean
) {
    val mimeType = inferMimeType(url, isVideo)
    val safeName = displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_")

    val cacheResult = withContext(Dispatchers.IO) {
        runCatching {
            val cacheDir = File(context.cacheDir, "chat_files").apply { mkdirs() }
            val uniquePrefix = url.hashCode().toUInt().toString(16)
            val cachedFile = File(cacheDir, "${uniquePrefix}_$safeName")
            if (!cachedFile.exists() || cachedFile.length() == 0L) {
                val request = Request.Builder().url(url).build()
                chatFileDownloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val cldError = response.header("X-Cld-Error")?.takeIf { it.isNotBlank() }
                        val message = when {
                            response.code == 401 ->
                                "Server blocked this file (401). Please re-send it or enable PDF delivery in Cloudinary."
                            cldError != null -> "Could not fetch file (${response.code}): $cldError"
                            else -> "Could not fetch file (${response.code})"
                        }
                        error(message)
                    }
                    val body = response.body ?: error("Empty file response")
                    cachedFile.outputStream().use { output ->
                        body.byteStream().use { input -> input.copyTo(output) }
                    }
                }
            }
            cachedFile
        }
    }

    cacheResult.onSuccess { file ->
        runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(viewIntent, "Open with").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        }.onFailure { error ->
            Toast.makeText(context, error.message ?: "No app found to open this file", Toast.LENGTH_SHORT).show()
        }
    }.onFailure { error ->
        Toast.makeText(context, error.message ?: "Failed to download file for viewing", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun BottomSheetItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector, 
    title: String, 
    tint: Color = TextPrimary, 
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = title, tint = tint)
        Spacer(modifier = Modifier.width(16.dp))
        Text(title, fontSize = 16.sp, color = tint)
    }
}
