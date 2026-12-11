package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.models.User
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.data.repository.StudyGroupRepository
import com.dbuconnect.presentation.common.UiState
import com.dbuconnect.presentation.screens.setup.collegesDepartments
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudyGroupFeedback(
    val message: String,
    val isError: Boolean = false,
    val retryGroupId: String? = null,
    val retryJoin: Boolean? = null
)

@HiltViewModel
class StudyGroupsViewModel @Inject constructor(
    private val studyGroupRepository: StudyGroupRepository,
    private val appRepository: AppRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private companion object {
        const val KEY_SELECTED_DEPARTMENT = "study_groups_selected_department"
        const val KEY_COURSE_QUERY = "study_groups_course_query"
        const val KEY_JOINED_ONLY = "study_groups_joined_only"
    }

    private val _uiState = MutableStateFlow<UiState<Unit>>(UiState.Loading)
    val uiState: StateFlow<UiState<Unit>> = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _refreshError = MutableStateFlow<String?>(null)
    val refreshError: StateFlow<String?> = _refreshError.asStateFlow()

    private val _membershipFeedback = MutableStateFlow<StudyGroupFeedback?>(null)
    val membershipFeedback: StateFlow<StudyGroupFeedback?> = _membershipFeedback.asStateFlow()

    private val _pendingGroupIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingGroupIds: StateFlow<Set<String>> = _pendingGroupIds.asStateFlow()

    val selectedDepartment: StateFlow<String?> =
        savedStateHandle.getStateFlow<String?>(KEY_SELECTED_DEPARTMENT, null)

    val courseQuery: StateFlow<String> =
        savedStateHandle.getStateFlow(KEY_COURSE_QUERY, "")

    val joinedOnly: StateFlow<Boolean> =
        savedStateHandle.getStateFlow(KEY_JOINED_ONLY, false)

    val currentUser: StateFlow<User?> = appRepository.observeCurrentUser()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val allCachedGroups: StateFlow<List<StudyGroup>> = studyGroupRepository
        .observeStudyGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val studyGroups: StateFlow<List<StudyGroup>> = combine(
        selectedDepartment,
        courseQuery,
        joinedOnly
    ) { department, query, joined ->
        Triple(department, query, joined)
    }.flatMapLatest { (department, query, joined) ->
        studyGroupRepository.observeStudyGroups(
            department = department,
            courseQuery = query,
            joinedOnly = joined
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val availableDepartments: StateFlow<List<String>> = combine(
        allCachedGroups,
        currentUser
    ) { groups, user ->
        val staticDepartments = collegesDepartments.values.flatten()
        val dynamicDepartments = groups.map { it.department }.filter { it.isNotBlank() }
        val userDepartment = user?.department?.takeIf { it.isNotBlank() }
        (listOfNotNull(userDepartment) + dynamicDepartments + staticDepartments)
            .distinct()
            .sorted()
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        collegesDepartments.values.flatten().distinct().sorted()
    )

    val hasActiveFilters: StateFlow<Boolean> = combine(
        selectedDepartment,
        courseQuery,
        joinedOnly
    ) { department, query, joined ->
        department != null || query.isNotBlank() || joined
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        loadStudyGroups()
    }

    fun loadStudyGroups() {
        viewModelScope.launch {
            if (allCachedGroups.value.isEmpty()) {
                _uiState.value = UiState.Loading
            }
            val result = studyGroupRepository.refreshStudyGroups()
            handleRefreshResult(result, emptyErrorFallback = "Failed to load study groups")
        }
    }

    fun refreshStudyGroups() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            _refreshError.value = null
            try {
                val result = studyGroupRepository.refreshStudyGroups()
                handleRefreshResult(result, emptyErrorFallback = "Failed to load study groups")
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun handleRefreshResult(result: Result<List<StudyGroup>>, emptyErrorFallback: String) {
        result.onSuccess {
            _uiState.value = UiState.Success(Unit)
        }.onFailure { error ->
            if (allCachedGroups.value.isEmpty()) {
                _uiState.value = UiState.Error(error.message ?: emptyErrorFallback)
            } else {
                _uiState.value = UiState.Success(Unit)
                _refreshError.value = error.message ?: "Failed to refresh study groups"
            }
        }
    }

    fun selectDepartment(department: String?) {
        val normalized = department?.trim()?.takeIf { it.isNotBlank() }
        val current = selectedDepartment.value
        savedStateHandle[KEY_SELECTED_DEPARTMENT] =
            if (normalized != null && current.equals(normalized, ignoreCase = true)) null else normalized
    }

    fun updateCourseQuery(query: String) {
        savedStateHandle[KEY_COURSE_QUERY] = query
    }

    fun toggleJoinedOnly() {
        savedStateHandle[KEY_JOINED_ONLY] = !joinedOnly.value
    }

    fun clearFilters() {
        savedStateHandle[KEY_SELECTED_DEPARTMENT] = null
        savedStateHandle[KEY_COURSE_QUERY] = ""
        savedStateHandle[KEY_JOINED_ONLY] = false
    }

    fun toggleMembership(group: StudyGroup) {
        if (group.id in _pendingGroupIds.value) return
        val joining = !group.isJoined
        if (joining && group.memberCount >= group.maxMembers) {
            _membershipFeedback.value = StudyGroupFeedback(
                message = "This study group is already full.",
                isError = true
            )
            return
        }
        performMembershipChange(group.id, group.courseCode, group.title, joining)
    }

    fun retryMembership(groupId: String, join: Boolean) {
        if (groupId in _pendingGroupIds.value) return
        val group = allCachedGroups.value.find { it.id == groupId }
        performMembershipChange(
            groupId = groupId,
            courseCode = group?.courseCode ?: "",
            title = group?.title ?: "study group",
            join = join
        )
    }

    fun clearFeedback() {
        _membershipFeedback.value = null
    }

    fun clearRefreshError() {
        _refreshError.value = null
    }

    private fun performMembershipChange(
        groupId: String,
        courseCode: String,
        title: String,
        join: Boolean
    ) {
        viewModelScope.launch {
            _pendingGroupIds.update { it + groupId }
            try {
                val result = if (join) {
                    studyGroupRepository.joinStudyGroup(groupId)
                } else {
                    studyGroupRepository.leaveStudyGroup(groupId)
                }
                val label = if (courseCode.isNotBlank()) "$courseCode • $title" else title
                result.onSuccess {
                    _membershipFeedback.value = StudyGroupFeedback(
                        message = if (join) "Joined $label" else "Left $label"
                    )
                }.onFailure { error ->
                    _membershipFeedback.value = StudyGroupFeedback(
                        message = error.message ?: "Couldn't update membership. Check your connection.",
                        isError = true,
                        retryGroupId = groupId,
                        retryJoin = join
                    )
                }
            } finally {
                _pendingGroupIds.update { it - groupId }
            }
        }
    }
}
