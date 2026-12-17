package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.BlockedUser
import com.dbuconnect.data.models.NotificationPreferences
import com.dbuconnect.data.models.PrivacySettings
import com.dbuconnect.data.models.RsvpStatus
import com.dbuconnect.data.models.User
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.data.repository.StudyGroupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileState(
    val user: User? = null,
    val privacySettings: PrivacySettings = PrivacySettings(),
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val friendsCount: Int = 0,
    val studyGroupsCount: Int = 0,
    val eventsGoingCount: Int = 0,
    val blockedUsers: List<BlockedUser> = emptyList(),
    val isLoadingBlockedUsers: Boolean = false,
    val unblockingUserIds: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val error: String? = null,
    val actionMessage: String? = null,
    val isSubmittingFeedback: Boolean = false,
    val feedbackSubmitted: Boolean = false,
    val feedbackError: String? = null,

    // Edit fields
    val editName: String = "",
    val editBio: String = "",
    val editDepartment: String = "",
    val editYear: Int = 1,
    val editAge: Int = 18,
    val editIntent: String = "Friends",
    val editInterests: List<String> = emptyList(),
    val editPhotos: List<String> = emptyList(),

    // Validation errors
    val nameError: String? = null,
    val departmentError: String? = null,
    val yearError: String? = null,
    val ageError: String? = null,
    val bioError: String? = null,
    val photosError: String? = null
)

data class EditProfileValidationResult(
    val nameError: String? = null,
    val departmentError: String? = null,
    val ageError: String? = null,
    val bioError: String? = null
) {
    val isValid: Boolean
        get() = nameError == null && departmentError == null && ageError == null && bioError == null
}

