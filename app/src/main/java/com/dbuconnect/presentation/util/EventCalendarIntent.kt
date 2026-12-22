package com.dbuconnect.presentation.util

import android.content.Intent
import android.provider.CalendarContract
import com.dbuconnect.data.models.Event
import java.util.concurrent.TimeUnit

/** Length used for the calendar entry when an event has no (valid) end time. */
internal val DEFAULT_CALENDAR_EVENT_DURATION_MILLIS: Long = TimeUnit.HOURS.toMillis(1)

/** The fields put into the calendar app's "new event" screen. */
internal data class EventCalendarDetails(
    val title: String,
    val beginMillis: Long,
    val endMillis: Long,
    val location: String,
    val description: String
)

/**
 * Builds the calendar entry for [event]. Events without an end time, or with an end time
 * before the start, get [DEFAULT_CALENDAR_EVENT_DURATION_MILLIS]. The organizer is added
 * to the description when known.
 */
internal fun eventCalendarDetails(event: Event): EventCalendarDetails {
    val end = event.endTime?.takeIf { it > event.dateTime }
        ?: (event.dateTime + DEFAULT_CALENDAR_EVENT_DURATION_MILLIS)
    val organizer = event.organizerName.trim()
    val description = listOfNotNull(
        event.description.trim().takeIf { it.isNotEmpty() },
        organizer.takeIf { it.isNotEmpty() }?.let { "Organized by $it" }
    ).joinToString("\n\n")

    return EventCalendarDetails(
        title = event.title.trim(),
        beginMillis = event.dateTime,
        endMillis = end,
        location = event.location.trim(),
        description = description
    )
}

/**
 * Intent that opens the device calendar's "new event" screen, pre-filled with [event].
 * It needs no calendar permission: the user reviews and saves the entry in the calendar app.
 * Callers should handle [android.content.ActivityNotFoundException] when no calendar app exists.
 */
internal fun buildAddToCalendarIntent(event: Event): Intent {
    val details = eventCalendarDetails(event)
    return Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, details.title)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, details.beginMillis)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, details.endMillis)
        .putExtra(CalendarContract.Events.EVENT_LOCATION, details.location)
        .putExtra(CalendarContract.Events.DESCRIPTION, details.description)
}
