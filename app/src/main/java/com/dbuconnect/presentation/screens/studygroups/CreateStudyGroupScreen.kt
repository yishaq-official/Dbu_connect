package com.dbuconnect.presentation.screens.studygroups

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.presentation.components.PrimaryButton
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.BorderFocused
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.StatusError
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.TextTertiary
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.CreateStudyGroupViewModel
import com.dbuconnect.presentation.viewmodels.MAX_STUDY_GROUP_DESCRIPTION_LENGTH
import com.dbuconnect.presentation.viewmodels.StudyGroupFormErrors
import com.dbuconnect.presentation.viewmodels.StudyGroupFormState

@Composable
fun CreateStudyGroupScreen(
    onBack: () -> Unit,
    onGroupCreated: (StudyGroup) -> Unit,
    viewModel: CreateStudyGroupViewModel = hiltViewModel()
) {
    val formState by viewModel.formState.collectAsState()
    val formErrors by viewModel.formErrors.collectAsState()
    val availableDepartments by viewModel.availableDepartments.collectAsState()
    val isDepartmentPrefilled by viewModel.isDepartmentPrefilled.collectAsState()
    val isSubmitting by viewModel.isSubmitting.collectAsState()
    val submitError by viewModel.submitError.collectAsState()
    val createdGroup by viewModel.createdGroup.collectAsState()

    LaunchedEffect(createdGroup) {
        val created = createdGroup ?: return@LaunchedEffect
        viewModel.consumeCreatedGroup()
        onGroupCreated(created)
    }

    CreateStudyGroupContent(
        formState = formState,
        formErrors = formErrors,
        availableDepartments = availableDepartments,
        isDepartmentPrefilled = isDepartmentPrefilled,
        isSubmitting = isSubmitting,
        submitError = submitError,
        onBack = onBack,
        onTitleChange = viewModel::onTitleChange,
        onCourseCodeChange = viewModel::onCourseCodeChange,
        onDepartmentChange = viewModel::onDepartmentChange,
        onDescriptionChange = viewModel::onDescriptionChange,
        onMeetingTimeChange = viewModel::onMeetingTimeChange,
        onLocationChange = viewModel::onLocationChange,
        onMaxMembersChange = viewModel::onMaxMembersChange,
        onSubmit = viewModel::submit
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateStudyGroupContent(
    formState: StudyGroupFormState,
    formErrors: StudyGroupFormErrors,
    availableDepartments: List<String>,
    isDepartmentPrefilled: Boolean,
    isSubmitting: Boolean,
    submitError: String?,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onCourseCodeChange: (String) -> Unit,
    onDepartmentChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onMeetingTimeChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onMaxMembersChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var showDepartmentPicker by remember { mutableStateOf(false) }

    val departmentInteractionSource = remember { MutableInteractionSource() }
    val isDepartmentFieldPressed by departmentInteractionSource.collectIsPressedAsState()
    LaunchedEffect(isDepartmentFieldPressed) {
        if (isDepartmentFieldPressed && !isSubmitting) {
            focusManager.clearFocus()
            showDepartmentPicker = true
        }
    }

    val errorForeground = if (isAppInDarkTheme) Color(0xFFFCA5A5) else StatusError
    val fieldShape = RoundedCornerShape(14.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BorderFocused,
        unfocusedBorderColor = BorderDefault,
        errorBorderColor = errorForeground,
        focusedContainerColor = BackgroundWhite,
        unfocusedContainerColor = BackgroundWhite,
        errorContainerColor = BackgroundWhite,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        errorTextColor = TextPrimary,
        focusedLabelColor = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen,
        unfocusedLabelColor = TextSecondary,
        errorLabelColor = errorForeground,
        cursorColor = PrimaryGreen
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Create Study Group",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPrimary),
                modifier = Modifier.shadow(elevation = 2.dp, spotColor = Color.Black.copy(alpha = 0.05f))
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(16.dp, spotColor = Color.Black.copy(alpha = 0.1f)),
                color = BackgroundWhite
            ) {
                PrimaryButton(
                    text = if (isSubmitting) "Creating Group..." else "Create Study Group",
                    onClick = {
                        focusManager.clearFocus()
                        onSubmit()
                    },
                    enabled = !isSubmitting,
                    isLoading = isSubmitting,
                    modifier = Modifier.padding(20.dp)
                )
            }
        },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Study Group Details",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Share your course and schedule. You will automatically join as the first member.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    lineHeight = 18.sp
                )
            }

            if (submitError != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = StatusError.copy(alpha = if (isAppInDarkTheme) 0.18f else 0.1f),
                    border = BorderStroke(1.dp, errorForeground.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = submitError,
                        color = errorForeground,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            OutlinedTextField(
                value = formState.courseCode,
                onValueChange = onCourseCodeChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting,
                label = { Text("Course Code or Name *") },
                placeholder = { Text("e.g. CS204 or Data Structures", color = TextTertiary) },
                leadingIcon = {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, tint = TextSecondary)
                },
                isError = formErrors.courseCodeError != null,
                supportingText = {
                    val error = formErrors.courseCodeError
                    if (error != null) {
                        Text(text = error, color = errorForeground)
                    } else {
                        Text(text = "Saved in uppercase for easier search (e.g. CS204)", color = TextSecondary)
                    }
                },
                singleLine = true,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Next
                ),
                colors = fieldColors
            )

            OutlinedTextField(
                value = formState.title,
                onValueChange = onTitleChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting,
                label = { Text("Group Title *") },
                placeholder = { Text("e.g. Algorithms Midterm Prep", color = TextTertiary) },
                leadingIcon = {
                    Icon(Icons.Outlined.Title, contentDescription = null, tint = TextSecondary)
                },
                isError = formErrors.titleError != null,
                supportingText = formErrors.titleError?.let { error ->
                    { Text(text = error, color = errorForeground) }
                },
                singleLine = true,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                colors = fieldColors
            )

            OutlinedTextField(
                value = formState.department,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting,
                interactionSource = departmentInteractionSource,
                label = { Text("Department *") },
                placeholder = { Text("Select your DBU department", color = TextTertiary) },
                leadingIcon = {
                    Icon(Icons.Outlined.School, contentDescription = null, tint = TextSecondary)
                },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            focusManager.clearFocus()
                            showDepartmentPicker = true
                        },
                        enabled = !isSubmitting
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Select department",
                            tint = TextSecondary
                        )
                    }
                },
                isError = formErrors.departmentError != null,
                supportingText = {
                    when {
                        formErrors.departmentError != null -> {
                            Text(text = formErrors.departmentError, color = errorForeground)
                        }
                        isDepartmentPrefilled && formState.department.isNotBlank() -> {
                            Text(
                                text = "Pre-filled from your profile",
                                color = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
                            )
                        }
                        else -> {
                            Text(text = "Tap to choose or enter a department", color = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors
            )

            OutlinedTextField(
                value = formState.meetingTime,
                onValueChange = onMeetingTimeChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting,
                label = { Text("Meeting Time / Schedule *") },
                placeholder = { Text("e.g. Tue & Thu • 4:30 PM", color = TextTertiary) },
                leadingIcon = {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, tint = TextSecondary)
                },
                isError = formErrors.meetingTimeError != null,
                supportingText = formErrors.meetingTimeError?.let { error ->
                    { Text(text = error, color = errorForeground) }
                },
                singleLine = true,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                ),
                colors = fieldColors
            )

            OutlinedTextField(
                value = formState.location,
                onValueChange = onLocationChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting,
                label = { Text("Location *") },
                placeholder = { Text("e.g. Main Library, 2nd Floor Room 4", color = TextTertiary) },
                leadingIcon = {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = TextSecondary)
                },
                isError = formErrors.locationError != null,
                supportingText = formErrors.locationError?.let { error ->
                    { Text(text = error, color = errorForeground) }
                },
                singleLine = true,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                colors = fieldColors
            )

            OutlinedTextField(
                value = formState.maxMembersInput,
                onValueChange = onMaxMembersChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSubmitting,
                label = { Text("Member Limit (Optional)") },
                placeholder = { Text("Default: 8 members (2–100)", color = TextTertiary) },
                leadingIcon = {
                    Icon(Icons.Outlined.Group, contentDescription = null, tint = TextSecondary)
                },
                isError = formErrors.maxMembersError != null,
                supportingText = {
                    val error = formErrors.maxMembersError
                    if (error != null) {
                        Text(text = error, color = errorForeground)
                    } else {
                        Text(text = "Leave blank for a default limit of 8 members", color = TextSecondary)
                    }
                },
                singleLine = true,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                colors = fieldColors
            )

            OutlinedTextField(
                value = formState.description,
                onValueChange = onDescriptionChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 110.dp),
                enabled = !isSubmitting,
                label = { Text("Short Description (Optional)") },
                placeholder = {
                    Text(
                        text = "What topics, labs, or exams will your group focus on?",
                        color = TextTertiary
                    )
                },
                isError = formErrors.descriptionError != null,
                supportingText = {
                    val error = formErrors.descriptionError
                    if (error != null) {
                        Text(text = error, color = errorForeground)
                    } else {
                        Text(
                            text = "Optional • ${formState.description.trim().length}/$MAX_STUDY_GROUP_DESCRIPTION_LENGTH",
                            color = TextSecondary
                        )
                    }
                },
                minLines = 3,
                maxLines = 5,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                colors = fieldColors
            )
        }
    }

    if (showDepartmentPicker) {
        CreateDepartmentPickerSheet(
            departments = availableDepartments,
            selectedDepartment = formState.department,
            onSelectDepartment = { selected ->
                onDepartmentChange(selected)
                showDepartmentPicker = false
            },
            onDismiss = { showDepartmentPicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateDepartmentPickerSheet(
    departments: List<String>,
    selectedDepartment: String,
    onSelectDepartment: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    val trimmedQuery = searchQuery.trim()
    val filteredDepartments = remember(departments, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            departments
        } else {
            departments.filter { it.contains(trimmedQuery, ignoreCase = true) }
        }
    }
    val hasExactMatch = trimmedQuery.isNotEmpty() &&
        departments.any { it.equals(trimmedQuery, ignoreCase = true) }
    val activeGreen = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen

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
            Text(
                text = "Select Department",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                placeholder = { Text("Search or type custom department", color = TextTertiary) },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = TextSecondary)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BorderFocused,
                    unfocusedBorderColor = BorderDefault,
                    focusedContainerColor = BackgroundPrimary,
                    unfocusedContainerColor = BackgroundPrimary,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )

            HorizontalDivider(color = BorderDefault.copy(alpha = 0.6f))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                if (trimmedQuery.isNotEmpty() && !hasExactMatch) {
                    item(key = "custom_department") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectDepartment(trimmedQuery) }
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = activeGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Use \"$trimmedQuery\"",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = activeGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                items(filteredDepartments, key = { "create_dept_$it" }) { department ->
                    val isSelected = selectedDepartment.trim().equals(department, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectDepartment(department) }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = department,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) activeGreen else TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = activeGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Create Study Group Light", showBackground = true)
@Composable
private fun CreateStudyGroupFormLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        CreateStudyGroupContent(
            formState = StudyGroupFormState(
                courseCode = "CS204",
                title = "Algorithms Midterm Prep",
                department = "Computer Science",
                meetingTime = "Tue & Thu • 4:30 PM",
                location = "Main Library, 2nd Floor",
                maxMembersInput = "10",
                description = "Dynamic programming and graph traversal practice."
            ),
            formErrors = StudyGroupFormErrors(),
            availableDepartments = listOf("Computer Science", "Software Engineering"),
            isDepartmentPrefilled = true,
            isSubmitting = false,
            submitError = null,
            onBack = {},
            onTitleChange = {},
            onCourseCodeChange = {},
            onDepartmentChange = {},
            onDescriptionChange = {},
            onMeetingTimeChange = {},
            onLocationChange = {},
            onMaxMembersChange = {},
            onSubmit = {}
        )
    }
}

@Preview(
    name = "Create Study Group Errors Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun CreateStudyGroupFormErrorsDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        CreateStudyGroupContent(
            formState = StudyGroupFormState(
                courseCode = "",
                title = "CS",
                department = "",
                meetingTime = "",
                location = "",
                maxMembersInput = "1",
                description = ""
            ),
            formErrors = StudyGroupFormErrors(
                courseCodeError = "Enter a course code or name",
                titleError = "Title must be at least 3 characters",
                departmentError = "Select a department",
                meetingTimeError = "Enter a meeting day and time",
                locationError = "Enter a meeting location",
                maxMembersError = "Enter a whole number between 2 and 100"
            ),
            availableDepartments = listOf("Computer Science", "Software Engineering"),
            isDepartmentPrefilled = false,
            isSubmitting = false,
            submitError = null,
            onBack = {},
            onTitleChange = {},
            onCourseCodeChange = {},
            onDepartmentChange = {},
            onDescriptionChange = {},
            onMeetingTimeChange = {},
            onLocationChange = {},
            onMaxMembersChange = {},
            onSubmit = {}
        )
    }
}
