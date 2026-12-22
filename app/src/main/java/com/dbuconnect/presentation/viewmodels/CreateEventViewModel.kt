package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.User
import com.dbuconnect.data.repository.AppRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class CreateEventViewModel @Inject constructor(
    private val repository: AppRepository
) : ViewModel() {

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _publishSuccess = MutableStateFlow(false)
    val publishSuccess: StateFlow<Boolean> = _publishSuccess.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** The signed-in user, who becomes the event's organizer. */
    val currentUser: StateFlow<User?> = repository.observeCurrentUser()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * Validates the form, uploads the picked poster (if any) and creates the event with the
     * current admin as organizer. Without a poster the event gets an empty image URL, and the
     * cards show their themed placeholder.
     */
    fun publishEvent(
        title: String,
        description: String,
        date: String,
        time: String,
        location: String,
        posterUri: String? = null
    ) {
        if (_isPublishing.value) return
        viewModelScope.launch {
            _isPublishing.value = true
            _error.value = null
            try {
                val event = prepareNewEvent(
                    form = NewEventForm(title, description, date, time, location, posterUri),
                    nowMillis = System.currentTimeMillis(),
                    loadCurrentUser = repository::getCurrentUser,
                    uploadPoster = repository::uploadEventPoster
                ).getOrElse { failure ->
                    _error.value = failure.message ?: "Failed to publish event"
                    return@launch
                }

                repository.createEvent(event)
                    .onSuccess { _publishSuccess.value = true }
                    .onFailure { _error.value = it.message ?: "Failed to publish event" }
            } finally {
                _isPublishing.value = false
            }
        }
    }
}

/** What the admin typed and picked on the Create Event screen. */
internal data class NewEventForm(
    val title: String,
    val description: String,
    val date: String,
    val time: String,
    val location: String,
    val posterUri: String? = null
)

/**
 * Turns the form into the event to create: validates it, refuses anyone who isn't an admin,
 * uploads the poster only after those checks pass, and sets the organizer.
 * A failure's message is ready to show to the user.
 */
internal suspend fun prepareNewEvent(
    form: NewEventForm,
    nowMillis: Long,
    loadCurrentUser: suspend () -> User?,
    uploadPoster: suspend (String) -> Result<String>
): Result<Event> {
    val dateTimeMillis = when (
        val validation = validateNewEvent(form.title, form.date, form.time, form.location, nowMillis)
    ) {
        is NewEventValidation.Invalid -> return Result.failure(IllegalArgumentException(validation.message))
        is NewEventValidation.Valid -> validation.dateTimeMillis
    }

    val organizer = loadCurrentUser()
    if (organizer?.isAdmin != true) {
        return Result.failure(SecurityException("Only admins can post events."))
    }

    val posterUri = form.posterUri?.trim().orEmpty()
    val imageUrl = if (posterUri.isEmpty()) {
        ""
    } else {
        uploadPoster(posterUri).getOrElse { failure ->
            return Result.failure(
                IllegalStateException("Couldn't upload the poster: ${failure.message ?: "please try again."}")
            )
        }
    }

    return Result.success(
        Event(
            id = "", // Set by the backend
            title = form.title.trim(),
            description = form.description.trim(),
            dateTime = dateTimeMillis,
            location = form.location.trim(),
            imageUrl = imageUrl,
            tags = listOf("Campus", "General"),
            organizerId = organizer.id,
            organizerName = organizer.name
        )
    )
}

internal sealed interface NewEventValidation {
    data class Valid(val dateTimeMillis: Long) : NewEventValidation
    data class Invalid(val message: String) : NewEventValidation
}

/** Checks the Create Event form and returns the start time, or a message to show. */
internal fun validateNewEvent(
    title: String,
    date: String,
    time: String,
    location: String,
    nowMillis: Long
): NewEventValidation {
    if (title.isBlank()) return NewEventValidation.Invalid("Add an event title.")
    if (date.isBlank()) return NewEventValidation.Invalid("Add the event date (MM/DD/YYYY).")
    if (location.isBlank()) return NewEventValidation.Invalid("Add where the event takes place.")
    val dateTimeMillis = parseEventDateTime(date.trim(), time.trim())
        ?: return NewEventValidation.Invalid(
            "Couldn't read the date or time. Use MM/DD/YYYY and a time like 06:30 PM."
        )
    if (dateTimeMillis <= nowMillis) {
        return NewEventValidation.Invalid("The event date and time must be in the future.")
    }
    return NewEventValidation.Valid(dateTimeMillis)
}

/**
 * Parses a date (MM/DD/YYYY) and time (HH:MM AM/PM or HH:MM) into epoch millis.
 * Uses the date alone when the time is blank. Returns null when it can't be parsed.
 */
internal fun parseEventDateTime(date: String, time: String): Long? {
    val combined = if (time.isNotBlank()) "$date $time" else date
    val patterns = listOf(
        "MM/dd/yyyy hh:mm a",
        "MM/dd/yyyy HH:mm",
        "MM/dd/yyyy h:mm a",
        "MM/dd/yyyy",
        "dd/MM/yyyy HH:mm",
        "dd/MM/yyyy",
        "yyyy-MM-dd HH:mm",
        "yyyy-MM-dd"
    )
    for (pattern in patterns) {
        val format = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
        val position = ParsePosition(0)
        val parsed = format.parse(combined, position)
        // Require the whole text to match, so a bad time isn't silently dropped.
        if (parsed != null && position.index == combined.length) return parsed.time
    }
    return null
}
