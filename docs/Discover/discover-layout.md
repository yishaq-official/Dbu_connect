# Discover layout, Messages and Connections

This page describes the main tabs after the redesign: the Discover rows, the event post card,
All Students, the Messages tab and the Connections tab. For the event data, posting and the
Supabase setup, see [discover-events-and-posts.md](discover-events-and-posts.md).

## Bottom bar

A floating pill bar with five tabs: **Discover**, **Connections**, **Messages**, **Events** and
**Profile**. The selected tab uses white text on green. The bar shows only on these five
tabs, so it is hidden on pages such as Chat, Filters and All Students.

## Discover

From top to bottom:

1. **Search bar and chips.** The quick filters (All, My Department, Same Year, Study Buddies,
   Connections), then the **Study Groups** and **Events Hub** shortcut chips.
2. **Recommended Profiles.** The best-ranked students you aren't connected with yet: pending
   requests to you first, then the same department, the same year and shared interests.
   Each card has a round photo, name, department and year, and a **Connect** button (or
   Requested / Accept / Message, depending on the connection). This is a horizontal
   scrolling row. **See All** opens All Students.
3. **Upcoming Events.** A vertical list of full-width event cards, at most 5
   (`DISCOVER_EVENT_LIST_LIMIT`). The trending event (the most GOING attendees, ties go to the
   sooner one) comes first with its **Trending** badge. The rest follow, soonest first. Past
   events never appear. **See All** opens the Events tab.
4. **From Your Department.** Other students in your department, as a horizontal row.

There is no Explore Campus section. Students from other departments who aren't in
Recommended Profiles are reached through **See All**, which opens All Students with every
student.

Rules for the rows:

- **One row per student.** A student shown in Recommended Profiles is left out of From Your
  Department.
- **At most 10 cards per row** (`DISCOVER_ROW_LIMIT`). **See All** shows everyone.
- If your department isn't set, From Your Department is hidden.
- Rows with nobody in them are hidden.

The rows are built by `buildDiscoverSections` (`presentation/viewmodels/DiscoverViewModel.kt`)
and `buildDiscoverEventRow` (`presentation/viewmodels/DiscoverEvents.kt`).

### Searching and filtering

While a search is typed, or any filter other than All is on (a quick filter or the Filters
screen), all the rows are hidden. Discover then shows **Matching Students (n)**: every
matching student as a vertical list of full cards. The rows come back when the search is
cleared and the filter is All again.

### Event post card

`EventPostCard` (`presentation/screens/discover/DiscoverEventPostCard.kt`). It takes the
full width of the screen. From top to bottom:

- The organizer's name ("DBU Campus" when there is none) and a three-dot menu with
  **Add to Calendar**. This opens the device calendar with the details filled in.
- The poster, or the themed placeholder when there is none, with the Trending badge on the
  trending event.
- The title, the date and time, the place ("Place to be announced" when it's blank) and a
  short description.
- A heart with the real Interested count, **Share**, and **I'm Going**.

The heart switches between INTERESTED and NONE, and I'm Going switches between GOING and
NONE. Both use the same RSVP path as the Events tab. The heart is disabled while you're
going, so one tap can't cancel your registration. There are no comments, no "posted ... ago"
times and no made-up numbers.

**Share** opens the Android share sheet with plain text: the title, the date and time, and
the place. Blank parts are left out. The text is built by `eventShareText`
(`presentation/util/EventShareIntent.kt`). If no app can share, a snackbar says so.

### All Students

**See All** on a student row opens All Students (`discover/students`). It lists every student
that matches Discover's current search and filters, as full cards with the profile sheet
and connection buttons. It shares its ViewModel with Discover, so a connection change shows
on both.

## Messages

The Messages tab lists your chats with each connection's photo, the last message and an unread
badge. The tab icon shows the total unread count. **Search chats or messages...** filters by name or message text. When
there are no chats yet, the empty state links to Connections.

## Connections

The Connections tab (route `friends`) has two segments:

- **Connections:** a banner for pending requests with **Review**, then **All Connections (n)**
  and everyone in one 2-column grid, newest first, each person once. Each card is the photo
  grid card (`DiscoverGridCard`): photo on top with the "looking for" badge, then name and age,
  department and year, and a **Message** button. A missing photo shows the person's initial;
  a missing age, or a missing department and year, is left out. Long text is cut with "...",
  and cards in a row have the same height, so the buttons line up. **Search connections...**
  filters the grid. Tapping a card opens the profile sheet. Pull down to refresh. The empty
  states are "No connections yet" and "No matching connections".
- **Requests:** Incoming Requests (accept or decline) and Sent Requests (cancel).

## Tests

- `DiscoverRankingTest`: ranking, Recommended Profiles, one row per student, 10 per row,
  the matching list while searching or filtering, and the rows coming back when cleared.
- `DiscoverEventRowTest`: the Upcoming Events list (trending first, soonest first, no past
  events, at most 5).
- `EventShareTextTest`: the share text.
- `DiscoverEventHelpersTest`: the time label, the organizer label and the RSVP toggles.
- `ConnectionsListTest`: newest first, each person once, the year from the cached card, the
  profile card for each connection and the search match.
