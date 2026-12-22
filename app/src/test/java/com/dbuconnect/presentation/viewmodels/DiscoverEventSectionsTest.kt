package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class DiscoverEventSectionsTest {

    private val now = 1_700_000_000_000L
    private val hour = TimeUnit.HOURS.toMillis(1)

    private fun event(
        id: String,
        startOffsetHours: Long,
        endOffsetHours: Long? = startOffsetHours + 2,
        attendees: Int = 0,
        title: String = id
    ) = Event(
        id = id,
        title = title,
        description = "",
        dateTime = now + startOffsetHours * hour,
        endTime = endOffsetHours?.let { now + it * hour },
        location = "Campus",
        tags = emptyList(),
        attendeeCount = attendees
    )

    private fun DiscoverEventSections.allIds(): List<String> =
        listOfNotNull(trending?.id) + featured.map { it.id } + upcoming.map { it.id }

    @Test
    fun `trending is the upcoming event with the most attendees`() {
        val sections = buildDiscoverEventSections(
            events = listOf(
                event("soon", startOffsetHours = 1, attendees = 10),
                event("popular", startOffsetHours = 48, attendees = 142),
                event("later", startOffsetHours = 72, attendees = 30)
            ),
            nowMillis = now
        )

        assertEquals("popular", sections.trending?.id)
    }

    @Test
    fun `attendee ties go to the event that starts sooner`() {
        val sections = buildDiscoverEventSections(
            events = listOf(
                event("later", startOffsetHours = 50, attendees = 20),
                event("sooner", startOffsetHours = 5, attendees = 20)
            ),
            nowMillis = now
        )

        assertEquals("sooner", sections.trending?.id)
    }

    @Test
    fun `past events are excluded even when they have the most attendees`() {
        val sections = buildDiscoverEventSections(
            events = listOf(
                event("past", startOffsetHours = -10, endOffsetHours = -8, attendees = 500),
                event("upcoming", startOffsetHours = 3, attendees = 5)
            ),
            nowMillis = now
        )

        assertEquals("upcoming", sections.trending?.id)
        assertEquals(listOf("upcoming"), sections.allIds())
    }

    @Test
    fun `ongoing events stay and can be trending`() {
        val sections = buildDiscoverEventSections(
            events = listOf(
                event("ongoing", startOffsetHours = -1, endOffsetHours = 2, attendees = 80),
                event("tomorrow", startOffsetHours = 24, attendees = 10)
            ),
            nowMillis = now
        )

        assertEquals("ongoing", sections.trending?.id)
    }

    @Test
    fun `no trending event when nobody has joined any event`() {
        val sections = buildDiscoverEventSections(
            events = listOf(
                event("b", startOffsetHours = 10),
                event("a", startOffsetHours = 5),
                event("c", startOffsetHours = 20)
            ),
            nowMillis = now
        )

        assertNull(sections.trending)
        assertEquals(listOf("a", "b"), sections.featured.map { it.id })
        assertEquals(listOf("c"), sections.upcoming.map { it.id })
    }

    @Test
    fun `featured and upcoming are soonest first without the trending event`() {
        val sections = buildDiscoverEventSections(
            events = listOf(
                event("e4", startOffsetHours = 40, attendees = 1),
                event("top", startOffsetHours = 30, attendees = 99),
                event("e1", startOffsetHours = 2, attendees = 3),
                event("e5", startOffsetHours = 50),
                event("e2", startOffsetHours = 10),
                event("e3", startOffsetHours = 20, attendees = 7)
            ),
            nowMillis = now
        )

        assertEquals("top", sections.trending?.id)
        assertEquals(listOf("e1", "e2"), sections.featured.map { it.id })
        assertEquals(listOf("e3", "e4", "e5"), sections.upcoming.map { it.id })
    }

    @Test
    fun `no event appears in more than one section`() {
        val events = (1..8).map { event("e$it", startOffsetHours = it * 3L, attendees = it % 3) }

        val ids = buildDiscoverEventSections(events, nowMillis = now).allIds()

        assertEquals(ids.distinct(), ids)
        assertEquals(events.size, ids.size)
    }

    @Test
    fun `featured count is respected and handles fewer events`() {
        val events = listOf(
            event("top", startOffsetHours = 1, attendees = 9),
            event("only", startOffsetHours = 2)
        )

        val sections = buildDiscoverEventSections(events, nowMillis = now, featuredCount = 3)

        assertEquals(listOf("only"), sections.featured.map { it.id })
        assertTrue(sections.upcoming.isEmpty())
    }

    @Test
    fun `empty or all past input gives empty sections`() {
        assertTrue(buildDiscoverEventSections(emptyList(), nowMillis = now).isEmpty)

        val allPast = listOf(event("old", startOffsetHours = -30, endOffsetHours = -28, attendees = 40))
        assertTrue(buildDiscoverEventSections(allPast, nowMillis = now).isEmpty)
    }
}
