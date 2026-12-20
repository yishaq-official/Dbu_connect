package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.models.StudyGroupMember
import com.dbuconnect.data.models.StudyGroupMessage
import com.dbuconnect.data.models.User
import com.dbuconnect.data.models.extractMentions
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.data.repository.StudyGroupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Returns the trailing `@query` token being typed in [text], or `null` when the user is not
 * currently typing a mention.
 */
fun findActiveMentionQuery(text: String): String? {
    val match = Regex("(?:^|\\s)@([a-zA-Z0-9_]*)$").find(text) ?: return null
    return match.groupValues[1].lowercase()
}

/**
 * Replaces the trailing `@partial` token in [text] with `@[username] `.
 */
fun applyMentionSuggestion(text: String, username: String): String {
    val regex = Regex("(^|\\s)@[a-zA-Z0-9_]*$")
    return if (regex.containsMatchIn(text)) {
        text.replace(regex) { match -> "${match.groupValues[1]}@$username " }
    } else {
        "$text@$username "
    }
}

@HiltViewModel
class StudyGroupChatViewModel @Inject constructor(
    private val studyGroupRepository: StudyGroupRepository,
    private val appRepository: AppRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val groupId: String = savedStateHandle.get<String>("groupId").orEmpty()

    val currentUser: StateFlow<User?> = appRepository.observeCurrentUser()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val group: StateFlow<StudyGroup?> = studyGroupRepository.observeStudyGroup(groupId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val messages: StateFlow<List<StudyGroupMessage>> = studyGroupRepository
        .observeStudyGroupMessages(groupId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedMessage: StateFlow<StudyGroupMessage?> = messages
        .map { list -> list.lastOrNull { it.isPinned } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _members = MutableStateFlow<List<StudyGroupMember>>(emptyList())
    val members: StateFlow<List<StudyGroupMember>> = _members.asStateFlow()

    private val _draftText = MutableStateFlow("")
    val draftText: StateFlow<String> = _draftText.asStateFlow()

    private val _replyingTo = MutableStateFlow<StudyGroupMessage?>(null)
    val replyingTo: StateFlow<StudyGroupMessage?> = _replyingTo.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _isLoadingInitial = MutableStateFlow(true)
    val isLoadingInitial: StateFlow<Boolean> = _isLoadingInitial.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val mentionSuggestions: StateFlow<List<StudyGroupMember>> = combine(
        _draftText,
        _members,
        currentUser
    ) { draft, memberList, user ->
        val query = findActiveMentionQuery(draft) ?: return@combine emptyList()
        memberList
            .filter { it.username.isNotBlank() && it.userId != user?.id }
            .filter { member ->
                query.isEmpty() ||
                    member.username.lowercase().startsWith(query) ||
                    member.name.lowercase().contains(query)
            }
            .take(5)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var pollingJob: Job? = null

    init {
        if (groupId.isNotBlank()) {
            loadInitial()
            startPolling()
        } else {
            _isLoadingInitial.value = false
            _errorMessage.value = "Study group not found"
        }
    }

    private fun loadInitial() {
        viewModelScope.launch {
            _isLoadingInitial.value = true
            studyGroupRepository.refreshStudyGroups()
            studyGroupRepository.refreshStudyGroupMessages(groupId).onFailure { error ->
                if (messages.value.isEmpty()) {
                    _errorMessage.value = error.message ?: "Could not load group discussion"
                }
            }
            studyGroupRepository.getStudyGroupMembers(groupId).onSuccess { list ->
                _members.value = list
            }
            _isLoadingInitial.value = false
        }
    }

    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (true) {
                delay(4000)
                studyGroupRepository.refreshStudyGroupMessages(groupId)
            }
        }
    }

    fun updateDraftText(text: String) {
        _draftText.value = text
    }

    fun insertMention(username: String) {
        _draftText.value = applyMentionSuggestion(_draftText.value, username)
    }

    fun setReplyingTo(message: StudyGroupMessage?) {
        _replyingTo.value = message
    }

    fun sendMessage() {
        val text = _draftText.value.trim()
        if (text.isEmpty() || _isSending.value || groupId.isBlank()) return
        val replyId = _replyingTo.value?.id
        val mentions = extractMentions(text)

        viewModelScope.launch {
            _isSending.value = true
            _errorMessage.value = null
            val result = studyGroupRepository.sendStudyGroupMessage(
                groupId = groupId,
                text = text,
                replyToId = replyId,
                mentionedUsernames = mentions
            )
            result.onSuccess {
                _draftText.value = ""
                _replyingTo.value = null
            }.onFailure { error ->
                _errorMessage.value = error.message ?: "Failed to send message"
            }
            _isSending.value = false
        }
    }

    fun togglePin(message: StudyGroupMessage) {
        viewModelScope.launch {
            val result = studyGroupRepository.pinStudyGroupMessage(
                groupId = groupId,
                messageId = message.id,
                pinned = !message.isPinned
            )
            result.onFailure { error ->
                _errorMessage.value = error.message ?: "Could not update pinned message"
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        pollingJob?.cancel()
    }
}
