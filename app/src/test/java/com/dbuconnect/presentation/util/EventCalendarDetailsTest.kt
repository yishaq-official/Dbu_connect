package com.dbuconnect.presentation.util

import com.dbuconnect.data.models.Event
import org.junit.Assert.assertEquals
import org.junit.Test

class EventCalendarDetailsTest {

    private fun event(
        dateTime: Long = 1_000_000L,
        endTime: Long? = null,
        description: String = "",
        organizerName: String = ""
    ) = Event(
        id = "e1",
        title = "  Campus Quiz Night ",
        description = description,
        dateTime = dateTime,
        endTime = endTime,
        location = " Events Hub ",
        tags = emptyList(),
        organizerName = organizerName
    )

    @Test
    fun `uses event times title and location`() {
        val details = eventCalendarDetails(event(dateTime = 1_000_000L, endTime = 5_000_000L))

        assertEquals("Campus Quiz Night", details.title)
        assertEquals(1_000_000L, details.beginMillis)
        assertEquals(5_000_000L, details.endMillis)
        assertEquals("Events Hub", details.location)
    }

    @Test
    fun `missing or invalid end time gets the default duration`() {
        val noEnd = eventCalendarDetails(event(dateTime = 1_000_000L, endTime = null))
        assertEquals(1_000_000L + DEFAULT_CALENDAR_EVENT_DURATION_MILLIS, noEnd.endMillis)

        val endBeforeStart = eventCalendarDetails(event(dateTime = 1_000_000L, endTime = 500_000L))
        assertEquals(1_000_000L + DEFAULT_CALENDAR_EVENT_DURATION_MILLIS, endBeforeStart.endMillis)
    }

    @Test
    fun `description includes organizer when known`() {
        assertEquals(
            "Trivia and prizes\n\nOrganized by Student Union",
            eventCalendarDetails(event(description = "Trivia and prizes", organizerName = "Student Union")).description
        )
        assertEquals(
            "Organized by Student Union",
            eventCalendarDetails(event(organizerName = " Student Union ")).description
        )
        assertEquals("", eventCalendarDetails(event()).description)
    }
}
