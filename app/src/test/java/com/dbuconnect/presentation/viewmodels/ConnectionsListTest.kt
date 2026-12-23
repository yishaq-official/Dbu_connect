package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.ConnectionStatus
import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.ProfileCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionsListTest {

    private fun match(
        id: String,
        userA: String,
        userB: String,
        name: String,
        photo: String = "https://img/$id",
        online: Boolean = false,
        createdAt: Long = 0L
    ) = Match(
        id = id,
        userAId = userA,
        userBId = userB,
        userName = name,
        userPhotoUrl = photo,
        createdAt = createdAt,
        isOnline = online
    )

    private fun entries(count: Int): List<ConnectionEntry> = (1..count).map {
        ConnectionEntry(
            chatId = "m$it",
            userId = "u$it",
            name = "Person $it",
            photoUrl = "",
            department = "",
            isOnline = false,
            card = null
        )
    }

    private fun card(userId: String, name: String, department: String, photo: String = "https://card/$userId") =
        ProfileCard(
            id = "card_$userId",
            userId = userId,
            photoUrl = photo,
            name = name,
            age = 21,
            department = department,
            year = 3,
            interests = emptyList()
        )

    @Test
    fun `friend is the other side of the match and takes the department from the cached card`() {
        val result = buildConnections(
            matches = listOf(match("m1", userA = "u2", userB = "me", name = "Abel Tekle", online = true)),
            cards = listOf(card("u2", "Abel Tekle", "Software Engineering")),
            currentUserId = "me"
        )

        val entry = result.single()
        assertEquals("m1", entry.chatId)
        assertEquals("u2", entry.userId)
        assertEquals("Abel Tekle", entry.name)
        assertEquals("https://img/m1", entry.photoUrl)
        assertEquals("Software Engineering", entry.department)
        assertTrue(entry.isOnline)
        assertEquals("card_u2", entry.card?.id)
    }

    @Test
    fun `department is empty and card is null when the student card is not cached`() {
        val entry = buildConnections(
            matches = listOf(match("m1", userA = "me", userB = "u3", name = "Gelila Birhanu")),
            cards = emptyList(),
            currentUserId = "me"
        ).single()

        assertEquals("u3", entry.userId)
        assertEquals("", entry.department)
        assertNull(entry.card)
    }

    @Test
    fun `blank match photo and name fall back to the card`() {
        val entry = buildConnections(
            matches = listOf(match("m1", userA = "me", userB = "u4", name = "", photo = "")),
            cards = listOf(card("u4", "Naod Kassahun", "Law", photo = "https://card/naod")),
            currentUserId = "me"
        ).single()

        assertEquals("Naod Kassahun", entry.name)
        assertEquals("https://card/naod", entry.photoUrl)
    }

    @Test
    fun `unknown current user picks the side that has a cached card`() {
        val entry = buildConnections(
            matches = listOf(match("m1", userA = "u5", userB = "admin_user", name = "Bethlehem Kassahun")),
            cards = listOf(card("u5", "Bethlehem Kassahun", "Medicine")),
            currentUserId = null
        ).single()

        assertEquals("u5", entry.userId)
        assertEquals("Medicine", entry.department)
    }

    @Test
    fun `newest connection comes first and the year comes from the cached card`() {
        val result = buildConnections(
            matches = listOf(
                match("m1", userA = "me", userB = "u1", name = "Old", createdAt = 100L),
                match("m2", userA = "me", userB = "u2", name = "Newest", createdAt = 300L),
                match("m3", userA = "me", userB = "u3", name = "Middle", createdAt = 200L)
            ),
            cards = listOf(card("u2", "Newest", "Law")),
            currentUserId = "me"
        )

        assertEquals(listOf("Newest", "Middle", "Old"), result.map { it.name })
        assertEquals(3, result.first().year)
        assertEquals(300L, result.first().connectedAt)
        assertEquals(0, result.last().year)
    }

    @Test
    fun `a person matched twice appears once, with the newest match`() {
        val result = buildConnections(
            matches = listOf(
                match("old", userA = "me", userB = "u1", name = "Abel", createdAt = 100L),
                match("new", userA = "u1", userB = "me", name = "Abel", createdAt = 500L)
            ),
            cards = emptyList(),
            currentUserId = "me"
        )

        assertEquals(listOf("new"), result.map { it.chatId })
    }

    @Test
    fun `first half goes in the row and the rest in the grid, each person once`() {
        val six = splitConnections(entries(6), isSearching = false)
        assertEquals(listOf("u1", "u2", "u3"), six.row.map { it.userId })
        assertEquals(listOf("u4", "u5", "u6"), six.grid.map { it.userId })

        val five = splitConnections(entries(5), isSearching = false)
        assertEquals(listOf("u1", "u2", "u3"), five.row.map { it.userId })
        assertEquals(listOf("u4", "u5"), five.grid.map { it.userId })
        assertEquals(5, (five.row + five.grid).map { it.userId }.toSet().size)
    }

    @Test
    fun `three people or fewer, or searching, show only the grid`() {
        assertEquals(3, CONNECTIONS_GRID_ONLY_MAX)
        listOf(0, 1, 3).forEach { count ->
            val layout = splitConnections(entries(count), isSearching = false)
            assertTrue(layout.row.isEmpty())
            assertEquals(count, layout.grid.size)
        }

        val searching = splitConnections(entries(8), isSearching = true)
        assertTrue(searching.row.isEmpty())
        assertEquals(8, searching.grid.size)

        assertEquals(2, splitConnections(entries(4), isSearching = false).row.size)
    }

    @Test
    fun `each friend appears once and ties are sorted by name`() {
        val result = buildConnections(
            matches = listOf(
                match("m1", userA = "me", userB = "u2", name = "zelalem"),
                match("m2", userA = "me", userB = "u3", name = "Abel"),
                match("m3", userA = "u2", userB = "me", name = "zelalem")
            ),
            cards = emptyList(),
            currentUserId = "me"
        )

        assertEquals(listOf("Abel", "zelalem"), result.map { it.name })
        assertEquals("m1", result.last().chatId)
    }

    @Test
    fun `profile card for a friend with a cached card keeps its details and is connected`() {
        val cached = card("u2", "Abel Tekle", "Software Engineering")
            .copy(connectionStatus = ConnectionStatus.REQUEST_SENT, pendingRequestId = "req_1", bio = "Hi")
        val entry = buildConnections(
            matches = listOf(match("m1", userA = "me", userB = "u2", name = "Abel Tekle")),
            cards = listOf(cached),
            currentUserId = "me"
        ).single()

        val profile = entry.toProfileCard()

        assertEquals("card_u2", profile.id)
        assertEquals("Hi", profile.bio)
        assertEquals(ConnectionStatus.CONNECTED, profile.connectionStatus)
        assertNull(profile.pendingRequestId)
    }

    @Test
    fun `profile card for a friend without a cached card is built from the match`() {
        val entry = buildConnections(
            matches = listOf(match("m1", userA = "me", userB = "u3", name = "Gelila Birhanu")),
            cards = emptyList(),
            currentUserId = "me"
        ).single()

        val profile = entry.toProfileCard()

        assertEquals("u3", profile.userId)
        assertEquals("Gelila Birhanu", profile.name)
        assertEquals("https://img/m1", profile.photoUrl)
        assertEquals("", profile.department)
        assertEquals(0, profile.age)
        assertEquals(ConnectionStatus.CONNECTED, profile.connectionStatus)
    }

    @Test
    fun `query matches name or department and ignores case and spaces`() {
        val matches = listOf(
            match("m1", userA = "me", userB = "u2", name = "Abel Tekle"),
            match("m2", userA = "me", userB = "u3", name = "Gelila Birhanu")
        )
        val cards = listOf(card("u2", "Abel Tekle", "Software Engineering"), card("u3", "Gelila Birhanu", "Law"))

        assertEquals(listOf("Abel Tekle"), buildConnections(matches, cards, "me", "  abel ").map { it.name })
        assertEquals(listOf("Gelila Birhanu"), buildConnections(matches, cards, "me", "LAW").map { it.name })
        assertTrue(buildConnections(matches, cards, "me", "physics").isEmpty())
    }
}
