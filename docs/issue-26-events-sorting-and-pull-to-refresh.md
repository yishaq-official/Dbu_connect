# Implementation Plan: Default Sort by Upcoming Events & Pull-to-Refresh (Issue #26)

**Issue:** `feat(events): default sort by upcoming events and add pull-to-refresh` ([#26](https://github.com/yishaq-official/Dbu_connect/issues/26))  
**Scope:** Subtask #26 only (events default chronological sorting, past-event handling, mock timestamps, and `PullToRefreshBox` on the Events screen).

---

## 1. Current State & Gaps Identified

1. **Sorting puts past events before upcoming events**
   - `EventDao.observeEvents()` (`app/src/main/java/com/dbuconnect/data/db/Daos.kt`) queries `SELECT * FROM events ORDER BY dateTime ASC`.
   - Supabase RPC `get_events_for_current_user()` (`supabase/migrations/001_initial_backend.sql`) uses `order by e.date_time asc`.
   - Simple ascending order places older (past) timestamps at the very top above upcoming events.
2. **Mock data (`MockApiService.kt`) is unordered and lacks past events**
   - `mockEvents` (`app/src/main/java/com/dbuconnect/data/api/MockApiService.kt`) currently orders items as `+3d`, `+5d`, `+2d`, `+7d` (so `event_3` at `+2d` appears third).
   - No past events exist in `mockEvents` to demonstrate/verify past-event placement or filtering.
   - `MockApiService.createEvent()` prepends created events at index `0` regardless of `dateTime`.
3. **ViewModel loading state breaks pull-to-refresh UX**
   - `EventsViewModel.loadEvents()` (`app/src/main/java/com/dbuconnect/presentation/viewmodels/EventsViewModel.kt`) unconditionally sets `_uiState.value = UiState.Loading`.
   - `EventsScreen` (`app/src/main/java/com/dbuconnect/presentation/screens/events/EventsScreen.kt`) replaces the entire list with a centered `CircularProgressIndicator` whenever `uiState` is `UiState.Loading`, which would hide the list during a pull-to-refresh gesture.
4. **Codebase note on `PullToRefreshBox`**
   - Although the issue references Discover, Matches, and Notifications, none of `DiscoverScreen`, `MatchesScreen`, or `NotificationsScreen` currently implement `PullToRefreshBox`.
   - Compose BOM `2025.04.01` includes Material 3 `1.3.x`, providing `androidx.compose.material3.pulltorefresh.PullToRefreshBox`. Adding it cleanly in `EventsScreen` establishes the standard pattern for the other screens later.

---

## 2. Proposed Architecture & Design

### A. Deterministic Event Sorting Helper (`EventSorter` / pure Kotlin utility)
Create a small, testable pure-Kotlin helper (e.g., `app/src/main/java/com/dbuconnect/data/models/EventSorting.kt` or inside `EventsViewModel` + shared utility):

- **Ongoing vs. Upcoming vs. Past rule:**
  - Define an event's effective cutoff time as `val cutoffTime = event.endTime ?: event.dateTime`.
  - **Upcoming / Ongoing (`cutoffTime >= nowMillis`):** Sorted ascending by `dateTime` (`compareBy<Event> { it.dateTime }.thenBy { it.title }`), so events happening now or soonest appear first.
  - **Past (`cutoffTime < nowMillis`):** Pushed after all upcoming events and sorted descending by `dateTime` (most recently ended first), or separated into a collapsible/labeled `"Past Events"` section at the bottom.
- **Why sort in a shared Kotlin helper (in addition to backend/DAO)?**
  - Guarantees identical ordering across **Supabase**, **Room cache**, and **MockApiService** (including when `SupabaseApiService.getEvents()` falls back to `MockApiService` or when an event is newly created).
  - Keeps sorting easily unit-testable with JUnit using an injected `nowMillis` parameter.

### B. Data & Mock Layer Updates
1. **`MockApiService.kt`**
   - Update `mockEvents` timestamps relative to `now` (e.g., via helper `relativeTime(daysOffset, hoursOffset)`):
     - Include both **upcoming** events (e.g., `+2 hours` / ongoing, `+1 day`, `+3 days`, `+5 days`, `+7 days`, intentionally declared out of order or ordered to verify sorting) and **1–2 past events** (e.g., `-2 days`, `-5 days`) so past-event separation/bottom placement is immediately verifiable offline.
   - Ensure `getEvents()` returns events sorted via the shared sorting helper (or let `AppRepository`/`EventsViewModel` apply the canonical sort so both `MockApiService` and `SupabaseApiService` behave identically).
2. **`SupabaseApiService.kt` & `AppRepository.kt`**
   - In `AppRepository.observeEvents()` (or `EventsViewModel`), map the Room `Flow<List<Event>>` through the shared sorting/partitioning logic so the UI always receives:
     - Upcoming/ongoing events first (soonest `dateTime` first)
     - Past events second (most recent first) or grouped separately.
   - Note: `EventDao.observeEvents()` can remain `ORDER BY dateTime ASC` as a stable DB baseline without requiring a Room schema migration.
   - Optional Supabase SQL improvement (non-breaking): keep `get_events_for_current_user()` compatible; client-side partitioning guarantees consistent behavior regardless of server clock/timezone.

### C. `EventsViewModel` State & Refresh Separation
Update `app/src/main/java/com/dbuconnect/presentation/viewmodels/EventsViewModel.kt`:
- Add:
  - `private val _isRefreshing = MutableStateFlow(false)`
  - `val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()`
  - `private val _refreshError = MutableStateFlow<String?>(null)` (one-shot message for snackbar when pull-to-refresh fails while cached events are already visible)
  - Optional toggle state for past events: `private val _showPastEvents = MutableStateFlow(false)` (or render past events in a visually distinct bottom section).
- Refactor loading:
  - `loadEvents()` (initial load / retry from empty error state): sets `_uiState.value = UiState.Loading` only when there are no cached events yet, calls `repository.refreshEvents()`, and sets `UiState.Success` or `UiState.Error`.
  - `refreshEvents()` (called by `PullToRefreshBox`): sets `_isRefreshing.value = true`, calls `repository.refreshEvents()`, updates `_uiState` to `UiState.Success` on success (or emits `_refreshError` if events are already cached on failure), and resets `_isRefreshing.value = false` in `finally`.
- Expose sorted/partitioned state cleanly:
  - `upcomingEvents` and `pastEvents` (or a `EventsListState` / sorted `events` flow) computed with `System.currentTimeMillis()` on each emission / refresh trigger.

### D. `EventsScreen` UI (`PullToRefreshBox` + Visual Separation)
Update `app/src/main/java/com/dbuconnect/presentation/screens/events/EventsScreen.kt`:
1. **Wrap content in Material 3 `PullToRefreshBox`:**
   ```kotlin
   PullToRefreshBox(
       isRefreshing = isRefreshing,
       onRefresh = { viewModel.refreshEvents() },
       modifier = Modifier
           .fillMaxSize()
           .padding(paddingValues)
   ) {
       LazyColumn(...) { ... }
   }
   ```
   - Ensure `LazyColumn` uses `Modifier.fillMaxSize()` so pull-to-refresh gestures work even when the list is empty or showing an `EmptyState` / error state.
   - Add `SnackbarHost` to `Scaffold` to display transient refresh errors without wiping cached events.
2. **Visual separation of Upcoming vs. Past events:**
   - Render upcoming/ongoing events first (soonest first).
   - If `pastEvents.isNotEmpty()`, either:
     - Render them below a subtle `"Past Events"` divider/header (muted styling or `"Ended"` badge on past `EventCard`s, with RSVP button disabled/read-only for past events), **or**
     - Show a `"Past Events (N)"` expandable section / toggle chip collapsed by default so students focus on upcoming events without losing access to past history.
3. **List stability & polish:**
   - Add `key = { it.id }` to `items(...)` in `LazyColumn` so item state, scroll position, and Coil images do not flicker when refreshing or updating RSVP status.

---

## 3. Step-by-Step Implementation Checklist

1. **Add sorting utility** (`EventSorting.kt` in `data/models/` or `domain/`):
   - Implement `partitionAndSortEvents(events: List<Event>, nowMillis: Long = System.currentTimeMillis()): Pair<List<Event>, List<Event>>` (or `SortedEvents(upcoming, past)`).
   - Handle `endTime ?: dateTime` so ongoing events stay in `upcoming`.
2. **Update `MockApiService.kt`**:
   - Add relative-time helper and include both out-of-order upcoming events and 1–2 past events in `mockEvents`.
   - Ensure `getEvents()` returns sorted events (upcoming first, soonest first).
3. **Update `EventsViewModel.kt`**:
   - Add `isRefreshing`, `refreshEvents()`, and `refreshError` handling without clearing the visible list on refresh.
   - Apply `partitionAndSortEvents` to observed events (re-evaluating `nowMillis` on refresh/emission).
4. **Update `EventsScreen.kt`**:
   - Wrap the `LazyColumn` in Material 3 `PullToRefreshBox`.
   - Add `key = { it.id }` on `LazyColumn` items.
   - Visually separate upcoming events (top, soonest first) and past events (bottom section / collapsible or muted).
   - Add `SnackbarHost` for refresh errors.
5. **Add Unit Tests (`app/src/test/...`)**:
   - Test `partitionAndSortEvents` with:
     - Unordered upcoming events -> sorted soonest first.
     - Ongoing event (`dateTime < now < endTime`) -> remains in upcoming.
     - Past events (`cutoff < now`) -> placed in `past` (most recent first) and never ahead of upcoming events.
     - Events without `endTime` -> uses `dateTime` as cutoff.
   - Test `EventsViewModel` refresh state transitions (`isRefreshing` true -> false, preserves list on refresh error).
6. **Build & Manual Verification**:
   - Run `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`.
   - Verify on device/emulator in both **Mock mode** and **Supabase mode**:
     - Soonest upcoming event appears at top.
     - Past events appear below / separated.
     - Pulling down triggers `PullToRefreshBox` indicator and reloads events from repository.

---

## 4. Recommended Improvements Beyond the Minimal Ticket

1. **Use `endTime ?: dateTime` instead of `dateTime` alone for "past" cutoff:**
   - An event that started 30 minutes ago and runs for 3 hours is still happening right now. Checking `endTime ?: dateTime` avoids prematurely hiding/demoting live events, and lets the card display a `"Happening Now"` badge.
2. **Preserve list + show `Snackbar` on pull-to-refresh error:**
   - Avoid setting `UiState.Loading` or `UiState.Error` when `events` is non-empty during a pull-to-refresh, so users keep seeing cached events if their network hiccups.
3. **Add `key = { it.id }` and disable RSVP on past events:**
   - Adding `key = { it.id }` prevents scroll jumps during refresh, and marking past events as `"Ended"` prevents users from clicking `"RSVP Now"` on an event that already happened.
4. **Memoize `SimpleDateFormat` in `EventCard`:**
   - Wrap `SimpleDateFormat` in `remember` inside `EventCard` so scrolling/refreshing does not allocate formatters on every recomposition.
5. **Roll out `PullToRefreshBox` to Discover, Matches, and Notifications later:**
   - Since those screens do not have `PullToRefreshBox` yet, extracting a tiny reusable wrapper or following this exact `isRefreshing` + `PullToRefreshBox` pattern will make adding it to the other tabs straightforward.
