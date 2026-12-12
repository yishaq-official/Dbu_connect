package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.data.repository.StudyGroupRepository
import com.dbuconnect.presentation.screens.setup.collegesDepartments
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudyGroupFormState(
    val title: String = "",
    val courseCode: String = "",
    val department: String = "",
    val description: String = "",
    val meetingTime: String = "",
    val location: String = "",
    val maxMembersInput: String = ""
)

data class StudyGroupFormErrors(
    val titleError: String? = null,
    val courseCodeError: String? = null,
    val departmentError: String? = null,
    val descriptionError: String? = null,
    val meetingTimeError: String? = null,
    val locationError: String? = null,
    val maxMembersError: String? = null
) {
    val hasErrors: Boolean
        get() = titleError != null ||
            courseCodeError != null ||
            departmentError != null ||
            descriptionError != null ||
            meetingTimeError != null ||
            locationError != null ||
            maxMembersError != null
}

data class ValidatedStudyGroupInput(
    val title: String,
    val courseCode: String,
    val department: String,
    val description: String,
    val meetingTime: String,
    val location: String,
    val maxMembers: Int
)

data class StudyGroupValidationResult(
    val errors: StudyGroupFormErrors,
    val validInput: ValidatedStudyGroupInput?
)

internal const val DEFAULT_STUDY_GROUP_MAX_MEMBERS = 8
internal const val MIN_STUDY_GROUP_MAX_MEMBERS = 2
internal const val MAX_STUDY_GROUP_MAX_MEMBERS = 100
internal const val MAX_STUDY_GROUP_DESCRIPTION_LENGTH = 240

internal fun validateStudyGroupForm(state: StudyGroupFormState): StudyGroupValidationResult {
    val trimmedTitle = state.title.trim()
    val normalizedCourseCode = state.courseCode.trim().uppercase()
    val trimmedDepartment = state.department.trim()
    val trimmedDescription = state.description.trim()
    val trimmedMeetingTime = state.meetingTime.trim()
    val trimmedLocation = state.location.trim()
    val trimmedMaxMembers = state.maxMembersInput.trim()

    val titleError = when {
        trimmedTitle.isEmpty() -> "Enter a study group title"
        trimmedTitle.length < 3 -> "Title must be at least 3 characters"
        trimmedTitle.length > 80 -> "Keep title under 80 characters"
        else -> null
    }

    val courseCodeError = when {
        normalizedCourseCode.isEmpty() -> "Enter a course code or name"
        normalizedCourseCode.length > 24 -> "Keep course code under 24 characters"
        else -> null
    }

    val departmentError = if (trimmedDepartment.isEmpty()) {
        "Select a department"
    } else {
        null
    }

    val descriptionError = if (trimmedDescription.length > MAX_STUDY_GROUP_DESCRIPTION_LENGTH) {
        "Keep description under $MAX_STUDY_GROUP_DESCRIPTION_LENGTH characters"
    } else {
        null
    }

    val meetingTimeError = when {
        trimmedMeetingTime.isEmpty() -> "Enter a meeting day and time"
        trimmedMeetingTime.length > 60 -> "Keep schedule under 60 characters"
        else -> null
    }

    val locationError = when {
        trimmedLocation.isEmpty() -> "Enter a meeting location"
        trimmedLocation.length > 80 -> "Keep location under 80 characters"
        else -> null
    }

    val (resolvedMaxMembers, maxMembersError) = parseOptionalMemberLimit(trimmedMaxMembers)

    val errors = StudyGroupFormErrors(
        titleError = titleError,
        courseCodeError = courseCodeError,
        departmentError = departmentError,
        descriptionError = descriptionError,
        meetingTimeError = meetingTimeError,
        locationError = locationError,
        maxMembersError = maxMembersError
    )

    val validInput = if (!errors.hasErrors && resolvedMaxMembers != null) {
        ValidatedStudyGroupInput(
            title = trimmedTitle,
            courseCode = normalizedCourseCode,
            department = trimmedDepartment,
            description = trimmedDescription,
            meetingTime = trimmedMeetingTime,
            location = trimmedLocation,
            maxMembers = resolvedMaxMembers
        )
    } else {
        null
    }

    return StudyGroupValidationResult(errors = errors, validInput = validInput)
}

internal fun parseOptionalMemberLimit(rawInput: String): Pair<Int?, String?> {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
        return DEFAULT_STUDY_GROUP_MAX_MEMBERS to null
    }
    val parsed = trimmed.toIntOrNull()
    return if (parsed == null || parsed !in MIN_STUDY_GROUP_MAX_MEMBERS..MAX_STUDY_GROUP_MAX_MEMBERS) {
        null to "Enter a whole number between $MIN_STUDY_GROUP_MAX_MEMBERS and $MAX_STUDY_GROUP_MAX_MEMBERS"
    } else {
        parsed to null
    }
}

