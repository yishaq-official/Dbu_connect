package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.User
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

class CreateEventViewModelTest {

    private val now = SimpleDateFormat("MM/dd/yyyy HH:mm", Locale.US).parse("06/01/2030 12:00")!!.time

    private val validForm = NewEventForm(
        title = "  Robotics Showcase ",
        description = " Demos from every team ",
        date = "06/15/2030",
        time = "06:30 PM",
        location = " Engineering Hall ",
        posterUri = null
    )

    private fun user(isAdmin: Boolean) = User(
        id = if (isAdmin) "admin_1" else "student_1",
        name = if (isAdmin) "Campus Admin" else "Student",
        age = 21,
        department = "Engineering",
        year = 3,
        bio = "",
        photos = emptyList(),
        interests = emptyList(),
        intent = "",
        isAdmin = isAdmin
    )

    /** Records poster uploads so tests can check whether and how one happened. */
    private class FakeUploader(private val result: Result<String>) {
        val uploaded = mutableListOf<String>()
        suspend fun upload(uri: String): Result<String> {
            uploaded += uri
            return result
        }
    }

    private fun prepare(
        form: NewEventForm = validForm,
        currentUser: User? = user(isAdmin = true),
        uploader: FakeUploader = FakeUploader(Result.success("https://cdn.example/poster.jpg"))
    ) = runBlocking {
        prepareNewEvent(
            form = form,
            nowMillis = now,
            loadCurrentUser = { currentUser },
            uploadPoster = uploader::upload
        )
    }

    @Test
    fun `admin without a poster gets an empty image and is the organizer`() {
        val uploader = FakeUploader(Result.success("unused"))
        val event = prepare(uploader = uploader).getOrThrow()

        assertEquals("", event.imageUrl)
        assertTrue(uploader.uploaded.isEmpty())
        assertEquals("admin_1", event.organizerId)
        assertEquals("Campus Admin", event.organizerName)
        assertEquals("Robotics Showcase", event.title)
        assertEquals("Demos from every team", event.description)
        assertEquals("Engineering Hall", event.location)
        assertEquals(parseEventDateTime("06/15/2030", "06:30 PM"), event.dateTime)
    }

    @Test
    fun `chosen poster is uploaded and its URL saved on the event`() {
        val uploader = FakeUploader(Result.success("https://cdn.example/poster.jpg"))
        val event = prepare(
            form = validForm.copy(posterUri = " content://media/picked/42 "),
            uploader = uploader
        ).getOrThrow()

        assertEquals(listOf("content://media/picked/42"), uploader.uploaded)
        assertEquals("https://cdn.example/poster.jpg", event.imageUrl)
    }

    @Test
    fun `failed poster upload stops publishing with a clear message`() {
        val uploader = FakeUploader(Result.failure(IllegalStateException("Selected poster exceeds the 10 MB limit")))
        val result = prepare(form = validForm.copy(posterUri = "content://media/picked/42"), uploader = uploader)

        assertTrue(result.isFailure)
        assertEquals(
            "Couldn't upload the poster: Selected poster exceeds the 10 MB limit",
            result.exceptionOrNull()?.message
        )
    }

    @Test
    fun `non admin is refused before any poster upload`() {
        val uploader = FakeUploader(Result.success("https://cdn.example/poster.jpg"))
        val result = prepare(
            form = validForm.copy(posterUri = "content://media/picked/42"),
            currentUser = user(isAdmin = false),
            uploader = uploader
        )

        assertEquals("Only admins can post events.", result.exceptionOrNull()?.message)
        assertTrue(uploader.uploaded.isEmpty())
    }

    @Test
    fun `missing signed in user is refused`() {
        val result = prepare(currentUser = null)

        assertEquals("Only admins can post events.", result.exceptionOrNull()?.message)
    }

    @Test
    fun `invalid form is refused before the admin check and upload`() {
        var userLoaded = false
        val uploader = FakeUploader(Result.success("unused"))
        val result = runBlocking {
            prepareNewEvent(
                form = validForm.copy(title = " ", posterUri = "content://media/picked/42"),
                nowMillis = now,
                loadCurrentUser = { userLoaded = true; user(isAdmin = true) },
                uploadPoster = uploader::upload
            )
        }

        assertEquals("Add an event title.", result.exceptionOrNull()?.message)
        assertTrue(!userLoaded)
        assertTrue(uploader.uploaded.isEmpty())
    }

    @Test
    fun `validation explains each missing or wrong field`() {
        fun message(form: NewEventForm) =
            (validateNewEvent(form.title, form.date, form.time, form.location, now) as? NewEventValidation.Invalid)?.message

        assertEquals("Add the event date (MM/DD/YYYY).", message(validForm.copy(date = "")))
        assertEquals("Add where the event takes place.", message(validForm.copy(location = "  ")))
        assertEquals(
            "Couldn't read the date or time. Use MM/DD/YYYY and a time like 06:30 PM.",
            message(validForm.copy(date = "13/45/2030"))
        )
        assertEquals(
            "The event date and time must be in the future.",
            message(validForm.copy(date = "05/31/2030"))
        )
    }

    @Test
    fun `a bad time is rejected instead of falling back to the date alone`() {
        assertNull(parseEventDateTime("06/15/2030", "25:99"))
        assertNull(parseEventDateTime("06/15/2030", "6:30 tonight"))
        assertNotNull(parseEventDateTime("06/15/2030", "18:30"))
        assertNotNull(parseEventDateTime("06/15/2030", ""))
    }
}
