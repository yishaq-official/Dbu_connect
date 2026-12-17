# Profile, Edit Profile, Privacy & Settings — Current Status and Proposed Redesign

**Folder:** `docs/profile/`  
**Scope:** Profile Hub (`ProfileScreen.kt`), Edit Profile (`ProfileSetupScreen.kt` via `Screen.EditProfile`), Privacy Center (`SettingsScreen` in `ProfileScreen.kt`), Notification Preferences (`NotificationPreferencesDialog`), Help & Support (`HelpSupportDialog`), and supporting data/backend layers (`ProfileViewModel.kt`, `AppRepository.kt`, `AppDataStore.kt`, `SupabaseApiService.kt`, `MockApiService.kt`, `001_initial_backend.sql`, `004_friend_requests.sql`).

---

## 1. Current App Status

### 1.1 Profile Hub (`ProfileScreen.kt` lines 33–228)
- **Visual Hierarchy:** Opens with an oversized onboarding `DBULogo()`, then a circular avatar with a non-clickable green pencil badge (`Box` instead of interactive button), name, `"Department • Year X"`, and selected interest `DBUChip`s.
- **Missing Profile Context:** Does not show the user's **bio**, **connection intent** (`Friends`, `Study Buddy`, `Networking`), **verified email/campus status**, **photo gallery**, or **campus activity counters** (Friends count, Study Groups joined, Events going).
- **Inconsistent Cards & Logout UX:** Uses `BackgroundWhite` and legacy bordered `Surface` rows instead of `BackgroundPrimary` + `DbuCardDefaults`; tapping **Log Out** signs out immediately with no confirmation dialog.
- **Stale State After Edit:** `ProfileViewModel.init` calls `loadProfile()` (`repository.getCurrentUser()`) once instead of observing `repository.observeCurrentUser()`. Because `ProfileScreen` stays on the back stack while `EditProfile` is open, changes saved in `EditProfile` do not appear on `ProfileScreen` until the screen is recreated.

### 1.2 Edit Profile (`ProfileSetupScreen.kt` + `ProfileViewModel.kt`)
- **Reuses Onboarding Wizard (`NavHost.kt` lines 425–430):** `Screen.EditProfile` routes to `ProfileSetupScreen`, forcing existing students back through the 4-step signup wizard (`Step 1 of 4` -> Photos -> Basic Info -> Interests -> Privacy).
- **Photo Loss Bug (`ProfileSetupScreen.kt` lines 137, 200, 324, 342):** `photoUris` initializes to `listOf(null, null, null, null)` and is never seeded from `state.editPhotos`. On Skip or Save, `photoUris.filterNotNull().map { it.toString() }` overwrites `editPhotos` with an empty list, causing `ProfileViewModel.validateProfile()` (lines 92–110) to silently replace user photos with a hardcoded Unsplash fallback URL.
- **No Photo Upload to Supabase Storage:** Although `supabase/migrations/001_initial_backend.sql` (lines 737–775) already defines the public `profile-photos` bucket (`5 MB` max, `auth.uid()/<filename>` RLS), `SupabaseApiService` has no upload method, so local `content://` gallery URIs cannot be viewed by other students.
- **Broken Validation & Missing Intent:** `validateProfile()` silently substitutes `"DBU Student"` / `"Computer Science"` / `3` instead of surfacing inline field validation errors, and `editIntent` is missing from `ProfileState`.

### 1.3 Privacy Center (`SettingsScreen` in `ProfileScreen.kt` lines 265–434)
- **Non-Functional Placeholder Rows:**
  - `"Account"` card (lines 322–336) has no `clickable` modifier or destination.
  - `"Blocked List"` card (lines 373–387) is static text — it never fetches blocked users from `public.blocks` and provides no unblock action.
  - `"Notification Preferences"` card (lines 397–411) is static text with no `onClick` handler.
- **Incomplete Visibility Controls:**
  - `PrivacySettings` (`showDepartment`, `showYear`, `hideProfile`) exists in `Models.kt` and `AppDataStore.kt`, yet `SettingsScreen` only shows a toggle for `"Hide profile"`.
  - `public.get_discover_students_for_current_user()` (`004_friend_requests.sql`) checks `hide_profile` but does not mask `department` or `year` when `show_department = false` or `show_year = false`.

### 1.4 Notification Preferences (`NotificationPreferencesDialog` lines 503–563)
- **Ephemeral UI-Only State:** All four toggles (`Direct Messages`, `New Connections`, `Event Invitations`, `Friend Requests`) live only in `remember { mutableStateOf(...) }` (`lines 506–509`).
- **No Persistence or Filtering:** Tapping **Save** only invokes `onDismiss()`. Preferences are never saved in `AppDataStore` or honored by `AppRepository` / `NotificationsViewModel`.

