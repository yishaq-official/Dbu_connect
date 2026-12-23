package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.FriendRequestStatus
import com.dbuconnect.data.models.Notification
import com.dbuconnect.data.models.NotificationPreferences
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.data.repository.StudyGroupRepository
import com.dbuconnect.presentation.common.toUserFriendlyMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repository: AppRepository,
    private val studyGroupRepository: StudyGroupRepository
) : ViewModel() {

    val notifications: StateFlow<List<Notification>> = repository.observeNotifications()
        .map { list -> list.filter { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadCount: StateFlow<Int> = repository.observeUnreadNotificationCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val notificationPreferences: StateFlow<NotificationPreferences> = repository.notificationPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NotificationPreferences())

    val activePendingRequestIds: StateFlow<Set<String>> = repository.observeFriendRequests()
        .map { requests ->
            requests
                .filter { it.isIncoming && it.status == FriendRequestStatus.PENDING }
                .map { it.id }
                .toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val activePendingStudyGroupInviteIds: StateFlow<Set<String>> = studyGroupRepository
        .observePendingInvites()
        .map { invites -> invites.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _pendingNotificationIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingNotificationIds: StateFlow<Set<String>> = _pendingNotificationIds.asStateFlow()

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var pollingJob: kotlinx.coroutines.Job? = null

    init {
        startPolling()
    }

    private fun startPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (true) {
                repository.refreshNotifications()
                repository.refreshFriendRequests()
                studyGroupRepository.refreshPendingInvites()
                kotlinx.coroutines.delay(5000) // Poll every 5 seconds for requests & messages
            }
        }
    }

    fun refresh() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                repository.refreshNotifications()
                repository.refreshFriendRequests()
                studyGroupRepository.refreshPendingInvites()
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun markAsRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationAsRead(notificationId)
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsAsRead()
        }
    }

    fun respondToFriendRequestNotification(notification: Notification, accept: Boolean) {
        val requestId = notification.relatedId
        if (requestId.isBlank() || notification.id in _pendingNotificationIds.value) return

        viewModelScope.launch {
            _pendingNotificationIds.update { it + notification.id }
            try {
                val result = repository.respondFriendRequest(requestId, accept)
                result.onSuccess {
                    repository.markNotificationAsRead(notification.id)
                    _actionFeedback.value = if (accept) {
                        "Connected with ${notification.fromUserName.ifBlank { "student" }}!"
                    } else {
                        "Request declined"
                    }
                }.onFailure { error ->
                    _actionFeedback.value = error.toUserFriendlyMessage("Couldn't respond to request. Please try again.")
                }
            } finally {
                _pendingNotificationIds.update { it - notification.id }
            }
        }
    }

    fun respondToStudyGroupInviteNotification(notification: Notification, accept: Boolean) {
        val inviteId = notification.relatedId
        if (inviteId.isBlank() || notification.id in _pendingNotificationIds.value) return

        viewModelScope.launch {
            _pendingNotificationIds.update { it + notification.id }
            try {
                val result = studyGroupRepository.respondStudyGroupInvite(inviteId, accept)
                result.onSuccess { invite ->
                    repository.markNotificationAsRead(notification.id)
                    _actionFeedback.value = if (accept) {
                        "Joined ${invite.groupTitle.ifBlank { "study group" }}!"
                    } else {
                        "Invite declined"
                    }
                }.onFailure { error ->
                    _actionFeedback.value = error.toUserFriendlyMessage("Couldn't respond to invite. Please try again.")
                }
            } finally {
                _pendingNotificationIds.update { it - notification.id }
            }
        }
    }

    fun clearActionFeedback() {
        _actionFeedback.value = null
    }

    override fun onCleared() {
        super.onCleared()
        pollingJob?.cancel()
    }
}
