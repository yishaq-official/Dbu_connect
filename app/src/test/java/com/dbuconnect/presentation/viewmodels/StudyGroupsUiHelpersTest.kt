package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.repository.filterStudyGroups
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyGroupsUiHelpersTest {

    private fun sampleGroup(
        id: String,
        title: String,
        courseCode: String = "CS204",
        department: String = "Computer Science",
        memberCount: Int = 4,
        maxMembers: Int = 8,
        isJoined: Boolean = false
    ) = StudyGroup(
        id = id,
        title = title,
        courseCode = courseCode,
        department = department,
        description = "Weekly problem solving session",
        meetingTime = "Tue • 4:00 PM",
        location = "Main Library",
        memberCount = memberCount,
        maxMembers = maxMembers,
        isJoined = isJoined
    )

    @Test
    fun `isStudyGroupFull returns true only when unjoined group is at or above capacity`() {
        val open = sampleGroup("1", "Open", memberCount = 5, maxMembers = 8, isJoined = false)
        val full = sampleGroup("2", "Full", memberCount = 8, maxMembers = 8, isJoined = false)
        val joinedAtCapacity = sampleGroup("3", "Joined Full", memberCount = 8, maxMembers = 8, isJoined = true)

        assertFalse(isStudyGroupFull(open))
        assertTrue(isStudyGroupFull(full))
        assertFalse(isStudyGroupFull(joinedAtCapacity))
    }

    @Test
    fun `formatStudyGroupMembershipMessage includes course code when present`() {
        assertEquals(
            "Joined CS204 • Algorithms",
            formatStudyGroupMembershipMessage("CS204", "Algorithms", joined = true)
        )
        assertEquals(
            "Left Algorithms",
            formatStudyGroupMembershipMessage("", "Algorithms", joined = false)
        )
    }

    @Test
    fun `mergeAvailableDepartments combines trims deduplicates and sorts`() {
        val groups = listOf(
            sampleGroup("1", "A", department = "  Robotics  "),
            sampleGroup("2", "B", department = ""),
            sampleGroup("3", "C", department = "Computer Science")
        )
        val merged = mergeAvailableDepartments(
            groups = groups,
            userDepartment = "Software Engineering",
            staticDepartments = listOf("Computer Science", "Mathematics")
        )
        assertEquals(
            listOf("Computer Science", "Mathematics", "Robotics", "Software Engineering"),
            merged
        )
    }

    @Test
    fun `filterStudyGroups supports combined department query and joined filters`() {
        val groups = listOf(
            sampleGroup("1", "Zebra Algorithms", courseCode = "CS204", department = "Computer Science", isJoined = false),
            sampleGroup("2", "Alpha Trees", courseCode = "CS204", department = "Computer Science", isJoined = true),
            sampleGroup("3", "Software Studio", courseCode = "SE301", department = "Software Engineering", isJoined = true)
        )

        val combined = filterStudyGroups(
            groups = groups,
            department = "computer science",
            courseQuery = "cs204",
            joinedOnly = false
        )
        assertEquals(listOf("2", "1"), combined.map { it.id })

        val joinedCs = filterStudyGroups(
            groups = groups,
            department = "Computer Science",
            courseQuery = "cs204",
            joinedOnly = true
        )
        assertEquals(listOf("2"), joinedCs.map { it.id })
    }
}
