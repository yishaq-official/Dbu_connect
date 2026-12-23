package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.ConnectionStatus
import com.dbuconnect.data.models.FilterSettings
import com.dbuconnect.data.models.ProfileCard
import com.dbuconnect.data.models.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoverRankingTest {

    private fun currentUser(
        department: String = "Computer Science",
        year: Int = 3,
        interests: List<String> = listOf("Technology", "Coffee", "Music")
    ) = User(
        id = "current_user",
        name = "Dani M.",
        age = 21,
        department = department,
        year = year,
        bio = "",
        photos = emptyList(),
        interests = interests,
        intent = "Friends"
    )

    private fun student(
        userId: String,
        name: String,
        department: String = "Economics",
        year: Int = 2,
        interests: List<String> = emptyList(),
        intent: String = "Friends",
        bio: String = "DBU student",
        status: ConnectionStatus = ConnectionStatus.NONE,
        isHidden: Boolean = false
    ) = ProfileCard(
        id = "card_$userId",
        userId = userId,
        photoUrl = "",
        name = name,
        age = 21,
        department = department,
        year = year,
        interests = interests,
        bio = bio,
        intent = intent,
        connectionStatus = status,
        isHidden = isHidden
    )

    @Test
    fun `filterAndRankStudents prioritizes incoming requests same department year and shared interests`() {
        val me = currentUser()
        val otherDept = student("u1", "Zebra", department = "Economics", year = 2)
        val sameDept = student("u2", "Abel", department = "Computer Science", year = 3, interests = listOf("Technology", "Coffee"))
        val incomingReq = student("u3", "Senait", department = "Law", year = 4, status = ConnectionStatus.REQUEST_RECEIVED)
        val hiddenStudent = student("u4", "Hidden", department = "Computer Science", year = 3, isHidden = true)

        val ranked = filterAndRankStudents(
            students = listOf(otherDept, sameDept, incomingReq, hiddenStudent),
            currentUser = me
        )

        assertEquals(listOf("u3", "u2", "u1"), ranked.map { it.userId })
        assertFalse(ranked.any { it.userId == "u4" })
    }

    @Test
    fun `filterAndRankStudents filters by searchQuery and quickFilter accurately`() {
        val me = currentUser()
        val students = listOf(
            student("u1", "Kirubel Worku", department = "Computer Science", year = 3, interests = listOf("Algorithms"), intent = "Study Buddy"),
            student("u2", "Gelila Birhanu", department = "Medicine (MBBS)", year = 3, status = ConnectionStatus.CONNECTED),
            student("u3", "Kidist Lemma", department = "Environmental Science", year = 2, bio = "Green campus hiking")
        )

        val searchByBio = filterAndRankStudents(students, me, searchQuery = "hiking")
        assertEquals(listOf("u3"), searchByBio.map { it.userId })

        val searchByInterest = filterAndRankStudents(students, me, searchQuery = "algorithms")
        assertEquals(listOf("u1"), searchByInterest.map { it.userId })

        val myDeptOnly = filterAndRankStudents(students, me, quickFilter = DiscoverQuickFilter.MY_DEPARTMENT)
        assertEquals(listOf("u1"), myDeptOnly.map { it.userId })

        val sameYearOnly = filterAndRankStudents(students, me, quickFilter = DiscoverQuickFilter.SAME_YEAR)
        assertEquals(listOf("u1", "u2"), sameYearOnly.map { it.userId })

        val studyBuddiesOnly = filterAndRankStudents(students, me, quickFilter = DiscoverQuickFilter.STUDY_BUDDIES)
        assertEquals(listOf("u1"), studyBuddiesOnly.map { it.userId })

        val friendsOnly = filterAndRankStudents(students, me, quickFilter = DiscoverQuickFilter.FRIENDS)
        assertEquals(listOf("u2"), friendsOnly.map { it.userId })
    }

    @Test
    fun `filterAndRankStudents keeps hidden year and senior students under default filter`() {
        val me = currentUser()
        val hiddenYearStudent = student("u_hidden_yr", "Sami", department = "", year = 0)
        val medSixthYear = student("u_med6", "Hanna", department = "Medicine (MBBS)", year = 6)

        val defaultRanked = filterAndRankStudents(
            students = listOf(hiddenYearStudent, medSixthYear),
            currentUser = me,
            filterSettings = FilterSettings()
        )
        assertEquals(listOf("u_med6", "u_hidden_yr"), defaultRanked.map { it.userId })

        val narrowedYearRange = filterAndRankStudents(
            students = listOf(hiddenYearStudent, medSixthYear),
            currentUser = me,
            filterSettings = FilterSettings(yearRange = 2..4)
        )
        assertTrue(narrowedYearRange.isEmpty())
    }

    @Test
    fun `buildDiscoverSections splits the rest into department and explore rows and collapses when filtered`() {
        val me = currentUser()
        val students = (1..9).map { index ->
            student(
                userId = "u$index",
                name = "Student $index",
                department = if (index <= 3) "Computer Science" else "Engineering",
                year = if (index % 2 == 0) 3 else 2,
                interests = if (index <= 4) listOf("Technology") else listOf("Sports"),
                status = ConnectionStatus.CONNECTED
            )
        }

        val rows = buildDiscoverSections(students, me)
        assertTrue(rows.recommended.isEmpty())
        assertEquals(listOf("u1", "u2", "u3").sorted(), rows.departmentStudents.map { it.userId }.sorted())
        assertEquals(6, rows.exploreStudents.size)
        assertTrue(rows.exploreStudents.none { it.department == "Computer Science" })
        assertTrue(rows.matchingStudents.isEmpty())

        val allIds = (rows.departmentStudents + rows.exploreStudents).map { it.userId }
        assertEquals(9, allIds.toSet().size)

        val searched = buildDiscoverSections(
            students = students,
            currentUser = me,
            searchQuery = "Student",
            filterSettings = FilterSettings()
        )
        assertTrue(searched.departmentStudents.isEmpty())
        assertTrue(searched.exploreStudents.isEmpty())
        assertEquals(9, searched.matchingStudents.size)
    }

    @Test
    fun `recommended puts same department first, then shared interests, and leaves out friends`() {
        val me = currentUser()
        val students = listOf(
            student("u1", "Other", department = "Economics", year = 2),
            student("u2", "Interests", department = "Economics", year = 2, interests = listOf("Coffee")),
            student("u3", "SameDept", department = "Computer Science", year = 2),
            student("u4", "Friend", department = "Computer Science", year = 3, status = ConnectionStatus.CONNECTED)
        )

        val sections = buildDiscoverSections(students, me)

        assertEquals(listOf("u3", "u2", "u1"), sections.recommended.map { it.userId })
    }

    @Test
    fun `recommended shows at most 10 students and keeps the best ranked`() {
        val me = currentUser()
        val students = (1..14).map { index ->
            student(
                userId = "u$index",
                name = "Student %02d".format(index),
                department = if (index <= 4) "Computer Science" else "Economics"
            )
        }

        val recommended = buildDiscoverSections(students, me).recommended

        assertEquals(DISCOVER_ROW_LIMIT, recommended.size)
        assertEquals(listOf("u1", "u2", "u3", "u4"), recommended.take(4).map { it.userId })
        assertEquals(recommended.size, recommended.map { it.userId }.toSet().size)
    }

    @Test
    fun `recommended is empty while searching or filtering`() {
        val me = currentUser()
        val students = listOf(student("u1", "Abel"), student("u2", "Hanna"))

        assertTrue(buildDiscoverSections(students, me, searchQuery = "Abel").recommended.isEmpty())
        assertTrue(
            buildDiscoverSections(students, me, quickFilter = DiscoverQuickFilter.STUDY_BUDDIES)
                .recommended.isEmpty()
        )
    }

    @Test
    fun `no student appears in more than one section`() {
        val me = currentUser()
        val students = (1..20).map { index ->
            student(
                userId = "u$index",
                name = "Student %02d".format(index),
                department = if (index % 3 == 0) "Computer Science" else "Economics",
                status = if (index % 4 == 0) ConnectionStatus.CONNECTED else ConnectionStatus.NONE
            )
        }

        val sections = buildDiscoverSections(students, me)
        val shown = sections.recommended + sections.departmentStudents + sections.exploreStudents

        assertEquals(20, shown.size)
        assertEquals(20, shown.map { it.userId }.toSet().size)
        assertTrue(sections.departmentStudents.all { it.department == "Computer Science" })
        assertTrue(sections.exploreStudents.none { it.department == "Computer Science" })
    }

    @Test
    fun `recommendedStudents respects the limit`() {
        val ranked = (1..5).map { student("u$it", "Student $it") }

        assertEquals(listOf("u1", "u2"), recommendedStudents(ranked, limit = 2).map { it.userId })
        assertTrue(recommendedStudents(ranked, limit = 0).isEmpty())
    }

    @Test
    fun `department and explore rows show at most 10 students each`() {
        val me = currentUser()
        val students = (1..30).map { index ->
            student(
                userId = "u$index",
                name = "Student %02d".format(index),
                department = if (index <= 15) "Computer Science" else "Economics",
                status = ConnectionStatus.CONNECTED
            )
        }

        val sections = buildDiscoverSections(students, me)

        assertEquals(DISCOVER_ROW_LIMIT, sections.departmentStudents.size)
        assertEquals(DISCOVER_ROW_LIMIT, sections.exploreStudents.size)
        assertEquals(30, sections.allMatchingStudents.size)
    }

    @Test
    fun `searching or filtering shows only the matching list and clearing brings the rows back`() {
        val me = currentUser()
        val students = listOf(
            student("u1", "Abel", department = "Computer Science"),
            student("u2", "Hanna", department = "Economics", intent = "Study Buddies"),
            student("u3", "Liya", department = "Computer Science", status = ConnectionStatus.CONNECTED),
            student("u4", "Mekdes", department = "Law", status = ConnectionStatus.CONNECTED)
        )

        val searched = buildDiscoverSections(students, me, searchQuery = "Hanna")
        assertEquals(listOf("u2"), searched.matchingStudents.map { it.userId })
        assertTrue(searched.recommended.isEmpty())
        assertTrue(searched.departmentStudents.isEmpty())
        assertTrue(searched.exploreStudents.isEmpty())

        val filtered = buildDiscoverSections(students, me, quickFilter = DiscoverQuickFilter.FRIENDS)
        assertEquals(listOf("u3", "u4"), filtered.matchingStudents.map { it.userId })
        assertTrue(filtered.recommended.isEmpty())

        val cleared = buildDiscoverSections(students, me, searchQuery = "  ", quickFilter = DiscoverQuickFilter.ALL)
        assertTrue(cleared.matchingStudents.isEmpty())
        assertEquals(listOf("u1", "u2"), cleared.recommended.map { it.userId })
        assertEquals(listOf("u3"), cleared.departmentStudents.map { it.userId })
        assertEquals(listOf("u4"), cleared.exploreStudents.map { it.userId })
    }

    @Test
    fun `the connected students quick filter is labelled Connections`() {
        assertEquals("Connections", DiscoverQuickFilter.FRIENDS.label)
    }

    @Test
    fun `without a department everyone goes to Explore Campus`() {
        val me = currentUser(department = "")
        val students = listOf(
            student("u1", "Abel", department = "Computer Science", status = ConnectionStatus.CONNECTED),
            student("u2", "Hanna", department = "Law (LLB)", status = ConnectionStatus.CONNECTED)
        )

        val sections = buildDiscoverSections(students, me)

        assertTrue(sections.departmentStudents.isEmpty())
        assertEquals(listOf("u1", "u2"), sections.exploreStudents.map { it.userId })
    }
}
