package com.dbuconnect.presentation.util

import com.dbuconnect.data.models.Event
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class EventShareTextTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance(utc, Locale.US).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    private fun event(
        title: String = "  Campus Quiz Night ",
        start: Long = millis(2026, 12, 18, 18),
        end: Long? = millis(2026, 12, 18, 20),
        location: String = " Events Hub "
    ) = Event(
        id = "e1",
        title = title,
        description = "A long description that is not shared",
        dateTime = start,
        endTime = end,
        location = location,
        tags = emptyList(),
        organizerName = "Quiz Club"
    )

    @Test
    fun `text has the title, date with same day end time, and place`() {
        assertEquals(
            "Campus Quiz Night\nFri, Dec 18, 2026, 6:00 PM - 8:00 PM\nEvents Hub",
            eventShareText(event(), utc, Locale.US)
        )
    }

    @Test
    fun `end time is left out when missing, invalid or on another day`() {
        val expected = "Campus Quiz Night\nFri, Dec 18, 2026, 6:00 PM\nEvents Hub"

        assertEquals(expected, eventShareText(event(end = null), utc, Locale.US))
        assertEquals(expected, eventShareText(event(end = millis(2026, 12, 18, 17)), utc, Locale.US))
        assertEquals(expected, eventShareText(event(end = millis(2026, 12, 19, 9)), utc, Locale.US))
    }

    @Test
    fun `blank place is skipped`() {
        assertEquals(
            "Campus Quiz Night\nFri, Dec 18, 2026, 6:00 PM - 8:00 PM",
            eventShareText(event(location = "  "), utc, Locale.US)
        )
    }
}
