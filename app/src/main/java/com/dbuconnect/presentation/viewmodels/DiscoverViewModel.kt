package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.ConnectionStatus
import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.FilterSettings
import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.ProfileCard
import com.dbuconnect.data.models.RsvpStatus
import com.dbuconnect.data.models.User
import com.dbuconnect.data.models.isPast
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.presentation.common.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** Longest wait for Room to deliver freshly loaded events before the skeleton is dropped. */
private const val EVENTS_CACHE_WAIT_MS = 3_000L

enum class DiscoverQuickFilter(val label: String) {
    ALL("All"),
    MY_DEPARTMENT("My Department"),
    SAME_YEAR("Same Year"),
    STUDY_BUDDIES("Study Buddies"),
    FRIENDS("Friends")
}

/** Most cards in one horizontal Discover row; See All shows the rest. */
internal const val DISCOVER_ROW_LIMIT = 10

data class DiscoverSections(
    val recommended: List<ProfileCard> = emptyList(),
    val departmentHighlights: List<ProfileCard> = emptyList(),
    val gridHighlights: List<ProfileCard> = emptyList(),
    val directoryStudents: List<ProfileCard> = emptyList(),
    val allMatchingStudents: List<ProfileCard> = emptyList()
)

data class ConnectionFeedback(
    val message: String,
    val isError: Boolean = false,
    val retryUserId: String? = null
)

internal fun countSharedInterests(student: ProfileCard, currentUser: User?): Int {
    val userInterests = currentUser?.interests
        ?.map { it.trim().lowercase() }
        ?.filter { it.isNotEmpty() }
        ?.toSet()
        ?: return 0
    return student.interests.count { it.trim().lowercase() in userInterests }
}

internal fun studentRelevanceScore(student: ProfileCard, currentUser: User?): Int {
    var score = 0
    if (student.connectionStatus == ConnectionStatus.REQUEST_RECEIVED) score += 200
    if (currentUser != null) {
        if (currentUser.department.isNotBlank() &&
            student.department.equals(currentUser.department, ignoreCase = true)
        ) {
            score += 100
        }
        if (currentUser.year > 0 && student.year == currentUser.year) {
            score += 30
        }
        score += countSharedInterests(student, currentUser) * 15
    }
    if (student.connectionStatus == ConnectionStatus.NONE) score += 10
    return score
}

internal fun filterAndRankStudents(
    students: List<ProfileCard>,
    currentUser: User?,
    searchQuery: String = "",
    quickFilter: DiscoverQuickFilter = DiscoverQuickFilter.ALL,
    filterSettings: FilterSettings = FilterSettings()
): List<ProfileCard> {
    val trimmedQuery = searchQuery.trim()
    val userDepartment = currentUser?.department?.trim().orEmpty()
    val userYear = currentUser?.year ?: 0

    return students
        .filter { student ->
            val isDefaultYearRange = filterSettings.yearRange == 1..5
            val matchesYear = if (isDefaultYearRange) {
                student.year == 0 || student.year in 1..8
            } else {
                student.year in filterSettings.yearRange
            }
            !student.isHidden &&
                (filterSettings.intent.isBlank() ||
                    student.intent.equals(filterSettings.intent, ignoreCase = true)) &&
                (filterSettings.departments.isEmpty() ||
                    filterSettings.departments.any { it.equals(student.department, ignoreCase = true) }) &&
                matchesYear
        }
        .filter { student ->
            when (quickFilter) {
                DiscoverQuickFilter.ALL -> true
                DiscoverQuickFilter.MY_DEPARTMENT ->
                    userDepartment.isNotBlank() && student.department.equals(userDepartment, ignoreCase = true)
                DiscoverQuickFilter.SAME_YEAR ->
                    userYear > 0 && student.year == userYear
                DiscoverQuickFilter.STUDY_BUDDIES ->
                    student.intent.contains("Study", ignoreCase = true)
                DiscoverQuickFilter.FRIENDS ->
                    student.connectionStatus == ConnectionStatus.CONNECTED
            }
        }
        .filter { student ->
            if (trimmedQuery.isEmpty()) {
                true
            } else {
                val handleQuery = trimmedQuery.trimStart('@')
                student.name.contains(trimmedQuery, ignoreCase = true) ||
                    (handleQuery.isNotEmpty() && student.username.contains(handleQuery, ignoreCase = true)) ||
                    student.department.contains(trimmedQuery, ignoreCase = true) ||
                    student.bio.contains(trimmedQuery, ignoreCase = true) ||
                    student.intent.contains(trimmedQuery, ignoreCase = true) ||
                    student.interests.any { it.contains(trimmedQuery, ignoreCase = true) }
            }
        }
        .sortedWith(
            compareByDescending<ProfileCard> { studentRelevanceScore(it, currentUser) }
                .thenBy { it.name.lowercase() }
        )
}

