package com.dbuconnect.data.models

import java.util.concurrent.TimeUnit

enum class EventFilter(val label: String) {
    ALL("All"),
    THIS_WEEK("This Week"),
    MY_DEPARTMENT("My Department"),
    GOING("Going")
}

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

private val DEPARTMENT_ALIASES: Map<String, List<String>> = mapOf(
    "computer science" to listOf("cs", "computing"),
    "software engineering" to listOf("se", "swe", "software"),
    "information technology" to listOf("it"),
    "information systems" to listOf("is"),
    "electrical and computer engineering" to listOf("ece"),
    "medicine (mbbs)" to listOf("medicine", "mbbs", "medical")
)

private val DEPARTMENT_STOP_WORDS = setOf("and", "the", "for", "of", "in")

fun Event.effectiveEndTime(): Long = endTime ?: dateTime

/**
 * Returns a copy of this [Event] updated optimistically for [targetStatus],
 * adjusting [attendeeCount] when moving into or out of [RsvpStatus.GOING]
 * and [interestedCount] when moving into or out of [RsvpStatus.INTERESTED].
 * Both counts are clamped at zero.
 */
fun Event.withOptimisticRsvp(targetStatus: RsvpStatus): Event = copy(
    rsvpStatus = targetStatus,
    attendeeCount = (attendeeCount + rsvpCountDelta(rsvpStatus, targetStatus, RsvpStatus.GOING))
        .coerceAtLeast(0),
    interestedCount = (interestedCount + rsvpCountDelta(rsvpStatus, targetStatus, RsvpStatus.INTERESTED))
        .coerceAtLeast(0)
)

private fun rsvpCountDelta(current: RsvpStatus, target: RsvpStatus, counted: RsvpStatus): Int = when {
    current != counted && target == counted -> 1
    current == counted && target != counted -> -1
    else -> 0
}

fun Event.isPast(nowMillis: Long = System.currentTimeMillis()): Boolean =
    effectiveEndTime() < nowMillis

fun Event.isOngoing(nowMillis: Long = System.currentTimeMillis()): Boolean =
    dateTime <= nowMillis && endTime != null && endTime >= nowMillis

fun Event.isWithinNextSevenDays(nowMillis: Long = System.currentTimeMillis()): Boolean {
    val weekEndMillis = nowMillis + TimeUnit.DAYS.toMillis(7)
    return effectiveEndTime() >= nowMillis && dateTime <= weekEndMillis
}

fun Event.matchesDepartment(department: String?): Boolean {
    val normalizedDept = department?.trim()?.lowercase().orEmpty()
    if (normalizedDept.isBlank()) return false

    val aliases = DEPARTMENT_ALIASES[normalizedDept].orEmpty()
    val significantWords = normalizedDept
        .split(Regex("[^a-z0-9]+"))
        .filter { it.length >= 3 && it !in DEPARTMENT_STOP_WORDS }
    val searchTerms = (listOf(normalizedDept) + aliases + significantWords).distinct()

    if (tags.any { tag -> searchTerms.any { term -> tag.trim().equals(term, ignoreCase = true) } }) {
        return true
    }

    val searchableBody = "${title.lowercase()} ${description.lowercase()}"
    return searchTerms.any { term ->
        Regex("\\b${Regex.escape(term)}\\b").containsMatchIn(searchableBody)
    }
}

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

/**
 * Filters [events] by [filter], optional [selectedTag], and [userDepartment],
 * then partitions and sorts the matching events chronologically.
 */
fun filterAndSortEvents(
    events: List<Event>,
    filter: EventFilter,
    userDepartment: String?,
    selectedTag: String? = null,
    nowMillis: Long = System.currentTimeMillis()
): SortedEvents {
    if (filter == EventFilter.MY_DEPARTMENT && userDepartment.isNullOrBlank()) {
        return SortedEvents(emptyList(), emptyList())
    }

    val filteredByPrimary = when (filter) {
        EventFilter.ALL -> events
        EventFilter.THIS_WEEK -> events.filter { it.isWithinNextSevenDays(nowMillis) }
        EventFilter.MY_DEPARTMENT -> events.filter { it.matchesDepartment(userDepartment) }
        EventFilter.GOING -> events.filter { it.rsvpStatus == RsvpStatus.GOING }
    }

    val filtered = if (selectedTag != null) {
        filteredByPrimary.filter { it.tags.contains(selectedTag) }
    } else {
        filteredByPrimary
    }

    return partitionAndSortEvents(filtered, nowMillis)
}
