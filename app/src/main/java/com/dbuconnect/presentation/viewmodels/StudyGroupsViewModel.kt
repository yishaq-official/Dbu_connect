package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.models.StudyGroupInvite
import com.dbuconnect.data.models.StudyGroupInviteCandidate
import com.dbuconnect.data.models.StudyGroupMember
import com.dbuconnect.data.models.User
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.data.repository.StudyGroupRepository
import com.dbuconnect.data.repository.StudyGroupViewFilter
import com.dbuconnect.presentation.common.UiState
import com.dbuconnect.presentation.screens.setup.collegesDepartments
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
        const val KEY_VIEW_FILTER = "study_groups_view_filter"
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

    private val _managedGroup = MutableStateFlow<StudyGroup?>(null)
    val managedGroup: StateFlow<StudyGroup?> = _managedGroup.asStateFlow()

    private val _groupMembers = MutableStateFlow<List<StudyGroupMember>>(emptyList())
    val groupMembers: StateFlow<List<StudyGroupMember>> = _groupMembers.asStateFlow()

    private val _isLoadingMembers = MutableStateFlow(false)
    val isLoadingMembers: StateFlow<Boolean> = _isLoadingMembers.asStateFlow()

    private val _isSavingGroup = MutableStateFlow(false)
    val isSavingGroup: StateFlow<Boolean> = _isSavingGroup.asStateFlow()

    private val _pendingMemberIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingMemberIds: StateFlow<Set<String>> = _pendingMemberIds.asStateFlow()

    private val _manageError = MutableStateFlow<String?>(null)
    val manageError: StateFlow<String?> = _manageError.asStateFlow()

    val pendingInvites: StateFlow<List<StudyGroupInvite>> = studyGroupRepository
        .observePendingInvites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _pendingInviteIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingInviteIds: StateFlow<Set<String>> = _pendingInviteIds.asStateFlow()

    private val _inviteTargetGroup = MutableStateFlow<StudyGroup?>(null)
    val inviteTargetGroup: StateFlow<StudyGroup?> = _inviteTargetGroup.asStateFlow()

    private val _inviteSearchQuery = MutableStateFlow("")
    val inviteSearchQuery: StateFlow<String> = _inviteSearchQuery.asStateFlow()

    private val _inviteCandidates = MutableStateFlow<List<StudyGroupInviteCandidate>>(emptyList())
    val inviteCandidates: StateFlow<List<StudyGroupInviteCandidate>> = _inviteCandidates.asStateFlow()

    private val _isSearchingInvites = MutableStateFlow(false)
    val isSearchingInvites: StateFlow<Boolean> = _isSearchingInvites.asStateFlow()

    private val _sendingInviteUserIds = MutableStateFlow<Set<String>>(emptySet())
    val sendingInviteUserIds: StateFlow<Set<String>> = _sendingInviteUserIds.asStateFlow()

    private val _inviteError = MutableStateFlow<String?>(null)
    val inviteError: StateFlow<String?> = _inviteError.asStateFlow()

    private var inviteSearchJob: Job? = null

    val selectedDepartment: StateFlow<String?> =
        savedStateHandle.getStateFlow<String?>(KEY_SELECTED_DEPARTMENT, null)

    val courseQuery: StateFlow<String> =
        savedStateHandle.getStateFlow(KEY_COURSE_QUERY, "")

    val joinedOnly: StateFlow<Boolean> =
        savedStateHandle.getStateFlow(KEY_JOINED_ONLY, false)

    val selectedTab: StateFlow<StudyGroupViewFilter> =
        savedStateHandle.getStateFlow(KEY_VIEW_FILTER, StudyGroupViewFilter.EXPLORE.name)
            .map { raw ->
                runCatching { StudyGroupViewFilter.valueOf(raw) }
                    .getOrDefault(StudyGroupViewFilter.EXPLORE)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyGroupViewFilter.EXPLORE)

    val currentUser: StateFlow<User?> = appRepository.observeCurrentUser()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val allCachedGroups: StateFlow<List<StudyGroup>> = studyGroupRepository
        .observeStudyGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val studyGroups: StateFlow<List<StudyGroup>> = combine(
        selectedDepartment,
        courseQuery,
        selectedTab,
        currentUser
    ) { department, query, tab, user ->
        StudyGroupQueryState(department, query, tab, user?.id.orEmpty())
    }.flatMapLatest { q ->
        studyGroupRepository.observeStudyGroups(
            department = q.department,
            courseQuery = q.query,
            viewFilter = q.tab,
            currentUserId = q.currentUserId
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val availableDepartments: StateFlow<List<String>> = combine(
        allCachedGroups,
        currentUser
    ) { groups, user ->
        mergeAvailableDepartments(
            groups = groups,
            userDepartment = user?.department
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        collegesDepartments.values.flatten().distinct().sorted()
    )

    val hasActiveFilters: StateFlow<Boolean> = combine(
        selectedDepartment,
        courseQuery,
        selectedTab
    ) { department, query, tab ->
        department != null || query.isNotBlank() || tab != StudyGroupViewFilter.EXPLORE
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
            studyGroupRepository.refreshPendingInvites()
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
                studyGroupRepository.refreshPendingInvites()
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

    fun selectTab(tab: StudyGroupViewFilter) {
        savedStateHandle[KEY_VIEW_FILTER] = tab.name
        savedStateHandle[KEY_JOINED_ONLY] = tab == StudyGroupViewFilter.JOINED
    }

    fun toggleJoinedOnly() {
        val next = if (selectedTab.value == StudyGroupViewFilter.JOINED) {
            StudyGroupViewFilter.EXPLORE
        } else {
            StudyGroupViewFilter.JOINED
        }
        selectTab(next)
    }

    fun clearFilters() {
        savedStateHandle[KEY_SELECTED_DEPARTMENT] = null
        savedStateHandle[KEY_COURSE_QUERY] = ""
        savedStateHandle[KEY_JOINED_ONLY] = false
        savedStateHandle[KEY_VIEW_FILTER] = StudyGroupViewFilter.EXPLORE.name
    }

    fun openManageSheet(group: StudyGroup) {
        _managedGroup.value = group
        _manageError.value = null
        loadMembers(group.id)
    }

    fun closeManageSheet() {
        _managedGroup.value = null
        _groupMembers.value = emptyList()
        _manageError.value = null
    }

    private fun loadMembers(groupId: String) {
        viewModelScope.launch {
            _isLoadingMembers.value = true
            _manageError.value = null
            val result = studyGroupRepository.getStudyGroupMembers(groupId)
            result.onSuccess { members ->
                _groupMembers.value = members
            }.onFailure { error ->
                _manageError.value = error.message ?: "Could not load group members"
            }
            _isLoadingMembers.value = false
        }
    }

    fun updateStudyGroupDetails(
        group: StudyGroup,
        formState: StudyGroupFormState,
        isInviteOnly: Boolean,
        onSuccess: () -> Unit = {}
    ): StudyGroupFormErrors? {
        val validation = validateStudyGroupForm(formState)
        if (validation.validInput == null) {
            return validation.errors
        }
        val valid = validation.validInput
        if (valid.maxMembers < group.memberCount) {
            return validation.errors.copy(
                maxMembersError = "Limit cannot be lower than current member count (${group.memberCount})"
            )
        }
        viewModelScope.launch {
            _isSavingGroup.value = true
            _manageError.value = null
            val updatedDraft = group.copy(
                title = valid.title,
                courseCode = valid.courseCode,
                department = valid.department,
                description = valid.description,
                meetingTime = valid.meetingTime,
                location = valid.location,
                maxMembers = valid.maxMembers,
                isInviteOnly = isInviteOnly
            )
            val result = studyGroupRepository.updateStudyGroup(updatedDraft)
            result.onSuccess { updated ->
                _managedGroup.value = updated
                _membershipFeedback.value = StudyGroupFeedback(message = "Study group updated")
                onSuccess()
            }.onFailure { error ->
                _manageError.value = error.message ?: "Failed to update study group"
            }
            _isSavingGroup.value = false
        }
        return null
    }

    fun removeMember(groupId: String, member: StudyGroupMember) {
        if (member.userId in _pendingMemberIds.value) return
        viewModelScope.launch {
            _pendingMemberIds.update { it + member.userId }
            try {
                val result = studyGroupRepository.removeStudyGroupMember(groupId, member.userId)
                result.onSuccess {
                    _groupMembers.update { list -> list.filterNot { it.userId == member.userId } }
                    _managedGroup.update { current ->
                        current?.takeIf { it.id == groupId }?.copy(
                            memberCount = (current.memberCount - 1).coerceAtLeast(1)
                        ) ?: current
                    }
                    _membershipFeedback.value = StudyGroupFeedback(message = "Removed ${member.name} from group")
                }.onFailure { error ->
                    _manageError.value = error.message ?: "Could not remove member"
                }
            } finally {
                _pendingMemberIds.update { it - member.userId }
            }
        }
    }

    fun transferOwnership(groupId: String, newOwner: StudyGroupMember) {
        if (newOwner.userId in _pendingMemberIds.value) return
        viewModelScope.launch {
            _pendingMemberIds.update { it + newOwner.userId }
            try {
                val result = studyGroupRepository.transferStudyGroupOwnership(groupId, newOwner.userId)
                result.onSuccess { updated ->
                    _managedGroup.value = updated
                    _groupMembers.update { list ->
                        list.map { it.copy(isOwner = it.userId == newOwner.userId) }
                            .sortedByDescending { it.isOwner }
                    }
                    _membershipFeedback.value = StudyGroupFeedback(
                        message = "Transferred ownership to ${newOwner.name}"
                    )
                }.onFailure { error ->
                    _manageError.value = error.message ?: "Could not transfer ownership"
                }
            } finally {
                _pendingMemberIds.update { it - newOwner.userId }
            }
        }
    }

    fun deleteGroup(groupId: String) {
        if (_isSavingGroup.value) return
        viewModelScope.launch {
            _isSavingGroup.value = true
            val result = studyGroupRepository.deleteStudyGroup(groupId)
            result.onSuccess {
                closeManageSheet()
                _membershipFeedback.value = StudyGroupFeedback(message = "Study group deleted")
            }.onFailure { error ->
                _manageError.value = error.message ?: "Could not delete study group"
            }
            _isSavingGroup.value = false
        }
    }

    fun clearManageError() {
        _manageError.value = null
    }

    fun openInviteSheet(group: StudyGroup) {
        _inviteTargetGroup.value = group
        _inviteSearchQuery.value = ""
        _inviteError.value = null
        searchInviteCandidates(group.id, "")
    }

    fun closeInviteSheet() {
        inviteSearchJob?.cancel()
        _inviteTargetGroup.value = null
        _inviteSearchQuery.value = ""
        _inviteCandidates.value = emptyList()
        _inviteError.value = null
    }

    fun updateInviteSearchQuery(query: String) {
        _inviteSearchQuery.value = query
        val groupId = _inviteTargetGroup.value?.id ?: return
        inviteSearchJob?.cancel()
        inviteSearchJob = viewModelScope.launch {
            delay(250)
            searchInviteCandidates(groupId, query)
        }
    }

    private fun searchInviteCandidates(groupId: String, query: String) {
        viewModelScope.launch {
            _isSearchingInvites.value = true
            _inviteError.value = null
            val result = studyGroupRepository.searchStudentsForInvite(groupId, query)
            result.onSuccess { list ->
                _inviteCandidates.value = list
            }.onFailure { error ->
                _inviteError.value = error.message ?: "Could not search students"
            }
            _isSearchingInvites.value = false
        }
    }

    fun sendInvite(candidate: StudyGroupInviteCandidate) {
        val group = _inviteTargetGroup.value ?: return
        if (candidate.userId in _sendingInviteUserIds.value || candidate.isAlreadyMember || candidate.hasPendingInvite) {
            return
        }
        viewModelScope.launch {
            _sendingInviteUserIds.update { it + candidate.userId }
            _inviteError.value = null
            try {
                val result = studyGroupRepository.sendStudyGroupInvite(group.id, candidate.userId)
                result.onSuccess {
                    _inviteCandidates.update { list ->
                        list.map {
                            if (it.userId == candidate.userId) it.copy(hasPendingInvite = true) else it
                        }
                    }
                    _membershipFeedback.value = StudyGroupFeedback(
                        message = "Invited ${candidate.name} to ${group.courseCode}"
                    )
                }.onFailure { error ->
                    _inviteError.value = error.message ?: "Failed to send invite"
                }
            } finally {
                _sendingInviteUserIds.update { it - candidate.userId }
            }
        }
    }

    fun respondToInvite(invite: StudyGroupInvite, accept: Boolean) {
        if (invite.id in _pendingInviteIds.value) return
        viewModelScope.launch {
            _pendingInviteIds.update { it + invite.id }
            try {
                val result = studyGroupRepository.respondStudyGroupInvite(invite.id, accept)
                result.onSuccess {
                    _membershipFeedback.value = StudyGroupFeedback(
                        message = if (accept) {
                            "Joined ${invite.courseCode} • ${invite.groupTitle}"
                        } else {
                            "Declined invite to ${invite.groupTitle}"
                        }
                    )
                }.onFailure { error ->
                    _membershipFeedback.value = StudyGroupFeedback(
                        message = error.message ?: "Could not respond to invite",
                        isError = true
                    )
                }
            } finally {
                _pendingInviteIds.update { it - invite.id }
            }
        }
    }

    fun clearInviteError() {
        _inviteError.value = null
    }

    fun toggleMembership(group: StudyGroup) {
        if (group.id in _pendingGroupIds.value) return
        val joining = !group.isJoined
        if (joining && isStudyGroupFull(group)) {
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
                result.onSuccess {
                    _membershipFeedback.value = StudyGroupFeedback(
                        message = formatStudyGroupMembershipMessage(
                            courseCode = courseCode,
                            title = title,
                            joined = join
                        )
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
    private data class StudyGroupQueryState(
        val department: String?,
        val query: String,
        val tab: StudyGroupViewFilter,
        val currentUserId: String
    )
}

internal fun isStudyGroupFull(group: StudyGroup): Boolean =
    !group.isJoined && group.memberCount >= group.maxMembers

internal fun formatStudyGroupMembershipMessage(
    courseCode: String,
    title: String,
    joined: Boolean
): String {
    val label = if (courseCode.isNotBlank()) "$courseCode • $title" else title
    return if (joined) "Joined $label" else "Left $label"
}

internal fun mergeAvailableDepartments(
    groups: List<StudyGroup>,
    userDepartment: String?,
    staticDepartments: List<String> = collegesDepartments.values.flatten()
): List<String> {
    val dynamicDepartments = groups.mapNotNull { it.department.trim().takeIf(String::isNotBlank) }
    val normalizedUserDepartment = userDepartment?.trim()?.takeIf(String::isNotBlank)
    return (listOfNotNull(normalizedUserDepartment) + dynamicDepartments + staticDepartments)
        .distinct()
        .sorted()
}
