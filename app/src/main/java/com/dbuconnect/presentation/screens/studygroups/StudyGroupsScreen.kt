package com.dbuconnect.presentation.screens.studygroups

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.models.StudyGroupInvite
import com.dbuconnect.data.repository.StudyGroupViewFilter
import com.dbuconnect.presentation.common.UiState
import com.dbuconnect.presentation.components.DBUChip
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.DbuCardDefaults
import com.dbuconnect.presentation.components.EmptyStateView
import com.dbuconnect.presentation.components.StudyGroupCardSkeleton
import com.dbuconnect.presentation.components.rememberShimmerBrush
import com.dbuconnect.presentation.screens.events.ListEndClearanceForFab
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.BorderFocused
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenContainer
import com.dbuconnect.presentation.theme.PrimaryGreenDark
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.StatusError
import com.dbuconnect.presentation.theme.SurfaceMuted
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.TextTertiary
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.StudyGroupFeedback
import com.dbuconnect.presentation.viewmodels.StudyGroupsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyGroupsScreen(
    onBack: (() -> Unit)? = null,
    onNavigateToEditProfile: () -> Unit = {},
    onNavigateToCreateStudyGroup: (() -> Unit)? = null,
    onOpenStudyGroupChat: (String) -> Unit = {},
    createdGroupMessage: String? = null,
    onClearCreatedGroupMessage: () -> Unit = {},
    viewModel: StudyGroupsViewModel = hiltViewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = PrimaryGreenContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Groups,
                                    contentDescription = null,
                                    tint = PrimaryGreen,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Study Groups",
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 22.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPrimary),
                modifier = Modifier.shadow(elevation = 2.dp, spotColor = Color.Black.copy(alpha = 0.05f))
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (onNavigateToCreateStudyGroup != null) {
                FloatingActionButton(
                    onClick = onNavigateToCreateStudyGroup,
                    containerColor = PrimaryGreen,
                    contentColor = Color.White,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Create Study Group")
                }
            }
        },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        StudyGroupsContent(
            viewModel = viewModel,
            snackbarHostState = snackbarHostState,
            onNavigateToEditProfile = onNavigateToEditProfile,
            onOpenStudyGroupChat = onOpenStudyGroupChat,
            createdGroupMessage = createdGroupMessage,
            onClearCreatedGroupMessage = onClearCreatedGroupMessage,
            modifier = Modifier.padding(paddingValues)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyGroupsContent(
    modifier: Modifier = Modifier,
    viewModel: StudyGroupsViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onNavigateToEditProfile: () -> Unit = {},
    onOpenStudyGroupChat: (String) -> Unit = {},
    createdGroupMessage: String? = null,
    onClearCreatedGroupMessage: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val studyGroups by viewModel.studyGroups.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val refreshError by viewModel.refreshError.collectAsState()
    val membershipFeedback by viewModel.membershipFeedback.collectAsState()
    val pendingGroupIds by viewModel.pendingGroupIds.collectAsState()
    val selectedDepartment by viewModel.selectedDepartment.collectAsState()
    val courseQuery by viewModel.courseQuery.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val availableDepartments by viewModel.availableDepartments.collectAsState()
    val hasActiveFilters by viewModel.hasActiveFilters.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val managedGroup by viewModel.managedGroup.collectAsState()
    val groupMembers by viewModel.groupMembers.collectAsState()
    val isLoadingMembers by viewModel.isLoadingMembers.collectAsState()
    val isSavingGroup by viewModel.isSavingGroup.collectAsState()
    val pendingMemberIds by viewModel.pendingMemberIds.collectAsState()
    val manageError by viewModel.manageError.collectAsState()
    val pendingInvites by viewModel.pendingInvites.collectAsState()
    val pendingInviteIds by viewModel.pendingInviteIds.collectAsState()
    val inviteTargetGroup by viewModel.inviteTargetGroup.collectAsState()
    val inviteSearchQuery by viewModel.inviteSearchQuery.collectAsState()
    val inviteCandidates by viewModel.inviteCandidates.collectAsState()
    val isSearchingInvites by viewModel.isSearchingInvites.collectAsState()
    val sendingInviteUserIds by viewModel.sendingInviteUserIds.collectAsState()
    val inviteError by viewModel.inviteError.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    var showDepartmentSheet by remember { mutableStateOf(false) }

    LaunchedEffect(refreshError) {
        refreshError?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearRefreshError()
        }
    }

    LaunchedEffect(createdGroupMessage) {
        val message = createdGroupMessage ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        } finally {
            onClearCreatedGroupMessage()
        }
    }

    StudyGroupFeedbackSnackbarEffect(
        feedback = membershipFeedback,
        snackbarHostState = snackbarHostState,
        onClear = { viewModel.clearFeedback() },
        onRetry = { groupId, join -> viewModel.retryMembership(groupId, join) }
    )

    val userDepartment = currentUser?.department?.trim()?.takeIf { it.isNotBlank() }
    val loadingShimmerBrush = if (uiState is UiState.Loading) rememberShimmerBrush() else null

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { viewModel.refreshStudyGroups() },
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 16.dp,
                bottom = ListEndClearanceForFab,
                start = 20.dp,
                end = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "study_group_view_tabs") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    StudyGroupViewFilter.entries.forEachIndexed { index, tab ->
                        val isSelected = selectedTab == tab
                        SegmentedButton(
                            selected = isSelected,
                            onClick = { viewModel.selectTab(tab) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = StudyGroupViewFilter.entries.size
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = PrimaryGreen,
                                activeContentColor = Color.White,
                                activeBorderColor = PrimaryGreen,
                                inactiveContainerColor = BackgroundWhite,
                                inactiveContentColor = TextSecondary,
                                inactiveBorderColor = BorderDefault
                            )
                        ) {
                            Text(
                                text = tab.label,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                color = LocalContentColor.current
                            )
                        }
                    }
                }
            }

            if (pendingInvites.isNotEmpty()) {
                item(key = "pending_invites_section") {
                    PendingInvitesSection(
                        invites = pendingInvites,
                        pendingInviteIds = pendingInviteIds,
                        onAccept = { viewModel.respondToInvite(it, accept = true) },
                        onDecline = { viewModel.respondToInvite(it, accept = false) }
                    )
                }
            }

            item(key = "course_search_bar") {
                StudyGroupSearchBar(
                    query = courseQuery,
                    onQueryChange = { viewModel.updateCourseQuery(it) }
                )
            }

            item(key = "study_group_filter_chips") {
                val isMyDeptSelected = userDepartment != null &&
                    selectedDepartment.equals(userDepartment, ignoreCase = true)
                val customDepartmentSelected = selectedDepartment != null && !isMyDeptSelected
                val departmentChipLabel = if (customDepartmentSelected) {
                    selectedDepartment.orEmpty()
                } else {
                    "Department"
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 20.dp)
                ) {
                    item(key = "chip_all") {
                        DBUChip(
                            label = "All",
                            selected = !hasActiveFilters,
                            onClick = { viewModel.clearFilters() }
                        )
                    }

                    item(key = "chip_my_department") {
                        DBUChip(
                            label = "My Department",
                            selected = isMyDeptSelected,
                            onClick = {
                                if (userDepartment != null) {
                                    viewModel.selectDepartment(userDepartment)
                                } else {
                                    coroutineScope.launch {
                                        val result = snackbarHostState.showSnackbar(
                                            message = "Add your department in Profile to filter by your major.",
                                            actionLabel = "Set Dept",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            onNavigateToEditProfile()
                                        }
                                    }
                                }
                            }
                        )
                    }

                    item(key = "chip_department_picker") {
                        DepartmentPickerChip(
                            label = departmentChipLabel,
                            selected = customDepartmentSelected,
                            onClick = { showDepartmentSheet = true }
                        )
                    }
                }
            }

            when (uiState) {
                is UiState.Loading -> {
                    items(count = 3, key = { "study_group_skeleton_$it" }) {
                        if (loadingShimmerBrush != null) {
                            StudyGroupCardSkeleton(brush = loadingShimmerBrush)
                        } else {
                            StudyGroupCardSkeleton()
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "study_groups_error_state") {
                        EmptyStateView(
                            icon = Icons.Outlined.CloudOff,
                            title = "Could not load study groups",
                            description = "Check your connection and try again.",
                            primaryActionText = "Retry",
                            onPrimaryAction = { viewModel.loadStudyGroups() },
                            compact = true
                        )
                    }
                }

                else -> {
                    if (studyGroups.isEmpty()) {
                        item(key = "study_groups_empty_state") {
                            if (hasActiveFilters) {
                                val (icon, title, description) = when {
                                    selectedTab == StudyGroupViewFilter.OWNED && selectedDepartment == null && courseQuery.isBlank() -> Triple(
                                        Icons.Outlined.Group,
                                        "No owned study groups yet",
                                        "Tap the + button to create your own study group and manage members."
                                    )
                                    selectedTab == StudyGroupViewFilter.JOINED && selectedDepartment == null && courseQuery.isBlank() -> Triple(
                                        Icons.Outlined.Group,
                                        "No joined study groups",
                                        "Join a study group to collaborate with classmates and track upcoming sessions."
                                    )
                                    courseQuery.isNotBlank() -> Triple(
                                        Icons.Outlined.FilterAltOff,
                                        "No matching study groups",
                                        "No study groups matched \"${courseQuery.trim()}\". Try another course code or clear filters."
                                    )
                                    selectedDepartment != null -> Triple(
                                        Icons.Outlined.FilterAltOff,
                                        "No matching study groups",
                                        "No active study groups found for $selectedDepartment right now."
                                    )
                                    else -> Triple(
                                        Icons.Outlined.FilterAltOff,
                                        "No matching study groups",
                                        "No study groups matched your active filters."
                                    )
                                }
                                EmptyStateView(
                                    icon = icon,
                                    title = title,
                                    description = description,
                                    primaryActionText = "Clear Filters",
                                    onPrimaryAction = { viewModel.clearFilters() },
                                    compact = true
                                )
                            } else {
                                EmptyStateView(
                                    icon = Icons.Outlined.Groups,
                                    title = "No study groups yet",
                                    description = "Pull to refresh or check back soon for new campus study groups.",
                                    primaryActionText = "Refresh",
                                    onPrimaryAction = { viewModel.refreshStudyGroups() },
                                    compact = true
                                )
                            }
                        }
                    } else {
                        val currentUserId = currentUser?.id.orEmpty()
                        items(studyGroups, key = { it.id }) { group ->
                            StudyGroupCard(
                                group = group,
                                isOwner = currentUserId.isNotBlank() && group.creatorId == currentUserId,
                                isPending = group.id in pendingGroupIds,
                                onCardClick = { viewModel.openManageSheet(group) },
                                onToggleMembership = { viewModel.toggleMembership(group) }
                            )
                        }
                    }
                }
            }
        }
    }

    managedGroup?.let { group ->
        ManageStudyGroupSheet(
            group = group,
            currentUserId = currentUser?.id.orEmpty(),
            members = groupMembers,
            isLoadingMembers = isLoadingMembers,
            isSaving = isSavingGroup,
            pendingMemberIds = pendingMemberIds,
            errorMessage = manageError,
            onDismiss = { viewModel.closeManageSheet() },
            onClearError = { viewModel.clearManageError() },
            onSaveDetails = { formState, isInviteOnly, onSuccess ->
                viewModel.updateStudyGroupDetails(group, formState, isInviteOnly, onSuccess)
            },
            onRemoveMember = { member -> viewModel.removeMember(group.id, member) },
            onTransferOwnership = { member -> viewModel.transferOwnership(group.id, member) },
            onDeleteGroup = { viewModel.deleteGroup(group.id) },
            onToggleMembership = { viewModel.toggleMembership(group) },
            onInviteClick = { viewModel.openInviteSheet(group) },
            onOpenDiscussion = { onOpenStudyGroupChat(group.id) }
        )
    }

    inviteTargetGroup?.let { group ->
        InviteMembersSheet(
            group = group,
            searchQuery = inviteSearchQuery,
            candidates = inviteCandidates,
            isLoading = isSearchingInvites,
            sendingInviteUserIds = sendingInviteUserIds,
            errorMessage = inviteError,
            onSearchQueryChange = { viewModel.updateInviteSearchQuery(it) },
            onInviteClick = { candidate -> viewModel.sendInvite(candidate) },
            onClearError = { viewModel.clearInviteError() },
            onDismiss = { viewModel.closeInviteSheet() }
        )
    }

    if (showDepartmentSheet) {
        DepartmentPickerBottomSheet(
            departments = availableDepartments,
            selectedDepartment = selectedDepartment,
            userDepartment = userDepartment,
            onSelectDepartment = { department ->
                viewModel.selectDepartment(department)
                showDepartmentSheet = false
            },
            onDismiss = { showDepartmentSheet = false }
        )
    }
}

