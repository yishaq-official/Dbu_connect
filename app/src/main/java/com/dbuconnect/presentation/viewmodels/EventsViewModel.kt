package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.*
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.presentation.common.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EventsViewModel @Inject constructor(
    private val repository: AppRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<Unit>>(UiState.Loading)
    val uiState: StateFlow<UiState<Unit>> = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _refreshError = MutableStateFlow<String?>(null)
    val refreshError: StateFlow<String?> = _refreshError.asStateFlow()

    private val _showPastEvents = MutableStateFlow(false)
    val showPastEvents: StateFlow<Boolean> = _showPastEvents.asStateFlow()

    private val _refreshTick = MutableStateFlow(0L)

    val sortedEvents: StateFlow<SortedEvents> = combine(
        repository.observeEvents(),
        _refreshTick
    ) { rawEvents, _ ->
        partitionAndSortEvents(rawEvents)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SortedEvents(emptyList(), emptyList())
    )

    val events: StateFlow<List<Event>> = sortedEvents
        .map { it.allOrdered }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentUser: StateFlow<User?> = repository.observeCurrentUser()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag.asStateFlow()

    init {
        loadEvents()
    }

    fun loadEvents() {
        viewModelScope.launch {
            if (events.value.isEmpty()) {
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
            if (events.value.isEmpty()) {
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
        _showPastEvents.value = !_showPastEvents.value
    }

    fun selectTag(tag: String?) {
        _selectedTag.value = if (_selectedTag.value == tag) null else tag
    }

    fun rsvp(eventId: String, status: RsvpStatus) {
        viewModelScope.launch {
            repository.rsvpEvent(eventId, status)
        }
    }
}
