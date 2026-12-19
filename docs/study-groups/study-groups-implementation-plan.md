# Implementation Plan: Unique `@username`, Study Group Management, Invites & Telegram-Style Discussion

**Reference:** [study-groups-current-status-and-proposal.md](./study-groups-current-status-and-proposal.md)  
**Goal:** Upgrade identity with unique `@username` handles and evolve Study Groups from basic cards into separated Owned/Joined/Explore views, `@username`/Friends invitations, and Telegram-style group discussions with replies, `@mentions`, and pinned messages.

Each phase updates **one concern independently**, preserves offline/Mock + Supabase parity, and passes `./gradlew testDebugUnitTest` before moving on.

---

## Phase 1: Unique `@username` Identity & Existing-User Migration
**Goal:** Add lowercase unique `@username` handles across Supabase, Room (`MIGRATION_7_8`), DTOs, Mock data, Profile/Edit Profile, and Discover without disrupting existing users.

- **Files to add/modify:**
  - `supabase/migrations/007_usernames.sql` (new)
  - `app/src/main/java/com/dbuconnect/data/models/Models.kt`
  - `app/src/main/java/com/dbuconnect/data/db/DBUDatabase.kt` *(bump `version = 8` + `MIGRATION_7_8`)*
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseDtos.kt`, `SupabaseRestApi.kt`, `DBUApiService.kt`, `MockApiService.kt`, `SupabaseApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/repository/AppRepository.kt`
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/ProfileViewModel.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/profile/EditProfileScreen.kt`, `ProfileScreen.kt`, `ProfileSetupScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/discover/DiscoverScreen.kt`
- **Tasks:**
  1. **Write `007_usernames.sql`:**
     - Add `username text` column to `public.profiles` with format check (`length >= 3 and length <= 24 and username ~ '^[a-z][a-z0-9_]*$'`) and unique index on `lower(username)`.
     - **Backfill existing users without usernames:** Normalize `name` (or email prefix fallback) into `[a-z0-9_]`, guarantee `>= 3` chars starting with `[a-z]`, and append short UUID suffix on collision so every existing profile immediately gets a unique valid handle.
     - Add RPC `check_username_available(candidate text)` and update `get_discover_students_for_current_user()`, `get_blocked_users_for_current_user()`, and `get_friend_requests_for_current_user()` to include `username`.
  2. **Room & Models Migration:**
     - Add `val username: String = ""` to `User`, `ProfileCard`, `FriendRequest`, and `BlockedUser`.
     - Implement `DBUDatabase.MIGRATION_7_8` adding `username TEXT NOT NULL DEFAULT ''` to `users`, `profile_cards`, and `friend_requests`.
  3. **Validation, Availability Check & UI Display:**
     - Add `validateUsernameFormat(username)` (`[a-z][a-z0-9_]{2,23}`) and live availability lookup in `ProfileViewModel`.
     - Add editable `@username` field to `EditProfileScreen` and optional suggestion step/field in `ProfileSetupScreen` (auto-suggested from Full Name).
     - Display `@username` cleanly on `ProfileScreen`, `PublicProfilePreviewSheet`, and `DiscoverScreen` (`StudentProfileSheet` / cards).
- **Exit Criteria:** Existing accounts receive valid unique `@username`s automatically; users can customize `@username` with live collision checks; Room migrates cleanly from v7 -> v8 without data loss.

---

## Phase 2: Separate Views (`Explore` | `Joined` | `Owned`) & Group Management
**Goal:** Separate public discovery from groups the user joined or created, and add full group management (member roster, edit group, delete group, remove member, visibility toggle).