@Composable
private fun PendingInvitesSection(
    invites: List<StudyGroupInvite>,
    pendingInviteIds: Set<String>,
    onAccept: (StudyGroupInvite) -> Unit,
    onDecline: (StudyGroupInvite) -> Unit
) {
    val accentGreen = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.MailOutline,
                contentDescription = null,
                tint = accentGreen,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Pending Invites (${invites.size})",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        invites.forEach { invite ->
            val isPending = invite.id in pendingInviteIds
            DbuCard(
                contentPadding = PaddingValues(14.dp),
                containerColor = PrimaryGreenContainer.copy(alpha = if (isAppInDarkTheme) 0.16f else 0.35f),
                border = BorderStroke(1.dp, accentGreen.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = PrimaryGreenContainer
                    ) {
                        Text(
                            text = invite.courseCode,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryGreenDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = if (invite.inviterUsername.isNotBlank()) {
                            "from @${invite.inviterUsername}"
                        } else {
                            "from ${invite.inviterName}"
                        },
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = invite.groupTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (invite.department.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = invite.department,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onAccept(invite) },
                        enabled = !isPending,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryGreen,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        if (isPending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Text("Accept", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LocalContentColor.current)
                        }
                    }

                    OutlinedButton(
                        onClick = { onDecline(invite) },
                        enabled = !isPending,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderDefault),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Decline", fontSize = 13.sp, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyGroupSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text(
                text = "Search course code, title, or topic (e.g. CS204)",
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 14.sp
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search study groups",
                tint = TextSecondary
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear search",
                        tint = TextSecondary
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BorderFocused,
            unfocusedBorderColor = BorderDefault,
            focusedContainerColor = BackgroundWhite,
            unfocusedContainerColor = BackgroundWhite,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            cursorColor = PrimaryGreen
        )
    )
}

