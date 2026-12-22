package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.FriendRequest
import com.dbuconnect.data.models.FriendRequestStatus
import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.NotificationType
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.presentation.common.UiState
import com.dbuconnect.presentation.common.toUserFriendlyMessage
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FriendsViewModel @Inject constructor(
    private val repository: AppRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<Unit>>(UiState.Loading)
    val uiState: StateFlow<UiState<Unit>> = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _pendingRequestIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingRequestIds: StateFlow<Set<String>> = _pendingRequestIds.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val rawNewFriends: StateFlow<List<Match>> = repository.observeNewMatches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val rawChats: StateFlow<List<Match>> = repository.observeChats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val unreadMessageCountsByChatId: StateFlow<Map<String, Int>> = repository
        .observeNotifications()
        .map { notifications ->
            notifications
                .filter { !it.isRead && it.type == NotificationType.NEW_MESSAGE && it.relatedId.isNotBlank() }
                .groupingBy { it.relatedId }
                .eachCount()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val newFriends: StateFlow<List<Match>> = combine(
        rawNewFriends,
        _searchQuery,
        unreadMessageCountsByChatId
    ) { list, query, notifCounts ->
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) list else list.filter { it.userName.contains(trimmed, ignoreCase = true) }
        filtered.map { match ->
            val mergedUnread = maxOf(match.unreadCount, notifCounts[match.id] ?: 0)
            if (mergedUnread != match.unreadCount) match.copy(unreadCount = mergedUnread) else match
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chats: StateFlow<List<Match>> = combine(
        rawChats,
        _searchQuery,
        unreadMessageCountsByChatId
    ) { list, query, notifCounts ->
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            list
        } else {
            list.filter {
                it.userName.contains(trimmed, ignoreCase = true) ||
                    (it.lastMessage?.contains(trimmed, ignoreCase = true) == true)
            }
        }
        filtered.map { match ->
            val mergedUnread = maxOf(match.unreadCount, notifCounts[match.id] ?: 0)
            if (mergedUnread != match.unreadCount) match.copy(unreadCount = mergedUnread) else match
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    internal val connections: StateFlow<List<ConnectionEntry>> = combine(
        repository.observeAllMatches(),
        repository.observeDiscoverCards(),
        repository.observeCurrentUser(),
        _searchQuery
    ) { matches, cards, currentUser, query ->
        buildConnections(matches, cards, currentUser?.id, query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allPendingRequests: StateFlow<List<FriendRequest>> = repository.observeFriendRequests()
        .map { list -> list.filter { it.status == FriendRequestStatus.PENDING } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val incomingRequests: StateFlow<List<FriendRequest>> = allPendingRequests
        .map { list -> list.filter { it.isIncoming } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sentRequests: StateFlow<List<FriendRequest>> = allPendingRequests
        .map { list -> list.filter { !it.isIncoming } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingIncomingCount: StateFlow<Int> = repository.observeIncomingFriendRequestCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private var pollingJob: Job? = null

    init {
        startPolling()
    }

    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            var isFirstLoad = true
            while (true) {
                if (isFirstLoad) {
                    _uiState.value = UiState.Loading
                }
                val matchesResult = repository.refreshMatches()
                repository.refreshFriendRequests()
                repository.refreshNotifications()
                matchesResult.onSuccess {
                    _uiState.value = UiState.Success(Unit)
                }.onFailure { error ->
                    if (isFirstLoad) {
                        _uiState.value = UiState.Error(error.toUserFriendlyMessage("Couldn't load your connections. Pull down to retry."))
                    }
                }
                isFirstLoad = false
                delay(5000)
            }
        }
    }

    fun refreshNow() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val matchesResult = repository.refreshMatches()
                repository.refreshFriendRequests()
                repository.refreshNotifications()
                matchesResult.onSuccess {
                    _uiState.value = UiState.Success(Unit)
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun acceptRequest(request: FriendRequest) {
        if (request.id in _pendingRequestIds.value) return
        viewModelScope.launch {
            _pendingRequestIds.update { it + request.id }
            try {
                val result = repository.respondFriendRequest(request.id, accept = true)
                result.onSuccess {
                    _feedback.value = "You and ${request.otherUserName} are now connected!"
                }.onFailure { error ->
                    _feedback.value = error.toUserFriendlyMessage("Couldn't accept request. Please try again.")
                }
            } finally {
                _pendingRequestIds.update { it - request.id }
            }
        }
    }

    fun declineRequest(request: FriendRequest) {
        if (request.id in _pendingRequestIds.value) return
        viewModelScope.launch {
            _pendingRequestIds.update { it + request.id }
            try {
                val result = repository.respondFriendRequest(request.id, accept = false)
                result.onSuccess {
                    _feedback.value = "Request declined"
                }.onFailure { error ->
                    _feedback.value = error.toUserFriendlyMessage("Couldn't decline request. Please try again.")
                }
            } finally {
                _pendingRequestIds.update { it - request.id }
            }
        }
    }

    fun cancelSentRequest(request: FriendRequest) {
        if (request.id in _pendingRequestIds.value) return
        viewModelScope.launch {
            _pendingRequestIds.update { it + request.id }
            try {
                val result = repository.cancelFriendRequest(request.otherUserId)
                result.onSuccess {
                    _feedback.value = "Canceled request to ${request.otherUserName}"
                }.onFailure { error ->
                    _feedback.value = error.toUserFriendlyMessage("Couldn't cancel request. Please try again.")
                }
            } finally {
                _pendingRequestIds.update { it - request.id }
            }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    override fun onCleared() {
        super.onCleared()
        pollingJob?.cancel()
    }
}
