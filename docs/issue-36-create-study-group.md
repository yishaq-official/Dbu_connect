# Implementation Plan: Create Study Group Flow with Validation (Issue #36)

**Issue:** `feat(study-groups): create study group flow with validation` ([#36](https://github.com/yishaq-official/Dbu_connect/issues/36), parent [#33](https://github.com/yishaq-official/Dbu_connect/issues/33))  
**Scope:** End-to-end creation flow allowing any authenticated DBU student to create a study group from the Study Groups FAB with profile department pre-fill, inline validation, Room/Supabase/Mock persistence (auto-joining the creator), and confirmation Snackbar upon returning to the list.

---

## 1. Current State & Integration Points

1. **Repository & API layer already implemented (Issue #34):**
   - `StudyGroupRepository.createStudyGroup(title, courseCode, department, description, meetingTime, location, maxMembers)` trims inputs, uppercases `courseCode`, sets `creatorId` from `AppDataStore`, sets `memberCount = 1` and `isJoined = true`, enforces `maxMembers.coerceIn(2, 100)`, calls `api.createStudyGroup(draft)`, and inserts the returned `StudyGroup` into `StudyGroupDao`.
   - `MockApiService.createStudyGroup` returns `memberCount = 1`, `isJoined = true`, and prepends to `mockStudyGroups`.
   - `SupabaseApiService.createStudyGroup` calls the `create_study_group` RPC via `CreateStudyGroupRequest`, which creates the group and adds the creator as a member.
2. **UI & Navigation hooks already prepared (Issue #35):**
   - `CampusHubScreen` already has a `CampusHubTab.STUDY_GROUPS` branch inside `floatingActionButton` wired to `onNavigateToCreateStudyGroup: (() -> Unit)?`.
   - Standalone `StudyGroupsScreen` also exposes `onNavigateToCreateStudyGroup: (() -> Unit)?`.
   - `StudyGroupDao.observeStudyGroups()` drives Room reactive updates, so saving a newly created group updates the list immediately without a manual reload.

---

## 2. Phased Implementation Plan

### Phase 1: Validation Helpers & `CreateStudyGroupViewModel`
**Goal:** Build pure validation logic and `@HiltViewModel class CreateStudyGroupViewModel` with profile department pre-fill, field-level inline errors, and submission state management.

- **File to add:**
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/CreateStudyGroupViewModel.kt` (new)
- **Tasks:**
  1. **Define form state & validation models (pure & unit-testable):**
     - `StudyGroupFormState`: `title`, `courseCode`, `department`, `description`, `meetingTime`, `location`, `maxMembersInput` (String so optional blank vs invalid numeric entry can be distinguished).
     - `StudyGroupFormErrors`: optional error strings per field (`titleError`, `courseCodeError`, `departmentError`, `meetingTimeError`, `locationError`, `maxMembersError`, `descriptionError`) plus computed `hasErrors`.
     - `validateStudyGroupForm(state: StudyGroupFormState): StudyGroupValidationResult`:
       - `title`: required, trimmed length `>= 3` and `<= 80` (`"Enter a study group title"`, `"Title must be at least 3 characters"`).
       - `courseCode`: required, trimmed (`"Enter a course code or name"`), normalized uppercase, max `24` chars.
       - `department`: required (`"Select a department"`).
       - `meetingTime`: required (`"Enter a meeting day and time"`).
       - `location`: required (`"Enter a meeting location"`).
       - `description`: optional, max `240` chars (`"Keep description under 240 characters"`).
       - `maxMembersInput`: optional; blank resolves to default `8`. Non-blank must parse as an integer in `2..100` (`"Enter a whole number between 2 and 100"`).
  2. **Create `@HiltViewModel class CreateStudyGroupViewModel`:**
     - Injects `StudyGroupRepository`, `AppRepository`, and `SavedStateHandle`.
     - Collects `appRepository.observeCurrentUser()` on init and pre-fills `department` if the user's profile has a non-blank `department` and the user has not manually modified the field yet.
     - Exposes `formState`, `formErrors`, `availableDepartments` (from `collegesDepartments.values.flatten()` + user's department), `isDepartmentPrefilled`, `isSubmitting`, `submitError`, and `createdGroup: StateFlow<StudyGroup?>`.
     - Field update methods (`onTitleChange`, `onCourseCodeChange`, `onDepartmentChange`, `onDescriptionChange`, `onMeetingTimeChange`, `onLocationChange`, `onMaxMembersChange`) update state and clear that field's inline error + `submitError`.
     - `submit()`: guards against duplicate clicks (`if (isSubmitting.value) return`), runs `validateStudyGroupForm(formState)`, populates `formErrors` and returns early if invalid, otherwise calls `studyGroupRepository.createStudyGroup(...)`, setting `createdGroup` on success or `submitError` on failure.
- **Phase 1 Exit Criteria:**
  - `CreateStudyGroupViewModel` and validation helpers compile cleanly and cover all required/optional field rules plus department pre-fill.

---

### Phase 2: `CreateStudyGroupScreen` UI & Department Picker
**Goal:** Build a polished Material 3 creation form matching `CreateEventScreen` and DBU Connect's Light/Dark theme with clear inline validation and profile department pre-fill.

- **File to add:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/studygroups/CreateStudyGroupScreen.kt` (new)
- **Tasks:**
  1. **Scaffold & Top/Bottom Chrome:**
     - `TopAppBar` with back arrow (`Icons.AutoMirrored.Filled.ArrowBack`) and title `"Create Study Group"`.
     - Sticky bottom `Surface` containing `PrimaryButton` (`text = if (isSubmitting) "Creating Group..." else "Create Study Group"`, `isLoading = isSubmitting`).
     - Trigger `onGroupCreated(created)` inside `LaunchedEffect(createdGroup)` once submission succeeds.
  2. **Form Fields & Inline Validation:**
     - Error alert banner at the top when `submitError != null` (e.g., offline failure, preserving all entered text).
     - **Course Code / Name** (`OutlinedTextField`, e.g., `"e.g. CS204 or Data Structures"`, `Capitalization.Characters` option or uppercase hint, `Icons.Outlined.MenuBook`).
     - **Study Group Title** (`OutlinedTextField`, e.g., `"e.g. Algorithms Midterm Prep"`, `Icons.Outlined.Title` / `Icons.Outlined.Groups`).
     - **Department** (clickable `OutlinedTextField` / selector card showing pre-filled `"From your profile"` helper text when `isDepartmentPrefilled` is true, opening a DBU `ModalBottomSheet` picker listing `availableDepartments` + option to type a custom department if not listed).
     - **Meeting Time / Schedule** (`OutlinedTextField`, `Icons.Outlined.Schedule`, e.g., `"e.g. Tue & Thu • 4:30 PM"`).
     - **Location** (`OutlinedTextField`, `Icons.Outlined.LocationOn`, e.g., `"e.g. Main Library, 2nd Floor"`).
     - **Member Limit (Optional)** (`OutlinedTextField`, `KeyboardType.Number`, `Icons.Outlined.Group`, placeholder `"Default: 8 (2–100 members)"`).
     - **Description (Optional)** (`OutlinedTextField`, multiline, `supportingText` showing error or `"Optional • ${description.length}/240"`).
  3. **Previews:**
     - Add Light and Dark `@Preview`s (`CreateStudyGroupFormLightPreview`, `CreateStudyGroupFormErrorsDarkPreview`).
- **Phase 2 Exit Criteria:**
  - `CreateStudyGroupScreen` renders cleanly in Light and Dark themes, displays inline errors on invalid submission, and notifies `onGroupCreated` on success.

---

### Phase 3: Navigation, FAB Wiring & Confirmation Snackbar
**Goal:** Connect the Study Groups FAB to `CreateStudyGroupScreen`, return cleanly to the Study Groups list, and display a confirmation Snackbar.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/navigation/Screen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/navigation/NavHost.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/campus/CampusHubScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/studygroups/StudyGroupsScreen.kt`
- **Tasks:**
  1. **Add `Screen.CreateStudyGroup` (`"create_study_group"`) to `Screen.kt`.**
  2. **Wire `CreateStudyGroup` route & confirmation handoff in `NavHost.kt`:**
     - Register `composable(Screen.CreateStudyGroup.route)` rendering `CreateStudyGroupScreen`.
     - Pass `onNavigateToCreateStudyGroup = { navController.navigate(Screen.CreateStudyGroup.route) }` to both `CampusHubScreen` (inside `Screen.Events.route`) and `StudyGroupsScreen` (inside `Screen.StudyGroups.route`).
     - On `onGroupCreated(group)`: set `navController.previousBackStackEntry?.savedStateHandle?.set(KEY_CREATED_STUDY_GROUP_MSG, "Created ${group.courseCode} • ${group.title}")` and call `navController.popBackStack()`.
  3. **Consume & display confirmation Snackbar in `CampusHubScreen` / `StudyGroupsContent`:**
     - Read `createdStudyGroupMessage` from the current `NavBackStackEntry`'s `SavedStateHandle`, pass it down to `StudyGroupsContent`, show `snackbarHostState.showSnackbar(message)`, and clear the key once displayed so configuration changes never replay the toast.
     - Note: Since `CampusHubScreen` persists `selectedTab` via `rememberSaveable`, returning from `CreateStudyGroupScreen` keeps the user on the **Study Groups** tab where the newly created (and auto-joined) group appears immediately at the top of the list.
- **Phase 3 Exit Criteria:**
  - Tapping the Study Groups FAB opens `CreateStudyGroupScreen`; creating a group pops back to Study Groups showing the new group (`1/N members`, `"Joined"` badge) and confirmation Snackbar.

---

### Phase 4: Unit Tests, Build & Verification
**Goal:** Verify validation edge cases, repository creation + creator auto-join, full test suite, and APK assembly.

- **File to add:**
  - `app/src/test/java/com/dbuconnect/presentation/viewmodels/CreateStudyGroupValidationTest.kt` (new)
- **Tasks:**
  1. Test `validateStudyGroupForm`:
     - All blank required fields produce exact per-field errors.
     - Whitespace-only inputs fail required checks.
     - Valid form with blank `maxMembersInput` defaults to `8`.
     - Out-of-range (`0`, `1`, `101`) or non-numeric `maxMembersInput` produces `maxMembersError`.
     - Over-limit description (`> 240` chars) produces `descriptionError`.
  2. Run `./gradlew testDebugUnitTest assembleDebug --offline -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`.
  3. Install & verify on device if wireless ADB is attached (pre-filled department, inline validation, creating a group, auto-join state, and confirmation Snackbar).

---

## 3. Recommended Improvements Beyond the Minimal Ticket

1. **Custom + Catalog Department Picker:**
   - Pre-fill `department` from the user's profile when available, and let students either pick any official DBU department from the picker sheet (keeping filter chips/search consistent) or enter a custom department/program name if theirs isn't listed.
2. **Preserve `CampusHubTab.STUDY_GROUPS` & Room Reactivity on Return:**
   - Passing only the confirmation message via `NavBackStackEntry.savedStateHandle` while letting Room (`StudyGroupDao.observeStudyGroups()`) drive list updates avoids redundant network refreshes and works seamlessly offline in both Mock and cached modes.
