package com.dbuconnect.presentation.screens.studygroups

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dbuconnect.data.api.getValidPhotoUrl
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.models.StudyGroupMember
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.PrimaryButton
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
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
import com.dbuconnect.presentation.viewmodels.StudyGroupFormErrors
import com.dbuconnect.presentation.viewmodels.StudyGroupFormState

private enum class ManageSheetSection(val label: String) {
    MEMBERS("Members"),
    EDIT("Edit Group")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageStudyGroupSheet(
    group: StudyGroup,
    currentUserId: String,
    members: List<StudyGroupMember>,
    isLoadingMembers: Boolean,
    isSaving: Boolean,
    pendingMemberIds: Set<String>,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onClearError: () -> Unit,
    onSaveDetails: (StudyGroupFormState, Boolean, () -> Unit) -> StudyGroupFormErrors?,
    onRemoveMember: (StudyGroupMember) -> Unit,
    onTransferOwnership: (StudyGroupMember) -> Unit,
    onDeleteGroup: () -> Unit,
    onToggleMembership: () -> Unit,
    onInviteClick: (() -> Unit)? = null,
    onOpenDiscussion: (() -> Unit)? = null
) {
    val isOwner = currentUserId.isNotBlank() && group.creatorId == currentUserId
    val isDark = isAppInDarkTheme
    val accentGreen = if (isDark) PrimaryGreenLight else PrimaryGreen
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedSection by remember(group.id) { mutableStateOf(ManageSheetSection.MEMBERS) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // Editable state for owner
    var title by remember(group) { mutableStateOf(group.title) }
    var courseCode by remember(group) { mutableStateOf(group.courseCode) }
    var department by remember(group) { mutableStateOf(group.department) }
    var description by remember(group) { mutableStateOf(group.description) }
    var meetingTime by remember(group) { mutableStateOf(group.meetingTime) }
    var location by remember(group) { mutableStateOf(group.location) }
    var maxMembersText by remember(group) { mutableStateOf(group.maxMembers.toString()) }
    var isInviteOnly by remember(group) { mutableStateOf(group.isInviteOnly) }
    var formErrors by remember(group.id) { mutableStateOf(StudyGroupFormErrors()) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            icon = {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = StatusError)
            },
            title = { Text("Delete Study Group?", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = {
                Text(
                    text = "\"${group.title}\" and its memberships will be permanently removed.",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteGroup()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) {
                    Text("Delete", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = BackgroundWhite,
            shape = RoundedCornerShape(16.dp)
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BackgroundWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isDark) PrimaryGreen.copy(alpha = 0.22f) else PrimaryGreenContainer
                        ) {
                            Text(
                                text = group.courseCode,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) PrimaryGreenLight else PrimaryGreenDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (isOwner) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PrimaryGreen
                            ) {
                                Text(
                                    text = "Owner",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (group.isInviteOnly) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SurfaceMuted
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "Invite-only",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = group.title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "${group.department} • ${group.memberCount}/${group.maxMembers} members",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusError.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = errorMessage,
                            fontSize = 12.sp,
                            color = StatusError,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearError) {
                            Text("OK", color = StatusError, fontSize = 12.sp)
                        }
                    }
                }
            }

            if (isOwner) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ManageSheetSection.entries.forEachIndexed { index, section ->
                        SegmentedButton(
                            selected = selectedSection == section,
                            onClick = { selectedSection = section },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ManageSheetSection.entries.size
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = PrimaryGreen,
                                activeContentColor = Color.White,
                                inactiveContainerColor = BackgroundWhite,
                                inactiveContentColor = TextSecondary
                            )
                        ) {
                            Text(
                                section.label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LocalContentColor.current
                            )
                        }
                    }
                }
            }

            if (!isOwner || selectedSection == ManageSheetSection.MEMBERS) {
                // Schedule & Description Summary
                if ((isOwner || group.isJoined) && onOpenDiscussion != null) {
                    Button(
                        onClick = {
                            onDismiss()
                            onOpenDiscussion()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Forum,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Open Group Discussion",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = LocalContentColor.current
                        )
                    }
                }

                DbuCard(contentPadding = PaddingValues(14.dp)) {
                    if (group.description.isNotBlank()) {
                        Text(
                            text = group.description,
                            fontSize = 13.sp,
                            color = TextPrimary,
                            lineHeight = 19.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Schedule, null, tint = accentGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(group.meetingTime, fontSize = 13.sp, color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.LocationOn, null, tint = accentGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(group.location, fontSize = 13.sp, color = TextSecondary)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Members (${if (members.isNotEmpty()) members.size else group.memberCount})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary
                    )
                    if ((isOwner || group.isJoined) && onInviteClick != null) {
                        TextButton(
                            onClick = onInviteClick,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PersonAdd,
                                contentDescription = null,
                                tint = accentGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Invite",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentGreen
                            )
                        }
                    }
                }

                when {
                    isLoadingMembers -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = accentGreen, modifier = Modifier.size(26.dp))
                        }
                    }

