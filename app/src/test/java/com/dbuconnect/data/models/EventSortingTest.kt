package com.dbuconnect.data.models

import com.dbuconnect.data.api.MockApiService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class EventSortingTest {

    private fun testEvent(
        id: String,
        title: String = id,
        description: String = "",
        dateTime: Long,
        endTime: Long? = null,
        tags: List<String> = listOf("Campus"),
        rsvpStatus: RsvpStatus = RsvpStatus.NONE
    ) = Event(
        id = id,
        title = title,
        description = description,
        dateTime = dateTime,
        endTime = endTime,
        location = "Campus",
        tags = tags,
        rsvpStatus = rsvpStatus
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

    @Test
    fun `THIS_WEEK filter includes ongoing and events within 7 days only`() {
        val now = 10_000_000_000L
        val ongoing = testEvent(
            id = "ongoing",
            dateTime = now - TimeUnit.HOURS.toMillis(1),
            endTime = now + TimeUnit.HOURS.toMillis(2)
        )
        val inThreeDays = testEvent(
            id = "in_3_days",
            dateTime = now + TimeUnit.DAYS.toMillis(3)
        )
        val exactlySevenDays = testEvent(
            id = "exact_7_days",
            dateTime = now + TimeUnit.DAYS.toMillis(7)
        )
        val inEightDays = testEvent(
            id = "in_8_days",
            dateTime = now + TimeUnit.DAYS.toMillis(8)
        )
        val past = testEvent(
            id = "past",
            dateTime = now - TimeUnit.DAYS.toMillis(2)
        )

        val result = filterAndSortEvents(
            events = listOf(inEightDays, past, exactlySevenDays, inThreeDays, ongoing),
            filter = EventFilter.THIS_WEEK,
            userDepartment = "Computer Science",
            nowMillis = now
        )

        assertEquals(listOf("ongoing", "in_3_days", "exact_7_days"), result.upcoming.map { it.id })
        assertTrue(result.past.isEmpty())
    }

    @Test
    fun `MY_DEPARTMENT filter matches department tags and words without false positives`() {
        val now = 10_000_000_000L
        val csStudy = testEvent(
            id = "cs_study",
            title = "Study Group: Data Structures",
            description = "All CS students welcome!",
            dateTime = now + 10_000L,
            tags = listOf("Study", "CS", "Academic")
        )
        val itOpportunity = testEvent(
            id = "coffee",
            title = "Campus Coffee Meetup",
            description = "A great opportunity to socialize with friends.",
            dateTime = now + 20_000L,
            tags = listOf("Social", "Coffee")
        )
        val engineeringSocial = testEvent(
            id = "eng_social",
            title = "Annual Engineering Social",
            description = "Connect with engineering students.",
            dateTime = now + 30_000L,
            tags = listOf("Engineering", "Social")
        )

        val csResult = filterAndSortEvents(
            events = listOf(csStudy, itOpportunity, engineeringSocial),
            filter = EventFilter.MY_DEPARTMENT,
            userDepartment = "Computer Science",
            nowMillis = now
        )
        assertEquals(listOf("cs_study"), csResult.upcoming.map { it.id })

        val itResult = filterAndSortEvents(
            events = listOf(csStudy, itOpportunity, engineeringSocial),
            filter = EventFilter.MY_DEPARTMENT,
            userDepartment = "Information Technology",
            nowMillis = now
        )
        assertTrue(itResult.allOrdered.isEmpty())

        val civilResult = filterAndSortEvents(
            events = listOf(csStudy, itOpportunity, engineeringSocial),
            filter = EventFilter.MY_DEPARTMENT,
            userDepartment = "Civil Engineering",
            nowMillis = now
        )
        assertEquals(listOf("eng_social"), civilResult.upcoming.map { it.id })
    }

    @Test
    fun `MY_DEPARTMENT filter with blank or null department safely returns empty`() {
        val now = 10_000_000_000L
        val events = listOf(testEvent("e1", dateTime = now + 10_000L, tags = listOf("CS")))

        assertTrue(filterAndSortEvents(events, EventFilter.MY_DEPARTMENT, null, nowMillis = now).allOrdered.isEmpty())
        assertTrue(filterAndSortEvents(events, EventFilter.MY_DEPARTMENT, "   ", nowMillis = now).allOrdered.isEmpty())
    }

    @Test
    fun `GOING filter shows only events with GOING rsvpStatus`() {
        val now = 10_000_000_000L
        val going = testEvent("going", dateTime = now + 10_000L, rsvpStatus = RsvpStatus.GOING)
        val interested = testEvent("interested", dateTime = now + 20_000L, rsvpStatus = RsvpStatus.INTERESTED)
        val none = testEvent("none", dateTime = now + 30_000L, rsvpStatus = RsvpStatus.NONE)
        val notGoing = testEvent("not_going", dateTime = now + 40_000L, rsvpStatus = RsvpStatus.NOT_GOING)

        val result = filterAndSortEvents(
            events = listOf(none, notGoing, interested, going),
            filter = EventFilter.GOING,
            userDepartment = "Computer Science",
            nowMillis = now
        )

        assertEquals(listOf("going"), result.upcoming.map { it.id })
    }

    @Test
    fun `MockApiService rsvpEvent persists GOING status across getEvents calls`() = runBlocking {
        val service = MockApiService()
        val initial = service.getEvents().getOrThrow().first()

        val going = service.rsvpEvent(initial.id, RsvpStatus.GOING).getOrThrow()
        assertEquals(RsvpStatus.GOING, going.rsvpStatus)
        assertEquals(initial.attendeeCount + 1, going.attendeeCount)

        val refreshedGoing = service.getEvents().getOrThrow().first { it.id == initial.id }
        assertEquals(RsvpStatus.GOING, refreshedGoing.rsvpStatus)
        assertEquals(initial.attendeeCount + 1, refreshedGoing.attendeeCount)

        val removed = service.rsvpEvent(initial.id, RsvpStatus.NONE).getOrThrow()
        assertEquals(RsvpStatus.NONE, removed.rsvpStatus)
        assertEquals(initial.attendeeCount, removed.attendeeCount)
    }

    @Test
    fun `withOptimisticRsvp increments decrements and clamps attendeeCount safely`() {
        val base = testEvent("e1", dateTime = 1_000_000L, rsvpStatus = RsvpStatus.NONE).copy(attendeeCount = 0)

        val going = base.withOptimisticRsvp(RsvpStatus.GOING)
        assertEquals(RsvpStatus.GOING, going.rsvpStatus)
        assertEquals(1, going.attendeeCount)

        val idempotentGoing = going.withOptimisticRsvp(RsvpStatus.GOING)
        assertEquals(RsvpStatus.GOING, idempotentGoing.rsvpStatus)
        assertEquals(1, idempotentGoing.attendeeCount)

        val removed = going.withOptimisticRsvp(RsvpStatus.NONE)
        assertEquals(RsvpStatus.NONE, removed.rsvpStatus)
        assertEquals(0, removed.attendeeCount)

        val zeroGoing = base.copy(rsvpStatus = RsvpStatus.GOING, attendeeCount = 0)
        val clamped = zeroGoing.withOptimisticRsvp(RsvpStatus.NONE)
        assertEquals(RsvpStatus.NONE, clamped.rsvpStatus)
        assertEquals(0, clamped.attendeeCount)
    }

    @Test
    fun `withOptimisticRsvp increments decrements and clamps interestedCount safely`() {
        val base = testEvent("e1", dateTime = 1_000_000L).copy(attendeeCount = 4, interestedCount = 0)

        val interested = base.withOptimisticRsvp(RsvpStatus.INTERESTED)
        assertEquals(RsvpStatus.INTERESTED, interested.rsvpStatus)
        assertEquals(1, interested.interestedCount)
        assertEquals(4, interested.attendeeCount)

        val idempotent = interested.withOptimisticRsvp(RsvpStatus.INTERESTED)
        assertEquals(1, idempotent.interestedCount)

        val removed = interested.withOptimisticRsvp(RsvpStatus.NONE)
        assertEquals(0, removed.interestedCount)
        assertEquals(4, removed.attendeeCount)

        val zeroInterested = base.copy(rsvpStatus = RsvpStatus.INTERESTED, interestedCount = 0)
        assertEquals(0, zeroInterested.withOptimisticRsvp(RsvpStatus.NONE).interestedCount)
    }

    @Test
    fun `withOptimisticRsvp moves counts between INTERESTED and GOING`() {
        val interested = testEvent("e1", dateTime = 1_000_000L, rsvpStatus = RsvpStatus.INTERESTED)
            .copy(attendeeCount = 10, interestedCount = 3)

        val going = interested.withOptimisticRsvp(RsvpStatus.GOING)
        assertEquals(11, going.attendeeCount)
        assertEquals(2, going.interestedCount)

        val backToInterested = going.withOptimisticRsvp(RsvpStatus.INTERESTED)
        assertEquals(10, backToInterested.attendeeCount)
        assertEquals(3, backToInterested.interestedCount)

        val notGoing = backToInterested.withOptimisticRsvp(RsvpStatus.NOT_GOING)
        assertEquals(10, notGoing.attendeeCount)
        assertEquals(2, notGoing.interestedCount)
    }

    @Test
    fun `MockApiService rsvpEvent tracks interestedCount across getEvents calls`() = runBlocking {
        val service = MockApiService()
        val initial = service.getEvents().getOrThrow().first()

        val interested = service.rsvpEvent(initial.id, RsvpStatus.INTERESTED).getOrThrow()
        assertEquals(RsvpStatus.INTERESTED, interested.rsvpStatus)
        assertEquals(initial.interestedCount + 1, interested.interestedCount)
        assertEquals(initial.attendeeCount, interested.attendeeCount)

        val refreshed = service.getEvents().getOrThrow().first { it.id == initial.id }
        assertEquals(initial.interestedCount + 1, refreshed.interestedCount)

        val removed = service.rsvpEvent(initial.id, RsvpStatus.NONE).getOrThrow()
        assertEquals(initial.interestedCount, removed.interestedCount)
    }

    @Test
    fun `filterAndSortEvents filters by selectedTag and restores all when tag cleared`() {
        val now = 10_000_000_000L
        val csEvent = testEvent("cs", dateTime = now + 10_000L, tags = listOf("CS"))
        val sportsEvent = testEvent("sports", dateTime = now + 20_000L, tags = listOf("Sports"))

        val unmatchedTag = filterAndSortEvents(
            events = listOf(csEvent, sportsEvent),
            filter = EventFilter.ALL,
            userDepartment = null,
            selectedTag = "Music",
            nowMillis = now
        )
        assertTrue(unmatchedTag.allOrdered.isEmpty())

        val cleared = filterAndSortEvents(
            events = listOf(csEvent, sportsEvent),
            filter = EventFilter.ALL,
            userDepartment = null,
            selectedTag = null,
            nowMillis = now
        )
        assertEquals(listOf("cs", "sports"), cleared.allOrdered.map { it.id })
    }
}
