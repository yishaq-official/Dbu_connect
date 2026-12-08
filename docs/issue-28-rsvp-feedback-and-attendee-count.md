# Implementation Plan: RSVP Confirmation Feedback & Attendee Count Visibility (Issue #28)

**Issue:** `ui(events): improve RSVP confirmation feedback and attendee count visibility` ([#28](https://github.com/yishaq-official/Dbu_connect/issues/28))  
**Scope:** Subtask #28 only (optimistic RSVP toggling with offline rollback, confirmation/error feedback, prominent attendee count visibility on event cards and event detail screen, and real-time count sync across Room, Supabase, and Mock data).

---

## 1. Current State & Gaps Identified

1. **RSVP does not toggle and provides no feedback**
   - `EventsScreen.kt` (`onRsvp = { viewModel.rsvp(event.id, RsvpStatus.GOING) }`) always sends `RsvpStatus.GOING` and never toggles back to `RsvpStatus.NONE`.
   - `EventsViewModel.rsvp()` ignores the `Result<Event>` returned by `AppRepository.rsvpEvent()`, so neither success confirmations nor offline/network failures reach the user.
2. **No optimistic UI or rollback on failure**
   - `AppRepository.rsvpEvent()` waits for `api.rsvpEvent(...)` to finish before calling `eventDao.updateEvent(...)`, causing noticeable latency on the button and attendee count and leaving no rollback mechanism when offline.
3. **Event Detail screen is missing from navigation**
   - `Screen.EventDetail` (`"event/{eventId}"`) is declared in `app/src/main/java/com/dbuconnect/presentation/navigation/Screen.kt`, but there is no `EventDetailScreen` composable, no `composable(Screen.EventDetail.route)` in `NavHost.kt`, and no click handler on `EventCard` in `EventsScreen.kt`.
4. **Attendee count visibility on cards can be clearer**
   - `EventCard` currently renders plain text `"${event.attendeeCount} Going"` without a dedicated people/group icon or prominent pill/badge, and there is no detail view displaying full description + prominent attendee count + RSVP action.
5. **Singleton fallback gap in `SupabaseApiService`**
   - `SupabaseApiService.getEvents()` and `SupabaseApiService.rsvpEvent()` instantiate `MockApiService()` inline instead of using the `@Singleton MockApiService`, which breaks RSVP state continuity in fallback mode on subsequent refreshes.

---

## 2. Phased Implementation Plan

### Phase 1: Data Layer Optimistic RSVP, Rollback & Event Observation
**Goal:** Make Room the single source of truth for immediate optimistic RSVP updates, authoritative Supabase/Mock reconciliation, automatic rollback on failure, and single-event observation for detail screens.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/data/db/Daos.kt`
  - `app/src/main/java/com/dbuconnect/data/repository/AppRepository.kt`
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/models/EventSorting.kt` *(optional small helper for optimistic count/status calculation so it can be unit-tested cleanly)*
- **Tasks:**
  1. **Add `observeEvent(id: String): Flow<Event?>` to `EventDao`** (`Daos.kt`) and expose `observeEvent(eventId: String): Flow<Event?>` from `AppRepository`.
  2. **Add pure optimistic-update helper** (e.g., `Event.withOptimisticRsvp(targetStatus: RsvpStatus): Event`):
     - Computes `delta`: `+1` when transitioning from non-`GOING` to `GOING`; `-1` when transitioning from `GOING` to non-`GOING`; `0` otherwise.
     - Returns `copy(rsvpStatus = targetStatus, attendeeCount = (attendeeCount + delta).coerceAtLeast(0))`.
  3. **Implement optimistic update + rollback in `AppRepository.rsvpEvent(eventId, status)`:**
     - Fetch `val snapshot = eventDao.getEvent(eventId)`.
     - If `snapshot != null`, immediately persist `eventDao.updateEvent(snapshot.withOptimisticRsvp(status))` before calling `api.rsvpEvent(eventId, status)`.
     - On API success: persist the authoritative server/mock `Event` (`eventDao.updateEvent(updatedEvent)`).
     - On API failure (e.g., offline / HTTP error): restore `snapshot` (`eventDao.updateEvent(snapshot)`) and return `Result.failure(error)`.
  4. **Inject `@Singleton MockApiService` into `SupabaseApiService`** (constructor injection via Hilt) instead of calling `MockApiService()` inline in `getEvents()` and `rsvpEvent()`, ensuring fallback events preserve RSVP state across refreshes.
- **Phase 1 Exit Criteria:**
  - `AppRepository.rsvpEvent()` immediately writes optimistic status & count to Room, reconciles with API response on success, and rolls back to exact snapshot on failure.
  - `observeEvent(id)` emits real-time Room updates for any event detail observer.

---

### Phase 2: `EventsViewModel` Toggle, In-Flight Guard & Feedback Events
**Goal:** Support toggling RSVP (`GOING` <-> `NONE`), prevent concurrent double-tap races per event, and emit structured confirmation / rollback error messages.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/EventsViewModel.kt`
- **Tasks:**
  1. **Add feedback & in-flight state:**
     - `data class RsvpFeedback(val message: String, val isError: Boolean = false, val retryEventId: String? = null, val retryStatus: RsvpStatus? = null)` (or `SharedFlow` / `StateFlow<RsvpFeedback?>` with `clearRsvpFeedback()`).
     - `pendingRsvpIds: StateFlow<Set<String>>` (`_pendingRsvpIds`) to prevent concurrent duplicate requests on the same event while still showing optimistic button state immediately.
  2. **Add `toggleRsvp(event: Event)` (and keep/update `rsvp(eventId, status)`):**
     - Guard: ignore if `event.id in _pendingRsvpIds.value` or `event.isPast()`.
     - Determine `targetStatus = if (event.rsvpStatus == RsvpStatus.GOING) RsvpStatus.NONE else RsvpStatus.GOING`.
     - Add `event.id` to `_pendingRsvpIds`, call `repository.rsvpEvent(event.id, targetStatus)`.
     - On success: emit confirmation feedback:
       - `RsvpStatus.GOING` -> `"You're going to ${event.title}"`
       - `RsvpStatus.NONE` -> `"RSVP removed for ${event.title}"`
     - On failure: emit actionable error feedback (`isError = true`, `retryEventId = event.id`, `retryStatus = targetStatus`), e.g. `"Could not update RSVP. Check your connection and try again."` (supporting Snackbar `"Retry"` action).
     - Remove `event.id` from `_pendingRsvpIds` in `finally`.
  3. **Expose single-event flow helper** (`fun observeEvent(eventId: String): Flow<Event?> = repository.observeEvent(eventId)`) or a dedicated `EventDetailViewModel` for `EventDetailScreen`.
- **Phase 2 Exit Criteria:**
  - Tapping RSVP toggles between `GOING` and `NONE`.
  - Success and failure feedback events fire accurately and clear cleanly.
  - Concurrent taps on the same event cannot corrupt rollback snapshots.

---

### Phase 3: Prominent Attendee Count UI, Confirmation Snackbar & `EventDetailScreen`
**Goal:** Surface attendee counts clearly on both event cards and a new Event Detail screen, wire navigation, and display immediate confirmation/rollback Snackbars.

- **Files to add/modify:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/events/EventsScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/events/EventDetailScreen.kt` (new)
  - `app/src/main/java/com/dbuconnect/presentation/navigation/NavHost.kt`
- **Tasks:**
  1. **Upgrade `EventCard` in `EventsScreen.kt`:**
     - Make `EventCard` clickable (`onClick = { onEventClick(event.id) }`) to open `EventDetailScreen`.
     - Replace plain attendee text with a prominent attendee badge/row using `Icons.Outlined.Group` (or `Icons.Filled.People`) and clear formatting: `"${event.attendeeCount} going"` (or `"${event.attendeeCount} attended"` for past events) + `"${event.attendeesFromDept} from your major"` when `> 0`.
     - Wire RSVP button to `viewModel.toggleRsvp(event)`; reflect immediate optimistic state (`"Going ✓"` vs `"RSVP Now"`) with an optional subtle inline indicator or disabled double-tap while `event.id in pendingRsvpIds`.
  2. **Snackbar confirmation & actionable error in `EventsScreen` (and `EventDetailScreen`):**
     - Observe `rsvpFeedback` in `LaunchedEffect`.
     - Show `Snackbar` with `duration = SnackbarDuration.Short` on success (`"You're going to [Event Name]"` / `"RSVP removed..."`), and `actionLabel = "Retry"` on error so tapping `"Retry"` re-attempts `viewModel.rsvp(retryEventId, retryStatus)`.
  3. **Create `EventDetailScreen.kt` and register in `NavHost.kt`:**
     - Route `Screen.EventDetail.route` (`event/{eventId}`) in `NavHost.kt`.
     - Displays hero image, status badge (`Happening Now` / `Ended`), category tags, title, full event `description`, date, time (`dateTime`–`endTime`), location, prominent attendee count card/chip (`Icons.Outlined.Group` + `"${event.attendeeCount} going"` + department count), and sticky/bottom RSVP action bar synced to the same Room-backed `Event` + confirmation/rollback Snackbar.
     - Note: using a dedicated `EventDetailViewModel` (with `SavedStateHandle` reading `eventId` and injecting `AppRepository`) or sharing `EventsViewModel` ensures consistent optimistic UI + rollback in both views.
- **Phase 3 Exit Criteria:**
  - Tapping an event card opens `EventDetailScreen` with prominent attendee count and RSVP button.
  - Tapping RSVP on either `EventsScreen` or `EventDetailScreen` updates the button & `"X going"` count immediately, shows confirmation Snackbar, and rolls back with `"Retry"` Snackbar on failure.

---

### Phase 4: Unit Tests, Build & On-Device Verification
**Goal:** Verify optimistic count math, rollback on API failure, toggle behavior, and end-to-end UX on device.

- **Files to add/modify:**
  - `app/src/test/java/com/dbuconnect/data/models/EventSortingTest.kt` *(or `EventRsvpTest.kt`)*
  - `app/src/test/java/com/dbuconnect/data/repository/AppRepositoryRsvpTest.kt` (new, using lightweight fake `DBUApiService` & fake/in-memory `EventDao` without extra test dependencies)
- **Tasks:**
  1. Write unit tests for:
     - `withOptimisticRsvp` count increment (`NONE -> GOING`), decrement (`GOING -> NONE`), no-op (`GOING -> GOING`), and non-negative clamp (`0` cannot become `-1`).
     - `AppRepository.rsvpEvent()` optimistic Room update -> server reconciliation on success.
     - `AppRepository.rsvpEvent()` rollback to exact original `rsvpStatus` and `attendeeCount` when API fails (offline simulation).
     - `MockApiService.rsvpEvent()` incrementing/decrementing `attendeeCount` accurately on toggle.
  2. Run verification commands:
     - `bash ./gradlew testDebugUnitTest assembleDebug -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`
  3. Install & verify on connected phone (`SM_A065F`) when ADB wireless debugging is connected:
     - Verify tapping RSVP updates button + `"X going"` immediately and displays confirmation Snackbar.
     - Verify tapping again removes RSVP, decrements count, and shows `"RSVP removed..."` Snackbar.
     - Verify opening `EventDetailScreen` shows matching `"X going"` count and synced RSVP state.
     - Verify turning on airplane mode / disconnecting network rolls back the optimistic UI and shows the actionable error Snackbar with `"Retry"`.
- **Phase 4 Exit Criteria:**
  - All unit tests pass, `assembleDebug` succeeds, and optimistic RSVP + rollback + detail screen sync are verified on device.

---

## 3. Recommended Improvements Beyond the Minimal Ticket

1. **Use Room as the single optimistic source of truth (instead of separate UI-local maps):**
   - Writing the optimistic update straight into `EventDao` automatically keeps `EventsScreen`, `"Going"` filter results, and `EventDetailScreen` in sync with zero extra state-reconciliation bugs.
2. **Provide a `"Retry"` action on the rollback error Snackbar:**
   - The ticket asks for an *"actionable error message if the Supabase RSVP request fails while offline"*; attaching `actionLabel = "Retry"` on the `Snackbar` lets students immediately retry once back online.
3. **Protect against double-tap snapshot corruption with `pendingRsvpIds`:**
   - Guarding concurrent RSVP calls per `eventId` avoids two rapid taps overwriting the true pre-flight rollback snapshot.
4. **Fix `SupabaseApiService`'s inline `MockApiService()` instantiation:**
   - Injecting the `@Singleton MockApiService` guarantees that mock fallback RSVPs and attendee counts survive pull-to-refresh as well.
