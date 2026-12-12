package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.*
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.presentation.screens.setup.collegesDepartments
import com.dbuconnect.presentation.screens.setup.getDepartmentDuration
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileState(
    val user: User? = null,
    val privacySettings: PrivacySettings = PrivacySettings(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val error: String? = null,

    // Edit fields
    val editName: String = "",
    val editBio: String = "",
    val editDepartment: String = "",
    val editYear: Int = 1,
    val editAge: Int = 18,
    val editInterests: List<String> = emptyList(),
    val editPhotos: List<String> = emptyList(),

    // Issue #7: setup form state lives here so it survives rotation
    val setupStep: Int = 0,
    val selectedCollege: String = "",
    val photoSlots: List<String?> = List(PHOTO_SLOT_COUNT) { null },

    // Validation errors
    val nameError: String? = null,
    val collegeError: String? = null,
    val departmentError: String? = null,
    val yearError: String? = null,
    val photosError: String? = null
)

const val PHOTO_SLOT_COUNT = 4

/** Issue #7: 0 = About you (required), 1 = Photos & interests (optional), 2 = Privacy (optional). */
const val PROFILE_SETUP_STEP_COUNT = 3

/** Issue #12: optional Edit Profile route argument with the step to open. */
const val EDIT_PROFILE_STEP_ARG = "step"

internal fun collegeForDepartment(department: String): String =
    collegesDepartments.entries.find { it.value.contains(department) }?.key ?: ""

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: AppRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    // Issue #12: the completeness nudge can open Edit Profile at the step with the first missing field
    private val _state = MutableStateFlow(
        ProfileState(
            setupStep = (savedStateHandle.get<Int>(EDIT_PROFILE_STEP_ARG) ?: 0)
                .coerceIn(0, PROFILE_SETUP_STEP_COUNT - 1)
        )
    )
    val state: StateFlow<ProfileState> = _state.asStateFlow()

    init {
        loadProfile()
        viewModelScope.launch {
            repository.privacySettings.collect { settings ->
                _state.update { it.copy(privacySettings = settings) }
            }
        }
    }

    private fun loadProfile() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val user = repository.getCurrentUser()
            val photos = user?.photos.orEmpty().take(PHOTO_SLOT_COUNT)
            _state.update {
                it.copy(
                    selectedCollege = it.selectedCollege.ifBlank { collegeForDepartment(user?.department.orEmpty()) },
                    photoSlots = photos + List(PHOTO_SLOT_COUNT - photos.size) { null },
                    isLoading = false,
                    user = user,
                    editName = user?.name ?: "",
                    editBio = user?.bio ?: "",
                    editDepartment = user?.department ?: "",
                    editYear = user?.year ?: 1,
                    editAge = user?.age ?: 18,
                    editInterests = user?.interests ?: emptyList(),
                    editPhotos = user?.photos ?: emptyList()
                )
            }
        }
    }

    fun updateName(name: String) { _state.update { it.copy(editName = name, nameError = null) } }
    fun updateBio(bio: String) { _state.update { it.copy(editBio = bio) } }
    fun updateDepartment(dept: String) {
        _state.update {
            val maxYear = getDepartmentDuration(dept)
            it.copy(
                editDepartment = dept,
                editYear = if (dept.isNotBlank() && it.editYear > maxYear) maxYear else it.editYear,
                departmentError = null
            )
        }
    }

    fun selectCollege(college: String) {
        _state.update {
            if (college == it.selectedCollege) it
            else it.copy(selectedCollege = college, editDepartment = "", collegeError = null)
        }
    }

    fun setPhotoSlot(index: Int, uri: String?) {
        if (index !in 0 until PHOTO_SLOT_COUNT) return
        _state.update { it.copy(photoSlots = it.photoSlots.toMutableList().also { slots -> slots[index] = uri }) }
    }

    /** Moves forward; leaving the required "About you" step validates it first. */
    fun goToNextSetupStep() {
        val step = _state.value.setupStep
        if (step == 0 && !validateProfile()) return
        _state.update { it.copy(setupStep = (step + 1).coerceAtMost(PROFILE_SETUP_STEP_COUNT - 1)) }
    }

    fun goToPreviousSetupStep() {
        _state.update { it.copy(setupStep = (it.setupStep - 1).coerceAtLeast(0)) }
    }
    fun updateYear(year: Int) { _state.update { it.copy(editYear = year, yearError = null) } }
    fun updateAge(age: Int) { _state.update { it.copy(editAge = age) } }
    fun updatePhotos(photos: List<String>) { _state.update { it.copy(editPhotos = photos, photosError = null) } }

    fun toggleInterest(interest: String) {
        _state.update { state ->
            val current = state.editInterests.toMutableList()
            if (current.contains(interest)) current.remove(interest) else current.add(interest)
            state.copy(editInterests = current)
        }
    }

    /**
     * Validates required profile fields (issue #7) and shows inline errors.
     * Returns true if name, college, department and year are filled in.
     */
    fun validateProfile(): Boolean {
        val current = _state.value
        val maxYear = if (current.editDepartment.isNotBlank()) getDepartmentDuration(current.editDepartment) else 8
        val errors = validateRequiredProfileFields(
            name = current.editName,
            college = current.selectedCollege,
            department = current.editDepartment,
            year = current.editYear,
            maxYear = maxYear
        )
        _state.update {
            it.copy(
                nameError = errors.name,
                collegeError = errors.college,
                departmentError = errors.department,
                yearError = errors.year
            )
        }
        return errors.isValid
    }

    fun saveProfile() {
        if (!validateProfile()) {
            // Send the user back to the required step so the inline errors are visible
            _state.update { it.copy(setupStep = 0) }
            return
        }
        viewModelScope.launch {
            val current = _state.value
            val user = current.user?.copy(
                name = current.editName,
                bio = current.editBio,
                department = current.editDepartment,
                year = current.editYear,
                age = current.editAge,
                interests = current.editInterests,
                photos = current.photoSlots.filterNotNull(),
                isProfileComplete = true
            ) ?: return@launch

            _state.update { it.copy(isSaving = true, error = null, saveSuccess = false) }
            val result = repository.updateProfile(user)
            result.onSuccess {
                _state.update { it.copy(isSaving = false, user = user, saveSuccess = true) }
            }.onFailure { error ->
                _state.update { it.copy(isSaving = false, error = error.message, saveSuccess = false) }
            }
        }
    }

    /** Issue #8: skip setup for now; likes and chat stay gated until the profile is complete. */
    fun startLimitedBrowsing(onStarted: () -> Unit) {
        viewModelScope.launch {
            repository.startLimitedBrowsing()
            onStarted()
        }
    }

    fun clearSaveSuccess() {
        _state.update { it.copy(saveSuccess = false) }
    }

    fun updatePrivacySetting(settings: PrivacySettings) {
        viewModelScope.launch {
            repository.updatePrivacySettings(settings)
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
        }
    }
}
