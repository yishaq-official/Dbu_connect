package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.*
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.presentation.common.toUserFriendlyMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatState(
    val matchId: String = "",
    val matchName: String = "",
    val matchPhotoUrl: String = "",
    val otherUserId: String = "",
    val currentUserId: String = "current_user",
    val isOnline: Boolean = false,
    val messageText: String = "",
    val editingMessageId: String? = null,
    val editingMessagePreview: String? = null,
    val attachedFileUri: String? = null,
    val isLoading: Boolean = true,
    val actionMessage: String? = null,
    val error: String? = null
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val repository: AppRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val matchId: String = savedStateHandle["matchId"] ?: ""

    private val _state = MutableStateFlow(ChatState(matchId = matchId))
    val state: StateFlow<ChatState> = _state.asStateFlow()

    val messages: StateFlow<List<Message>> = repository.observeMessages(matchId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var pollingJob: kotlinx.coroutines.Job? = null

    init {
        loadCurrentUserId()
        observeMatch()
        startMessagePolling()
    }

    private fun startMessagePolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            var isFirst = true
            while (true) {
                try {
                    repository.refreshMessages(matchId)
                    repository.markMessagesAsRead(matchId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    if (isFirst) {
                        isFirst = false
                        _state.update { it.copy(isLoading = false) }
                    }
                }
                kotlinx.coroutines.delay(3000) // Poll every 3 seconds
            }
        }
    }

    private fun loadCurrentUserId() {
        viewModelScope.launch {
            val user = repository.getCurrentUser()
            if (user != null) {
                _state.update { it.copy(currentUserId = user.id) }
            }
        }
    }

    private fun observeMatch() {
        viewModelScope.launch {
            val currentUserId = repository.getCurrentUser()?.id
            repository.observeMatch(matchId).collect { match ->
                if (match != null) {
                    val otherUserId = when (currentUserId) {
                        match.userAId -> match.userBId
                        match.userBId -> match.userAId
                        else -> match.userBId
                    }

                    _state.update {
                        it.copy(
                            matchName = match.userName,
                            matchPhotoUrl = match.userPhotoUrl,
                            otherUserId = otherUserId,
                            isOnline = match.isOnline
                        )
                    }
                }
            }
        }
    }

    fun updateMessageText(text: String) {
        _state.update { it.copy(messageText = text) }
    }

    fun setEditingMessage(message: Message?) {
        if (message != null) {
            var cleanText = message.text
            if (cleanText.startsWith("Replying to:\n\"")) {
                cleanText = cleanText.substringAfter("\"\n\n")
            }
            if (cleanText.startsWith("📷 Image: ")) {
                val parts = cleanText.removePrefix("📷 Image: ").split("\n\n", limit = 2)
                cleanText = if (parts.size > 1) parts[1] else ""
            }
            _state.update { it.copy(
                editingMessageId = message.id, 
                editingMessagePreview = cleanText.ifBlank { "Attachment" }, 
                messageText = cleanText,
                attachedFileUri = null
            ) }
        } else {
            _state.update { it.copy(editingMessageId = null, editingMessagePreview = null, messageText = "") }
        }
    }

    fun setAttachedFile(uri: String?) {
        _state.update { it.copy(attachedFileUri = uri, editingMessageId = null) }
    }

    fun sendMessage() {
        val text = _state.value.messageText.trim()
        val editingId = _state.value.editingMessageId
        val attachedUri = _state.value.attachedFileUri

        if (editingId != null) {
            if (text.isEmpty()) return
            viewModelScope.launch {
                val result = repository.editMessage(matchId, editingId, text)
                if (result.isSuccess) {
                    setEditingMessage(null)
                } else {
                    _state.update { it.copy(error = result.exceptionOrNull()?.toUserFriendlyMessage("Couldn't edit message. Please try again.") ?: "Couldn't edit message. Please try again.") }
                }
            }
            return
        }

        if (attachedUri != null) {
            viewModelScope.launch {
                val tempId = "temp_${System.currentTimeMillis()}"
                val localAttachmentType = repository.getAttachmentType(attachedUri)
                val localDisplayName = repository.getAttachmentDisplayName(attachedUri)
                val encodedLocalName = android.net.Uri.encode(localDisplayName)
                val tempPrefix = when (localAttachmentType) {
                    "image" -> "📷 Image: "
                    "video" -> "🎥 Video: "
                    else -> "📁 File: "
                }
                val tempAttachmentRef = if (localAttachmentType != "image" && localDisplayName.isNotBlank()) {
                    "$attachedUri#name=$encodedLocalName"
                } else {
                    attachedUri
                }
                
                val tempMsg = Message(
                    id = tempId,
                    chatId = matchId,
                    senderId = _state.value.currentUserId,
                    text = tempPrefix + tempAttachmentRef + (if (text.isNotBlank()) "\n\n$text" else ""),
                    timestamp = System.currentTimeMillis(),
                    status = MessageStatus.SENDING
                )
                repository.insertLocalMessage(tempMsg)
                _state.update { it.copy(messageText = "", attachedFileUri = null) }
                
                val uploadResult = repository.uploadFileToCloudinary(attachedUri)
                uploadResult.onSuccess { resultStr ->
                    val parts = resultStr.split("|", limit = 4)
                    val baseUrl = if (parts.size >= 2) parts[1] else resultStr
                    val fileSizeBytes = parts.getOrNull(2)?.toLongOrNull() ?: 0L
                    val encodedUploadedName = parts.getOrNull(3)?.takeIf { it.isNotBlank() } ?: encodedLocalName
                    val url = if (localAttachmentType != "image" && !baseUrl.contains("#")) {
                        val meta = buildList {
                            if (fileSizeBytes > 0L) add("size=$fileSizeBytes")
                            if (encodedUploadedName.isNotBlank()) add("name=$encodedUploadedName")
                        }.joinToString("&")
                        if (meta.isNotEmpty()) "$baseUrl#$meta" else baseUrl
                    } else {
                        baseUrl
                    }
                    
                    // Preserve the local attachment type because Cloudinary /auto/upload
                    // reports PDFs as resource_type="image".
                    val prefix = when (localAttachmentType) {
                        "video" -> "🎥 Video: "
                        "image" -> "📷 Image: "
                        else -> "📁 File: "
                    }
                    val finalText = prefix + url + (if (text.isNotBlank()) "\n\n$text" else "")
                    
                    val sendResult = repository.sendMessage(matchId, finalText)
                    sendResult.onSuccess { message ->
                        repository.deleteLocalMessage(tempId)
                        repository.updateMatchLastMessage(matchId, message.text, message.timestamp)
                    }.onFailure { error ->
                        // Failed to insert to backend, so keep local and mark failed
                        repository.insertLocalMessage(tempMsg.copy(status = MessageStatus.FAILED))
                        _state.update { it.copy(error = error.toUserFriendlyMessage("Couldn't send attachment. Tap to retry.")) }
                    }
                }.onFailure { error ->
                    // Upload to cloudinary failed
                    repository.insertLocalMessage(tempMsg.copy(status = MessageStatus.FAILED))
                    _state.update { it.copy(error = error.toUserFriendlyMessage("Couldn't upload file. Check your connection and tap to retry.")) }
                }
            }
            return
        }

        if (text.isEmpty()) return

        viewModelScope.launch {
            val tempId = "temp_${System.currentTimeMillis()}"
            val tempMsg = Message(
                id = tempId,
                chatId = matchId,
                senderId = _state.value.currentUserId,
                text = text,
                timestamp = System.currentTimeMillis(),
                status = MessageStatus.SENDING
            )
            repository.insertLocalMessage(tempMsg)
            _state.update { it.copy(messageText = "") }

            val result = repository.sendMessage(matchId, text)
            result.onSuccess { message ->
                repository.deleteLocalMessage(tempId)
                repository.updateMatchLastMessage(matchId, message.text, message.timestamp)
            }.onFailure { error ->
                repository.insertLocalMessage(tempMsg.copy(status = MessageStatus.FAILED))
                _state.update {
                    it.copy(error = error.toUserFriendlyMessage("Couldn't send message. Check your connection and tap to retry."))
                }
            }
        }
    }

    fun sendQuickPrompt(prompt: String) {
        viewModelScope.launch {
            val tempId = "temp_${System.currentTimeMillis()}"
            val tempMsg = Message(
                id = tempId,
                chatId = matchId,
                senderId = _state.value.currentUserId,
                text = prompt,
                timestamp = System.currentTimeMillis(),
                status = MessageStatus.SENDING
            )
            repository.insertLocalMessage(tempMsg)

            val result = repository.sendMessage(matchId, prompt)
            result.onSuccess { message ->
                repository.deleteLocalMessage(tempId)
                repository.updateMatchLastMessage(matchId, message.text, message.timestamp)
            }.onFailure { error ->
                repository.insertLocalMessage(tempMsg.copy(status = MessageStatus.FAILED))
                _state.update {
                    it.copy(error = error.toUserFriendlyMessage("Couldn't send message. Check your connection and tap to retry."))
                }
            }
        }
    }

    fun retryMessage(message: Message) {
        if (message.status != MessageStatus.FAILED) return
        viewModelScope.launch {
            val sendingCopy = message.copy(status = MessageStatus.SENDING)
            repository.insertLocalMessage(sendingCopy)

            val text = message.text
            val prefix = when {
                text.startsWith("📷 Image: ") -> "📷 Image: "
                text.startsWith("🎥 Video: ") -> "🎥 Video: "
                text.startsWith("📁 File: ") -> "📁 File: "
                else -> null
            }

            if (prefix == null) {
                // Retry plain text message
                val sendResult = repository.sendMessage(matchId, text)
                sendResult.onSuccess { sent ->
                    repository.deleteLocalMessage(message.id)
                    repository.updateMatchLastMessage(matchId, sent.text, sent.timestamp)
                }.onFailure { error ->
                    repository.insertLocalMessage(message.copy(status = MessageStatus.FAILED))
                    _state.update { it.copy(error = error.toUserFriendlyMessage("Couldn't resend message. Please check your connection.")) }
                }
                return@launch
            }

            val withoutPrefix = text.removePrefix(prefix)
            val parts = withoutPrefix.split("\n\n", limit = 2)
            val rawUrl = parts[0].trim()
            val cleanUri = rawUrl.substringBefore('#').trim()
            val caption = if (parts.size > 1) parts[1].trim() else ""

            // If it already uploaded to http(s), skip re-uploading and just resend to backend.
            if (cleanUri.startsWith("http://") || cleanUri.startsWith("https://")) {
                val sendResult = repository.sendMessage(matchId, text)
                sendResult.onSuccess { sent ->
                    repository.deleteLocalMessage(message.id)
                    repository.updateMatchLastMessage(matchId, sent.text, sent.timestamp)
                }.onFailure { error ->
                    repository.insertLocalMessage(message.copy(status = MessageStatus.FAILED))
                    _state.update { it.copy(error = error.toUserFriendlyMessage("Couldn't resend attachment. Please check your connection.")) }
                }
                return@launch
            }

            val localAttachmentType = when (prefix) {
                "📷 Image: " -> "image"
                "🎥 Video: " -> "video"
                else -> "file"
            }
            val localDisplayName = runCatching { repository.getAttachmentDisplayName(cleanUri) }.getOrDefault("")
            val encodedLocalName = android.net.Uri.encode(localDisplayName)

            val uploadResult = repository.uploadFileToCloudinary(cleanUri)
            uploadResult.onSuccess { resultStr ->
                val resultParts = resultStr.split("|", limit = 4)
                val baseUrl = if (resultParts.size >= 2) resultParts[1] else resultStr
                val fileSizeBytes = resultParts.getOrNull(2)?.toLongOrNull() ?: 0L
                val encodedUploadedName = resultParts.getOrNull(3)?.takeIf { it.isNotBlank() } ?: encodedLocalName
                val finalUrl = if (localAttachmentType != "image" && !baseUrl.contains("#")) {
                    val meta = buildList {
                        if (fileSizeBytes > 0L) add("size=$fileSizeBytes")
                        if (encodedUploadedName.isNotBlank()) add("name=$encodedUploadedName")
                    }.joinToString("&")
                    if (meta.isNotEmpty()) "$baseUrl#$meta" else baseUrl
                } else {
                    baseUrl
                }
                val finalText = prefix + finalUrl + (if (caption.isNotBlank()) "\n\n$caption" else "")
                val sendResult = repository.sendMessage(matchId, finalText)
                sendResult.onSuccess { sent ->
                    repository.deleteLocalMessage(message.id)
                    repository.updateMatchLastMessage(matchId, sent.text, sent.timestamp)
                }.onFailure { error ->
                    repository.insertLocalMessage(message.copy(status = MessageStatus.FAILED))
                    _state.update { it.copy(error = error.message ?: "Failed to send attachment") }
                }
            }.onFailure { error ->
                repository.insertLocalMessage(message.copy(status = MessageStatus.FAILED))
                _state.update { it.copy(error = error.message ?: "Failed to upload file") }
            }
        }
    }

    fun deleteMessage(messageId: String, deleteForBoth: Boolean) {
        viewModelScope.launch {
            val result = repository.deleteMessage(matchId, messageId, deleteForBoth)
            result.onSuccess {
                _state.update { it.copy(actionMessage = if (deleteForBoth) "Message deleted for everyone" else "Message deleted for you") }
            }.onFailure { error ->
                _state.update { it.copy(error = error.toUserFriendlyMessage("Couldn't delete message. Please try again.")) }
            }
        }
    }

    fun editMessage(messageId: String, newText: String) {
        viewModelScope.launch {
            val result = repository.editMessage(matchId, messageId, newText)
            result.onSuccess {
                _state.update { it.copy(actionMessage = "Message updated") }
            }.onFailure { error ->
                _state.update { it.copy(error = error.toUserFriendlyMessage("Couldn't update message. Please try again.")) }
            }
        }
    }

    fun reportMatch(reason: String = "Inappropriate behavior", details: String = "") {
        val userId = _state.value.otherUserId
        if (userId.isBlank()) {
            _state.update { it.copy(error = "Could not identify the user to report") }
            return
        }

        viewModelScope.launch {
            val result = repository.reportUser(userId, reason, details)
            result.onSuccess {
                _state.update { it.copy(actionMessage = "Report submitted. Thank you for helping keep DBU Connect safe.") }
            }.onFailure { error ->
                _state.update { it.copy(error = error.toUserFriendlyMessage("Couldn't submit report. Please try again.")) }
            }
        }
    }

    fun blockMatch() {
        val userId = _state.value.otherUserId
        if (userId.isBlank()) {
            _state.update { it.copy(error = "Could not identify the user to block") }
            return
        }

        viewModelScope.launch {
            val result = repository.blockUser(userId)
            result.onSuccess {
                _state.update { it.copy(actionMessage = "User blocked") }
            }.onFailure { error ->
                _state.update { it.copy(error = error.toUserFriendlyMessage("Couldn't block user. Please try again.")) }
            }
        }
    }

    fun clearTransientMessages() {
        _state.update { it.copy(actionMessage = null, error = null) }
    }
}
