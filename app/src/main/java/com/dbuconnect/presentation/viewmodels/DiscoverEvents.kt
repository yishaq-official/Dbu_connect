package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.RsvpStatus
import com.dbuconnect.data.models.partitionAndSortEvents
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong

/** Number of smaller event cards shown under the Trending Event card. */
internal const val DISCOVER_FEATURED_EVENT_COUNT = 2

/** Most rows in the "Upcoming Event Posts" list; the full list lives on the Events tab. */
internal const val DISCOVER_UPCOMING_EVENT_LIMIT = 5

/**
 * Campus events for the Discover screen.
 *
 * [trending] is the large card, [featured] are the smaller cards under it,
 * and [upcoming] is the compact "Upcoming Event Posts" list. No event appears twice.
 */
data class DiscoverEventSections(
    val trending: Event? = null,
    val featured: List<Event> = emptyList(),
    val upcoming: List<Event> = emptyList()
) {
    val isEmpty: Boolean
        get() = trending == null && featured.isEmpty() && upcoming.isEmpty()
}

/**
 * Splits [events] into Discover sections. Past events are left out; ongoing ones stay.
 *
 * - Trending: the event with the most attendees. Ties go to the one that starts sooner.
 *   When no event has any attendees there is no trending event, so the badge is never
 *   shown for an event nobody has joined.
 * - Featured: the next [featuredCount] events, soonest first.
 * - Upcoming: the next [upcomingLimit] remaining events, soonest first.
 */
internal fun buildDiscoverEventSections(
    events: List<Event>,
    nowMillis: Long = System.currentTimeMillis(),
    featuredCount: Int = DISCOVER_FEATURED_EVENT_COUNT,
    upcomingLimit: Int = DISCOVER_UPCOMING_EVENT_LIMIT
): DiscoverEventSections {
    val active = partitionAndSortEvents(events, nowMillis).upcoming
    if (active.isEmpty()) return DiscoverEventSections()

    val trending = active
        .filter { it.attendeeCount > 0 }
        .sortedWith(
            compareByDescending<Event> { it.attendeeCount }
                .thenBy { it.dateTime }
                .thenBy { it.title }
        )
        .firstOrNull()

    val remaining = active.filterNot { it.id == trending?.id }
    val featured = remaining.take(featuredCount.coerceAtLeast(0))
    val upcoming = remaining.drop(featured.size).take(upcomingLimit.coerceAtLeast(0))

    return DiscoverEventSections(
        trending = trending,
        featured = featured,
        upcoming = upcoming
    )
}

/**
 * The single "Upcoming Events" row on Discover. [trendingId] marks the event that shows the
 * Trending badge; it is always the first event when set.
 */
data class DiscoverEventRow(
    val events: List<Event> = emptyList(),
    val trendingId: String? = null
) {
    val isEmpty: Boolean get() = events.isEmpty()
}

/**
 * Builds the Upcoming Events row: the trending event first (the most attendees, ties going to
 * the sooner one; none when nobody has joined any event), then the rest soonest first.
 * Past events are left out, ongoing ones stay, and the row holds at most [limit] events.
 */
internal fun buildDiscoverEventRow(
    events: List<Event>,
    nowMillis: Long = System.currentTimeMillis(),
    limit: Int = DISCOVER_ROW_LIMIT
): DiscoverEventRow {
    val max = limit.coerceAtLeast(0)
    val active = partitionAndSortEvents(events, nowMillis).upcoming.distinctBy { it.id }
    if (active.isEmpty() || max == 0) return DiscoverEventRow()

    val trending = active
        .filter { it.attendeeCount > 0 }
        .sortedWith(
            compareByDescending<Event> { it.attendeeCount }
                .thenBy { it.dateTime }
                .thenBy { it.title }
        )
        .firstOrNull()

    val ordered = listOfNotNull(trending) + active.filterNot { it.id == trending?.id }
    return DiscoverEventRow(events = ordered.take(max), trendingId = trending?.id)
}

/**
 * Short, human date label for Discover event cards, for example
 * "Today, 4:00 PM", "Tomorrow, 2:00 PM - 6:00 PM", "Friday, 6:00 PM" or "Fri, Oct 24, 6:00 PM".
 * Ongoing events read "Happening now, until 6:00 PM". The end time is shown only when the
 * event ends on the same day it starts.
 */