@HiltViewModel
class CreateStudyGroupViewModel @Inject constructor(
    private val studyGroupRepository: StudyGroupRepository,
    private val appRepository: AppRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private companion object {
        const val KEY_TITLE = "create_sg_title"
        const val KEY_COURSE_CODE = "create_sg_course_code"
        const val KEY_DEPARTMENT = "create_sg_department"
        const val KEY_DESCRIPTION = "create_sg_description"
        const val KEY_MEETING_TIME = "create_sg_meeting_time"
        const val KEY_LOCATION = "create_sg_location"
        const val KEY_MAX_MEMBERS = "create_sg_max_members"
        const val KEY_USER_EDITED_DEPARTMENT = "create_sg_user_edited_department"
    }

    private val _formState = MutableStateFlow(
        StudyGroupFormState(
            title = savedStateHandle[KEY_TITLE] ?: "",
            courseCode = savedStateHandle[KEY_COURSE_CODE] ?: "",
            department = savedStateHandle[KEY_DEPARTMENT] ?: "",
            description = savedStateHandle[KEY_DESCRIPTION] ?: "",
            meetingTime = savedStateHandle[KEY_MEETING_TIME] ?: "",
            location = savedStateHandle[KEY_LOCATION] ?: "",
            maxMembersInput = savedStateHandle[KEY_MAX_MEMBERS] ?: ""
        )
    )
    val formState: StateFlow<StudyGroupFormState> = _formState.asStateFlow()

    private val _formErrors = MutableStateFlow(StudyGroupFormErrors())
    val formErrors: StateFlow<StudyGroupFormErrors> = _formErrors.asStateFlow()

    private val _isDepartmentPrefilled = MutableStateFlow(false)
    val isDepartmentPrefilled: StateFlow<Boolean> = _isDepartmentPrefilled.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _submitError = MutableStateFlow<String?>(null)
    val submitError: StateFlow<String?> = _submitError.asStateFlow()

    private val _createdGroup = MutableStateFlow<StudyGroup?>(null)
    val createdGroup: StateFlow<StudyGroup?> = _createdGroup.asStateFlow()

    private var profileDepartment: String? = null

    val availableDepartments: StateFlow<List<String>> = appRepository.observeCurrentUser()
        .map { user ->
            mergeAvailableDepartments(
                groups = emptyList(),
                userDepartment = user?.department
            )
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            collegesDepartments.values.flatten().distinct().sorted()
        )

    init {
        viewModelScope.launch {
            appRepository.observeCurrentUser().collect { user ->
                val userDept = user?.department?.trim()?.takeIf { it.isNotBlank() }
                profileDepartment = userDept
                val userEdited = savedStateHandle.get<Boolean>(KEY_USER_EDITED_DEPARTMENT) == true
                if (!userEdited && userDept != null) {
                    if (_formState.value.department.isBlank()) {
                        savedStateHandle[KEY_DEPARTMENT] = userDept
                        _formState.update { it.copy(department = userDept) }
                        _formErrors.update { it.copy(departmentError = null) }
                    }
                    _isDepartmentPrefilled.value =
                        _formState.value.department.trim().equals(userDept, ignoreCase = true)
                }
            }
        }
    }

    fun onTitleChange(value: String) {
        savedStateHandle[KEY_TITLE] = value
        _formState.update { it.copy(title = value) }
        _formErrors.update { it.copy(titleError = null) }
        _submitError.value = null
    }

    fun onCourseCodeChange(value: String) {
        savedStateHandle[KEY_COURSE_CODE] = value
        _formState.update { it.copy(courseCode = value) }
        _formErrors.update { it.copy(courseCodeError = null) }
        _submitError.value = null
    }

    fun onDepartmentChange(value: String) {
        savedStateHandle[KEY_USER_EDITED_DEPARTMENT] = true
        savedStateHandle[KEY_DEPARTMENT] = value
        _formState.update { it.copy(department = value) }
        _formErrors.update { it.copy(departmentError = null) }
        _isDepartmentPrefilled.value =
            profileDepartment != null && value.trim().equals(profileDepartment, ignoreCase = true)
        _submitError.value = null
    }

    fun onDescriptionChange(value: String) {
        savedStateHandle[KEY_DESCRIPTION] = value
        _formState.update { it.copy(description = value) }
        _formErrors.update { it.copy(descriptionError = null) }
        _submitError.value = null
    }

    fun onMeetingTimeChange(value: String) {
        savedStateHandle[KEY_MEETING_TIME] = value
        _formState.update { it.copy(meetingTime = value) }
        _formErrors.update { it.copy(meetingTimeError = null) }
        _submitError.value = null
    }

    fun onLocationChange(value: String) {
        savedStateHandle[KEY_LOCATION] = value
        _formState.update { it.copy(location = value) }
        _formErrors.update { it.copy(locationError = null) }
        _submitError.value = null
    }

    fun onMaxMembersChange(value: String) {
        savedStateHandle[KEY_MAX_MEMBERS] = value
        _formState.update { it.copy(maxMembersInput = value) }
        _formErrors.update { it.copy(maxMembersError = null) }
        _submitError.value = null
    }

    fun submit() {
        if (_isSubmitting.value) return
        val validation = validateStudyGroupForm(_formState.value)
        _formErrors.value = validation.errors
        val input = validation.validInput ?: return

        viewModelScope.launch {
            _isSubmitting.value = true
            _submitError.value = null
            try {
                val result = studyGroupRepository.createStudyGroup(
                    title = input.title,
                    courseCode = input.courseCode,
                    department = input.department,
                    description = input.description,
                    meetingTime = input.meetingTime,
                    location = input.location,
                    maxMembers = input.maxMembers
                )
                result.onSuccess { created ->
                    _createdGroup.value = created
                }.onFailure { error ->
                    _submitError.value = error.message ?: "Failed to create study group. Check your connection."
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun clearSubmitError() {
        _submitError.value = null
    }

    fun consumeCreatedGroup() {
        _createdGroup.value = null
    }
}