- **Files to add/modify:**
  - `supabase/migrations/008_study_group_management.sql` (new)
  - `app/src/main/java/com/dbuconnect/data/models/Models.kt` *(add `StudyGroupMember`, `isInviteOnly` on `StudyGroup` + Room `MIGRATION_8_9`)*
  - `app/src/main/java/com/dbuconnect/data/db/DBUDatabase.kt`, `Daos.kt`
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseDtos.kt`, `SupabaseRestApi.kt`, `DBUApiService.kt`, `MockApiService.kt`, `SupabaseApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/repository/StudyGroupRepository.kt`
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/StudyGroupsViewModel.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/studygroups/StudyGroupsScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/studygroups/ManageStudyGroupSheet.kt` (new)
- **Tasks:**
  1. **SQL Migration (`008_study_group_management.sql`):**
     - Add `is_invite_only boolean default false` to `public.study_groups` and exclude invite-only groups from general `Explore` unless already a member.
     - Add RPCs: `get_study_group_members(target_group_id)`, `update_study_group(...)`, `remove_study_group_member(target_group_id, target_user_id)`, `transfer_study_group_ownership(target_group_id, new_owner_id)`, and `delete_study_group(target_group_id)`.
  2. **Segmented View Tabs in `StudyGroupsScreen`:**
     - Replace the simple `"My Groups"` boolean filter with a clean 3-tab filter: **Explore** | **Joined** | **Owned** (plus **Owner** / **Joined** / **Invite-Only** badges on cards).
  3. **Group Management UI (`ManageStudyGroupSheet`):**
     - Show full member roster (`avatar`, `name`, `@username`, `department`, **Owner** badge).
     - Owner actions: Edit group details (reusing validation rules from `CreateStudyGroupValidation`), toggle **Public vs. Invite-Only**, remove members, transfer ownership, or delete group with confirmation.
- **Exit Criteria:** Students see Explore, Joined, and Owned groups distinctly; owners can edit, delete, and manage members in Supabase and Mock modes.

---

## Phase 3: Study Group Invitations (`@username` Search, Friends Picker & Notifications)
**Goal:** Allow group owners/members to invite classmates by `@username` or Friends list, and let recipients Accept or Decline from Notifications or Study Groups.

- **Files to add/modify:**
  - `supabase/migrations/009_study_group_invites.sql` (new)
  - `app/src/main/java/com/dbuconnect/data/models/Models.kt` *(add `StudyGroupInvite`, `NotificationType.STUDY_GROUP_INVITE`)*
  - `app/src/main/java/com/dbuconnect/data/db/DBUDatabase.kt` *(if caching invites in Room, `MIGRATION_9_10`)*
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseDtos.kt`, `SupabaseRestApi.kt`, `DBUApiService.kt`, `MockApiService.kt`, `SupabaseApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/repository/StudyGroupRepository.kt`
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/StudyGroupsViewModel.kt`, `NotificationsViewModel.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/studygroups/InviteMembersSheet.kt` (new)
  - `app/src/main/java/com/dbuconnect/presentation/screens/studygroups/StudyGroupsScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/notifications/NotificationsScreen.kt`
- **Tasks:**
  1. **SQL Migration (`009_study_group_invites.sql`):**
     - Create `public.study_group_invites` table (`id`, `group_id`, `inviter_id`, `invitee_id`, `status`, `created_at`) + RLS.
     - Expand `notifications_type_check` to include `'STUDY_GROUP_INVITE'` and trigger notification on insert.
     - Add RPCs: `search_students_for_invite(query_text, target_group_id)`, `send_study_group_invite(target_group_id, target_user_id)`, `get_my_study_group_invites()`, and `respond_study_group_invite(invite_id, accept_invite)`.
  2. **Invite Sheet (`InviteMembersSheet`):**
     - Live search bar matching `@username` or student name + quick **"Your Friends"** section showing connected friends not yet in the group with one-tap **Invite** / **Invited** state.
  3. **Accept / Decline Flow:**
     - Add a **Pending Invites** banner/section on `StudyGroupsScreen` AND **Accept / Decline** action buttons on `STUDY_GROUP_INVITE` rows in `NotificationsScreen`.
- **Exit Criteria:** Inviting by `@username` or friend list delivers a notification + invite card; accepting adds the student to the group and opens access immediately.

