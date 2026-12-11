package com.dbuconnect.presentation.viewmodels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateStudyGroupValidationTest {

    @Test
    fun `validateStudyGroupForm flags all blank required fields`() {
        val result = validateStudyGroupForm(StudyGroupFormState())

        assertNull(result.validInput)
        assertTrue(result.errors.hasErrors)
        assertEquals("Enter a study group title", result.errors.titleError)
        assertEquals("Enter a course code or name", result.errors.courseCodeError)
        assertEquals("Select a department", result.errors.departmentError)
        assertEquals("Enter a meeting day and time", result.errors.meetingTimeError)
        assertEquals("Enter a meeting location", result.errors.locationError)
        assertNull(result.errors.maxMembersError)
        assertNull(result.errors.descriptionError)
    }

    @Test
    fun `validateStudyGroupForm rejects whitespace-only inputs and short titles`() {
        val result = validateStudyGroupForm(
            StudyGroupFormState(
                title = "  AI ",
                courseCode = "   ",
                department = "\t ",
                meetingTime = "   ",
                location = "  ",
                description = "x".repeat(MAX_STUDY_GROUP_DESCRIPTION_LENGTH + 1)
            )
        )

        assertNull(result.validInput)
        assertEquals("Title must be at least 3 characters", result.errors.titleError)
        assertEquals("Enter a course code or name", result.errors.courseCodeError)
        assertEquals("Select a department", result.errors.departmentError)
        assertEquals("Enter a meeting day and time", result.errors.meetingTimeError)
        assertEquals("Enter a meeting location", result.errors.locationError)
        assertEquals(
            "Keep description under $MAX_STUDY_GROUP_DESCRIPTION_LENGTH characters",
            result.errors.descriptionError
        )
    }

    @Test
    fun `validateStudyGroupForm normalizes inputs and defaults blank member limit to 8`() {
        val result = validateStudyGroupForm(
            StudyGroupFormState(
                title = "  Algorithms Midterm Prep  ",
                courseCode = "  cs204 ",
                department = " Computer Science ",
                description = "  Trees and graph problems  ",
                meetingTime = " Tue & Thu • 4:30 PM ",
                location = " Main Library, Room 4 ",
                maxMembersInput = "   "
            )
        )

        assertFalse(result.errors.hasErrors)
        val valid = result.validInput
        assertNotNull(valid)
        assertEquals("Algorithms Midterm Prep", valid?.title)
        assertEquals("CS204", valid?.courseCode)
        assertEquals("Computer Science", valid?.department)
        assertEquals("Trees and graph problems", valid?.description)
        assertEquals("Tue & Thu • 4:30 PM", valid?.meetingTime)
        assertEquals("Main Library, Room 4", valid?.location)
        assertEquals(DEFAULT_STUDY_GROUP_MAX_MEMBERS, valid?.maxMembers)
    }

    @Test
    fun `parseOptionalMemberLimit rejects invalid non-numeric and out-of-range values`() {
        val expectedError =
            "Enter a whole number between $MIN_STUDY_GROUP_MAX_MEMBERS and $MAX_STUDY_GROUP_MAX_MEMBERS"

        listOf("0", "1", "101", "-5", "abc", "12.5").forEach { invalid ->
            val (parsed, error) = parseOptionalMemberLimit(invalid)
            assertNull("Expected null limit for $invalid", parsed)
            assertEquals("Expected range error for $invalid", expectedError, error)
        }

        val (minParsed, minError) = parseOptionalMemberLimit("2")
        assertEquals(2, minParsed)
        assertNull(minError)

        val (maxParsed, maxError) = parseOptionalMemberLimit("100")
        assertEquals(100, maxParsed)
        assertNull(maxError)
    }
}
