package com.dbuconnect.presentation.util

import android.content.Intent
import com.dbuconnect.data.models.Event
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * The text shared for [event]: the title, the date and time, and the place, each on its own line.
 * The end time is added when the event ends later on the same day. Blank parts are skipped.
 *
 * For example:
 * ```
 * Campus Quiz Night
 * Fri, Dec 18, 2026, 6:00 PM - 8:00 PM
 * Events Hub
 * ```
 */
internal fun eventShareText(
    event: Event,
    timeZone: TimeZone = TimeZone.getDefault(),
    locale: Locale = Locale.getDefault()
): String {
    fun format(pattern: String, millis: Long) =
        SimpleDateFormat(pattern, locale).apply { this.timeZone = timeZone }.format(Date(millis))

    fun dayOf(millis: Long): Pair<Int, Int> =
        Calendar.getInstance(timeZone, locale).apply { timeInMillis = millis }
            .let { it.get(Calendar.YEAR) to it.get(Calendar.DAY_OF_YEAR) }

    val start = format("EEE, MMM d, yyyy, h:mm a", event.dateTime)
    val end = event.endTime
        ?.takeIf { it > event.dateTime && dayOf(it) == dayOf(event.dateTime) }
        ?.let { format("h:mm a", it) }
    val dateLine = if (end != null) "$start - $end" else start

    return listOf(event.title.trim(), dateLine, event.location.trim())
        .filter { it.isNotEmpty() }
        .joinToString("\n")
}

/**
 * Opens the Android share sheet with [eventShareText]. The person picks the app and the
 * recipient there; nothing is sent until they do.
 */
internal fun buildEventShareIntent(event: Event): Intent {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, event.title.trim())
        .putExtra(Intent.EXTRA_TEXT, eventShareText(event))
    return Intent.createChooser(send, "Share event")
}