---

## Phase 4: Telegram-Style Group Discussion (`StudyGroupChatScreen`)
**Goal:** Build a full-featured group discussion screen for joined study groups with sender attribution, swipe/tap-to-reply, `@mention` autocomplete, and pinned announcements.

- **Files to add/modify:**
  - `supabase/migrations/010_study_group_messages.sql` (new)
  - `app/src/main/java/com/dbuconnect/data/models/Models.kt` *(add `StudyGroupMessage`, `NotificationType.STUDY_GROUP_MENTION`)*
  - `app/src/main/java/com/dbuconnect/data/db/DBUDatabase.kt`, `Daos.kt` *(`StudyGroupMessageDao` + `MIGRATION_10_11`)*
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseDtos.kt`, `SupabaseRestApi.kt`, `DBUApiService.kt`, `MockApiService.kt`, `SupabaseApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/repository/StudyGroupRepository.kt`
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/StudyGroupChatViewModel.kt` (new)
  - `app/src/main/java/com/dbuconnect/presentation/screens/studygroups/StudyGroupChatScreen.kt` (new)
  - `app/src/main/java/com/dbuconnect/presentation/navigation/Screen.kt`, `NavHost.kt`
- **Tasks:**
  1. **SQL Migration (`010_study_group_messages.sql`):**
     - Create `public.study_group_messages` (`id`, `group_id`, `sender_id`, `text`, `reply_to_id`, `mentioned_usernames text[]`, `is_pinned`, `timestamp`, `created_at`) with RLS restricted to group members + `pin_study_group_message` RPC restricted to group owner.
     - Add RPCs `get_study_group_messages(target_group_id)` and `send_study_group_message(target_group_id, message_text, reply_to_message_id, mentioned_handles)` (and optional `STUDY_GROUP_MENTION` notification when a member is `@mentioned`).
  2. **Discussion Screen UI (`StudyGroupChatScreen`):**
     - Register `Screen.StudyGroupChat` (`study_group_chat/{groupId}`) navigated when tapping **"Open Discussion"** or any joined group card.
     - **Top Bar & Pinned Banner:** Group title, course code, `"X members"` subtitle (opens `ManageStudyGroupSheet`), and sticky pinned announcement banner (`Icons.Outlined.PushPin`).
     - **Telegram-Style Bubbles:** Group incoming messages with sender avatar, name + `@username`, **Owner** badge, reply-quote preview (tap to jump to parent message), and clickable/highlighted `@username` mentions.
     - **Composer Bar:** Quoted reply preview strip when replying, inline `@mention` member suggestion popup when typing `@`, optimistic send state, and 3–5s active polling while screen is open.
- **Exit Criteria:** Joined students can chat, reply, `@mention` members, and read cached discussion offline; group owners can pin/unpin announcements.

---

## Phase 5: Unit Tests, Light/Dark Polish, APK Build & Device Testing
**Goal:** Verify `@username` normalization/validation, group management, invites, reply/`@mention` parsing, Room migrations, and end-to-end live behavior across two accounts.

- **Files to add:**
  - `app/src/test/java/com/dbuconnect/data/models/UsernameAndMentionTest.kt` (new)
  - `app/src/test/java/com/dbuconnect/data/repository/StudyGroupAdvancedRepositoryTest.kt` (new)
  - `app/src/test/java/com/dbuconnect/presentation/viewmodels/StudyGroupChatHelpersTest.kt` (new)
- **Tasks:**
  1. Unit-test `@username` normalization, regex validation, and mention extraction (`extractMentions("@abebe check this with @hanna_cs")`).
  2. Unit-test repository methods for Owned/Joined/Explore separation, invite send/accept/decline, and reply/pin state updates.
  3. Run `./gradlew testDebugUnitTest assembleDebug --offline -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`.
  4. Apply migrations `007`–`010` in Supabase SQL Editor and verify multi-device invites, `@username` customization, management, and Telegram-style discussion on device.
