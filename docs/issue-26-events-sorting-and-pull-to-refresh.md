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

## 2. Phased Implementation Plan

### Phase 1: Sorting Utility & Relative Mock Data
**Goal:** Establish a single deterministic sorting rule that works identically for Supabase and offline Mock data.

- **Files to add/modify:**
  - `app/src/main/java/com/dbuconnect/data/models/EventSorting.kt` (new)
  - `app/src/main/java/com/dbuconnect/data/api/MockApiService.kt`
- **Tasks:**
  1. Create `SortedEvents(val upcoming: List<Event>, val past: List<Event>)` and `partitionAndSortEvents(events: List<Event>, nowMillis: Long = System.currentTimeMillis()): SortedEvents`:
     - Effective cutoff per event: `val cutoffTime = event.endTime ?: event.dateTime`.
     - **Upcoming / Ongoing (`cutoffTime >= nowMillis`):** Sort ascending by `dateTime`, tie-break by `title` (soonest first, live events remain at the top).
     - **Past (`cutoffTime < nowMillis`):** Sort descending by `dateTime` (most recently ended first) so past items sit cleanly at the bottom.
  2. Update `MockApiService.mockEvents` with a relative-timestamp helper so timestamps are always calculated relative to current time, including:
     - Unordered upcoming events (e.g., `+3d`, `+1d`, `+5d`, `+2h` ongoing/soon, `+7d`) to prove chronological sorting.
     - At least 1–2 past events (e.g., `-2d`, `-5d`) to prove past-event separation.
  3. Update `MockApiService.getEvents()` to return sorted events (or partition-sorted) so offline calls are already ordered before caching in Room.
- **Phase 1 Exit Criteria:**
  - `partitionAndSortEvents` deterministically places ongoing/upcoming events first (ascending) and past events second (descending).
  - `MockApiService` includes both upcoming and past events relative to `System.currentTimeMillis()`.

---

### Phase 2: Repository & `EventsViewModel` Refresh Architecture
**Goal:** Expose partitioned upcoming/past event streams and add non-destructive pull-to-refresh state without replacing visible content during refresh.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/EventsViewModel.kt`
  - `app/src/main/java/com/dbuconnect/data/repository/AppRepository.kt` *(optional if sorting is applied in `observeEvents()` or kept in `EventsViewModel`)*
- **Tasks:**
  1. Add refresh state to `EventsViewModel`:
     - `isRefreshing: StateFlow<Boolean>` (`_isRefreshing`, default `false`).
     - `refreshError: StateFlow<String?>` (`_refreshError`, one-shot error message for snackbar feedback + `clearRefreshError()`).
     - Optional `showPastEvents: StateFlow<Boolean>` toggle (default `false` or expanded section control depending on chosen past-event presentation).
  2. Split initial loading vs. pull-to-refresh:
     - `loadEvents()`: Sets `_uiState.value = UiState.Loading` only when no cached events exist yet; calls `repository.refreshEvents()` and transitions to `UiState.Success` or `UiState.Error`.
     - `refreshEvents()`: Sets `_isRefreshing.value = true`, calls `repository.refreshEvents()`, updates `UiState.Success` on success, emits `_refreshError` on failure when cached events are already on screen, and resets `_isRefreshing.value = false` in `finally`.
  3. Map `repository.observeEvents()` (and re-evaluate `nowMillis` on refresh/emission) through `partitionAndSortEvents` to expose sorted `upcomingEvents` / `pastEvents` (or a combined `EventsUiModel`).
- **Phase 2 Exit Criteria:**
  - Calling `refreshEvents()` reloads from `AppRepository` while keeping existing events rendered.
  - Both Supabase-backed and Mock-backed flows emit sorted upcoming events first and past events separately.

---

### Phase 3: `EventsScreen` Pull-to-Refresh & Visual Separation UI
**Goal:** Integrate Material 3 `PullToRefreshBox` and cleanly present upcoming vs. past events in the UI.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/events/EventsScreen.kt`
- **Tasks:**
  1. Add `SnackbarHostState` to `Scaffold` and observe `refreshError` so failed pull-to-refresh shows a snackbar instead of replacing the list.
  2. Wrap the screen content inside Material 3 `PullToRefreshBox`:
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
     - Keep `Modifier.fillMaxSize()` on `LazyColumn` so pull-to-refresh works on empty/error states as well.
  3. Update `LazyColumn` rendering:
     - Add `key = { it.id }` to `items(...)` to prevent scroll jumps and image flicker during refresh or RSVP updates.
     - Render **upcoming events** first (soonest first), with an optional `"Happening Now"` badge when `dateTime <= now <= endTime`.
     - Visually separate **past events** at the bottom under a `"Past Events"` header/divider (or toggleable/collapsible section) with muted styling and disabled/read-only RSVP action (`"Ended"`).
  4. Memoize `SimpleDateFormat` instances with `remember` inside `EventCard`.
