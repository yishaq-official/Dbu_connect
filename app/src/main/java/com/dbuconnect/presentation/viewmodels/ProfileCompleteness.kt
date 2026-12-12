package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.User
import com.dbuconnect.presentation.screens.setup.getDepartmentDuration

/**
 * Issue #12: one item of the profile completeness checklist.
 *
 * [weight]s add up to 100. [setupStep] is the Edit Profile step where the field
 * lives (0 = About you, 1 = Photos & interests), so the nudge can open it directly.
 * [required] items are the ones Phase 2 (#7/#8) already requires before liking or
 * chatting; the rest are optional extras that help matching.
 */
enum class ProfileChecklistItem(
    val weight: Int,
    val setupStep: Int,
    val required: Boolean,
    val tip: String
) {
    NAME(weight = 15, setupStep = 0, required = true, tip = "Add your name so people know who you are"),
    STUDIES(weight = 25, setupStep = 0, required = true, tip = "Add your department and year so classmates can find you"),
    PHOTO(weight = 25, setupStep = 1, required = false, tip = "Add a photo to get more matches"),
    BIO(weight = 20, setupStep = 0, required = false, tip = "Add a bio to get more matches"),
    INTERESTS(weight = 15, setupStep = 1, required = false, tip = "Add your interests to meet people like you")
}

data class ProfileCompleteness(
    val percent: Int,
    /** Missing items in the order the user should fill them in (required first). */
    val missing: List<ProfileChecklistItem>
) {
    val isComplete: Boolean get() = missing.isEmpty()
    val nextItem: ProfileChecklistItem? get() = missing.firstOrNull()
}

/** Issue #12: single source of truth for how complete a profile is. Pure, so it's easy to unit test. */
object ProfileCompletenessCalculator {

    fun calculate(user: User): ProfileCompleteness {
        // Reuse Phase 2's required-field rules so "required done" here always
        // matches what the "Browse first" gate and profile setup consider complete
        val department = user.department.trim()
        val required = validateRequiredProfileFields(
            name = user.name,
            // College isn't stored on User; it's derived from the department. A
            // department outside the app's list (e.g. older Supabase rows) still counts.
            college = collegeForDepartment(department).ifBlank { department },
            department = department,
            year = user.year,
            maxYear = if (department.isNotBlank()) getDepartmentDuration(department) else 8
        )

        val missing = ProfileChecklistItem.entries.filter { item ->
            when (item) {
                ProfileChecklistItem.NAME -> required.name != null
                ProfileChecklistItem.STUDIES ->
                    required.college != null || required.department != null || required.year != null
                ProfileChecklistItem.PHOTO -> user.photos.none { it.isNotBlank() }
                ProfileChecklistItem.BIO -> user.bio.isBlank()
                ProfileChecklistItem.INTERESTS -> user.interests.none { it.isNotBlank() }
            }
        }

        val percent = 100 - missing.sumOf { it.weight }
        return ProfileCompleteness(percent = percent, missing = missing)
    }
}
