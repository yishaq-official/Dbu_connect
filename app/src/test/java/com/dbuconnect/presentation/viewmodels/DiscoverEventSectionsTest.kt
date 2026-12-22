package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.RsvpStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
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
    fun `upcoming list is capped and keeps the soonest events`() {
        val events = (1..12).map { event("e$it", startOffsetHours = it.toLong()) }

        val sections = buildDiscoverEventSections(events, nowMillis = now)

        assertNull(sections.trending)
        assertEquals(listOf("e1", "e2"), sections.featured.map { it.id })
        assertEquals(DISCOVER_UPCOMING_EVENT_LIMIT, sections.upcoming.size)
        assertEquals(listOf("e3", "e4", "e5", "e6", "e7"), sections.upcoming.map { it.id })

        val custom = buildDiscoverEventSections(events, nowMillis = now, upcomingLimit = 2)
        assertEquals(listOf("e3", "e4"), custom.upcoming.map { it.id })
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

    private val utc = TimeZone.getTimeZone("UTC")

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance(utc, Locale.US).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    private fun timeLabel(start: Long, end: Long?, now: Long) =
        formatDiscoverEventTime(start, end, nowMillis = now, timeZone = utc, locale = Locale.US)

    @Test
    fun `time label uses Today and Tomorrow with same day end time`() {
        val now = utcMillis(2026, 12, 22, 9)

        assertEquals(
            "Today, 4:00 PM",
            timeLabel(utcMillis(2026, 12, 22, 16), null, now)
        )
        assertEquals(
            "Tomorrow, 2:00 PM - 6:00 PM",
            timeLabel(utcMillis(2026, 12, 23, 14), utcMillis(2026, 12, 23, 18), now)
        )
    }

    @Test
    fun `time label uses weekday within a week and short date after`() {
        val now = utcMillis(2026, 12, 22, 9) // Tuesday

        assertEquals("Friday, 6:00 PM", timeLabel(utcMillis(2026, 12, 25, 18), null, now))
        assertEquals("Wed, Dec 30, 10:30 AM", timeLabel(utcMillis(2026, 12, 30, 10, 30), null, now))
        assertEquals("Fri, Jan 8, 2027, 9:00 AM", timeLabel(utcMillis(2027, 1, 8, 9), null, now))
    }

    @Test
    fun `time label for ongoing and multi day events`() {
        val now = utcMillis(2026, 12, 22, 15)

        assertEquals(
            "Happening now, until 6:00 PM",
            timeLabel(utcMillis(2026, 12, 22, 14), utcMillis(2026, 12, 22, 18), now)
        )
        assertEquals(
            "Happening now",
            timeLabel(utcMillis(2026, 12, 22, 14), utcMillis(2026, 12, 24, 18), now)
        )
        // Multi-day upcoming event: only the start time is shown.
        assertEquals(
            "Tomorrow, 9:00 AM",
            timeLabel(utcMillis(2026, 12, 23, 9), utcMillis(2026, 12, 25, 17), now)
        )
    }

    @Test
    fun `info line skips blank organizer and location`() {
        assertEquals(
            "Organized by Engineering Club • Tomorrow, 2:00 PM • Main Auditorium",
            discoverEventInfoLine("Engineering Club", "Tomorrow, 2:00 PM", "Main Auditorium")
        )
        assertEquals("Today, 4:00 PM • Library Hall", discoverEventInfoLine("  ", "Today, 4:00 PM", "Library Hall"))
        assertEquals("Today, 4:00 PM", discoverEventInfoLine("", "Today, 4:00 PM", ""))
    }

    @Test
    fun `organizer label is empty for blank organizer`() {
        assertEquals("Organized by Student Union", discoverOrganizerLabel("  Student Union "))
        assertEquals("", discoverOrganizerLabel(""))
        assertEquals("", discoverOrganizerLabel("   "))
        // Compact card's second line: time and location only.
        assertEquals("Friday, 6:00 PM • Quad Lawn", discoverEventInfoLine("", "Friday, 6:00 PM", "Quad Lawn"))
    }

    @Test
    fun `upcoming info line uses first non blank tag and skips blanks`() {
        assertEquals(
            "Study • Today, 4:00 PM • Library Hall",
            discoverUpcomingInfoLine(listOf("Study", "CS"), "Today, 4:00 PM", "Library Hall")
        )
        assertEquals(
            "Social • Friday, 6:00 PM",
            discoverUpcomingInfoLine(listOf(" ", " Social "), "Friday, 6:00 PM", "")
        )
        assertEquals("Friday, 6:00 PM • Events Hub", discoverUpcomingInfoLine(emptyList(), "Friday, 6:00 PM", "Events Hub"))
    }

    @Test
    fun `interested and going buttons toggle their own status`() {
        val interested = DiscoverEventAction.INTERESTED
        val going = DiscoverEventAction.GOING

        assertEquals(RsvpStatus.INTERESTED, nextDiscoverRsvpStatus(RsvpStatus.NONE, interested))
        assertEquals(RsvpStatus.NONE, nextDiscoverRsvpStatus(RsvpStatus.INTERESTED, interested))
        assertEquals(RsvpStatus.INTERESTED, nextDiscoverRsvpStatus(RsvpStatus.GOING, interested))
        assertEquals(RsvpStatus.INTERESTED, nextDiscoverRsvpStatus(RsvpStatus.NOT_GOING, interested))

        assertEquals(RsvpStatus.GOING, nextDiscoverRsvpStatus(RsvpStatus.NONE, going))
        assertEquals(RsvpStatus.NONE, nextDiscoverRsvpStatus(RsvpStatus.GOING, going))
        assertEquals(RsvpStatus.GOING, nextDiscoverRsvpStatus(RsvpStatus.INTERESTED, going))
    }

    @Test
    fun `rsvp success messages describe the change`() {
        assertEquals(
            "You're registered for Quiz Night",
            discoverRsvpSuccessMessage("Quiz Night", RsvpStatus.NONE, RsvpStatus.GOING)
        )
        assertEquals(
            "Marked as interested in Quiz Night",
            discoverRsvpSuccessMessage("Quiz Night", RsvpStatus.NONE, RsvpStatus.INTERESTED)
        )
        assertEquals(
            "Registration canceled for Quiz Night",
            discoverRsvpSuccessMessage("Quiz Night", RsvpStatus.GOING, RsvpStatus.NONE)
        )
        assertEquals(
            "Removed interest in Quiz Night",
            discoverRsvpSuccessMessage("Quiz Night", RsvpStatus.INTERESTED, RsvpStatus.NONE)
        )
    }

    @Test
    fun `joined label is empty when nobody joined`() {
        assertEquals("", discoverJoinedLabel(0))
        assertEquals("Joined by 1 student", discoverJoinedLabel(1))
        assertEquals("Joined by 142 students", discoverJoinedLabel(142))
    }

    @Test
    fun `empty or all past input gives empty sections`() {
        assertTrue(buildDiscoverEventSections(emptyList(), nowMillis = now).isEmpty)

        val allPast = listOf(event("old", startOffsetHours = -30, endOffsetHours = -28, attendees = 40))
        assertTrue(buildDiscoverEventSections(allPast, nowMillis = now).isEmpty)
    }
}
