package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue #12: profile completeness calculator, nudge state and session dismissal. */
class ProfileCompletenessTest {

    private fun user(
        id: String = "u1",
        name: String = "Hana",
        department: String = "Software Engineering",
        year: Int = 2,
        bio: String = "Coffee and code",
        photos: List<String> = listOf("https://example.com/p.jpg"),
        interests: List<String> = listOf("Music")
    ) = User(
        id = id, name = name, age = 20, department = department, year = year, bio = bio,
        photos = photos, interests = interests, intent = "Friends"
    )

    @Test
    fun checklistWeightsAddUpTo100() {
        assertEquals(100, ProfileChecklistItem.entries.sumOf { it.weight })
    }

    @Test
    fun fullProfileIsComplete() {
        val result = ProfileCompletenessCalculator.calculate(user())
        assertEquals(100, result.percent)
        assertTrue(result.isComplete)
        assertNull(result.nextItem)
    }

    @Test
    fun freshSignUpOnlyHasName() {
        // Same shape as MockApiService.signUp: no department, year defaults to 1
        val result = ProfileCompletenessCalculator.calculate(
            user(department = "", year = 1, bio = "", photos = emptyList(), interests = emptyList())
        )
        assertEquals(15, result.percent)
        assertEquals(ProfileChecklistItem.STUDIES, result.nextItem)
        assertEquals(0, result.nextItem!!.setupStep)
    }

    @Test
    fun requiredOnlyProfileAsksForPhotoFirst() {
        val result = ProfileCompletenessCalculator.calculate(
            user(bio = "", photos = emptyList(), interests = emptyList())
        )
        assertEquals(40, result.percent)
        assertEquals(
            listOf(ProfileChecklistItem.PHOTO, ProfileChecklistItem.BIO, ProfileChecklistItem.INTERESTS),
            result.missing
        )
        assertEquals("Add a photo to get more matches", result.nextItem!!.tip)
        assertEquals(1, result.nextItem!!.setupStep)
    }

    @Test
    fun missingBioOnly() {
        val result = ProfileCompletenessCalculator.calculate(user(bio = "   "))
        assertEquals(80, result.percent)
        assertEquals("Add a bio to get more matches", result.nextItem!!.tip)
        assertEquals(0, result.nextItem!!.setupStep)
    }

    @Test
    fun blankPhotoAndInterestEntriesDoNotCount() {
        val result = ProfileCompletenessCalculator.calculate(user(photos = listOf(""), interests = listOf(" ")))
        assertEquals(listOf(ProfileChecklistItem.PHOTO, ProfileChecklistItem.INTERESTS), result.missing)
        assertEquals(60, result.percent)
    }

    @Test
    fun blankNameComesFirst() {
        val result = ProfileCompletenessCalculator.calculate(user(name = " "))
        assertEquals(ProfileChecklistItem.NAME, result.nextItem)
        assertEquals(85, result.percent)
    }

    @Test
    fun yearOutsideDepartmentDurationIsMissing() {
        // Reuses Phase 2's rule: year must be within the department's duration
        val result = ProfileCompletenessCalculator.calculate(user(department = "Software Engineering", year = 9))
        assertEquals(ProfileChecklistItem.STUDIES, result.nextItem)
    }

    @Test
    fun departmentOutsideKnownListStillCounts() {
        // e.g. an older Supabase row with a department the app's college list doesn't know
        val result = ProfileCompletenessCalculator.calculate(user(department = "Applied Physics", year = 2))
        assertTrue(result.isComplete)
    }

    @Test
    fun requiredItemsMatchPhase2Validation() {
        val samples = listOf(
            user(),
            user(name = ""),
            user(department = ""),
            user(department = "Medicine (MBBS)", year = 7),
            user(department = "Software Engineering", year = 0)
        )
        samples.forEach { u ->
            val requiredMissing = ProfileCompletenessCalculator.calculate(u).missing.any { it.required }
            val phase2Errors = validateRequiredProfileFields(
                name = u.name,
                college = collegeForDepartment(u.department),
                department = u.department,
                year = u.year,
                maxYear = 8.takeIf { u.department.isBlank() }
                    ?: com.dbuconnect.presentation.screens.setup.getDepartmentDuration(u.department)
            )
            assertEquals("mismatch for $u", !phase2Errors.isValid, requiredMissing)
        }
    }

    @Test
    fun nudgeStateHiddenWithoutUserOrWhenComplete() {
        assertNull(profileNudgeState(null, emptySet()))
        assertNull(profileNudgeState(user(), emptySet()))
    }

    @Test
    fun nudgeStateShowsPercentTipAndTargetStep() {
        val state = profileNudgeState(user(bio = "", photos = emptyList(), interests = emptyList()), emptySet())
        assertNotNull(state)
        assertEquals("u1", state!!.userId)
        assertEquals(40, state.percent)
        assertEquals("Add a photo to get more matches", state.tip)
        assertEquals(1, state.targetStep)
    }

    @Test
    fun dismissHidesNudgeForThatUserOnly() {
        val session = ProfileNudgeSession()
        val incomplete = user(bio = "")
        assertNotNull(profileNudgeState(incomplete, session.dismissedUserIds.value))

        session.dismiss("u1")
        session.dismiss("u1")
        assertEquals(setOf("u1"), session.dismissedUserIds.value)
        assertNull(profileNudgeState(incomplete, session.dismissedUserIds.value))

        // Another account on the same device still sees it
        assertNotNull(profileNudgeState(incomplete.copy(id = "u2"), session.dismissedUserIds.value))
    }

    @Test
    fun freshSessionShowsNudgeAgain() {
        // Dismissal is in memory only: a new session (new holder) starts empty
        assertFalse("u1" in ProfileNudgeSession().dismissedUserIds.value)
    }
}
