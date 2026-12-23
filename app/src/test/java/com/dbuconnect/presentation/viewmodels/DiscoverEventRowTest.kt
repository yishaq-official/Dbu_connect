package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class DiscoverEventRowTest {

    private val now = 1_700_000_000_000L
    private val hour = TimeUnit.HOURS.toMillis(1)

    private fun event(
        id: String,
        startOffsetHours: Long,
        endOffsetHours: Long? = startOffsetHours + 2,
        attendees: Int = 0
    ) = Event(
        id = id,
        title = id,
        description = "",
        dateTime = now + startOffsetHours * hour,
        endTime = endOffsetHours?.let { now + it * hour },
        location = "Campus",
        tags = emptyList(),
        attendeeCount = attendees
    )

    @Test
    fun `trending event comes first, then the rest soonest first`() {
        val row = buildDiscoverEventRow(
            listOf(
                event("later", 48, attendees = 3),
                event("popular", 72, attendees = 40),
                event("soon", 2, attendees = 5)
            ),
            nowMillis = now
        )

        assertEquals(listOf("popular", "soon", "later"), row.events.map { it.id })
        assertEquals("popular", row.trendingId)
    }

    @Test
    fun `attendee ties go to the sooner event`() {
        val row = buildDiscoverEventRow(
            listOf(event("b", 30, attendees = 10), event("a", 10, attendees = 10)),
            nowMillis = now
        )

        assertEquals("a", row.trendingId)
        assertEquals(listOf("a", "b"), row.events.map { it.id })
    }

    @Test
    fun `no trending badge when nobody has joined any event`() {
        val row = buildDiscoverEventRow(
            listOf(event("b", 20), event("a", 5)),
            nowMillis = now
        )

        assertNull(row.trendingId)
        assertEquals(listOf("a", "b"), row.events.map { it.id })
    }

    @Test
    fun `past events are left out and ongoing events stay`() {
        val row = buildDiscoverEventRow(
            listOf(
                event("past", -10, endOffsetHours = -8, attendees = 99),
                event("ongoing", -1, endOffsetHours = 1),
                event("upcoming", 5)
            ),
            nowMillis = now
        )

        assertEquals(listOf("ongoing", "upcoming"), row.events.map { it.id })
        assertNull(row.trendingId)
    }

    @Test
    fun `list holds at most 5 events and keeps the trending one`() {
        val events = (1..15).map { event("e$it", it.toLong()) } + event("hot", 100, attendees = 50)

        val row = buildDiscoverEventRow(events, nowMillis = now)

        assertEquals(5, DISCOVER_EVENT_LIST_LIMIT)
        assertEquals(DISCOVER_EVENT_LIST_LIMIT, row.events.size)
        assertEquals("hot", row.events.first().id)
        assertEquals((1..4).map { "e$it" }, row.events.drop(1).map { it.id })
    }

    @Test
    fun `each event appears once and empty input gives an empty row`() {
        val duplicated = listOf(event("a", 3), event("a", 3), event("b", 4))

        assertEquals(listOf("a", "b"), buildDiscoverEventRow(duplicated, nowMillis = now).events.map { it.id })
        assertTrue(buildDiscoverEventRow(emptyList(), nowMillis = now).isEmpty)
        assertTrue(buildDiscoverEventRow(listOf(event("a", 3)), nowMillis = now, limit = 0).isEmpty)
    }
}
