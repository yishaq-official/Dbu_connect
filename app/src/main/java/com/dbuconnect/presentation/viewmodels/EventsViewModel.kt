package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.*
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.presentation.common.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RsvpFeedback(
    val message: String,
    val isError: Boolean = false,
    val retryEventId: String? = null,
    val retryStatus: RsvpStatus? = null
)

@HiltViewModel
class EventsViewModel @Inject constructor(
    private val repository: AppRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private companion object {
        const val KEY_SELECTED_FILTER = "events_selected_filter"
        const val KEY_SELECTED_TAG = "events_selected_tag"
        const val KEY_SHOW_PAST_EVENTS = "events_show_past_events"
    }

    private val _uiState = MutableStateFlow<UiState<Unit>>(UiState.Loading)
    val uiState: StateFlow<UiState<Unit>> = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _refreshError = MutableStateFlow<String?>(null)
    val refreshError: StateFlow<String?> = _refreshError.asStateFlow()

    private val _rsvpFeedback = MutableStateFlow<RsvpFeedback?>(null)
    val rsvpFeedback: StateFlow<RsvpFeedback?> = _rsvpFeedback.asStateFlow()

    private val _pendingRsvpIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingRsvpIds: StateFlow<Set<String>> = _pendingRsvpIds.asStateFlow()

    val showPastEvents: StateFlow<Boolean> =
        savedStateHandle.getStateFlow(KEY_SHOW_PAST_EVENTS, false)

    val selectedFilter: StateFlow<EventFilter> =
        savedStateHandle.getStateFlow(KEY_SELECTED_FILTER, EventFilter.ALL.name)
            .map { name -> EventFilter.entries.find { it.name == name } ?: EventFilter.ALL }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EventFilter.ALL)

    val selectedTag: StateFlow<String?> =
        savedStateHandle.getStateFlow<String?>(KEY_SELECTED_TAG, null)

    private val _refreshTick = MutableStateFlow(0L)

    val currentUser: StateFlow<User?> = repository.observeCurrentUser()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val rawEvents: StateFlow<List<Event>> = repository.observeEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTags: StateFlow<List<String>> = rawEvents
        .map { events ->
            val reservedLabels = EventFilter.entries.map { it.label.lowercase() }.toSet()
            events.flatMap { it.tags }
                .distinct()
                .filterNot { it.trim().lowercase() in reservedLabels }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sortedEvents: StateFlow<SortedEvents> = combine(
        rawEvents,
        selectedFilter,
        selectedTag,
        currentUser,
        _refreshTick
    ) { events, filter, tag, user, _ ->
        filterAndSortEvents(
            events = events,
            filter = filter,
            userDepartment = user?.department,
            selectedTag = tag
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SortedEvents(emptyList(), emptyList())
    )

    val events: StateFlow<List<Event>> = sortedEvents
        .map { it.allOrdered }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isDepartmentMissing: StateFlow<Boolean> = combine(
        selectedFilter,
        currentUser
    ) { filter, user ->
        filter == EventFilter.MY_DEPARTMENT && user?.department.isNullOrBlank()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val hasActiveFilters: StateFlow<Boolean> = combine(
        selectedFilter,
        selectedTag
    ) { filter, tag ->
        filter != EventFilter.ALL || tag != null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        loadEvents()
    }

    fun loadEvents() {
        viewModelScope.launch {
            if (rawEvents.value.isEmpty()) {
                _uiState.value = UiState.Loading
            }
            val result = repository.refreshEvents()
            handleRefreshResult(result, emptyErrorFallback = "Failed to load events")
        }
    }

    fun refreshEvents() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            _refreshError.value = null
            try {
                val result = repository.refreshEvents()
                handleRefreshResult(result, emptyErrorFallback = "Failed to load events")
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun handleRefreshResult(result: Result<List<Event>>, emptyErrorFallback: String) {
        _refreshTick.value += 1
        result.onSuccess {
            _uiState.value = UiState.Success(Unit)
        }.onFailure { error ->
            if (rawEvents.value.isEmpty()) {
                _uiState.value = UiState.Error(error.message ?: emptyErrorFallback)
            } else {
                _uiState.value = UiState.Success(Unit)
                _refreshError.value = error.message ?: "Failed to refresh events"
            }
        }
    }

    fun clearRefreshError() {
        _refreshError.value = null
    }

    fun toggleShowPastEvents() {
        savedStateHandle[KEY_SHOW_PAST_EVENTS] = !showPastEvents.value
    }

    fun selectFilter(filter: EventFilter) {
        if (filter == EventFilter.ALL) {
            clearFilters()
        } else {
            val next = if (selectedFilter.value == filter) EventFilter.ALL else filter
            savedStateHandle[KEY_SELECTED_FILTER] = next.name
        }
    }

    fun clearFilters() {
        savedStateHandle[KEY_SELECTED_FILTER] = EventFilter.ALL.name
        savedStateHandle[KEY_SELECTED_TAG] = null
    }

    fun selectTag(tag: String?) {
        savedStateHandle[KEY_SELECTED_TAG] = if (selectedTag.value == tag) null else tag
    }

    fun observeEvent(eventId: String): Flow<Event?> = repository.observeEvent(eventId)

    fun toggleRsvp(event: Event) {
        if (event.isPast() || event.id in _pendingRsvpIds.value) return
        val targetStatus = if (event.rsvpStatus == RsvpStatus.GOING) {
            RsvpStatus.NONE
        } else {
            RsvpStatus.GOING
        }
        performRsvp(event.id, event.title, targetStatus)
    }

    fun rsvp(eventId: String, status: RsvpStatus) {
        if (eventId in _pendingRsvpIds.value) return
        val title = rawEvents.value.find { it.id == eventId }?.title ?: "this event"
        performRsvp(eventId, title, status)
    }

    fun clearRsvpFeedback() {
        _rsvpFeedback.value = null
    }

    private fun performRsvp(eventId: String, eventTitle: String, targetStatus: RsvpStatus) {
        viewModelScope.launch {
            _pendingRsvpIds.update { it + eventId }
            try {
                val result = repository.rsvpEvent(eventId, targetStatus)
                result.onSuccess {
                    val message = when (targetStatus) {
                        RsvpStatus.GOING -> "You're going to $eventTitle"
                        RsvpStatus.NONE -> "RSVP removed for $eventTitle"
                        else -> "RSVP updated for $eventTitle"
                    }
                    _rsvpFeedback.value = RsvpFeedback(message = message)
                }.onFailure {
                    _rsvpFeedback.value = RsvpFeedback(
                        message = "Couldn't update RSVP. Check your connection and try again.",
                        isError = true,
                        retryEventId = eventId,
                        retryStatus = targetStatus
                    )
                }
            } finally {
                _pendingRsvpIds.update { it - eventId }
            }
        }
    }
}
