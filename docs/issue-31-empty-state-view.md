# Implementation Plan: Standardized `EmptyStateView` Component with Primary Actions (Issue #31)

**Issue:** `ui(shared): create standardized empty-state component with primary actions` ([#31](https://github.com/yishaq-official/Dbu_connect/issues/31))  
**Scope:** Subtask #31 only (reusable `EmptyStateView` component with icon/illustration, title, description, optional primary/secondary actions, KDoc adoption guide for Discover/Matches/Notifications, and integration into the Events screens).

---

## 1. Current State & Gaps Identified

1. **Existing `EmptyState` in `SharedComponents.kt` is too limited**
   - `EmptyState` (`app/src/main/java/com/dbuconnect/presentation/components/SharedComponents.kt`, lines 163–221) only accepts `(title, description, actionText, onAction, modifier)`.
   - It hardcodes `Icons.Outlined.Search`, has no custom illustration slot, has no secondary action button, uses a fixed `width(200.dp)` button, adds an unconditional `48.dp` top spacer, and does not center-align `title`.
2. **Existing callers across the app**
   - `EventsScreen.kt`, `EventDetailScreen.kt`, `DiscoverScreen.kt`, `MatchesScreen.kt`, and `NotificationsScreen.kt` currently import `EmptyState` from `com.dbuconnect.presentation.components`.
   - Keeping `EmptyState` as a backward-compatible forwarding wrapper to `EmptyStateView` avoids breaking `DiscoverScreen`, `MatchesScreen`, or `NotificationsScreen` while teammates (Tsion & Yirgalem) migrate their screens.
3. **Events empty-state gaps**
   - In `EventsScreen.kt`, when `selectedFilter == EventFilter.ALL` and a category `selectedTag` produces zero matches, no `"Clear Filters"` button is shown (`actionText` is `null`).
   - When `isDepartmentMissing` is true, offering both `"Set Department"` (primary) and `"Clear Filters"` (secondary) gives users an immediate way back to all events.
   - When only `pastEvents` remain (`upcomingEvents.isEmpty()`), offering `"Show Past Events"` (primary) and `"Clear Filters"` (secondary, when filtered) prevents a dead end.

---

## 2. Phased Implementation Plan

### Phase 1: Reusable `EmptyStateView` Component & KDoc Documentation
**Goal:** Build the standardized Material 3 `EmptyStateView` composable with icon/illustration support, primary/secondary actions, and concise KDoc for immediate team adoption.

- **Files to add/modify:**
  - `app/src/main/java/com/dbuconnect/presentation/components/EmptyStateView.kt` (new)
  - `app/src/main/java/com/dbuconnect/presentation/components/SharedComponents.kt`
- **Tasks:**
  1. **Create `EmptyStateView` in `EmptyStateView.kt`** (in `com.dbuconnect.presentation.components` matching `SharedComponents.kt` and `SkeletonLoader.kt`):
     - Parameters:
       - `title: String`
       - `description: String`
       - `modifier: Modifier = Modifier`
       - `icon: ImageVector = Icons.Outlined.Search`
       - `iconTint: Color = MaterialTheme.colorScheme.primary`
       - `illustration: (@Composable () -> Unit)? = null` *(overrides the default icon badge when a custom graphic/illustration is provided)*
       - `primaryActionText: String? = null`, `onPrimaryAction: (() -> Unit)? = null`
       - `secondaryActionText: String? = null`, `onSecondaryAction: (() -> Unit)? = null`
       - `compact: Boolean = false` *(optional flag to reduce vertical padding when embedded inside a `LazyColumn` item below filter chips vs. full-screen centered)*
     - Material 3 styling:
       - Default `96.dp` circular `Surface` using `MaterialTheme.colorScheme.surfaceVariant` with a `40.dp` `Icon` tinted with `iconTint`.
       - `title` with `MaterialTheme.typography.headlineMedium`, `MaterialTheme.colorScheme.onBackground`, `TextAlign.Center`.
       - `description` with `MaterialTheme.typography.bodyMedium`, `MaterialTheme.colorScheme.onSurfaceVariant`, `TextAlign.Center`.
       - Primary action rendered with `PrimaryButton` (`widthIn(min = 180.dp, max = 260.dp)`) and optional secondary action rendered with `SecondaryButton` (`12.dp` spacing below).
  2. **Write clear, team-oriented KDoc on `EmptyStateView`:**
     - Document parameter usage, `illustration` vs `icon`, primary/secondary button pairing, and include brief copy-paste examples for **Discover** (Tsion) and **Matches / Notifications** (Yirgalem).
  3. **Maintain backward compatibility in `SharedComponents.kt`:**
     - Delegate `EmptyState(...)` to `EmptyStateView(...)` (marked `@Deprecated` with `ReplaceWith` pointing to `EmptyStateView`) so existing callers in Discover, Matches, and Notifications continue to compile without changes.
- **Phase 1 Exit Criteria:**
  - `EmptyStateView.kt` compiles cleanly with complete KDoc and Material 3 light/dark styling.
  - Existing callers of `EmptyState` continue to build with zero regressions.

---

### Phase 2: `EventsViewModel` Filter-Reset Helper & Events Screen Integration
**Goal:** Integrate `EmptyStateView` across `EventsScreen` and `EventDetailScreen` with clear contextual icons, `"Clear Filters"`, `"Retry"`, `"Set Department"`, and `"Show Past Events"` actions.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/EventsViewModel.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/events/EventsScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/events/EventDetailScreen.kt`
- **Tasks:**
  1. **Add `clearFilters()` to `EventsViewModel`:**
     - Resets both `KEY_SELECTED_FILTER` (`EventFilter.ALL`) and `KEY_SELECTED_TAG` (`null`), and expose `hasActiveFilters` (or compute `selectedFilter != EventFilter.ALL || selectedTag != null` cleanly).
  2. **Replace all `EmptyState` calls in `EventsScreen.kt` with `EmptyStateView`:**
     - **Load Error (`UiState.Error`):** `icon = Icons.Outlined.CloudOff`, `"Could not load events"`, `"Check your connection and try again."`, primary `"Retry"` (`viewModel.loadEvents()`).
     - **Missing Department (`isDepartmentMissing`):** `icon = Icons.Outlined.School`, `"Department not set"`, `"Add your department in your profile to see events tailored to your major."`, primary `"Set Department"` (`onNavigateToEditProfile`), secondary `"Clear Filters"` (`viewModel.clearFilters()`).
     - **No Matching Events (`upcomingEvents.isEmpty() && pastEvents.isEmpty()`):**
       - When `selectedFilter != EventFilter.ALL || selectedTag != null`: tailored title/description (`This Week`, `My Department`, `Going`, or category tag) with primary `"Clear Filters"` (`viewModel.clearFilters()`) and `Icons.Outlined.FilterAltOff` / `Icons.Outlined.EventBusy` / `Icons.Outlined.BookmarkBorder`.
       - When truly no events exist (`ALL` with no tag): `Icons.Outlined.Event`, `"No events yet"`, `"Check back soon for upcoming campus events."`, primary `"Refresh"` (`viewModel.refreshEvents()`).
     - **No Upcoming Events while Past Events exist (`upcomingEvents.isEmpty() && pastEvents.isNotEmpty()`):**
       - `icon = Icons.Outlined.History`, `"No upcoming events"`, description guiding user, primary `"Show Past Events"` (when `!showPastEvents`, calling `viewModel.toggleShowPastEvents()`), and secondary `"Clear Filters"` (when `hasActiveFilters`).
  3. **Update `EventDetailScreen.kt`:**
     - Replace `EmptyState` with `EmptyStateView(icon = Icons.Outlined.EventBusy, title = "Event not found", ..., primaryActionText = "Go Back", onPrimaryAction = onBack)`.
- **Phase 2 Exit Criteria:**
  - Every empty and error state in Events provides an appropriate icon, clear explanation, and actionable `"Clear Filters"` / `"Retry"` / `"Set Department"` / `"Show Past Events"` next step.

---

### Phase 3: Compose Previews, Unit Tests & Verification
**Goal:** Add Light/Dark Compose previews for `EmptyStateView`, verify filter-clearing behavior via unit tests, and build/verify cleanly.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/components/EmptyStateView.kt` (Light & Dark `@Preview`s covering single-action, dual-action, and custom illustration variants)
  - `app/src/test/java/com/dbuconnect/data/models/EventSortingTest.kt` (or `EventsFilterResetTest` if needed)
- **Tasks:**
  1. Add Light & Dark `@Preview`s in `EmptyStateView.kt` wrapped in `DBUConnectTheme`.
  2. Run `testDebugUnitTest` and `assembleDebug`:
     - `bash ./gradlew testDebugUnitTest assembleDebug --offline -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`
  3. Install & verify on device when ADB wireless debugging is connected (confirming `"Clear Filters"`, `"Set Department"`, and Dark Mode contrast).
- **Phase 3 Exit Criteria:**
  - Unit tests pass, `assembleDebug` succeeds, and Light/Dark previews render cleanly without clipping.

---

## 3. Recommended Improvements Beyond the Minimal Ticket

1. **Support both `icon: ImageVector` and `illustration: (@Composable () -> Unit)?`:**
   - Allows Discover/Matches/Notifications to start immediately with a single Material icon while leaving an easy slot for custom vector/illustrations later.
2. **Fix the category-tag empty-state gap on `EventsScreen`:**
   - Currently tapping a category tag that yields 0 events has no reset button; unifying `"Clear Filters"` for both `selectedFilter != EventFilter.ALL` and `selectedTag != null` handles all filter combinations consistently.
3. **Add `compact` spacing option for inline `LazyColumn` empty states:**
   - `EventsScreen` renders empty states below the filter chip row, where a `48.dp` top spacer pushes content down too far; reducing top padding in `compact = true` mode keeps the icon and `"Clear Filters"` button comfortably above the fold.
4. **Keep `EmptyState` as a forwarding `@Deprecated` wrapper:**
   - Prevents merge conflicts or broken builds for Tsion (Discover) and Yirgalem (Matches/Notifications) while giving them IDE quick-fix migration to `EmptyStateView`.
