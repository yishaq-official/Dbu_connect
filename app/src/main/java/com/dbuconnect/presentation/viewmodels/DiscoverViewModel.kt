package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.*
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.data.repository.DiscoverRepository
import com.dbuconnect.presentation.common.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SwipeAction {
    LIKE, PASS
}

data class SwipedCardRecord(
    val card: ProfileCard,
    val index: Int,
    val action: SwipeAction
)

@HiltViewModel
class DiscoverViewModel internal constructor(
    private val repository: DiscoverRepository,
    autoInit: Boolean
) : ViewModel() {

    @Inject
    constructor(repository: AppRepository) : this(repository, autoInit = true)

    private val _uiState = MutableStateFlow<UiState<List<ProfileCard>>>(UiState.Loading)
    val uiState: StateFlow<UiState<List<ProfileCard>>> = _uiState.asStateFlow()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _matchResult = MutableStateFlow<Match?>(null)
    val matchResult: StateFlow<Match?> = _matchResult.asStateFlow()

    private val _likedNotification = MutableSharedFlow<String>()
    val likedNotification = _likedNotification.asSharedFlow()

    // Issue #8: true while the "complete your profile to like" prompt should show
    private val _showProfileGate = MutableStateFlow(false)
    val showProfileGate: StateFlow<Boolean> = _showProfileGate.asStateFlow()

    private val _errorMessage = MutableSharedFlow<String>()
    val errorMessage = _errorMessage.asSharedFlow()

    private val _filters = MutableStateFlow(FilterSettings())
    val filters: StateFlow<FilterSettings> = _filters.asStateFlow()

    private val _isUpdating = MutableStateFlow(false)
    val isUpdating: StateFlow<Boolean> = _isUpdating.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _remainingCount = MutableStateFlow(0)
    val remainingCount: StateFlow<Int> = _remainingCount.asStateFlow()

    private val _peopleWhoLikedYou = MutableStateFlow<List<ProfileCard>>(emptyList())
    val peopleWhoLikedYou: StateFlow<List<ProfileCard>> = _peopleWhoLikedYou.asStateFlow()

    private var loadedCards: List<ProfileCard> = emptyList()
    private val swipeHistory = ArrayDeque<SwipedCardRecord>()

    init {
        if (autoInit) {
            loadCards()
            viewModelScope.launch {
                repository.filterSettings.collect { _filters.value = it }
            }
        }
    }

    fun loadCards() {
        viewModelScope.launch {
            performLoadCards()
        }
    }

    internal suspend fun performLoadCards() {
        _uiState.value = UiState.Loading
        swipeHistory.clear()
        loadedCards = emptyList()
        _currentIndex.value = 0
        syncDerivedState()

        val result = repository.getDiscoverCards()
        result.onSuccess { cards ->
            loadedCards = cards
            _currentIndex.value = 0
            _uiState.value = if (cards.isEmpty()) UiState.Empty else UiState.Success(cards)
        }.onFailure { error ->
            _uiState.value = UiState.Error(error.message ?: "Failed to load profiles")
        }
        performLoadPeopleWhoLikedYou()
        syncDerivedState()
    }

    fun refreshCards() {
        viewModelScope.launch {
            performRefreshCards()
        }
    }

    internal suspend fun performRefreshCards() {
        if (_isRefreshing.value || _isUpdating.value) return
        _isRefreshing.value = true
        try {
            val result = repository.getDiscoverCards()
            result.onSuccess { cards ->
                loadedCards = cards
                _currentIndex.value = 0
                _uiState.value = if (cards.isEmpty()) UiState.Empty else UiState.Success(cards)
            }.onFailure { error ->
                if (loadedCards.isEmpty() && _uiState.value !is UiState.Success) {
                    _uiState.value = UiState.Error(error.message ?: "Failed to load profiles")
                } else {
                    _errorMessage.emit(error.message ?: "Failed to refresh profiles. Please try again.")
                }
            }
            performLoadPeopleWhoLikedYou()
        } finally {
            _isRefreshing.value = false
            syncDerivedState()
        }
    }

    internal suspend fun performLoadPeopleWhoLikedYou() {
        repository.getPeopleWhoLikedYou().onSuccess { incoming ->
            _peopleWhoLikedYou.value = incoming
        }
    }

    fun likeProfile(card: ProfileCard) {
        viewModelScope.launch {
            performLike(card)
        }
    }

    internal suspend fun performLike(card: ProfileCard) {
        if (isGatedByIncompleteProfile()) return
        executeSwipe(card) { swipedIndex ->
            val result = repository.likeProfile(card)
            result.onSuccess { match ->
                _peopleWhoLikedYou.value = _peopleWhoLikedYou.value.filterNot { it.userId == card.userId }
                if (match != null) {
                    _matchResult.value = match
                    swipeHistory.clear()
                } else {
                    swipeHistory.addLast(
                        SwipedCardRecord(card = card, index = swipedIndex, action = SwipeAction.LIKE)
                    )
                    _likedNotification.emit("Liked ${card.name}! You will match when they like you back.")
                }
                advanceCard()
            }.onFailure { error ->
                _errorMessage.emit(error.message ?: "Failed to like profile. Please try again.")
            }
        }
    }

    fun passProfile(card: ProfileCard) {
        viewModelScope.launch {
            performPass(card)
        }
    }

    internal suspend fun performPass(card: ProfileCard) {
        executeSwipe(card) { swipedIndex ->
            val result = repository.passProfile(card)
            result.onSuccess {
                _peopleWhoLikedYou.value = _peopleWhoLikedYou.value.filterNot { it.userId == card.userId }
                swipeHistory.addLast(
                    SwipedCardRecord(card = card, index = swipedIndex, action = SwipeAction.PASS)
                )
                advanceCard()
            }.onFailure { error ->
                _errorMessage.emit(error.message ?: "Failed to pass profile. Please try again.")
            }
        }
    }

    fun likeBackFromLikesYou(card: ProfileCard) {
        viewModelScope.launch {
            performLikeBackFromLikesYou(card)
        }
    }

    internal suspend fun performLikeBackFromLikesYou(card: ProfileCard) {
        if (isGatedByIncompleteProfile()) return
        runBusyAction {
            val result = repository.likeProfile(card)
            result.onSuccess { match ->
                _peopleWhoLikedYou.value = _peopleWhoLikedYou.value.filterNot { it.userId == card.userId }
                removeCardFromCurrentDeck(card.userId)
                if (match != null) {
                    _matchResult.value = match
                    swipeHistory.clear()
                } else {
                    _likedNotification.emit("Liked ${card.name} back!")
                }
            }.onFailure { error ->
                _errorMessage.emit(error.message ?: "Failed to like profile. Please try again.")
            }
        }
    }

    fun passFromLikesYou(card: ProfileCard) {
        viewModelScope.launch {
            performPassFromLikesYou(card)
        }
    }

    internal suspend fun performPassFromLikesYou(card: ProfileCard) {
        runBusyAction {
            val result = repository.passProfile(card)
            result.onSuccess {
                _peopleWhoLikedYou.value = _peopleWhoLikedYou.value.filterNot { it.userId == card.userId }
                removeCardFromCurrentDeck(card.userId)
            }.onFailure { error ->
                _errorMessage.emit(error.message ?: "Failed to pass profile. Please try again.")
            }
        }
    }

    fun undoLastSwipe() {
        viewModelScope.launch {
            performUndoLastSwipe()
        }
    }

    internal suspend fun performUndoLastSwipe() {
        if (_isUpdating.value) return
        val record = swipeHistory.removeLastOrNull() ?: return
        runBusyAction {
            val result = repository.undoSwipe(record.card)
            result.onSuccess {
                if (loadedCards.getOrNull(record.index)?.id == record.card.id) {
                    _uiState.value = UiState.Success(loadedCards)
                    _currentIndex.value = record.index
                } else {
                    val withoutDuplicate = loadedCards.filterNot { it.id == record.card.id }.toMutableList()
                    val insertIndex = _currentIndex.value.coerceIn(0, withoutDuplicate.size)
                    withoutDuplicate.add(insertIndex, record.card)
                    loadedCards = withoutDuplicate
                    _uiState.value = UiState.Success(loadedCards)
                    _currentIndex.value = insertIndex
                }
                performLoadPeopleWhoLikedYou()
            }.onFailure { error ->
                swipeHistory.addLast(record)
                _errorMessage.emit(error.message ?: "Failed to undo swipe. Please try again.")
            }
        }
    }

    private fun removeCardFromCurrentDeck(userId: String) {
        val currentIdx = _currentIndex.value
        val existingIdx = loadedCards.indexOfFirst { it.userId == userId }
        if (existingIdx == -1) return

        val updated = loadedCards.toMutableList().apply { removeAt(existingIdx) }
        loadedCards = updated
        val adjustedIndex = when {
            existingIdx < currentIdx -> (currentIdx - 1).coerceAtLeast(0)
            else -> currentIdx
        }
        if (updated.isEmpty() || adjustedIndex >= updated.size) {
            _currentIndex.value = updated.size
            _uiState.value = UiState.Empty
        } else {
            _currentIndex.value = adjustedIndex
            _uiState.value = UiState.Success(updated)
        }
    }

    private suspend fun executeSwipe(
        card: ProfileCard,
        action: suspend (swipedIndex: Int) -> Unit
    ) {
        val state = _uiState.value as? UiState.Success ?: return
        val index = _currentIndex.value
        val activeCard = state.data.getOrNull(index) ?: return
        if (activeCard.id != card.id) return

        runBusyAction {
            action(index)
        }
    }

    private suspend fun runBusyAction(block: suspend () -> Unit) {
        if (_isUpdating.value) return
        _isUpdating.value = true
        syncDerivedState()
        try {
            block()
        } finally {
            _isUpdating.value = false
            syncDerivedState()
        }
    }

    private fun advanceCard() {
        val state = _uiState.value
        if (state is UiState.Success) {
            val newIndex = _currentIndex.value + 1
            if (newIndex >= state.data.size) {
                _currentIndex.value = state.data.size
                _uiState.value = UiState.Empty
            } else {
                _currentIndex.value = newIndex
            }
        }
    }

    private fun syncDerivedState() {
        val cards = (_uiState.value as? UiState.Success)?.data
        _remainingCount.value = if (cards != null && _currentIndex.value < cards.size) {
            cards.size - _currentIndex.value
        } else {
            0
        }
        _canUndo.value = swipeHistory.isNotEmpty() && !_isUpdating.value
    }

    /** Limited-browsing users (issue #8) can look and pass, but not like. */
    private suspend fun isGatedByIncompleteProfile(): Boolean {
        if (repository.isProfileComplete.first()) return false
        _showProfileGate.value = true
        return true
    }

    fun dismissProfileGate() {
        _showProfileGate.value = false
    }

    fun clearMatchResult() {
        _matchResult.value = null
    }

    fun updateFilters(settings: FilterSettings) {
        viewModelScope.launch {
            performUpdateFilters(settings)
        }
    }

    fun resetFilters() {
        updateFilters(FilterSettings())
    }

    internal suspend fun performUpdateFilters(settings: FilterSettings) {
        repository.updateFilterSettings(settings)
        _filters.value = settings
        performLoadCards()
    }
}
