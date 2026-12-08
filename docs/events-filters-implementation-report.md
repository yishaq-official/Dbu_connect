# Implementation Report: "This Week", "My Department", and "Going" Event Filters

**Issue:** `feat(events): add "This Week", "My Department", and "Going" filters`  
**Status:** Implemented & verified via unit tests and debug APK build (on-device verification pending ADB reconnection)

---

## 1. Summary of Changes

Added primary quick-filter chips (**"All"**, **"This Week"**, **"My Department"**, and **"Going"**) to the Campus Events screen with persistent filter state in `EventsViewModel`, department-missing empty-state handling, and RSVP persistence in `MockApiService`.

### Key Behaviors Implemented
- **Filter Chip Row:** Added `EventFilter` chips (**"All"**, **"This Week"**, **"My Department"**, **"Going"**) at the start of the `LazyRow` ahead of dynamic category tag chips, highlighted via `DBUChip(selected = ...)`. Tapping **"All"** resets both the primary filter and any active category tag; tapping an active non-`All` filter toggles back to **"All"**.
- **"This Week" Filter:** Filters events occurring within the next 7 days (`effectiveEndTime() >= now && dateTime <= now + 7 days`), including ongoing events and excluding past or >7-day future events.
- **"My Department" Filter & Missing-Department Edge Case:** Matches events against the logged-in user's `department` using normalized department names, common abbreviations/aliases (e.g., `CS`, `SE`/`SWE`, `IT`, `IS`, `ECE`, `MBBS`/`medical`), and significant words with regex word boundaries (`\b`) across `tags`, `title`, and `description`. When `user.department` is null or blank, the screen avoids crashing and renders a `"Department not set"` empty state with a **"Set Department"** action that navigates to `Screen.EditProfile`.
- **"Going" Filter & Mock RSVP Persistence:** Filters events where `rsvpStatus == RsvpStatus.GOING`, and updated `MockApiService.rsvpEvent()` to persist the updated `rsvpStatus` and `attendeeCount` in memory across refreshes.
- **Configuration & Process Persistence:** Backed `selectedFilter`, `selectedTag`, and `showPastEvents` with `SavedStateHandle` inside `EventsViewModel`.

---

## 2. Files Implemented / Modified

| File | Action | Summary of Changes |
| :--- | :--- | :--- |
| `app/src/main/java/com/dbuconnect/data/models/EventSorting.kt` | Modified | Added `EventFilter` enum, `Event.isWithinNextSevenDays()`, `Event.matchesDepartment()` (with `DEPARTMENT_ALIASES` and word-boundary matching), and `filterAndSortEvents()`. |
| `app/src/main/java/com/dbuconnect/data/api/MockApiService.kt` | Modified | Updated `rsvpEvent()` to persist `rsvpStatus` and update `attendeeCount` inside `mockEvents` instead of returning an unpersisted copy. |
| `app/src/main/java/com/dbuconnect/presentation/viewmodels/EventsViewModel.kt` | Modified | Injected `SavedStateHandle` to persist `selectedFilter`, `selectedTag`, and `showPastEvents`; added `allTags`, `isDepartmentMissing`, `selectFilter()`, and combined `sortedEvents` via `filterAndSortEvents()`. |
| `app/src/main/java/com/dbuconnect/presentation/screens/events/EventsScreen.kt` | Modified | Rendered `EventFilter.entries` chips before category tags, added `onNavigateToEditProfile` parameter, added `"Department not set"` prompt (`EmptyState` with `"Set Department"` button), and added tailored empty states for `"This Week"`, `"My Department"`, and `"Going"`. |
| `app/src/main/java/com/dbuconnect/presentation/navigation/NavHost.kt` | Modified | Wired `onNavigateToEditProfile = { navController.navigate(Screen.EditProfile.route) }` into `Screen.Events.route`. |
| `app/src/test/java/com/dbuconnect/data/models/EventSortingTest.kt` | Modified | Added 5 new JUnit 4 unit tests covering `THIS_WEEK`, `MY_DEPARTMENT` (tag/word matching & false-positive prevention), null/blank department safety, `GOING`, and `MockApiService.rsvpEvent()` persistence (10 tests total). |

---

## 3. Acceptance Criteria Status

- [x] Filter chip row includes **"All"**, **"This Week"**, **"My Department"**, and **"Going"**.
- [x] Selecting **"This Week"** filters events occurring within the next 7 days.
- [x] Selecting **"My Department"** filters events matching the logged-in user's department.
- [x] Selecting **"Going"** displays only events the user has RSVP'd to (`RsvpStatus.GOING`).
- [x] Active filter state is clearly highlighted and persists across configuration changes via `SavedStateHandle` in `EventsViewModel`.
- [x] Blank/null user department edge case displays a helpful `"Department not set"` prompt with a `"Set Department"` navigation action instead of crashing.

---

## 4. Verification Results

- **Command:** `bash ./gradlew testDebugUnitTest assembleDebug --offline -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`
  - **Build:** `BUILD SUCCESSFUL` (`app/build/outputs/apk/debug/app-debug.apk`)
  - **Unit Tests:**
    - `com.dbuconnect.data.models.EventSortingTest`: 10/10 passed (0 skipped, 0 failures, 0 errors)
    - `com.example.dbu_connect1.ExampleUnitTest`: 1/1 passed (0 skipped, 0 failures, 0 errors)
- **On-device verification:** Skipped because no ADB device was attached (`adb devices -l` returned an empty list).