- **Phase 3 Exit Criteria:**
  - Pulling down on `EventsScreen` triggers the Material 3 refresh indicator and reloads events from the repository.
  - Soonest upcoming event appears at the top; past events are clearly separated at the bottom or toggled cleanly.

---

### Phase 4: Unit Tests & On-Device Verification
**Goal:** Verify sorting edge cases, refresh state behavior, and end-to-end UX on Android.

- **Files to add/run:**
  - `app/src/test/java/com/dbuconnect/data/models/EventSortingTest.kt` (new)
  - `app/src/test/java/com/dbuconnect/presentation/viewmodels/EventsViewModelTest.kt` (new, if test dependencies/coroutines test helper are available or unit test `EventSorting` + ViewModel)
- **Tasks:**
  1. Write JUnit tests for `partitionAndSortEvents`:
     - Unordered upcoming events -> sorted soonest `dateTime` first.
     - Ongoing event (`dateTime < now < endTime`) -> remains in `upcoming`.
     - Past events (`cutoff < now`) -> placed in `past` (most recent first), never above upcoming events.
     - Event with `endTime == null` -> uses `dateTime` as cutoff.
  2. Run unit tests and debug build:
     - `./gradlew testDebugUnitTest`
     - `./gradlew assembleDebug`
  3. Verify on connected phone (`SM_A065F`) in both Mock mode and Supabase mode:
     - Initial open shows soonest upcoming event first.
     - Past events appear below/separated rather than before upcoming events.
     - Pull-to-refresh spinner appears and updates the list without blanking the screen.
- **Phase 4 Exit Criteria:**
  - All unit tests pass, `assembleDebug` succeeds, and behavior is verified on device.

---

## 3. Recommended Improvements Beyond the Minimal Ticket

1. **Use `endTime ?: dateTime` instead of `dateTime` alone for the "past" cutoff:**
   - An event that started 30 minutes ago and runs for 3 hours is still happening right now. Checking `endTime ?: dateTime` avoids prematurely demoting live events and enables a `"Happening Now"` badge.
2. **Preserve list + show `Snackbar` on pull-to-refresh error:**
   - Avoid setting `UiState.Loading` or `UiState.Error` when `events` is non-empty during pull-to-refresh so users keep seeing cached events if the network fails.
3. **Add `key = { it.id }` and disable RSVP on past events:**
   - Adding `key = { it.id }` prevents scroll jumps during refresh, and marking past events as `"Ended"` prevents users from clicking `"RSVP Now"` on finished events.
4. **Sort past events descending (`most recently ended first`) at the bottom:**
   - More useful than ascending order when scrolling down to check recent campus events.
5. **Reuse this `PullToRefreshBox` pattern on Discover, Matches, and Notifications later:**
   - Since those screens do not implement `PullToRefreshBox` yet, `EventsScreen` can serve as the clean reference pattern for the rest of the app.
