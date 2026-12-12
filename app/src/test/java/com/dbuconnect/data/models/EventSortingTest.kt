package com.dbuconnect.data.models

import com.dbuconnect.data.api.MockApiService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventSortingTest {

    private fun testEvent(
        id: String,
        title: String = id,
        dateTime: Long,
        endTime: Long? = null
    ) = Event(
        id = id,
        title = title,
        description = "",
        dateTime = dateTime,
        endTime = endTime,
        location = "Campus",
        tags = listOf("Campus")
    )

    @Test
    fun `partitionAndSortEvents sorts upcoming soonest first and past most recent first`() {
        val now = 1_000_000L
        val events = listOf(
            testEvent("past_old", dateTime = now - 50_000L),
            testEvent("upcoming_later", dateTime = now + 30_000L),
            testEvent("past_recent", dateTime = now - 10_000L),
            testEvent("upcoming_soon", dateTime = now + 5_000L),
            testEvent("upcoming_mid", dateTime = now + 15_000L)
        )

        val result = partitionAndSortEvents(events, nowMillis = now)

        assertEquals(
            listOf("upcoming_soon", "upcoming_mid", "upcoming_later"),
            result.upcoming.map { it.id }
        )
        assertEquals(
            listOf("past_recent", "past_old"),
            result.past.map { it.id }
        )
        assertEquals(
            listOf("upcoming_soon", "upcoming_mid", "upcoming_later", "past_recent", "past_old"),
            result.allOrdered.map { it.id }
        )
    }

    @Test
    fun `ongoing event stays in upcoming and is flagged as ongoing`() {
        val now = 1_000_000L
        val ongoing = testEvent(
            id = "ongoing",
            dateTime = now - 3_600_000L,
            endTime = now + 3_600_000L
        )
        val future = testEvent(
            id = "future",
            dateTime = now + 7_200_000L
        )
        val endedWithEndTime = testEvent(
            id = "ended",
            dateTime = now - 7_200_000L,
            endTime = now - 1L
        )

        val result = partitionAndSortEvents(listOf(future, endedWithEndTime, ongoing), nowMillis = now)

        assertTrue(ongoing.isOngoing(now))
        assertFalse(ongoing.isPast(now))
        assertFalse(future.isOngoing(now))
        assertTrue(endedWithEndTime.isPast(now))
        assertEquals(listOf("ongoing", "future"), result.upcoming.map { it.id })
        assertEquals(listOf("ended"), result.past.map { it.id })
    }

    @Test
    fun `boundary event without endTime at exact now stays upcoming and ties break by title`() {
        val now = 1_000_000L
        val eventB = testEvent("b", title = "Beta", dateTime = now)
        val eventA = testEvent("a", title = "Alpha", dateTime = now)

        val result = partitionAndSortEvents(listOf(eventB, eventA), nowMillis = now)

        assertEquals(listOf("a", "b"), result.upcoming.map { it.id })
        assertTrue(result.past.isEmpty())
    }

    @Test
    fun `empty input returns empty upcoming and past lists`() {
        val result = partitionAndSortEvents(emptyList(), nowMillis = 1_000_000L)

        assertTrue(result.upcoming.isEmpty())
        assertTrue(result.past.isEmpty())
        assertTrue(result.allOrdered.isEmpty())
    }

    @Test
    fun `MockApiService getEvents returns upcoming soonest first followed by past`() = runBlocking {
        val service = MockApiService()
        val events = service.getEvents().getOrThrow()
        val now = System.currentTimeMillis()
        val upcoming = events.filter { !it.isPast(now) }
        val past = events.filter { it.isPast(now) }

        assertTrue(upcoming.isNotEmpty())
        assertTrue(past.isNotEmpty())
        assertEquals(upcoming + past, events)
        assertEquals(upcoming.sortedBy { it.dateTime }, upcoming)
        assertEquals(past.sortedByDescending { it.dateTime }, past)
    }
}
