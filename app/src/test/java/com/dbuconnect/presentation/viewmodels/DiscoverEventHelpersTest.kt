package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.RsvpStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class DiscoverEventHelpersTest {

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
    fun `organizer label is empty for blank organizer`() {
        assertEquals("Organized by Student Union", discoverOrganizerLabel("  Student Union "))
        assertEquals("", discoverOrganizerLabel(""))
        assertEquals("", discoverOrganizerLabel("   "))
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
}
