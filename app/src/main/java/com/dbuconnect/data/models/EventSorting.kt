package com.dbuconnect.data.models

/**
 * Partitioned and chronologically sorted campus events.
 *
 * [upcoming] holds ongoing and future events sorted soonest-first.
 * [past] holds already-ended events sorted most-recently-ended-first.
 */
data class SortedEvents(
    val upcoming: List<Event>,
    val past: List<Event>
) {
    val allOrdered: List<Event>
        get() = upcoming + past
}

fun Event.effectiveEndTime(): Long = endTime ?: dateTime

fun Event.isPast(nowMillis: Long = System.currentTimeMillis()): Boolean =
    effectiveEndTime() < nowMillis

fun Event.isOngoing(nowMillis: Long = System.currentTimeMillis()): Boolean =
    dateTime <= nowMillis && endTime != null && endTime >= nowMillis

/**
 * Splits [events] into upcoming/ongoing vs. past events relative to [nowMillis],
 * sorting upcoming ascending by start time and past descending by start time.
 */
fun partitionAndSortEvents(
    events: List<Event>,
    nowMillis: Long = System.currentTimeMillis()
): SortedEvents {
    val (past, upcoming) = events.partition { it.isPast(nowMillis) }
    return SortedEvents(
        upcoming = upcoming.sortedWith(compareBy<Event> { it.dateTime }.thenBy { it.title }),
        past = past.sortedWith(compareByDescending<Event> { it.dateTime }.thenBy { it.title })
    )
}