internal fun validateEditedProfileFields(
    name: String,
    department: String,
    age: Int,
    bio: String
): EditProfileValidationResult {
    val trimmedName = name.trim()
    val nameError = when {
        trimmedName.isEmpty() -> "Enter your full name"
        trimmedName.length < 2 -> "Name must be at least 2 characters"
        trimmedName.length > 60 -> "Keep name under 60 characters"
        else -> null
    }
    val departmentError = if (department.trim().isEmpty()) "Select your department" else null
    val ageError = if (age !in 16..65) "Enter an age between 16 and 65" else null
    val bioError = if (bio.trim().length > 160) "Keep bio under 160 characters" else null

    return EditProfileValidationResult(
        nameError = nameError,
        departmentError = departmentError,
        ageError = ageError,
        bioError = bioError
    )
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: AppRepository,
    private val studyGroupRepository: StudyGroupRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = _state.asStateFlow()

    private var hasSeededEditFields = false

    init {
        observeUserAndStats()
        viewModelScope.launch {
            repository.privacySettings.collect { settings ->
                _state.update { it.copy(privacySettings = settings) }
            }
        }
        viewModelScope.launch {
            repository.notificationPreferences.collect { prefs ->
                _state.update { it.copy(notificationPreferences = prefs) }
            }
        }
    }

    private fun observeUserAndStats() {
        viewModelScope.launch {
            combine(
                repository.observeCurrentUser(),
                repository.observeAllMatches(),
                studyGroupRepository.observeStudyGroups(joinedOnly = true),
                repository.observeEvents()
            ) { user, friends, joinedGroups, events ->
                val goingEvents = events.count { it.rsvpStatus == RsvpStatus.GOING }
                QuadStats(user, friends.size, joinedGroups.size, goingEvents)
            }.collect { (user, friendsCount, groupsCount, eventsGoingCount) ->
                _state.update { current ->
                    val shouldSeed = !hasSeededEditFields && user != null
                    if (shouldSeed) {
                        hasSeededEditFields = true
                    }
                    current.copy(
                        isLoading = false,
                        user = user,
                        friendsCount = friendsCount,
                        studyGroupsCount = groupsCount,
                        eventsGoingCount = eventsGoingCount,
                        editName = if (shouldSeed) user?.name.orEmpty() else current.editName,
                        editBio = if (shouldSeed) user?.bio.orEmpty() else current.editBio,
                        editDepartment = if (shouldSeed) user?.department.orEmpty() else current.editDepartment,
                        editYear = if (shouldSeed) (user?.year ?: 1) else current.editYear,
                        editAge = if (shouldSeed) (user?.age ?: 18) else current.editAge,
                        editIntent = if (shouldSeed) (user?.intent?.ifBlank { "Friends" } ?: "Friends") else current.editIntent,
                        editInterests = if (shouldSeed) (user?.interests ?: emptyList()) else current.editInterests,
                        editPhotos = if (shouldSeed) (user?.photos ?: emptyList()) else current.editPhotos
                    )
                }
            }
        }
    }

    fun resetEditFieldsFromUser() {
        val user = _state.value.user ?: return
        hasSeededEditFields = true
        _state.update {
            it.copy(
                editName = user.name,
                editBio = user.bio,
                editDepartment = user.department,
                editYear = user.year.coerceAtLeast(1),
                editAge = user.age.coerceAtLeast(16),
                editIntent = user.intent.ifBlank { "Friends" },
                editInterests = user.interests,
                editPhotos = user.photos,
                nameError = null,
                departmentError = null,
                yearError = null,
                ageError = null,
                bioError = null,
                photosError = null,
                error = null
            )
        }
    }

    fun updateName(name: String) {
        _state.update { it.copy(editName = name, nameError = null, error = null) }
    }

    fun updateBio(bio: String) {
        _state.update { it.copy(editBio = bio, bioError = null, error = null) }
    }

    fun updateDepartment(dept: String) {
        _state.update { it.copy(editDepartment = dept, departmentError = null, error = null) }
    }

    fun updateYear(year: Int) {
        _state.update { it.copy(editYear = year, yearError = null, error = null) }
    }

    fun updateAge(age: Int) {
        _state.update { it.copy(editAge = age, ageError = null, error = null) }
    }

    fun updateIntent(intent: String) {
        _state.update { it.copy(editIntent = intent, error = null) }
    }

    fun updatePhotos(photos: List<String>) {
        _state.update { it.copy(editPhotos = photos, photosError = null, error = null) }
    }

    fun addPhoto(photoUriOrUrl: String) {
        _state.update { current ->
            if (current.editPhotos.size >= 4 || photoUriOrUrl.isBlank()) {
                current
            } else {
                current.copy(editPhotos = current.editPhotos + photoUriOrUrl, photosError = null)
            }
        }
    }

    fun removePhotoAt(index: Int) {
        _state.update { current ->
            if (index !in current.editPhotos.indices) {
                current
            } else {
                val updated = current.editPhotos.toMutableList().apply { removeAt(index) }
                current.copy(editPhotos = updated, photosError = null)
            }
        }
    }

    fun toggleInterest(interest: String) {
        _state.update { state ->
            val current = state.editInterests.toMutableList()
            if (current.contains(interest)) current.remove(interest) else current.add(interest)
            state.copy(editInterests = current)
        }
    }

    /**
     * Kept for first-time ProfileSetupScreen onboarding wizard until EditProfile is separated.
     */
    fun validateProfile(): Boolean {
        val current = _state.value

        if (current.editName.isBlank()) {
            updateName(current.user?.name ?: "DBU Student")
        }
        if (current.editDepartment.isBlank()) {
            updateDepartment("Computer Science")
        }
        if (current.editYear < 1) {
            updateYear(3)
        }
        if (current.editPhotos.isEmpty()) {
            updatePhotos(
                current.user?.photos?.takeIf { it.isNotEmpty() }
                    ?: listOf("https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=500")
            )
        }

        return true
    }

    fun saveProfile() {
        viewModelScope.launch {
            val current = _state.value
            val resolvedPhotos = current.editPhotos
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            _state.update { it.copy(isSaving = true, error = null, saveSuccess = false) }

            val uploadedPhotos = mutableListOf<String>()
            for (photo in resolvedPhotos) {
                val uploadResult = repository.uploadProfilePhoto(photo)
                if (uploadResult.isFailure) {
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = uploadResult.exceptionOrNull()?.message ?: "Failed to upload photo"
                        )
                    }
                    return@launch
                }
                uploadedPhotos += uploadResult.getOrThrow()
            }

            val user = current.user?.copy(
                name = current.editName.trim(),
                bio = current.editBio.trim(),
                department = current.editDepartment.trim(),
                year = current.editYear,
                age = current.editAge,
                intent = current.editIntent.ifBlank { "Friends" },
                interests = current.editInterests,
                photos = uploadedPhotos,
                isProfileComplete = true
            ) ?: run {
                _state.update { it.copy(isSaving = false, error = "User session not found") }
                return@launch
            }

            val result = repository.updateProfile(user)
            result.onSuccess { updated ->
                _state.update {
                    it.copy(
                        isSaving = false,
                        user = updated,
                        editPhotos = updated.photos,
                        saveSuccess = true
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isSaving = false,
                        error = error.message ?: "Failed to save profile",
                        saveSuccess = false
                    )
                }
            }
        }
    }

    fun saveEditedProfile(): Boolean {
        val current = _state.value
        val validation = validateEditedProfileFields(
            name = current.editName,
            department = current.editDepartment,
            age = current.editAge,
            bio = current.editBio
        )
        _state.update {
            it.copy(
                nameError = validation.nameError,
                departmentError = validation.departmentError,
                ageError = validation.ageError,
                bioError = validation.bioError
            )
        }
        if (!validation.isValid) return false
        saveProfile()
        return true
    }

    fun clearSaveSuccess() {
        _state.update { it.copy(saveSuccess = false) }
    }

    fun updatePrivacySetting(settings: PrivacySettings) {
        viewModelScope.launch {
            val result = repository.updatePrivacySettings(settings)
            result.onFailure { error ->
                _state.update {
                    it.copy(actionMessage = error.message ?: "Saved locally; server sync pending")
                }
            }
        }
    }

    fun updateNotificationPreferences(preferences: NotificationPreferences) {
        viewModelScope.launch {
            repository.updateNotificationPreferences(preferences)
            _state.update { it.copy(actionMessage = "Notification preferences saved") }
        }
    }

    fun loadBlockedUsers() {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingBlockedUsers = true) }
            val result = repository.getBlockedUsers()
            result.onSuccess { users ->
                _state.update { it.copy(isLoadingBlockedUsers = false, blockedUsers = users) }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isLoadingBlockedUsers = false,
                        actionMessage = error.message ?: "Could not load blocked users"
                    )
                }
            }
        }
    }

    fun unblockUser(userId: String) {
        if (userId in _state.value.unblockingUserIds) return
        viewModelScope.launch {
            _state.update { it.copy(unblockingUserIds = it.unblockingUserIds + userId) }
            try {
                val result = repository.unblockUser(userId)
                result.onSuccess {
                    _state.update { current ->
                        current.copy(
                            blockedUsers = current.blockedUsers.filterNot { it.id == userId },
                            actionMessage = "User unblocked"
                        )
                    }
                }.onFailure { error ->
                    _state.update {
                        it.copy(actionMessage = error.message ?: "Couldn't unblock user")
                    }
                }
            } finally {
                _state.update { it.copy(unblockingUserIds = it.unblockingUserIds - userId) }
            }
        }
    }

    fun submitSupportFeedback(category: String, message: String) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) {
            _state.update { it.copy(feedbackError = "Please describe your feedback or issue") }
            return
        }
        viewModelScope.launch {
            _state.update {
                it.copy(isSubmittingFeedback = true, feedbackError = null, feedbackSubmitted = false)
            }
            val result = repository.submitSupportFeedback(category, trimmed)
            result.onSuccess {
                _state.update {
                    it.copy(
                        isSubmittingFeedback = false,
                        feedbackSubmitted = true,
                        actionMessage = "Feedback sent — thank you!"
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isSubmittingFeedback = false,
                        feedbackError = error.message ?: "Failed to submit feedback"
                    )
                }
            }
        }
    }

    fun clearFeedbackState() {
        _state.update { it.copy(feedbackSubmitted = false, feedbackError = null) }
    }

    fun requestPasswordResetForCurrentUser() {
        val email = _state.value.user?.email.orEmpty()
        if (email.isBlank()) {
            _state.update { it.copy(actionMessage = "No email associated with this account") }
            return
        }
        viewModelScope.launch {
            val result = repository.requestPasswordReset(email)
            result.onSuccess {
                _state.update {
                    it.copy(actionMessage = "Password reset verification sent to $email")
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(actionMessage = error.message ?: "Couldn't send password reset")
                }
            }
        }
    }

    fun clearActionMessage() {
        _state.update { it.copy(actionMessage = null) }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
        }
    }

    private data class QuadStats(
        val user: User?,
        val friendsCount: Int,
        val groupsCount: Int,
        val eventsGoingCount: Int
    )
}