@Composable
private fun DepartmentPickerChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) PrimaryGreen else Color.Transparent,
        border = BorderStroke(1.dp, if (selected) PrimaryGreen else BorderDefault)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) Color.White else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Choose department",
                tint = if (selected) Color.White else TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DepartmentPickerBottomSheet(
    departments: List<String>,
    selectedDepartment: String?,
    userDepartment: String?,
    onSelectDepartment: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BackgroundWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Filter by Department",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                if (selectedDepartment != null) {
                    TextButton(onClick = { onSelectDepartment(null) }) {
                        Text(
                            text = "Clear",
                            color = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderDefault.copy(alpha = 0.6f))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                item(key = "dept_all") {
                    DepartmentOptionRow(
                        label = "All Departments",
                        badge = null,
                        selected = selectedDepartment == null,
                        onClick = { onSelectDepartment(null) }
                    )
                }

                items(departments, key = { "dept_$it" }) { department ->
                    val isSelected = selectedDepartment.equals(department, ignoreCase = true)
                    val isUserDept = userDepartment != null && userDepartment.equals(department, ignoreCase = true)
                    DepartmentOptionRow(
                        label = department,
                        badge = if (isUserDept) "Yours" else null,
                        selected = isSelected,
                        onClick = { onSelectDepartment(department) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DepartmentOptionRow(
    label: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) {
                    if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
                } else {
                    TextPrimary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = PrimaryGreenContainer
                ) {
                    Text(
                        text = badge,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrimaryGreenDark,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Selected",
                tint = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun StudyGroupCard(
    group: StudyGroup,
    isPending: Boolean,
    onToggleMembership: () -> Unit,
    modifier: Modifier = Modifier,
    isOwner: Boolean = false,
    onCardClick: () -> Unit = {}
) {
    val isFull = !group.isJoined && group.memberCount >= group.maxMembers

    DbuCard(
        onClick = onCardClick,
        modifier = modifier,
        containerColor = DbuCardDefaults.containerColor(isMuted = false),
        elevation = if (isFull) DbuCardDefaults.MutedElevation else DbuCardDefaults.Elevation,
        border = DbuCardDefaults.border(isMuted = isFull)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PrimaryGreenContainer
                ) {
                    Text(
                        text = group.courseCode,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryGreenDark,
                        maxLines = 1
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SurfaceMuted
                ) {
                    Text(
                        text = group.department,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isOwner || group.isJoined || isFull) {
                Spacer(modifier = Modifier.width(8.dp))
                StudyGroupStatusBadge(
                    isOwner = isOwner,
                    isJoined = group.isJoined,
                    isFull = isFull
                )
            }
        }

        if (group.isInviteOnly) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Invite-only",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = group.title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 24.sp
        )

        if (group.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = group.description,
                fontSize = 14.sp,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 20.sp
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StudyGroupMetaRow(
                icon = Icons.Outlined.Schedule,
                text = group.meetingTime
            )
            StudyGroupMetaRow(
                icon = Icons.Outlined.LocationOn,
                text = group.location
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = BorderDefault.copy(alpha = 0.5f))
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudyGroupMemberCountPill(
                memberCount = group.memberCount,
                maxMembers = group.maxMembers,
                isFull = isFull,
                modifier = Modifier.weight(1f)
            )

            if (isOwner) {
                OutlinedButton(
                    onClick = onCardClick,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Manage",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                StudyGroupMembershipButton(
                    isJoined = group.isJoined,
                    isFull = isFull,
                    isPending = isPending,
                    onClick = onToggleMembership
                )
            }
        }
    }
}

@Composable
private fun StudyGroupStatusBadge(
    isJoined: Boolean,
    isFull: Boolean,
    isOwner: Boolean = false
) {
    val fullTextColor = if (isAppInDarkTheme) Color(0xFFFCA5A5) else StatusError
    val containerColor = when {
        isOwner -> PrimaryGreenDark
        isJoined -> PrimaryGreen
        isFull -> StatusError.copy(alpha = if (isAppInDarkTheme) 0.22f else 0.14f)
        else -> SurfaceMuted
    }
    val textColor = when {
        isOwner || isJoined -> Color.White
        isFull -> fullTextColor
        else -> TextSecondary
    }
    val label = when {
        isOwner -> "Owner"
        isJoined -> "Joined"
        isFull -> "Full"
        else -> ""
    }
    if (label.isEmpty()) return

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@Composable
private fun StudyGroupMetaRow(
    icon: ImageVector,
    text: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PrimaryGreen,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StudyGroupMemberCountPill(
    memberCount: Int,
    maxMembers: Int,
    isFull: Boolean,
    modifier: Modifier = Modifier
) {
    val pillBackground = when {
        isFull -> StatusError.copy(alpha = if (isAppInDarkTheme) 0.18f else 0.1f)
        isAppInDarkTheme -> PrimaryGreen.copy(alpha = 0.24f)
        else -> PrimaryGreenContainer.copy(alpha = 0.7f)
    }
    val pillForeground = when {
        isFull -> if (isAppInDarkTheme) Color(0xFFFCA5A5) else StatusError
        isAppInDarkTheme -> PrimaryGreenLight
        else -> PrimaryGreenDark
    }
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = pillBackground
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Group,
                    contentDescription = "Members",
                    tint = pillForeground,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "$memberCount/$maxMembers members",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = pillForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StudyGroupMembershipButton(
    isJoined: Boolean,
    isFull: Boolean,
    isPending: Boolean,
    onClick: () -> Unit
) {
    when {
        isJoined -> {
            val leaveContentColor = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreenDark
            val leaveContainerColor = if (isAppInDarkTheme) {
                PrimaryGreen.copy(alpha = 0.18f)
            } else {
                PrimaryGreenContainer.copy(alpha = 0.65f)
            }
            OutlinedButton(
                onClick = { if (!isPending) onClick() },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = leaveContainerColor,
                    contentColor = leaveContentColor
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Text(
                    text = "Leave",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                if (isPending) {
                    Spacer(modifier = Modifier.width(8.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = leaveContentColor
                    )
                }
            }
        }

        isFull -> {
            Button(
                onClick = {},
                enabled = false,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    disabledContainerColor = SurfaceMuted,
                    disabledContentColor = TextSecondary
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Text(
                    text = "Full",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }

        else -> {
            Button(
                onClick = { if (!isPending) onClick() },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Text(
                    text = "Join",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = LocalContentColor.current
                )
                if (isPending) {
                    Spacer(modifier = Modifier.width(8.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
internal fun StudyGroupFeedbackSnackbarEffect(
    feedback: StudyGroupFeedback?,
    snackbarHostState: SnackbarHostState,
    onClear: () -> Unit,
    onRetry: (String, Boolean) -> Unit
) {
    LaunchedEffect(feedback) {
        val current = feedback ?: return@LaunchedEffect
        try {
            val result = snackbarHostState.showSnackbar(
                message = current.message,
                actionLabel = if (
                    current.isError &&
                    current.retryGroupId != null &&
                    current.retryJoin != null
                ) {
                    "Retry"
                } else {
                    null
                },
                duration = SnackbarDuration.Short
            )
            if (
                result == SnackbarResult.ActionPerformed &&
                current.retryGroupId != null &&
                current.retryJoin != null
            ) {
                onRetry(current.retryGroupId, current.retryJoin)
            }
        } finally {
            onClear()
        }
    }
}

private val previewSampleGroups = listOf(
    StudyGroup(
        id = "sg-preview-1",
        title = "Data Structures & Algorithms Prep",
        courseCode = "CS204",
        department = "Computer Science",
        description = "Weekly problem solving on trees, graphs, and dynamic programming before midterm exams.",
        meetingTime = "Tue & Thu â€¢ 4:30 PM",
        location = "Main Library, 2nd Floor Room 4",
        creatorId = "user-1",
        memberCount = 5,
        maxMembers = 8,
        isJoined = false
    ),
    StudyGroup(
        id = "sg-preview-2",
        title = "Android Jetpack Compose Studio",
        courseCode = "SE312",
        department = "Software Engineering",
        description = "Hands-on lab review for Hilt, Room persistence, and Material 3 layouts.",
        meetingTime = "Wed â€¢ 3:00 PM",
        location = "Engineering Block B, Lab 2",
        creatorId = "user-2",
        memberCount = 4,
        maxMembers = 6,
        isJoined = true
    ),
    StudyGroup(
        id = "sg-preview-3",
        title = "Circuit Analysis Exam Sprint",
        courseCode = "ECE201",
        department = "Electrical Engineering",
        description = "Intensive practice on AC circuits and Thevenin equivalents.",
        meetingTime = "Sat â€¢ 10:00 AM",
        location = "Central Hall Study Lounge",
        creatorId = "user-3",
        memberCount = 6,
        maxMembers = 6,
        isJoined = false
    )
)

@Preview(name = "Study Group Cards Light", showBackground = true)
@Composable
private fun StudyGroupCardsLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        Surface(color = BackgroundPrimary) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                previewSampleGroups.forEach { group ->
                    StudyGroupCard(
                        group = group,
                        isPending = false,
                        onToggleMembership = {}
                    )
                }
            }
        }
    }
}

@Preview(
    name = "Study Group Cards Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun StudyGroupCardsDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        Surface(color = BackgroundPrimary) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                previewSampleGroups.forEach { group ->
                    StudyGroupCard(
                        group = group,
                        isPending = false,
                        onToggleMembership = {}
                    )
                }
            }
        }
    }
}
