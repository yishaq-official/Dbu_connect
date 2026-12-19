# Study Groups & Unique Usernames — Current Status and Proposed Redesign

**Folder:** `docs/study-groups/`  
**Scope:** Unique `@username` Identity (`Models.kt`, `EditProfileScreen.kt`, `ProfileSetupScreen.kt`, `ProfileScreen.kt`, `DiscoverScreen.kt`), Study Groups List & Management (`StudyGroupsScreen.kt`, `CreateStudyGroupScreen.kt`, `StudyGroupsViewModel.kt`, `StudyGroupRepository.kt`), Group Invitations & Notifications, Telegram-style Group Discussion UI, Room Schema (`DBUDatabase.kt`, `Daos.kt`), and Supabase Schema/RPCs (`003_study_groups.sql`, `001_initial_backend.sql`).

---

## 1. Current App Status

### 1.1 Identity Model (`Models.kt` & `public.profiles`)
- **No Unique Handle:** `User`, `ProfileCard`, `FriendRequest`, `BlockedUser`, and `public.profiles` store `name` (non-unique display name), `email` (private auth identifier), and `id` (raw UUID).
- **Impact on Social Features:**
  - Two students named `"Abebe Kebede"` cannot be distinguished easily in search or invitations.
  - There is no safe public handle to invite students to a group without exposing their private Gmail address.
  - Group discussions have no clean `@username` mention or reply attribution mechanism.

### 1.2 Study Groups Browse & Membership (`StudyGroupsScreen.kt`, `StudyGroupRepository.kt`)
- **Mixed Single List:** `StudyGroupsScreen` renders one list sorted `isJoined desc, title asc`. There is no dedicated view separating **Owned (`Created by Me`)** groups from **Joined** groups vs **Discover / Explore** groups.
- **No Owner Management Tools:** `StudyGroup.creatorId` is stored in Room and PostgreSQL, and `003_study_groups.sql` already includes RLS policies for `"Creators can update own study groups"` and `"Creators can delete own study groups"`, yet the app provides:
  - No **Edit Study Group** flow (cannot update title, course code, meeting schedule, location, description, or member limit).
  - No **Delete Study Group** action.
  - No **Member Roster** view or **Remove Member** / **Transfer Ownership** controls.
  - No **Public vs. Invite-Only** group visibility setting.
  - **Owner Leave Bug Risk:** `leave_study_group` lets a creator delete their own membership row without transferring ownership or deleting the group, leaving an unowned group behind.

### 1.3 Invitations
- **Discovery-Only Joining:** Students can only join a group by finding it manually in the full directory (`All` / Department filter / Search).
- **No Invite Flow:** Creators and members cannot invite friends or search classmates by `@username` to send a Study Group invitation.

### 1.4 Discussion / Chat Inside Study Groups
- **Static Cards Only:** Tapping a study group card currently opens a `ModalBottomSheet` (`StudyGroupDetailSheet`) displaying metadata and a Join/Leave button.
- **No Discussion Interface:** Joined members have no place to message each other, share exam prep notes, reply to a specific question, `@mention` teammates, or view pinned group announcements.

---

## 2. Proposed Modifications (Inspired by Telegram Groups, Discord & LinkedIn)

### 2.1 Unique `@username` System + Existing User Migration Strategy
- **Format & Validation Rules:**
  - Stored as lowercase handle without leading `@` (`username`, e.g., `abebe_cs`), displayed in UI as `@abebe_cs`.
  - Valid pattern: `3–24` characters, `[a-z0-9_]`, starting with a letter (`[a-z]`), no consecutive underscores or spaces.
  - Case-insensitive uniqueness enforced in PostgreSQL via `create unique index ... on public.profiles (lower(username))`.
