# Discover: Campus Events & Posts

Discover now opens with campus events above the student sections. This page explains what
each section shows, where the data comes from, how event posting works, and the Supabase
setup it needs.

## What the screen shows

From top to bottom:

1. **Search bar and chips.** The student quick filters (All, My Department, Same Year,
   Study Buddies, Friends) are followed by two shortcut chips. **Study Groups** opens the
   Study Groups screen. **Events Hub** switches to the Events tab. The bottom navigation is
   unchanged.
2. **Discover Campus Events & Posts.**
   - **Trending Event:** the upcoming or ongoing event with the most GOING attendees. Ties go to
     the sooner event. It shows the poster, organizer, time, location, "Joined by N students"
     with up to 3 attendee photos, and **Interested** / **Register** buttons. Interested is
     hidden once the student is registered, so a tap can't cancel the registration by mistake.
   - **Featured events:** the next 2 events after the trending one, as compact cards with an
     **Add to Calendar** button.
3. **Upcoming Event Posts:** up to 5 of the remaining events, soonest first, each with a
   star (Interested) and **Join Event**.
4. **Students on Campus:** the existing student sections (From Your Department, Explore
   Campus, More Students on Campus), the profile sheet, and Connect. None of these changed.

Rules worth knowing:

- Past events never appear. Sections with no events are hidden.
- While a search is typed or any student filter other than All is active (a quick filter
  or the Filters screen), both events sections are hidden. Search and filters only apply to
  students. They come back when the search is cleared and the filter is All.
- A skeleton holds the events' space until the first event load finishes, so the list
  doesn't jump on a cold start.
- Tapping any event card or row opens Event Details. Back returns to Discover.

Sections are built by `buildDiscoverEventSections` in
`presentation/viewmodels/DiscoverEvents.kt` and loaded by `DiscoverViewModel`.
The cards live in `presentation/screens/discover/DiscoverEventCards.kt`.

## Buttons

All RSVP buttons go through `repository.rsvpEvent`, the same path the Events tab uses. The
status and counts therefore match on both screens.

| Button | Change | Feedback |
| :--- | :--- | :--- |
| Interested / star | INTERESTED ↔ NONE | Snackbar; the interested count updates |
| Register / Join Event | GOING ↔ NONE | Snackbar; "Joined by N" updates |
| Add to Calendar | Opens the device calendar with the title, time, location and description filled in. No permission needed. | "No calendar app found…" if there isn't one |

Updates are optimistic. On failure the event goes back to its previous state and the
snackbar offers **Retry**. A spinner shows while a change is in flight.

## Data

`Event` has four fields for Discover: `organizerId`, `organizerName`, `interestedCount` and
`attendeePhotos`. Room migration `MIGRATION_11_12` adds them (database version 12).

- **Supabase sessions** read them from `get_events_for_current_user()` (migration 011).
  The new DTO fields are nullable. Against a database without 011, events still load;
  the organizer and avatars are just hidden.
- **Demo sessions** (`current_user`, `admin_user`) use `MockApiService`, which has
  organizers, interested counts and attendee photos.
- Real accounts never fall back to the mock events. An empty events table shows no events.

## Posting an event (admins only)

The **+** button on the Events tab is shown to admins only. On Create Event:

- The form shows "Organized by {name}". The signed-in admin is saved as the organizer.
- **Publish Event** stays enabled, so problems show as a message at the top of the form:
  a missing title, date or location, a date or time that can't be read, or a time in the
  past. A bad time is rejected instead of being silently dropped.
- Anyone who isn't an admin gets "Only admins can post events.", and nothing is uploaded.
- **Poster:** the picked image is uploaded to `event-posters/{userId}/poster_*.ext`
  (10 MB limit) and its public URL is saved on the event. Without a poster the event has
  no image, and the cards show the themed placeholder. There is no stock image.
  Demo sessions keep the image's local URI instead of uploading it.

The publish rules live in `prepareNewEvent` and `validateNewEvent`
(`presentation/viewmodels/CreateEventViewModel.kt`) and are covered by
`CreateEventViewModelTest`.

## Supabase setup

Run these in the Supabase SQL Editor, in order, after 001–010:

1. **`011_discover_events.sql`**
   - `events.created_by` defaults to the signed-in admin.
   - `get_events_for_current_user()` and `rsvp_event()` are dropped and recreated with
     `organizer_id`, `organizer_name`, `interested_count` and `attendee_photos`.
   - `attendee_photos` holds up to 3 GOING attendees' first photo. It leaves out the
     current user, students who hid their profile, anyone blocked in either direction, and
     students without a photo. Those students still count in `attendee_count`.
   - Admins can update and delete files in `event-posters`. Uploads (insert) were already
     admin-only from 001.
2. **`012_protect_is_admin.sql`**: stops users from changing their own `is_admin`
   (see the migration's header).

## Checking it

- Unit tests: `DiscoverEventSectionsTest`, `EventSortingTest`, `EventDtoMappingTest`,
  `EventCalendarDetailsTest`, `CreateEventViewModelTest`.
- In the app with a demo admin (`admin@dbu.edu.et`):
  - The trending card shows the event with the most attendees.
  - Interested, Register and Join change the counts, and the Events tab shows the same status.
  - Typing a search hides the events, and clearing it brings them back.
  - Post an event without a poster: the placeholder and "Organized by Campus Admin" show on
    Discover and Events.
- With Supabase after 011:
  - Post as an admin with a poster and check that the file is in `event-posters`.
  - A student gets no create access.
  - A hidden or blocked attendee is counted but not shown in the avatars.
