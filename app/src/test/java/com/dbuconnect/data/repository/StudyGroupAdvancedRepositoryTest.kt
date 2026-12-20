package com.dbuconnect.data.repository

import com.dbuconnect.data.api.MockApiService
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.models.StudyGroupInviteStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyGroupAdvancedRepositoryTest {

    private val sampleGroups = listOf(
        StudyGroup(
            id = "g_owned",
            title = "Algorithms Prep",
            courseCode = "CS204",
            department = "Computer Science",
            meetingTime = "Mon 4 PM",
            location = "Library",
            creatorId = "current_user",
            memberCount = 4,
            maxMembers = 8,
            isJoined = true
        ),
        StudyGroup(
            id = "g_joined",
            title = "Database Lab",
            courseCode = "IT204",
            department = "Information Technology",
            meetingTime = "Wed 3 PM",
            location = "ICT Lab 1",
            creatorId = "user_2",
            memberCount = 5,
            maxMembers = 8,
            isJoined = true
        ),
        StudyGroup(
            id = "g_explore",
            title = "Signals Review",
            courseCode = "ECE210",
            department = "Electrical and Computer Engineering",
            meetingTime = "Fri 2 PM",
            location = "Block B",
            creatorId = "user_3",
            memberCount = 3,
            maxMembers = 8,
            isJoined = false
        )
    )

    @Test
    fun `filterStudyGroups separates Explore Joined and Owned views`() {
        val explore = filterStudyGroups(
            groups = sampleGroups,
            viewFilter = StudyGroupViewFilter.EXPLORE,
            currentUserId = "current_user"
        )
        assertEquals(listOf("g_owned", "g_joined", "g_explore"), explore.map { it.id })

        val joined = filterStudyGroups(
            groups = sampleGroups,
            viewFilter = StudyGroupViewFilter.JOINED,
            currentUserId = "current_user"
        )
        assertEquals(listOf("g_owned", "g_joined"), joined.map { it.id })

        val owned = filterStudyGroups(
            groups = sampleGroups,
            viewFilter = StudyGroupViewFilter.OWNED,
            currentUserId = "current_user"
        )
        assertEquals(listOf("g_owned"), owned.map { it.id })
    }

    @Test
    fun `mock invite flow searches sends and updates pending state`() = runBlocking {
        val api = MockApiService()
        val initialInvites = api.getMyStudyGroupInvites().getOrThrow()
        assertTrue(initialInvites.isNotEmpty())

        val candidates = api.searchStudentsForInvite("sg_1", "").getOrThrow()
        val target = candidates.first { !it.isAlreadyMember && !it.hasPendingInvite }

        val sent = api.sendStudyGroupInvite("sg_1", target.userId).getOrThrow()
        assertEquals(StudyGroupInviteStatus.PENDING, sent.status)

        val updatedCandidates = api.searchStudentsForInvite("sg_1", target.username.ifBlank { target.name }).getOrThrow()
        assertTrue(updatedCandidates.first { it.userId == target.userId }.hasPendingInvite)
    }

    @Test
    fun `mock accept invite joins group and removes pending invite`() = runBlocking {
        val api = MockApiService()
        val pending = api.getMyStudyGroupInvites().getOrThrow().first()

        val accepted = api.respondStudyGroupInvite(pending.id, accept = true).getOrThrow()
        assertEquals(StudyGroupInviteStatus.ACCEPTED, accepted.status)

        val remaining = api.getMyStudyGroupInvites().getOrThrow()
        assertFalse(remaining.any { it.id == pending.id })

        val group = api.getStudyGroups().getOrThrow().first { it.id == pending.groupId }
        assertTrue(group.isJoined)
    }

    @Test
    fun `mock group messages support send reply and single pinned announcement`() = runBlocking {
        val api = MockApiService()
        val initial = api.getStudyGroupMessages("sg_1").getOrThrow()
        assertTrue(initial.any { it.isPinned })

        val sent = api.sendStudyGroupMessage(
            groupId = "sg_1",
            text = "@hanna_t let's start at 4:00 PM sharp",
            replyToId = initial.first().id,
            mentionedUsernames = listOf("hanna_t")
        ).getOrThrow()
        assertEquals(initial.first().id, sent.replyToId)
        assertEquals(listOf("hanna_t"), sent.mentionedUsernames)

        val pinned = api.pinStudyGroupMessage("sg_1", sent.id, pinned = true).getOrThrow()
        assertTrue(pinned.isPinned)

        val afterPin = api.getStudyGroupMessages("sg_1").getOrThrow()
        assertEquals(1, afterPin.count { it.isPinned })
        assertEquals(sent.id, afterPin.first { it.isPinned }.id)
    }
}
