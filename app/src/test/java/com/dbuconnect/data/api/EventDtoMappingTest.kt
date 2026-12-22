package com.dbuconnect.data.api

import com.dbuconnect.data.models.Event
import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventDtoMappingTest {

    private val gson = Gson()

    private val baseJson = """
        "id": "e1",
        "title": "Tech Summit",
        "description": "Talks and demos",
        "date_time": 1000,
        "location": "Main Auditorium",
        "image_url": "",
        "tags": ["Tech"],
        "rsvp_status": "GOING",
        "attendee_count": 5,
        "attendees_from_dept": 2
    """.trimIndent()

    @Test
    fun `response without migration 011 fields maps to safe defaults`() {
        val dto = gson.fromJson("{ $baseJson }", EventDto::class.java)

        val event = dto.toEvent()

        assertEquals("", event.organizerId)
        assertEquals("", event.organizerName)
        assertEquals(0, event.interestedCount)
        assertTrue(event.attendeePhotos.isEmpty())
        assertEquals(5, event.attendeeCount)
    }

    @Test
    fun `response with migration 011 fields maps organizer and preview`() {
        val json = """
            { $baseJson,
              "organizer_id": "admin-1",
              "organizer_name": "Engineering Club",
              "interested_count": 7,
              "attendee_photos": ["https://a/1.jpg", "", "https://a/2.jpg"] }
        """.trimIndent()
        val dto = gson.fromJson(json, EventDto::class.java)

        val event = dto.toEvent()

        assertEquals("admin-1", event.organizerId)
        assertEquals("Engineering Club", event.organizerName)
        assertEquals(7, event.interestedCount)
        assertEquals(listOf("https://a/1.jpg", "https://a/2.jpg"), event.attendeePhotos)
    }

    @Test
    fun `null 011 fields map to safe defaults`() {
        val json = """
            { $baseJson,
              "organizer_id": null,
              "organizer_name": null,
              "interested_count": null,
              "attendee_photos": null }
        """.trimIndent()

        val event = gson.fromJson(json, EventDto::class.java).toEvent()

        assertEquals("", event.organizerName)
        assertEquals(0, event.interestedCount)
        assertTrue(event.attendeePhotos.isEmpty())
    }

    @Test
    fun `create request sends table columns only`() {
        val event = Event(
            id = "e1",
            title = "Tech Summit",
            description = "Talks",
            dateTime = 1000,
            location = "Main Auditorium",
            tags = listOf("Tech"),
            attendeeCount = 99,
            organizerName = "Engineering Club",
            attendeePhotos = listOf("https://a/1.jpg")
        )

        val body = JsonParser.parseString(gson.toJson(event.toCreateEventRequest())).asJsonObject

        assertFalse(body.has("rsvp_status"))
        assertFalse(body.has("attendee_count"))
        assertFalse(body.has("organizer_name"))
        assertFalse(body.has("attendee_photos"))
        assertFalse("blank organizer leaves created_by to the database default", body.has("created_by"))
        assertEquals("Tech Summit", body.get("title").asString)
    }

    @Test
    fun `create request sends created_by when organizer is known`() {
        val event = Event(
            id = "e1",
            title = "Tech Summit",
            description = "",
            dateTime = 1000,
            location = "Hall",
            tags = emptyList(),
            organizerId = "admin-1"
        )

        val body = JsonParser.parseString(gson.toJson(event.toCreateEventRequest())).asJsonObject

        assertEquals("admin-1", body.get("created_by").asString)
    }
}
