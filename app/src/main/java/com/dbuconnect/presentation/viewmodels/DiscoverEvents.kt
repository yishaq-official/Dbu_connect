package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.partitionAndSortEvents

/** Number of smaller event cards shown under the Trending Event card. */
internal const val DISCOVER_FEATURED_EVENT_COUNT = 2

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
 * - Upcoming: all remaining events, soonest first.
 */
internal fun buildDiscoverEventSections(
    events: List<Event>,
    nowMillis: Long = System.currentTimeMillis(),
    featuredCount: Int = DISCOVER_FEATURED_EVENT_COUNT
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
    val upcoming = remaining.drop(featured.size)

    return DiscoverEventSections(
        trending = trending,
        featured = featured,
        upcoming = upcoming
    )
}
