# Discover: Campus Events & Posts

Discover shows campus events in an **Upcoming Events** list. This page explains where the
event data comes from, how the buttons and event posting work, and the Supabase setup it
needs. The full Discover layout (the student rows, the event post card, All Students) is
described in [discover-layout.md](discover-layout.md).

## Upcoming Events

- A vertical list of full-width event post cards, after Recommended Profiles. The trending event
  (the most GOING attendees, ties go to the sooner one) comes first with its badge, then
  the rest soonest first. At most 5 cards. **See All** opens the Events tab.
- Past events never appear. The list is hidden when there are no events.
- While a search is typed or any student filter other than All is active (a quick filter
  or the Filters screen), the list is hidden. It comes back when the search is cleared and
  the filter is All.
- A skeleton holds the list's space until the first event load finishes, so the list
  doesn't jump on a cold start.
- Tapping a card opens Event Details. Back returns to Discover.

The list is built by `buildDiscoverEventRow` in `presentation/viewmodels/DiscoverEvents.kt`
and loaded by `DiscoverViewModel`. The card is `EventPostCard` in
`presentation/screens/discover/DiscoverEventPostCard.kt`.

## Buttons

All RSVP buttons go through `repository.rsvpEvent`, the same path the Events tab uses. The
status and counts therefore match on both screens.

| Button | Change | Feedback |
| :--- | :--- | :--- |
| Heart (Interested) | INTERESTED ↔ NONE | Snackbar; the interested count updates. Disabled while going. |
| I'm Going | GOING ↔ NONE | Snackbar; the button shows you're going, and the attendee count on Events updates |
| Share | Opens the Android share sheet with the title, date and time, and place | "No app found to share this event." if there isn't one |
| Add to Calendar (three-dot menu) | Opens the device calendar with the title, time, location and description filled in. No permission needed. | "No calendar app found…" if there isn't one |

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

- Unit tests: `DiscoverEventRowTest`, `DiscoverEventHelpersTest`, `EventShareTextTest`,
  `EventSortingTest`, `EventDtoMappingTest`, `EventCalendarDetailsTest`,
  `CreateEventViewModelTest`.
- In the app with a demo admin (`admin@dbu.edu.et`):
  - The first card is the event with the most attendees, with the Trending badge.
  - The heart and I'm Going change the counts, and the Events tab shows the same status.
  - Typing a search hides the events, and clearing it brings them back.
  - Post an event without a poster: the placeholder and "Organized by Campus Admin" show on
    Discover and Events.
- With Supabase after 011:
  - Post as an admin with a poster and check that the file is in `event-posters`.
  - A student gets no create access.
  - A hidden or blocked attendee is counted but not shown in the avatars.
