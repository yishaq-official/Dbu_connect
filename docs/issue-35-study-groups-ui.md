# Implementation Plan: Study Groups List, Filter, and Join UI (Issue #35)

**Issue:** `feat(study-groups): list, filter (department/course), and join study groups UI` ([#35](https://github.com/yishaq-official/Dbu_connect/issues/35), parent [#33](https://github.com/yishaq-official/Dbu_connect/issues/33))  
**Scope:** Subtask #35 only (navigation entry point alongside Events, `StudyGroupsViewModel`, `StudyGroupsScreen` with `DbuCard` styling, department/course filtering, Join/Leave + `"Full"` capacity state, `StudyGroupCardSkeleton`, `PullToRefreshBox`, and `EmptyStateView`). *(Create Study Group screen/dialog is covered in the next subtask #36.)*

---

## 1. Current State & Integration Points

1. **Data layer ready from Issue #34**
   - `StudyGroup` entity/model, `StudyGroupDao`, `MockApiService` (6 DBU sample study groups including joined and full groups), `SupabaseApiService`, and `StudyGroupRepository` are implemented and wired via Hilt.
   - `StudyGroupRepository.observeStudyGroups(department, courseQuery, joinedOnly)` and `toggleMembership(group)` (optimistic update + capacity guard + rollback) are ready to consume.
2. **Shared UI components ready from Issues #30–#32**
   - `DbuCard` & `DbuCardDefaults` (`presentation/components/DbuCard.kt`)
   - `EmptyStateView` (`presentation/components/EmptyStateView.kt`)
   - `rememberShimmerBrush`, `SkeletonBox`, `SkeletonCircle`, `SkeletonTextLine` (`presentation/components/SkeletonLoader.kt`)
   - `DBUChip` (`presentation/components/SharedComponents.kt`)
3. **Navigation structure (`Screen.kt`, `NavHost.kt`, `EventsScreen.kt`)**
   - `BottomNavItem` currently has 4 main tabs: `DISCOVER`, `MATCHES`, `EVENTS`, `PROFILE`.
   - Adding a sleek top segmented switch (`Events` | `Study Groups`) on the `Screen.Events.route` destination avoids crowding the 4-item bottom navigation bar, preserves tab state independently, and supports a clean route `Screen.StudyGroups` if direct navigation is needed later.

---

## 2. Phased Implementation Plan

### Phase 1: `StudyGroupCardSkeleton` & `StudyGroupsViewModel`
**Goal:** Add the shared skeleton preset for study group cards and build `StudyGroupsViewModel` with persistent filters, course search, pull-to-refresh, and optimistic join/leave feedback.

- **Files to add/modify:**
  - `app/src/main/java/com/dbuconnect/presentation/components/SkeletonLoader.kt`
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/StudyGroupsViewModel.kt` (new)
- **Tasks:**
  1. **Add `StudyGroupCardSkeleton` to `SkeletonLoader.kt`:**
     - Uses `DbuCardDefaults.Shape`, `DbuCardDefaults.containerColor()`, `DbuCardDefaults.Elevation`, `DbuCardDefaults.border()`, and `DbuCardDefaults.ContentPadding`.
     - Displays top badge pills (course code + department), 2-line title, description lines, meeting/location row, divider, member count pill + Join button placeholder, plus Light/Dark `@Preview`s.
  2. **Create `@HiltViewModel class StudyGroupsViewModel`:**
     - Injects `StudyGroupRepository`, `AppRepository` (for `observeCurrentUser()`), and `SavedStateHandle`.
     - Persists filter state in `SavedStateHandle`:
       - `selectedDepartment: StateFlow<String?>`
       - `courseQuery: StateFlow<String>`
       - `joinedOnly: StateFlow<Boolean>`
     - Exposes:
       - `uiState: StateFlow<UiState<Unit>>` (`Loading` only when Room cache is empty)
       - `isRefreshing: StateFlow<Boolean>` & `refreshError: StateFlow<String?>`
       - `studyGroups: StateFlow<List<StudyGroup>>` via `combine(...)` + `flatMapLatest` calling `studyGroupRepository.observeStudyGroups(dept, query, joinedOnly)`
       - `availableDepartments: StateFlow<List<String>>` (combining `collegesDepartments.values.flatten()` and any distinct departments in cached groups)
       - `pendingGroupIds: StateFlow<Set<String>>` (prevents concurrent double-taps per group)
       - `membershipFeedback: StateFlow<StudyGroupFeedback?>` (`message`, `isError`, `retryGroupId`, `retryJoin`)
       - `hasActiveFilters: StateFlow<Boolean>`
     - Methods: `loadStudyGroups()`, `refreshStudyGroups()`, `selectDepartment(dept: String?)`, `updateCourseQuery(query: String)`, `toggleJoinedOnly()`, `clearFilters()`, `toggleMembership(group: StudyGroup)`, `retryMembership(groupId: String, join: Boolean)`, `clearFeedback()`, `clearRefreshError()`.
     - Guard in `toggleMembership(group)`: if `!group.isJoined && group.memberCount >= group.maxMembers`, emit `"This study group is already full."` feedback without launching an API call.
- **Phase 1 Exit Criteria:**
  - `StudyGroupsViewModel` and `StudyGroupCardSkeleton` compile cleanly and expose all state needed by the UI.

---

### Phase 2: `StudyGroupsScreen` & `StudyGroupCard` UI
**Goal:** Build the Study Groups browsing screen with course search, department filter controls, standardized `DbuCard` cards, Join/Leave + `"Full"` handling, pull-to-refresh, skeletons, and `EmptyStateView`.

- **File to add:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/studygroups/StudyGroupsScreen.kt` (new)
- **Tasks:**
  1. **Search & filter controls:**
     - Course search bar (`OutlinedTextField`, rounded `12.dp`) searching by course code, title, or description, with a trailing clear icon button when non-blank.
     - Filter chip row (`LazyRow` with `DBUChip`):
       - **"All"** (selected when `!hasActiveFilters`)
       - **"My Department"** (visible/enabled when user has a department, or prompts to set department if blank)
       - **"Joined"** (`joinedOnly` toggle)
       - **"Department"** picker chip (opens a clean `ModalBottomSheet` or `DropdownMenu` listing DBU departments from `availableDepartments` with `"All Departments"` option; shows selected department name when active).
  2. **`StudyGroupCard` using `DbuCard` & `DbuCardDefaults`:**
     - Uses `DbuCard` (`DbuCardDefaults.Shape`, `DbuCardDefaults.Elevation`, `DbuCardDefaults.border(isMuted = isFull && !group.isJoined)`).
     - Header badges: Course code chip (`group.courseCode`), Department chip (`group.department`, `maxLines = 1, overflow = TextOverflow.Ellipsis`), and status badge (`"Joined"` in green or `"Full"` in muted/error-tinted pill when `!group.isJoined && group.memberCount >= group.maxMembers`).
     - Title (`maxLines = 2, overflow = TextOverflow.Ellipsis`) and optional description (`maxLines = 2, overflow = TextOverflow.Ellipsis`).
     - Meeting time (`Icons.Outlined.Schedule`) and location (`Icons.Outlined.LocationOn`) rows with `maxLines = 1, overflow = TextOverflow.Ellipsis`.
     - Footer row:
       - Left: Member count pill (`Icons.Outlined.Group`, `"${group.memberCount}/${group.maxMembers} members"`).
       - Right: Action button:
         - `group.isJoined`: `"Leave"` (tonal/outlined style, clickable)
         - `!group.isJoined && isFull`: disabled `"Full"` button (`enabled = false`)
         - Otherwise: `"Join"` (`PrimaryGreen`, clickable, inline `14.dp` spinner while `group.id in pendingGroupIds`)
  3. **Loading, Refresh, Empty & Error states:**
     - Wrap `LazyColumn` in `PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = { viewModel.refreshStudyGroups() })`.
     - `UiState.Loading`: 3 `StudyGroupCardSkeleton` items sharing `rememberShimmerBrush()`.
     - `UiState.Error`: `EmptyStateView(icon = Icons.Outlined.CloudOff, ..., primaryActionText = "Retry", compact = true)`.
     - Empty filtered results: `EmptyStateView(icon = Icons.Outlined.FilterAltOff, title = "No matching study groups", ..., primaryActionText = "Clear Filters", onPrimaryAction = { viewModel.clearFilters() }, compact = true)`.
     - Empty unfiltered results: `EmptyStateView(icon = Icons.Outlined.Groups, title = "No study groups yet", ..., primaryActionText = "Refresh", onPrimaryAction = { viewModel.refreshStudyGroups() }, compact = true)`.
     - `SnackbarHost` showing Join/Leave confirmation (`"Joined CS204 • ..."` / `"Left CS204 • ..."`) and actionable `"Retry"` on offline failure.
- **Phase 2 Exit Criteria:**
  - `StudyGroupsScreen` renders all states cleanly in both Light and Dark mode without clipping or invalid join actions on full groups.

---

### Phase 3: Navigation Entry Point Alongside Events (`CampusHub` Switch)
**Goal:** Provide a clean, intuitive navigation entry point so students can switch effortlessly between **Events** and **Study Groups**.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/navigation/Screen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/navigation/NavHost.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/events/EventsScreen.kt` *(or a new `CampusHubScreen.kt` coordinating the top segmented switch and shared header)*
- **Tasks:**
  1. **Add `Screen.StudyGroups` to `Screen.kt`** (for direct navigation/deep-linking if needed, while keeping the bottom bar clean at 4 items).
  2. **Create top segmented switch (`"Events"` | `"Study Groups"`) on the `Screen.Events.route` hub:**
     - Add a Material 3 `SingleChoiceSegmentedButtonRow` (or clean custom pill switch matching `PrimaryGreen` / `PrimaryGreenContainer`) right in/below the Campus top bar (`Campus Events` / `Study Groups`, or `"Campus Hub"` with `"Events"` and `"Study Groups"` tabs).
     - Keep `EventsScreen` and `StudyGroupsScreen` cleanly separated: the hub switches which content body (`EventsContent` vs `StudyGroupsContent`) is shown, preserving selected tab across configuration changes via `rememberSaveable`.
     - Keep `Events` admin FAB (`onNavigateToCreateEvent`) scoped to the `"Events"` tab (and leave a clean hook for the `"Create Study Group"` FAB in Issue #36!).
     - Also register `composable(Screen.StudyGroups.route)` in `NavHost.kt` so `StudyGroupsScreen` is directly routable too.
- **Phase 3 Exit Criteria:**
  - Tapping the Campus bottom tab lets users toggle smoothly between **Events** and **Study Groups** via the top segmented switch, and `Screen.StudyGroups` is also wired in `NavHost.kt`.

---

### Phase 4: Unit Tests, Build & On-Device Verification
**Goal:** Verify `StudyGroupsViewModel` filter/membership logic, previews, full test suite, and APK build/install.

- **Files to add/modify:**
  - `app/src/test/java/com/dbuconnect/data/repository/StudyGroupRepositoryTest.kt` *(or `StudyGroupUiHelpersTest` for any extracted UI helper logic)*
  - `app/src/main/java/com/dbuconnect/presentation/screens/studygroups/StudyGroupsScreen.kt` (`@Preview`s in Light and Dark themes)
- **Tasks:**
  1. Add Light and Dark `@Preview`s for `StudyGroupCard` (open, joined, and full states).
  2. Run `testDebugUnitTest` and `assembleDebug`:
     - `bash ./gradlew testDebugUnitTest assembleDebug --offline -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`
  3. Install & verify on connected phone (`SM_A065F`) when ADB is attached (switching between Events and Study Groups, filtering by department/course, joining/leaving, full group disabled state, pull-to-refresh, and Light/Dark themes).
- **Phase 4 Exit Criteria:**
  - All unit tests pass, `assembleDebug` succeeds, and the UI compiles and renders cleanly in Light and Dark themes.

---

## 3. Recommended Improvements Beyond the Minimal Ticket

1. **Keep the 4-item Bottom Navigation Bar and use a Top Segmented Switch (`Events` | `Study Groups`):**
   - Prevents cramped bottom-bar labels on smaller screens while keeping Study Groups 1 tap away under the Campus tab (and leaves `Screen.StudyGroups` available as a standalone route).
2. **Department Picker Bottom Sheet + `"My Department"` Quick Chip:**
   - DBU has 20+ departments across colleges; a single `"My Department"` chip for instant one-tap filtering plus a `"Department"` picker sheet avoids a cluttered horizontal row of 20 department chips.
3. **Sync `refreshStudyGroups()` & Offline Fallback:**
   - Guard `UiState.Loading` with `rawGroups.value.isEmpty()` just like `EventsViewModel` so `PullToRefreshBox` never blanks out cached Room study groups while refreshing.
