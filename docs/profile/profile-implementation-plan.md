# Implementation Plan: Profile, Edit Profile, Privacy, Notifications & Help Redesign

**Reference:** [profile-current-status-and-proposal.md](./profile-current-status-and-proposal.md)  
**Goal:** Upgrade every component under the Profile tab from static placeholders / broken wizard re-use into polished, functional features one small phase at a time.

Each phase updates **one component/concern independently**, compiles cleanly, and is verified before moving on.

---

## Phase 1: DataStore, Models, Supabase Migration (`005_profile_privacy_and_support.sql`) & Reactive `ProfileViewModel`
**Goal:** Fix reactive profile loading, persist `NotificationPreferences`, add Supabase photo upload + block/unblock + support feedback backend contracts, and enforce `show_department` / `show_year` in Discover.

- **Files to add/modify:**
  - `supabase/migrations/005_profile_privacy_and_support.sql` (new)
  - `app/src/main/java/com/dbuconnect/data/models/Models.kt`
  - `app/src/main/java/com/dbuconnect/data/datastore/AppDataStore.kt`
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseDtos.kt`
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseRestApi.kt`
  - `app/src/main/java/com/dbuconnect/data/api/DBUApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/api/MockApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/repository/AppRepository.kt`
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/ProfileViewModel.kt`
- **Tasks:**
  1. **Write `005_profile_privacy_and_support.sql`:**
     - Create `public.support_feedback` table (`id`, `user_id`, `category`, `message`, `app_version`, `created_at`) with RLS (`auth.uid() = user_id` insert/select).
     - Add RPCs: `get_blocked_users_for_current_user()` and `unblock_user(target_user_id uuid)`.
     - Update `get_discover_students_for_current_user()` so when `ps.show_department = false`, `department` is returned as `'Hidden Department'` (or `''`), and when `ps.show_year = false`, `year` is returned as `0`.
  2. **Persist `NotificationPreferences`:**
     - Add `data class NotificationPreferences(directMessages, friendRequests, requestAccepted, eventsAndGroups)` to `Models.kt` and store/observe keys in `AppDataStore.kt`.
     - Filter muted notification categories in `AppRepository` / `NotificationsViewModel` based on `notificationPreferences`.
  3. **Add Storage Photo Upload + Block/Unblock + Support Feedback API methods:**
     - Add `uploadProfilePhoto(byteArray, mimeType, fileName)` to `DBUApiService`, uploading to Supabase Storage bucket `profile-photos/{userId}/{fileName}` in `SupabaseApiService` (and returning mock/local fallback in `MockApiService`).
     - Add `getBlockedUsers()`, `unblockUser(userId)`, and `submitSupportFeedback(category, message)` to `DBUApiService`, `MockApiService`, `SupabaseApiService`, and `AppRepository`.
  4. **Make `ProfileViewModel` Reactive & Validation-Safe:**
     - Replace one-shot `getCurrentUser()` with `repository.observeCurrentUser()` + combine campus counts (`friendsCount`, `studyGroupsCount`, `eventsGoingCount`) from Room DAOs.
     - Add `editIntent`, `uploadAndSaveProfile(...)` (preserving existing remote URLs and uploading new `content://` photos), and real inline validation (`nameError`, `departmentError`, `ageError`, `bioError`) without overwriting fields with fake defaults.
- **Exit Criteria:** All backend/repository/ViewModel contracts compile and existing + new unit tests pass (`./gradlew testDebugUnitTest`).

---