                    members.isEmpty() -> {
                        Text(
                            text = "No members loaded yet.",
                            fontSize = 13.sp,
                            color = TextSecondary
                        )
                    }

                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            members.forEach { member ->
                                StudyGroupMemberRow(
                                    member = member,
                                    canManage = isOwner && !member.isOwner,
                                    isBusy = member.userId in pendingMemberIds,
                                    accentGreen = accentGreen,
                                    onRemove = { onRemoveMember(member) },
                                    onMakeOwner = { onTransferOwnership(member) }
                                )
                            }
                        }
                    }
                }

                if (!isOwner) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            onToggleMembership()
                            onDismiss()
                        },
                        enabled = group.isJoined || group.memberCount < group.maxMembers,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (group.isJoined) StatusError.copy(alpha = 0.5f) else accentGreen
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (group.isJoined) StatusError else accentGreen
                        )
                    ) {
                        Text(
                            text = when {
                                group.isJoined -> "Leave Group"
                                group.memberCount >= group.maxMembers -> "Group Full"
                                else -> "Join Group"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                // Edit Group Section (owner only)
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        formErrors = formErrors.copy(titleError = null)
                    },
                    label = { Text("Title *") },
                    isError = formErrors.titleError != null,
                    supportingText = formErrors.titleError?.let { { Text(it, color = StatusError) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = manageFieldColors()
                )
                OutlinedTextField(
                    value = courseCode,
                    onValueChange = {
                        courseCode = it.uppercase()
                        formErrors = formErrors.copy(courseCodeError = null)
                    },
                    label = { Text("Course Code *") },
                    isError = formErrors.courseCodeError != null,
                    supportingText = formErrors.courseCodeError?.let { { Text(it, color = StatusError) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = manageFieldColors()
                )
                OutlinedTextField(
                    value = meetingTime,
                    onValueChange = {
                        meetingTime = it
                        formErrors = formErrors.copy(meetingTimeError = null)
                    },
                    label = { Text("Meeting Time *") },
                    isError = formErrors.meetingTimeError != null,
                    supportingText = formErrors.meetingTimeError?.let { { Text(it, color = StatusError) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = manageFieldColors()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = {
                        location = it
                        formErrors = formErrors.copy(locationError = null)
                    },
                    label = { Text("Location *") },
                    isError = formErrors.locationError != null,
                    supportingText = formErrors.locationError?.let { { Text(it, color = StatusError) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = manageFieldColors()
                )
                OutlinedTextField(
                    value = maxMembersText,
                    onValueChange = { raw ->
                        maxMembersText = raw.filter { it.isDigit() }.take(3)
                        formErrors = formErrors.copy(maxMembersError = null)
                    },
                    label = { Text("Max Members (min ${group.memberCount})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = formErrors.maxMembersError != null,
                    supportingText = formErrors.maxMembersError?.let { { Text(it, color = StatusError) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = manageFieldColors()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it
                        formErrors = formErrors.copy(descriptionError = null)
                    },
                    label = { Text("Description") },
                    isError = formErrors.descriptionError != null,
                    supportingText = formErrors.descriptionError?.let { { Text(it, color = StatusError) } },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = manageFieldColors()
                )

                DbuCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isInviteOnly = !isInviteOnly },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Invite-Only Group",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            Text(
                                text = "Hide from Explore; only invited members can join",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isInviteOnly,
                            onCheckedChange = { isInviteOnly = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PrimaryGreen,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = BorderDefault
                            )
                        )
                    }
                }

                PrimaryButton(
                    text = if (isSaving) "Saving..." else "Save Changes",
                    isLoading = isSaving,
                    onClick = {
                        val errors = onSaveDetails(
                            StudyGroupFormState(
                                title = title,
                                courseCode = courseCode,
                                department = department,
                                description = description,
                                meetingTime = meetingTime,
                                location = location,
                                maxMembersInput = maxMembersText
                            ),
                            isInviteOnly
                        ) {
                            selectedSection = ManageSheetSection.MEMBERS
                        }
                        if (errors != null) {
                            formErrors = errors
                        }
                    }
                )

                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
                ) {
                    Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Study Group", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun StudyGroupMemberRow(
    member: StudyGroupMember,
    canManage: Boolean,
    isBusy: Boolean,
    accentGreen: Color,
    onRemove: () -> Unit,
    onMakeOwner: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    DbuCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = getValidPhotoUrl(member.photoUrl, member.userId, member.name),
                contentDescription = "${member.name}'s photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = member.name.ifBlank { "Student" },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (member.isOwner) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = PrimaryGreen
                        ) {
                            Text(
                                text = "Owner",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (member.username.isNotBlank()) {
                    Text(
                        text = "@${member.username}",
                        fontSize = 12.sp,
                        color = accentGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val meta = when {
                    member.department.isNotBlank() && member.year > 0 -> "${member.department} • Yr ${member.year}"
                    member.department.isNotBlank() -> member.department
                    member.year > 0 -> "Year ${member.year}"
                    else -> ""
                }
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = accentGreen
                )
            } else if (canManage) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Member actions", tint = TextSecondary)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Make Owner") },
                            leadingIcon = { Icon(Icons.Outlined.SwapHoriz, null) },
                            onClick = {
                                menuExpanded = false
                                onMakeOwner()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Remove Member", color = StatusError) },
                            leadingIcon = { Icon(Icons.Outlined.PersonRemove, null, tint = StatusError) },
                            onClick = {
                                menuExpanded = false
                                onRemove()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun manageFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PrimaryGreen,
    unfocusedBorderColor = BorderDefault,
    focusedContainerColor = BackgroundWhite,
    unfocusedContainerColor = BackgroundWhite,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)