### 1.5 Help & Support (`HelpSupportDialog` lines 567–722)
- **Fake Feedback Submission:** Submitting feedback triggers `Toast("Thank you for your feedback!")` and clears the text without storing anything in Supabase or local persistence.
- **Non-Interactive Contact Info:** Support email (`support@dbu.edu.et`) and phone (`+251 11 284 7799`) are plain `Text` elements instead of clickable intents (`ACTION_SENDTO` / `ACTION_DIAL`) or clipboard actions, squeezed inside an `AlertDialog`.

---

## 2. Proposed Modifications (Inspired by LinkedIn, Instagram & Discord)

### 2.1 Profile Hub Redesign (`ProfileScreen`)
- **Clean Identity Header:** Replace the oversized `DBULogo()` with a `TopAppBar("Profile")` featuring a **Settings** icon and a **"Preview Profile"** icon/pill (previewing how classmates see you on Discover using `StudentProfileSheet`-style layout).
- **Rich Bio Card (`DbuCard`):** Tappable avatar (`Edit` photo badge opens Edit Profile), Name + Age, verified student email pill, `Department • Year`, **Intent** badge, **Bio** text (with `"Add a short bio"` link if empty), and a horizontal gallery strip if multiple photos exist.
- **3-Stat Activity Strip:** Clickable counters for **Friends** (navigates to `Screen.Friends`), **Study Groups** (navigates to `Screen.StudyGroups`), and **Events Going** (navigates to `Screen.Events`).
- **Grouped Material 3 Menu Cards:** Cleanly grouped into *Profile* (**Edit Profile**, **Preview Public Profile**), *Privacy & Preferences* (**Privacy & Blocked Users**, **Notification Preferences**, **Appearance: Dark / Light Mode**), and *Support* (**Help & Support**, **About DBU Connect**, **Log Out** with confirmation dialog).

### 2.2 Dedicated Single-Page `EditProfileScreen`
- Keep `ProfileSetupScreen` **strictly for post-signup onboarding**.
- Create a dedicated single-scroll **`EditProfileScreen`** with sticky **"Save Changes"** bottom bar:
  - **Real Photo Management:** Preserves existing remote URLs, lets users add/replace/remove up to 4 photos, and uploads newly picked local `content://` images to Supabase's `profile-photos/{userId}/...` bucket (with safe fallback in Mock/offline mode).
  - **Full Field Editing + Inline Validation:** Full Name (`>= 2` chars), Age (`16..60`), College + Department (`collegesDepartments`), Academic Year (`1..duration`), **Connection Intent** (`Friends`, `Study Buddy`, `Networking`, `All`), **Bio** (`160` char counter), and **Interests** selector.
  - **Instant Reactive Updates:** `ProfileViewModel` observes `repository.observeCurrentUser()` continuously so every change updates `ProfileScreen`, `DiscoverScreen`, and `CreateStudyGroupViewModel` immediately.

### 2.3 Working Privacy, Account & Blocked Users Center (`SettingsScreen` + `BlockedUsersScreen`)
- **Account Card:** Shows actual user name, email, role (`Student` / `Admin`), and a **Reset Password** button.
- **Full Visibility Toggles:**
  - `Hide profile from Discover`
  - `Show my department on Discover`
  - `Show my academic year on Discover`
  - Persisted via `AppDataStore` + `update_privacy_settings` RPC and respected in `get_discover_students_for_current_user()` (`005_profile_privacy_and_support.sql`).
- **Working Blocked Users List:** Clicking **Blocked List** opens `BlockedUsersScreen` (or dedicated sheet) showing blocked students from `get_blocked_users_for_current_user()` with one-tap **Unblock** (`unblock_user` RPC) and Snackbar feedback.
- **Working Notification Preferences Entry:** Clicking **Notification Preferences** in Settings opens the persistent preferences sheet/screen.

### 2.4 Real Persistent Notification Preferences
- Store `NotificationPreferences` (`directMessages`, `friendRequests`, `requestAccepted`, `eventsAndGroups`) in `AppDataStore`.
- Wire `ProfileViewModel` to load and persist preferences immediately on save/toggle.
- Wire `AppRepository.refreshNotifications()` / `NotificationsViewModel` to filter muted notification categories locally so disabled notification types stop appearing and no longer inflate the unread bell badge.

### 2.5 Working Help & Support Screen (`HelpSupportScreen`)
- Replace the cramped `AlertDialog` with a dedicated **`HelpSupportScreen`** (or spacious bottom sheet / route `Screen.HelpSupport`):
  - **Searchable Expandable FAQs** covering Connections, Study Groups, Events, Privacy, and Blocking.
  - **One-Tap Support Contact:** Clicking `support@dbu.edu.et` opens email (`Intent.ACTION_SENDTO`) and clicking the phone number opens the dialer (`Intent.ACTION_DIAL`), with Snackbar fallback if no client is installed.
  - **Real Feedback / Bug Reporting:** Category selector (`Bug Report`, `Feature Idea`, `Safety Concern`, `Other`) + message + app version metadata submitted to `public.support_feedback` in Supabase (and mock fallback offline).
