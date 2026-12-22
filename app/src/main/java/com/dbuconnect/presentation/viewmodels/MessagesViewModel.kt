package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.Notification
import com.dbuconnect.data.models.NotificationType
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.presentation.common.UiState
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Chat list for the Messages tab, plus the total unread count shown on its tab badge.
 * Data comes from the local cache; [startPolling] keeps it fresh while a screen needs it.
 */
@HiltViewModel
class MessagesViewModel @Inject constructor(
    private val repository: AppRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<Unit>>(UiState.Loading)
    val uiState: StateFlow<UiState<Unit>> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val unreadByChatId: StateFlow<Map<String, Int>> = repository.observeNotifications()
        .map(::unreadMessageCountsByChat)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val chats: StateFlow<List<Match>> = combine(
        repository.observeChats(),
        _searchQuery,
        unreadByChatId
    ) { list, query, unread ->
        filterChats(withMergedUnread(list, unread), query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Unread messages across every chat, ignoring the search box. */
    val totalUnread: StateFlow<Int> = combine(
        repository.observeAllMatches(),
        unreadByChatId
    ) { matches, unread ->
        totalUnreadMessages(withMergedUnread(matches, unread))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private var pollingJob: Job? = null

    /** Refreshes chats and notifications now, then every [intervalMs] until [stopPolling]. */
    fun startPolling(intervalMs: Long = CHAT_POLL_INTERVAL_MS) {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive) {
                refreshOnce()
                delay(intervalMs)
            }
        }
    }

    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun refreshNow() {
        viewModelScope.launch { refreshOnce() }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    private suspend fun refreshOnce() {
        val result = repository.refreshMatches()
        repository.refreshNotifications()
        result.onSuccess {
            _uiState.value = UiState.Success(Unit)
        }.onFailure { error ->
            if (_uiState.value is UiState.Loading) {
                _uiState.value = UiState.Error(error.message ?: "Couldn't load your chats")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPolling()
    }

    companion object {
        const val CHAT_POLL_INTERVAL_MS = 5_000L
        const val BADGE_POLL_INTERVAL_MS = 30_000L
    }
}

/** Unread NEW_MESSAGE notifications, counted per chat id. */
internal fun unreadMessageCountsByChat(notifications: List<Notification>): Map<String, Int> =
    notifications
        .filter { !it.isRead && it.type == NotificationType.NEW_MESSAGE && it.relatedId.isNotBlank() }
        .groupingBy { it.relatedId }
        .eachCount()

/** Uses the larger of the chat's own unread count and its unread message notifications. */
internal fun withMergedUnread(chats: List<Match>, unreadByChatId: Map<String, Int>): List<Match> =
    chats.map { chat ->
        val merged = maxOf(chat.unreadCount, unreadByChatId[chat.id] ?: 0)
        if (merged != chat.unreadCount) chat.copy(unreadCount = merged) else chat
    }

/** Keeps chats whose name or last message contains [query]; a blank query keeps all. */
internal fun filterChats(chats: List<Match>, query: String): List<Match> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return chats
    return chats.filter {
        it.userName.contains(trimmed, ignoreCase = true) ||
            it.lastMessage?.contains(trimmed, ignoreCase = true) == true
    }
}

internal fun totalUnreadMessages(chats: List<Match>): Int = chats.sumOf { it.unreadCount.coerceAtLeast(0) }