internal fun formatDiscoverEventTime(
    startMillis: Long,
    endMillis: Long?,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
    locale: Locale = Locale.getDefault()
): String {
    fun pattern(value: String) = SimpleDateFormat(value, locale).apply { this.timeZone = timeZone }
    fun startOfDay(millis: Long): Long = Calendar.getInstance(timeZone, locale).apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    fun yearOf(millis: Long): Int =
        Calendar.getInstance(timeZone, locale).apply { timeInMillis = millis }.get(Calendar.YEAR)

    val time = pattern("h:mm a")
    val validEnd = endMillis?.takeIf { it > startMillis }
    val endsSameDay = validEnd != null && startOfDay(validEnd) == startOfDay(startMillis)

    if (validEnd != null && startMillis <= nowMillis && validEnd >= nowMillis) {
        return if (endsSameDay) {
            "Happening now, until ${time.format(Date(validEnd))}"
        } else {
            "Happening now"
        }
    }

    val timeRange = if (endsSameDay) {
        "${time.format(Date(startMillis))} - ${time.format(Date(validEnd!!))}"
    } else {
        time.format(Date(startMillis))
    }

    // Rounded so daylight-saving shifts never turn "tomorrow" into "today".
    val dayDifference = ((startOfDay(startMillis) - startOfDay(nowMillis)).toDouble() /
        TimeUnit.DAYS.toMillis(1)).roundToLong()

    val dayLabel = when {
        dayDifference == 0L -> "Today"
        dayDifference == 1L -> "Tomorrow"
        dayDifference in 2L..6L -> pattern("EEEE").format(Date(startMillis))
        yearOf(startMillis) != yearOf(nowMillis) -> pattern("EEE, MMM d, yyyy").format(Date(startMillis))
        else -> pattern("EEE, MMM d").format(Date(startMillis))
    }
    return "$dayLabel, $timeRange"
}

/**
 * The info line under an event title: "Organized by X • <time> • <location>".
 * Blank parts are skipped, so events without an organizer never show an empty "Organized by".
 */
internal fun discoverEventInfoLine(
    organizerName: String,
    timeLabel: String,
    location: String
): String = listOfNotNull(
    discoverOrganizerLabel(organizerName).takeIf { it.isNotEmpty() },
    timeLabel.trim().takeIf { it.isNotEmpty() },
    location.trim().takeIf { it.isNotEmpty() }
).joinToString(" • ")

/**
 * The line under a title in the "Upcoming Event Posts" list: "<first tag> • <time> • <location>",
 * for example "Study • Today, 4:00 PM • Library Hall". Blank parts are skipped.
 */
internal fun discoverUpcomingInfoLine(
    tags: List<String>,
    timeLabel: String,
    location: String
): String = listOfNotNull(
    tags.firstOrNull { it.isNotBlank() }?.trim(),
    timeLabel.trim().takeIf { it.isNotEmpty() },
    location.trim().takeIf { it.isNotEmpty() }
).joinToString(" • ")

/** "Organized by X", or empty when the event has no organizer. */
internal fun discoverOrganizerLabel(organizerName: String): String =
    organizerName.trim().takeIf { it.isNotEmpty() }?.let { "Organized by $it" }.orEmpty()

/** "Joined by 1 student" / "Joined by 142 students"; empty when nobody has joined yet. */
internal fun discoverJoinedLabel(attendeeCount: Int): String = when {
    attendeeCount <= 0 -> ""
    attendeeCount == 1 -> "Joined by 1 student"
    else -> "Joined by $attendeeCount students"
}

/** The two RSVP buttons on Discover event cards. */
enum class DiscoverEventAction { INTERESTED, GOING }

/**
 * The RSVP status a Discover button moves to. Each button toggles its own status:
 * Interested switches INTERESTED <-> NONE, and Register/Join switches GOING <-> NONE.
 * Pressing a button while in the other status switches to this button's status.
 */
internal fun nextDiscoverRsvpStatus(current: RsvpStatus, action: DiscoverEventAction): RsvpStatus {
    val target = when (action) {
        DiscoverEventAction.INTERESTED -> RsvpStatus.INTERESTED
        DiscoverEventAction.GOING -> RsvpStatus.GOING
    }
    return if (current == target) RsvpStatus.NONE else target
}

/** Snackbar text after a Discover RSVP change succeeds. */
internal fun discoverRsvpSuccessMessage(
    eventTitle: String,
    previous: RsvpStatus,
    target: RsvpStatus
): String = when (target) {
    RsvpStatus.GOING -> "You're registered for $eventTitle"
    RsvpStatus.INTERESTED -> "Marked as interested in $eventTitle"
    RsvpStatus.NONE, RsvpStatus.NOT_GOING -> when (previous) {
        RsvpStatus.GOING -> "Registration canceled for $eventTitle"
        RsvpStatus.INTERESTED -> "Removed interest in $eventTitle"
        else -> "RSVP updated for $eventTitle"
    }
}
