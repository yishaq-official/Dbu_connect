# Implementation Report: Default Sort by Upcoming Events & Pull-to-Refresh

**Issue:** `feat(events): default sort by upcoming events and add pull-to-refresh` ([#26](https://github.com/yishaq-official/Dbu_connect/issues/26))  
**Status:** Implemented & verified via unit tests and debug APK build (on-device verification pending ADB reconnection)

---

## 1. Summary of Changes

Implemented chronological event sorting (upcoming/ongoing soonest-first, past events separated at the bottom most-recently-ended-first) across both Supabase-backed Room streams and the offline Mock API, along with Material 3 pull-to-refresh on the Events screen.

### Key Behaviors Implemented
- **Partitioned Chronological Sorting:** Events with `(endTime ?: dateTime) >= now` appear in the upcoming section sorted ascending by `dateTime` (tie-broken by `title`). Events that already started and have not ended yet (`dateTime <= now <= endTime`) stay in upcoming and show a **"Happening Now"** badge. Past events (`(endTime ?: dateTime) < now`) are placed in a collapsible **"Past Events (N)"** section at the bottom (collapsed by default), sorted descending by `dateTime`, with muted card styling, an **"Ended"** badge, and a disabled **"Ended"** button.
- **Pull-to-Refresh (`PullToRefreshBox`):** Separated initial load (`UiState.Loading` when no cached events exist) from `refreshEvents()` (`isRefreshing: StateFlow<Boolean>`), so pulling down keeps existing events visible, animates the Material 3 refresh indicator, and surfaces refresh errors in a `Snackbar` rather than replacing the list.
- **Relative Mock Event Timestamps:** Updated `MockApiService` to generate timestamps relative to `System.currentTimeMillis()`, including unordered upcoming events (`+2d`, `+3d`, `+5d`, `+7d`), an ongoing event (`-1h` to `+2h`), and past events (`-2d`, `-5d`).

---

## 2. Files Implemented / Modified

| File | Action | Summary of Changes |
| :--- | :--- | :--- |
| `docs/issue-26-events-sorting-and-pull-to-refresh.md` | Created | Phased implementation plan and technical design notes for Issue #26. |
| `app/src/main/java/com/dbuconnect/data/models/EventSorting.kt` | Created | Added `SortedEvents`, `Event.effectiveEndTime()`, `Event.isPast()`, `Event.isOngoing()`, and `partitionAndSortEvents()`. |
| `app/src/main/java/com/dbuconnect/data/api/MockApiService.kt` | Modified | Added `relativeTimeMillis()` and `buildInitialMockEvents()` with upcoming, ongoing, and past mock events; updated `getEvents()` to return `partitionAndSortEvents(mockEvents).allOrdered`. |
| `app/src/main/java/com/dbuconnect/data/repository/AppRepository.kt` | Modified | Mapped `observeEvents()` Room stream through `partitionAndSortEvents(events).allOrdered` for consistent sorting across Supabase and Mock data. |
| `app/src/main/java/com/dbuconnect/presentation/viewmodels/EventsViewModel.kt` | Modified | Added `isRefreshing`, `refreshError`, `showPastEvents`, `sortedEvents`, `refreshEvents()`, `clearRefreshError()`, `toggleShowPastEvents()`, and shared `handleRefreshResult()`. |
| `app/src/main/java/com/dbuconnect/presentation/screens/events/EventsScreen.kt` | Modified | Wrapped `LazyColumn` in Material 3 `PullToRefreshBox`, added `SnackbarHost` for `refreshError`, added stable `key`s, memoized `SimpleDateFormat` in `EventCard`, and added `PastEventsHeader` with `"Happening Now"` / `"Ended"` UI states. |
| `app/src/test/java/com/dbuconnect/data/models/EventSortingTest.kt` | Created | Added 5 JUnit 4 unit tests covering `partitionAndSortEvents`, ongoing/past boundary logic, title tie-breaking, empty input, and `MockApiService.getEvents()`. |

---

## 3. Acceptance Criteria Status

- [x] Events list defaults to sorting chronologically by upcoming event start time (soonest first).
- [x] Past events are pushed to the bottom in a visually separated, collapsible `"Past Events"` section (collapsed by default).
- [x] Pull-to-refresh is implemented with Material 3 `PullToRefreshBox` on the Events screen and reloads events from `AppRepository`.
- [x] Sorting works consistently across both Supabase/Room and the offline `MockApiService` layer.
- [x] Mock event timestamps are relative to the current date and include upcoming, ongoing, and past entries.

---

## 4. Verification Results

- **Command:** `bash ./gradlew testDebugUnitTest assembleDebug -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`
  - **Build:** `BUILD SUCCESSFUL` (`app/build/outputs/apk/debug/app-debug.apk`)
  - **Unit Tests:**
    - `com.dbuconnect.data.models.EventSortingTest`: 5/5 passed (0 skipped, 0 failures, 0 errors)
    - `com.example.dbu_connect1.ExampleUnitTest`: 1/1 passed (0 skipped, 0 failures, 0 errors)
- **On-device verification:** Skipped because no ADB device was attached (`adb devices -l` empty / `10.42.0.88:33053` returned `No route to host`).