## Phase 2: Professional `ProfileScreen` Hub + Public Profile Preview
**Goal:** Replace the plain `ProfileScreen` layout with a polished social profile hub featuring bio, intent, clickable campus activity stats, public preview sheet, grouped `DbuCard` menus, and logout confirmation.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/profile/ProfileScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/navigation/NavHost.kt`
- **Tasks:**
  1. Replace the oversized `DBULogo()` header with a clean `TopAppBar("Profile")` + **Preview Profile** icon + **Settings** icon.
  2. Build an elevated `ProfileHeaderCard` (`DbuCard`): tappable avatar with edit badge, Name + Age, email badge, `Department • Year`, Intent pill, Bio snippet (or `"Tap to add bio"`), interest chips, and multi-photo thumbnail strip if >1 photo.
  3. Add a **3-stat Campus Activity Bar** (**Friends** | **Study Groups** | **Events Going**) that navigates to the corresponding tabs.
  4. Group menu rows into styled `DbuCard` sections (*Your Profile*, *Privacy & Preferences*, *Support*), add a **Log Out confirmation `AlertDialog`**, and add a **Public Profile Preview `ModalBottomSheet`** showing how classmates see your card in Discover.
  5. Add Light and Dark `@Preview`s for `ProfileScreen`.
- **Exit Criteria:** `ProfileScreen` reflects profile edits live without restarting and navigates cleanly in Light & Dark modes.

---

## Phase 3: Dedicated Single-Page `EditProfileScreen`
**Goal:** Separate profile editing from the 4-step signup onboarding wizard (`ProfileSetupScreen`), fix photo wipe bugs, and provide a smooth single-screen editor.

- **Files to add/modify:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/profile/EditProfileScreen.kt` (new)
  - `app/src/main/java/com/dbuconnect/presentation/navigation/NavHost.kt` *(route `Screen.EditProfile` to `EditProfileScreen` instead of `ProfileSetupScreen`)*
- **Tasks:**
  1. Keep `ProfileSetupScreen` exclusively for `Screen.ProfileSetup.route` (first-time onboarding).
  2. Build `EditProfileScreen`:
     - `TopAppBar("Edit Profile")` with Back button and sticky bottom `PrimaryButton("Save Changes")` showing upload/saving spinner.
     - **Photo Grid (up to 4 photos):** Shows existing saved URLs + newly picked gallery URIs, supports removing a photo (`Close` badge) and picking replacements/additions via `GetContent()`.
     - **Editable Fields with Inline Errors:** Full Name, Age (`16..60`), College -> Department picker sheet (`collegesDepartments`) -> Academic Year selector (`1..getDepartmentDuration(dept)`), **Connection Intent** (`Friends`, `Study Buddy`, `Networking`, `All`), **Bio** (`160` char counter), and **Interests** `DBUChip` selector.
  3. Return clean confirmation feedback via `SavedStateHandle` -> `ProfileScreen` Snackbar when saved.
  4. Add Light & Dark `@Preview`s.
- **Exit Criteria:** Editing any field or photo preserves existing photos, uploads new ones cleanly, validates inline, and updates `ProfileScreen` immediately on pop-back.

---

## Phase 4: Functional Privacy Center, Visibility Toggles & Blocked Users Screen
**Goal:** Replace every dead placeholder row in `SettingsScreen` with real interactive controls and a working Blocked Users manager.

- **Files to add/modify:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/profile/BlockedUsersScreen.kt` (new, or combined inside `SettingsScreen.kt` / `BlockedUsersSheet`)
  - `app/src/main/java/com/dbuconnect/presentation/screens/profile/ProfileScreen.kt` *(or split `SettingsScreen` into `SettingsScreen.kt` for clarity)*
  - `app/src/main/java/com/dbuconnect/presentation/navigation/Screen.kt` & `NavHost.kt`
- **Tasks:**
  1. Make **Account** row interactive: displays real user name, email, role (`Student` / `Admin`), and opens a **Change / Reset Password** confirmation flow using `AppRepository.requestPasswordReset` / existing auth flow.
  2. Wire all 3 visibility toggles in **Privacy & Visibility**:
     - `Hide my profile from Discover`
     - `Show my department on Discover`
     - `Show my academic year on Discover`
  3. Make **Blocked List** clickable -> opens **`BlockedUsersScreen`** (`Screen.BlockedUsers`) with `PullToRefreshBox`, skeleton/loading state, `EmptyStateView("No blocked users", ...)`, and **`Unblock`** button per blocked student (calling `ProfileViewModel.unblockUser(userId)`).
  4. Make **Notification Preferences** row in `SettingsScreen` clickable -> opens the persistent Notification Preferences sheet/dialog.
- **Exit Criteria:** Zero non-clickable placeholder rows remain in `SettingsScreen`; visibility toggles persist across restarts and blocked users can be listed and unblocked.

---

## Phase 5: Persistent & Enforced Notification Preferences
**Goal:** Ensure Notification Preferences persist in `AppDataStore` and genuinely mute disabled categories in `NotificationsScreen` and unread counts.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/profile/ProfileScreen.kt` *(and `SettingsScreen`)*
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/ProfileViewModel.kt`
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/NotificationsViewModel.kt`
  - `app/src/main/java/com/dbuconnect/data/repository/AppRepository.kt`