/**
 * Recommended Profiles: the best-ranked students the user isn't connected with yet, at most
 * [limit]. [ranked] is already sorted by [filterAndRankStudents] (incoming requests, then same
 * department, same year and shared interests).
 */
internal fun recommendedStudents(
    ranked: List<ProfileCard>,
    limit: Int = DISCOVER_ROW_LIMIT
): List<ProfileCard> = ranked
    .filter { it.connectionStatus != ConnectionStatus.CONNECTED }
    .distinctBy { it.userId }
    .take(limit.coerceAtLeast(0))

internal fun buildDiscoverSections(
    students: List<ProfileCard>,
    currentUser: User?,
    searchQuery: String = "",
    quickFilter: DiscoverQuickFilter = DiscoverQuickFilter.ALL,
    filterSettings: FilterSettings = FilterSettings()
): DiscoverSections {
    val ranked = filterAndRankStudents(
        students = students,
        currentUser = currentUser,
        searchQuery = searchQuery,
        quickFilter = quickFilter,
        filterSettings = filterSettings
    )

    if (ranked.isEmpty()) {
        return DiscoverSections()
    }

    val isFilteredMode = searchQuery.isNotBlank() ||
        quickFilter != DiscoverQuickFilter.ALL ||
        filterSettings.departments.isNotEmpty() ||
        filterSettings.intent.isNotBlank() ||
        filterSettings.yearRange != 1..5

    if (isFilteredMode) {
        return DiscoverSections(
            directoryStudents = ranked,
            allMatchingStudents = ranked
        )
    }

    val recommended = recommendedStudents(ranked)
    val recommendedIds = recommended.map { it.userId }.toSet()
    // Each student is shown in one place only: the rest of the sections skip Recommended.
    val rest = ranked.filterNot { it.userId in recommendedIds }

    if (rest.isEmpty()) {
        return DiscoverSections(
            recommended = recommended,
            allMatchingStudents = ranked
        )
    }

    if (rest.size == 1) {
        return DiscoverSections(
            recommended = recommended,
            departmentHighlights = rest,
            allMatchingStudents = ranked
        )
    }

    if (rest.size == 2) {
        return DiscoverSections(
            recommended = recommended,
            gridHighlights = rest,
            allMatchingStudents = ranked
        )
    }

    val userDept = currentUser?.department?.trim().orEmpty()
    val deptMatches = if (userDept.isNotBlank()) {
        rest.filter { it.department.equals(userDept, ignoreCase = true) }
    } else {
        emptyList()
    }

    val spotlightPool = (deptMatches + rest.filter { countSharedInterests(it, currentUser) > 0 } + rest)
        .distinctBy { it.userId }
    val spotlightCount = if (rest.size >= 8) 3 else 2
    val spotlight = spotlightPool.take(spotlightCount)
    val spotlightIds = spotlight.map { it.userId }.toSet()

    val afterSpotlight = rest.filterNot { it.userId in spotlightIds }
    val gridCount = when {
        afterSpotlight.size >= 6 -> 4
        afterSpotlight.size >= 2 -> 2
        else -> 0
    }
    val grid = afterSpotlight.take(gridCount)
    val gridIds = grid.map { it.userId }.toSet()

    val directory = afterSpotlight.filterNot { it.userId in gridIds }
    return DiscoverSections(
        recommended = recommended,
        departmentHighlights = spotlight,
        gridHighlights = grid,
        directoryStudents = directory,
        allMatchingStudents = ranked
    )
}

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val repository: AppRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private companion object {
        const val KEY_SEARCH_QUERY = "discover_search_query"
        const val KEY_QUICK_FILTER = "discover_quick_filter"
    }

    private val _uiState = MutableStateFlow<UiState<List<ProfileCard>>>(UiState.Loading)
    val uiState: StateFlow<UiState<List<ProfileCard>>> = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _pendingUserIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingUserIds: StateFlow<Set<String>> = _pendingUserIds.asStateFlow()

    private val _connectionFeedback = MutableStateFlow<ConnectionFeedback?>(null)
    val connectionFeedback: StateFlow<ConnectionFeedback?> = _connectionFeedback.asStateFlow()

    val searchQuery: StateFlow<String> =
        savedStateHandle.getStateFlow(KEY_SEARCH_QUERY, "")

    private val quickFilterName: StateFlow<String> =
        savedStateHandle.getStateFlow(KEY_QUICK_FILTER, DiscoverQuickFilter.ALL.name)

    val quickFilter: StateFlow<DiscoverQuickFilter> = quickFilterName
        .combine(MutableStateFlow(Unit)) { name, _ ->
            runCatching { DiscoverQuickFilter.valueOf(name) }.getOrDefault(DiscoverQuickFilter.ALL)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, DiscoverQuickFilter.ALL)

    val filters: StateFlow<FilterSettings> = repository.filterSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FilterSettings())

    val currentUser: StateFlow<User?> = repository.observeCurrentUser()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val cachedStudents: StateFlow<List<ProfileCard>> = repository.observeDiscoverCards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sections: StateFlow<DiscoverSections> = combine(
        cachedStudents,
        currentUser,
        searchQuery,
        quickFilter,
        filters
    ) { students, user, query, filter, filterSettings ->
        buildDiscoverSections(
            students = students,
            currentUser = user,
            searchQuery = query,
            quickFilter = filter,
            filterSettings = filterSettings
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DiscoverSections())

    val hasActiveFilters: StateFlow<Boolean> = combine(
        searchQuery,
        quickFilter,
        filters
    ) { query, quick, filterSettings ->
        query.isNotBlank() ||
            quick != DiscoverQuickFilter.ALL ||
            filterSettings.departments.isNotEmpty() ||
            filterSettings.intent.isNotBlank() ||
            filterSettings.yearRange != 1..5
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** Event refreshes still running; several can overlap (startup, filters, pull to refresh). */
    private val eventLoadsInFlight = MutableStateFlow(0)
    private val firstEventLoadDone = MutableStateFlow(false)

    /**
     * True until the first event load finishes, and while any later load runs.
     * The screen only shows the skeleton when no events are available yet.
     */
    val isLoadingEvents: StateFlow<Boolean> = combine(
        firstEventLoadDone,
        eventLoadsInFlight
    ) { firstDone, inFlight ->
        !firstDone || inFlight > 0
    }.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** Bumped after each event refresh so events that have ended drop out of the sections. */
    private val eventsRefreshTick = MutableStateFlow(0L)

    private val cachedEvents: StateFlow<List<Event>> = repository.observeEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _pendingEventIds = MutableStateFlow<Set<String>>(emptySet())
    /** Events with an RSVP change in flight; their buttons show a spinner. */
    val pendingEventIds: StateFlow<Set<String>> = _pendingEventIds.asStateFlow()

    private val _eventFeedback = MutableStateFlow<RsvpFeedback?>(null)
    /** Snackbar message for the last Interested / Register / Join action. */
    val eventFeedback: StateFlow<RsvpFeedback?> = _eventFeedback.asStateFlow()

    /** The single Upcoming Events row: the trending event first, then the rest soonest first. */
    val eventRow: StateFlow<DiscoverEventRow> = combine(
        cachedEvents,
        eventsRefreshTick
    ) { events, _ ->
        buildDiscoverEventRow(events)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DiscoverEventRow())

    val friendsByUserId: StateFlow<Map<String, Match>> = repository.observeAllMatches()
        .map { matches ->
            buildMap {
                matches.forEach { match ->
                    put(match.userBId, match)
                    put(match.userAId, match)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    init {
        viewModelScope.launch {
            sections.collect { discoverSections ->
                if (_uiState.value !is UiState.Loading || discoverSections.allMatchingStudents.isNotEmpty()) {
                    _uiState.value = if (discoverSections.allMatchingStudents.isEmpty()) {
                        UiState.Empty
                    } else {
                        UiState.Success(discoverSections.allMatchingStudents)
                    }
                }
            }
        }
        loadCards()
    }

    fun loadCards() {
        loadEvents()
        viewModelScope.launch {
            if (cachedStudents.value.isEmpty()) {
                _uiState.value = UiState.Loading
            }
            val result = repository.getDiscoverCards()
            repository.refreshFriendRequests()
            repository.refreshMatches()
            result.onSuccess { cards ->
                val activeList = sections.value.allMatchingStudents.ifEmpty { cards }
                _uiState.value = if (activeList.isEmpty()) UiState.Empty else UiState.Success(activeList)
            }.onFailure { error ->
                if (cachedStudents.value.isEmpty()) {
                    _uiState.value = UiState.Error(error.message ?: "Failed to load profiles")
                } else {
                    _connectionFeedback.value = ConnectionFeedback(
                        message = error.message ?: "Failed to refresh students",
                        isError = true
                    )
                }
            }
        }
    }

    fun refreshStudents() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            loadEvents()
            try {
                val result = repository.getDiscoverCards()
                repository.refreshFriendRequests()
                result.onFailure { error ->
                    if (cachedStudents.value.isEmpty()) {
                        _uiState.value = UiState.Error(error.message ?: "Failed to load profiles")
                    } else {
                        _connectionFeedback.value = ConnectionFeedback(
                            message = error.message ?: "Couldn't refresh campus directory",
                            isError = true
                        )
                    }
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    /**
     * Refreshes campus events in their own coroutine, so the student list never waits on them.
     * A failure keeps any cached events and leaves the student feed untouched.
     */
    private fun loadEvents() {
        viewModelScope.launch {
            eventLoadsInFlight.update { it + 1 }
            try {
                val loaded = repository.refreshEvents().getOrNull().orEmpty()
                if (loaded.isNotEmpty()) {
                    // Room delivers the saved events a moment later; keep the skeleton until then.
                    withTimeoutOrNull(EVENTS_CACHE_WAIT_MS) {
                        cachedEvents.first { it.isNotEmpty() }
                    }
                }
            } finally {
                eventsRefreshTick.update { it + 1 }
                firstEventLoadDone.value = true
                eventLoadsInFlight.update { it - 1 }
            }
        }
    }

    /** Interested button: INTERESTED <-> NONE. */
    fun toggleInterested(event: Event) {
        performEventRsvp(event, nextDiscoverRsvpStatus(event.rsvpStatus, DiscoverEventAction.INTERESTED))
    }

    /** Register / Join Event button: GOING <-> NONE. */
    fun toggleGoing(event: Event) {
        performEventRsvp(event, nextDiscoverRsvpStatus(event.rsvpStatus, DiscoverEventAction.GOING))
    }

    /** Snackbar Retry after a failed RSVP; uses the event as it is now (rolled back). */
    fun retryEventRsvp(eventId: String, status: RsvpStatus) {
        val event = cachedEvents.value.find { it.id == eventId } ?: return
        performEventRsvp(event, status)
    }

    fun clearEventFeedback() {
        _eventFeedback.value = null
    }

    /**
     * Sends the RSVP through the existing optimistic repository flow: the card updates at once,
     * and rolls back with an error snackbar (with Retry) if the request fails.
     */
    private fun performEventRsvp(event: Event, target: RsvpStatus) {
        if (event.isPast() || event.id in _pendingEventIds.value || target == event.rsvpStatus) return
        val previous = event.rsvpStatus
        viewModelScope.launch {
            _pendingEventIds.update { it + event.id }
            try {
                repository.rsvpEvent(event.id, target)
                    .onSuccess {
                        _eventFeedback.value = RsvpFeedback(
                            message = discoverRsvpSuccessMessage(event.title, previous, target)
                        )
                    }
                    .onFailure {
                        _eventFeedback.value = RsvpFeedback(
                            message = "Couldn't update ${event.title}. Check your connection and try again.",
                            isError = true,
                            retryEventId = event.id,
                            retryStatus = target
                        )
                    }
            } finally {
                _pendingEventIds.update { it - event.id }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        savedStateHandle[KEY_SEARCH_QUERY] = query
    }

    fun selectQuickFilter(filter: DiscoverQuickFilter) {
        val current = quickFilter.value
        savedStateHandle[KEY_QUICK_FILTER] =
            if (filter != DiscoverQuickFilter.ALL && current == filter) {
                DiscoverQuickFilter.ALL.name
            } else {
                filter.name
            }
    }

    fun clearAllFilters() {
        savedStateHandle[KEY_SEARCH_QUERY] = ""
        savedStateHandle[KEY_QUICK_FILTER] = DiscoverQuickFilter.ALL.name
        viewModelScope.launch {
            repository.updateFilterSettings(FilterSettings())
        }
    }

    fun sendConnectRequest(student: ProfileCard, note: String = "") {
        if (student.userId in _pendingUserIds.value) return
        viewModelScope.launch {
            _pendingUserIds.update { it + student.userId }
            try {
                val result = repository.sendFriendRequest(student.userId, note)
                result.onSuccess { created ->
                    _connectionFeedback.value = ConnectionFeedback(
                        message = if (created.status.name == "ACCEPTED") {
                            "Connected with ${student.name}! You can now chat."
                        } else {
                            "Connection request sent to ${student.name}"
                        }
                    )
                }.onFailure { error ->
                    _connectionFeedback.value = ConnectionFeedback(
                        message = error.message ?: "Couldn't send connection request",
                        isError = true,
                        retryUserId = student.userId
                    )
                }
            } finally {
                _pendingUserIds.update { it - student.userId }
            }
        }
    }

    fun cancelConnectRequest(student: ProfileCard) {
        if (student.userId in _pendingUserIds.value) return
        viewModelScope.launch {
            _pendingUserIds.update { it + student.userId }
            try {
                val result = repository.cancelFriendRequest(student.userId)
                result.onSuccess {
                    _connectionFeedback.value = ConnectionFeedback(
                        message = "Connection request canceled"
                    )
                }.onFailure { error ->
                    _connectionFeedback.value = ConnectionFeedback(
                        message = error.message ?: "Couldn't cancel request",
                        isError = true
                    )
                }
            } finally {
                _pendingUserIds.update { it - student.userId }
            }
        }
    }

    fun respondToStudentRequest(student: ProfileCard, accept: Boolean) {
        val requestId = student.pendingRequestId ?: return
        if (student.userId in _pendingUserIds.value) return
        viewModelScope.launch {
            _pendingUserIds.update { it + student.userId }
            try {
                val result = repository.respondFriendRequest(requestId, accept)
                result.onSuccess {
                    _connectionFeedback.value = ConnectionFeedback(
                        message = if (accept) {
                            "Connected with ${student.name}! Say hi in Friends."
                        } else {
                            "Request declined"
                        }
                    )
                }.onFailure { error ->
                    _connectionFeedback.value = ConnectionFeedback(
                        message = error.message ?: "Couldn't update request",
                        isError = true
                    )
                }
            } finally {
                _pendingUserIds.update { it - student.userId }
            }
        }
    }

    fun hideStudent(userId: String) {
        viewModelScope.launch {
            repository.hideStudent(userId)
        }
    }

    fun clearFeedback() {
        _connectionFeedback.value = null
    }

    fun retryConnectRequest(userId: String) {
        val student = cachedStudents.value.find { it.userId == userId } ?: return
        sendConnectRequest(student)
    }

    fun updateFilters(settings: FilterSettings) {
        viewModelScope.launch {
            repository.updateFilterSettings(settings)
            loadCards()
        }
    }
}
