package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.api.MockApiService
import com.dbuconnect.data.models.Notification
import com.dbuconnect.data.models.NotificationPreferences
import com.dbuconnect.data.models.NotificationType
import com.dbuconnect.data.models.filterNotificationsByPreferences
import com.dbuconnect.data.models.normalizeUsername
import com.dbuconnect.data.models.suggestUsernameFromName
import com.dbuconnect.data.models.validateUsernameFormat
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileValidationAndPrefsTest {

    @Test
    fun `validateEditedProfileFields accepts valid profile details`() {
        val result = validateEditedProfileFields(
            name = "Abebe Kebede",
            department = "Computer Science",
            age = 21,
            bio = "Enjoying algorithms and campus coding clubs."
        )

        assertTrue(result.isValid)
        assertNull(result.nameError)
        assertNull(result.departmentError)
        assertNull(result.ageError)
        assertNull(result.bioError)
    }

    @Test
    fun `validateEditedProfileFields flags invalid name, department, age, and overlong bio`() {
        val result = validateEditedProfileFields(
            name = " ",
            department = "",
            age = 15,
            bio = "a".repeat(161)
        )

        assertFalse(result.isValid)
        assertEquals("Enter your full name", result.nameError)
        assertEquals("Select your department", result.departmentError)
        assertEquals("Enter an age between 16 and 65", result.ageError)
        assertEquals("Keep bio under 160 characters", result.bioError)
    }

    @Test
    fun `validateEditedProfileFields enforces name length and age bounds`() {
        val shortName = validateEditedProfileFields("A", "Software Engineering", 16, "")
        assertEquals("Name must be at least 2 characters", shortName.nameError)
        assertNull(shortName.ageError)
        assertNull(shortName.bioError)

        val longName = validateEditedProfileFields("X".repeat(61), "Software Engineering", 65, "a".repeat(160))
        assertEquals("Keep name under 60 characters", longName.nameError)
        assertNull(longName.ageError)
        assertNull(longName.bioError)

        val upperAgeError = validateEditedProfileFields("Dawit", "Law (LLB)", 66, "Bio")
        assertNotNull(upperAgeError.ageError)
    }

    @Test
    fun `filterNotificationsByPreferences mutes only disabled categories`() {
        val allTypes = listOf(
            sampleNotification("1", NotificationType.NEW_MESSAGE),
            sampleNotification("2", NotificationType.FRIEND_REQUEST),
            sampleNotification("3", NotificationType.PROFILE_LIKED),
            sampleNotification("4", NotificationType.REQUEST_ACCEPTED),
            sampleNotification("5", NotificationType.MUTUAL_LIKE),
            sampleNotification("6", NotificationType.EVENT_REMINDER),
            sampleNotification("7", NotificationType.INCOMING_CALL)
        )

        val onlyMessagesAndCalls = filterNotificationsByPreferences(
            notifications = allTypes,
            prefs = NotificationPreferences(
                directMessages = true,
                friendRequests = false,
                requestAccepted = false,
                eventsAndGroups = false
            )
        )
        assertEquals(listOf("1", "7"), onlyMessagesAndCalls.map { it.id })

        val noMessagesOrEvents = filterNotificationsByPreferences(
            notifications = allTypes,
            prefs = NotificationPreferences(
                directMessages = false,
                friendRequests = true,
                requestAccepted = true,
                eventsAndGroups = false
            )
        )
        assertEquals(listOf("2", "3", "4", "5", "7"), noMessagesOrEvents.map { it.id })
    }

    @Test
    fun `filterNotificationsByPreferences keeps all categories when enabled`() {
        val sample = listOf(
            sampleNotification("1", NotificationType.NEW_MESSAGE),
            sampleNotification("2", NotificationType.FRIEND_REQUEST),
            sampleNotification("3", NotificationType.REQUEST_ACCEPTED),
            sampleNotification("4", NotificationType.EVENT_REMINDER)
        )

        val filtered = filterNotificationsByPreferences(sample, NotificationPreferences())
        assertEquals(4, filtered.size)
    }

    @Test
    fun `username normalization, validation, suggestion, and mock availability check work cleanly`() = runBlocking {
        assertEquals("abebe_cs", normalizeUsername("  @Abebe_CS  "))
        assertNull(validateUsernameFormat("@abebe_cs3"))
        assertEquals("Choose a @username", validateUsernameFormat(" "))
        assertEquals("Username must be at least 3 characters", validateUsernameFormat("ab"))
        assertEquals("Username must start with a letter (a-z)", validateUsernameFormat("1abebe"))
        assertEquals(
            "Use lowercase letters, numbers, or underscores only",
            validateUsernameFormat("abebe-cs")
        )

        assertEquals("abebe_kebede", suggestUsernameFromName("Abebe Kebede!"))
        assertEquals("u_123", suggestUsernameFromName("123"))

        val mockApi = MockApiService()
        assertFalse(mockApi.isUsernameAvailable("abel_tekle").getOrThrow())
        assertTrue(mockApi.isUsernameAvailable("new_dbu_handle").getOrThrow())
    }

    private fun sampleNotification(id: String, type: NotificationType) = Notification(
        id = id,
        type = type,
        title = "Title $id",
        message = "Body $id",
        timestamp = 1_000L
    )
}