- **Handling Existing Users Without a Username (Zero-Downtime Strategy):**
  1. **Automatic Idempotent Backfill in SQL Migration:** For every existing user in `public.profiles` whose `username` is null or blank, generate a deterministic, collision-free handle derived from their normalized `name` (falling back to email prefix or `dbu_student`) with a short unique suffix from their `id` (e.g., `abebe_kebede_4f9a`) if the base handle is already taken.
  2. **Non-Blocking Soft Nudge in UI:** Existing users are **never blocked** from logging in or using the app; instead, `ProfileScreen` / `EditProfileScreen` displays their current `@username` and lets them customize it anytime with live availability checking (`check_username_available` RPC).
  3. **New Signups & Onboarding:** `SignUpScreen` / `ProfileSetupScreen` suggests a default `@username` from their Full Name that they can accept or customize before completing setup.
- **Visibility Across the App:** Show `@username` subtly on `ProfileScreen`, `EditProfileScreen`, `DiscoverScreen` cards/sheet, `FriendsScreen`, Study Group member lists, and Group Chat `@mentions`.

### 2.2 Separate Management: Explore, Joined & Owned (`My Groups`)
- Upgrade `StudyGroupsScreen` filter/navigation bar into clear views:
  - **Explore:** Public study groups across DBU (filterable by Department & Course search).
  - **Joined:** Groups the student belongs to (with quick shortcut button to open Group Chat).
  - **Owned (`Created by Me`):** Groups where `group.creatorId == currentUserId` with a crisp `"Owner"` badge and quick `"Manage"` button.
- Add **Group Details & Management Screen / Sheet (`StudyGroupDetailScreen` / `StudyGroupInfoSheet`)**:
  - **Member Roster:** Live list of members (`avatar`, `name`, `@username`, `department`, `Owner` badge).
  - **Owner Controls:** Edit group metadata (`EditStudyGroupSheet`), toggle **Public / Invite-Only**, remove members, transfer ownership, or **Delete Group** (with confirmation dialog).
  - **Owner Leave Guard:** Owners see `"Delete Group"` or `"Transfer Ownership to Leave"` instead of abandoning an ownerless group.

### 2.3 Study Group Invitations (`@username` + Friends Picker)
- **Invite Flow (`InviteToStudyGroupSheet`):**
  - Tab 1 / Quick List: Select from connected **Friends** (`observeAllMatches()`) who are not yet in the group.
  - Tab 2 / Search: Search any registered DBU student by `@username` (exact or prefix match) or display name (`search_students_for_group_invite` RPC).
- **Database & Notification Integration:**
  - Table `public.study_group_invites` (`PENDING`, `ACCEPTED`, `DECLINED`) with RLS & RPCs (`send_study_group_invite`, `respond_study_group_invite`, `get_pending_group_invites_for_current_user`).
  - Trigger inserts a `STUDY_GROUP_INVITE` notification in `public.notifications` so invited students get **Accept / Decline** actions right in `NotificationsScreen` (mirroring `FRIEND_REQUEST`), plus a **Pending Invites** section in `StudyGroupsScreen`.

### 2.4 Telegram-Style Group Discussion (`StudyGroupChatScreen`)
- **Clean Entry Point:** Tapping any joined group card (or `"Open Discussion"`) navigates to `Screen.StudyGroupChat(groupId)`.
- **Telegram-Inspired Message Experience:**
  - **Header:** Group avatar/course badge, group title, member count (`"6 members"`), and tap-to-open **Group Info & Manage** action.
  - **Pinned Announcement Banner:** Sticky compact bar below the TopAppBar showing the group's pinned message (e.g., `"Midterm prep moved to Library Room 204"`), pinned/unpinned by the group owner.
  - **Rich Group Bubbles (`study_group_messages`):**
    - Incoming bubbles show sender avatar, sender name, `@username`, `Owner` tag if creator, message body with highlighted `@mentions`, and timestamp.
    - **Reply-to-Message (`reply_to_id`):** Swipe right or tap `"Reply"` on any message to show a quoted reply bar above the composer and inside the sent bubble; tapping the quoted block scrolls to the parent message.
    - **`@mention` Autocomplete Popup:** Typing `@` opens an inline member suggestion list above the message input showing `@username` + display name; tapping inserts `@username ` cleanly and notifies mentioned members.
    - **Offline Cache & Sync:** Messages cache in Room (`study_group_messages` table) for instant offline viewing, backed by polling / Supabase RPC sync when online.