- **Tasks:**
  1. Bind `NotificationPreferencesDialog` / bottom sheet directly to `ProfileViewModel`'s `notificationPreferences: StateFlow<NotificationPreferences>` backed by `AppDataStore`.
  2. Save changes immediately via `ProfileViewModel.updateNotificationPreferences(...)` with Snackbar confirmation.
  3. Apply `notificationPreferences` inside `AppRepository.observeNotifications()` / `observeUnreadNotificationCount()` (or `NotificationsViewModel`) so muted notification categories are filtered out cleanly without corrupting server rows.
- **Exit Criteria:** Toggling any notification preference persists across app restarts and immediately updates the Notifications list and unread bell badge.

---

## Phase 6: Working `HelpSupportScreen` (Feedback Persistence, Contact Intents & FAQs)
**Goal:** Upgrade `HelpSupportDialog` into a clean, functional Support screen with searchable FAQs, real email/phone intents, and database-backed feedback submission.

- **Files to add/modify:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/profile/HelpSupportScreen.kt` (new)
  - `app/src/main/java/com/dbuconnect/presentation/navigation/Screen.kt` & `NavHost.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/profile/ProfileScreen.kt`
- **Tasks:**
  1. Register `Screen.HelpSupport` in `Screen.kt` and `NavHost.kt`, navigated from `ProfileScreen` (replacing the cramped `AlertDialog`).
  2. Implement searchable, expandable **FAQs** covering Connections, Study Groups, Events, Privacy, and Blocking.
  3. Make **Email Support** (`mailto:support@dbu.edu.et`) and **Call Support** (`tel:+251112847799`) launch native Android intents with `Snackbar` / clipboard fallback.
  4. Build **Send Feedback / Report Issue** form with category chips (`Bug Report`, `Feature Idea`, `Safety`, `Other`), inline validation, loading state, and persistence via `ProfileViewModel.submitFeedback(...)` -> `public.support_feedback` (or `MockApiService` offline).
- **Exit Criteria:** Feedback submits to repository with validation and loading state; contact actions launch native apps or copy safely.

---

## Phase 7: Unit Tests, Light/Dark Verification, APK Build & Device Testing
**Goal:** Verify all Profile, Privacy, Notification Preference, and Feedback logic with unit tests and test end-to-end on the connected phone.

- **Files to add:**
  - `app/src/test/java/com/dbuconnect/presentation/viewmodels/ProfileValidationAndPrefsTest.kt` (new)
  - `app/src/test/java/com/dbuconnect/data/repository/ProfilePrivacySupportTest.kt` (new)
- **Tasks:**
  1. Unit-test `EditProfile` validation rules (never wiping existing photos, rejecting empty/invalid age/name, preserving bio/intent).
  2. Unit-test notification preference filtering (`filterNotificationsByPreferences`) and privacy/unblock/support-feedback repository calls via fake DAOs/APIs & `MockApiService`.
  3. Run `./gradlew testDebugUnitTest assembleDebug --offline -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`.
  4. Apply `supabase/migrations/005_profile_privacy_and_support.sql` in Supabase and verify on device (`ProfileScreen`, `EditProfileScreen` photo & field updates, `SettingsScreen` visibility + unblock, `NotificationPreferences`, `HelpSupportScreen` in Light and Dark modes).
