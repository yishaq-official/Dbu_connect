# Implementation Plan: Discover Redesign & Friend/Connect Request Flow

**Reference:** [discover-current-status-and-proposal.md](./discover-current-status-and-proposal.md)  
**Goal:** Transition Discover from a single-pass Tinder-style swipe stack into a persistent LinkedIn-style hybrid feed/grid/carousel backed by explicit **Connect Requests -> Notifications -> Accept/Decline -> Chat** under a renamed **Friends** tab.

Each phase isolates one focused change so it can be implemented, compiled, and verified independently.

---

## Phase 1: Domain Models, Notification Types & Room Migration
**Goal:** Update domain models, enums, and local Room database schema for persistent student profiles, connection states, and friend requests.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/data/models/Models.kt`
  - `app/src/main/java/com/dbuconnect/data/models/Converters.kt`
  - `app/src/main/java/com/dbuconnect/data/db/Daos.kt`
  - `app/src/main/java/com/dbuconnect/data/db/DBUDatabase.kt`
  - `app/src/main/java/com/dbuconnect/di/AppModule.kt`
- **Tasks:**
  1. Add `enum class ConnectionStatus { NONE, REQUEST_SENT, REQUEST_RECEIVED, CONNECTED }` to `Models.kt`.
  2. Extend `ProfileCard` with:
     - `photos: List<String> = emptyList()` (or keep `photoUrl` + optional gallery)
     - `connectionStatus: ConnectionStatus = ConnectionStatus.NONE`
     - `pendingRequestId: String? = null`
     - `isHidden: Boolean = false`
  3. Add `@Entity(tableName = "friend_requests") data class FriendRequest(...)` (`id`, `senderId`, `receiverId`, `senderName`, `senderPhotoUrl`, `department`, `year`, `note`, `status`, `isIncoming`, `createdAt`).
  4. Add `FRIEND_REQUEST` and `REQUEST_ACCEPTED` to `NotificationType`.
  5. Add `FriendRequestDao` to `Daos.kt`, update `Converters.kt` for `ConnectionStatus`, bump `DBUDatabase` from version `6` to `7` with explicit `MIGRATION_6_7` (preserving existing user/chat/event/study-group data), and provide `FriendRequestDao` in `AppModule.kt`.
- **Exit Criteria:** Room schema, DAOs, and `MIGRATION_6_7` compile cleanly (`./gradlew testDebugUnitTest`).

---

## Phase 2: Supabase Migration (`004_friend_requests.sql`), DTOs & API Services
**Goal:** Add backend schema, RPCs, Retrofit contracts, and Mock/Supabase service implementations for friend requests and persistent Discover browsing.

- **Files to add/modify:**
  - `supabase/migrations/004_friend_requests.sql` (new)
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseDtos.kt`
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseRestApi.kt`
  - `app/src/main/java/com/dbuconnect/data/api/DBUApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/api/MockApiService.kt`
- **Tasks:**
  1. Write `supabase/migrations/004_friend_requests.sql`:
     - `public.friend_requests` table, indexes, RLS policies, and triggers inserting `FRIEND_REQUEST` and `REQUEST_ACCEPTED` notifications.
     - Relax/expand `notifications.type` check constraint to allow `FRIEND_REQUEST` and `REQUEST_ACCEPTED`.
     - RPCs:
       - `get_discover_students_for_current_user()` (returns complete, non-blocked, non-hidden profiles annotated with current `connection_status` & `pending_request_id`)
       - `send_friend_request(target_user_id uuid, request_note text default '')`
       - `cancel_friend_request(target_user_id uuid)`
       - `respond_friend_request(request_id uuid, accept_request boolean)` (creates `public.matches` row on accept and returns created match/connection)
       - `get_friend_requests_for_current_user()`
  2. Add request/response DTOs and `SupabaseRestApi` endpoints.
  3. Add `getDiscoverStudents`, `sendFriendRequest`, `cancelFriendRequest`, `respondFriendRequest`, `getFriendRequests` to `DBUApiService` (retaining legacy `likeProfile`/`passProfile` temporarily only if needed during transition, then removing unused paths).
  4. Update `MockApiService` with realistic DBU student profiles and stateful friend requests (including pre-seeded incoming requests so offline/demo testing shows Accept/Decline + Notifications + Chat immediately).
- **Exit Criteria:** API interfaces, DTOs, and Mock/Supabase implementations compile and unit-test cleanly.

---

## Phase 3: Repository & ViewModel Layer (`AppRepository`, `DiscoverViewModel`, `FriendsViewModel`)
**Goal:** Wire optimistic connection-request actions, non-destructive Discover filtering/search, and incoming/outgoing request streams.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/data/repository/AppRepository.kt`
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/DiscoverViewModel.kt`
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/MatchesViewModel.kt` *(refactor/alias to `FriendsViewModel.kt` or add `FriendsViewModel.kt`)*
  - `app/src/main/java/com/dbuconnect/presentation/viewmodels/NotificationsViewModel.kt`
- **Tasks:**
  1. In `AppRepository`:
     - Keep Discover cards cached in `ProfileCardDao` without deleting cards when sending/canceling requests; update `connectionStatus` optimistically with rollback on failure.
     - Add `observeFriendRequests()`, `refreshFriendRequests()`, `sendFriendRequest(userId, note)`, `cancelFriendRequest(userId)`, `respondFriendRequest(requestId, accept)` (inserting the new `Match`/connection into `MatchDao` on accept), and clear `friendRequestDao` in `logout()`.
  2. Extract pure sorting/sectioning/filtering helpers for Discover (`filterAndRankStudents(students, currentUser, query, quickFilter, filterSettings)`) so unit tests can verify department ranking, shared-interest matching, and search cleanly:
     - `departmentHighlights` (for horizontal spotlight carousel)
     - `gridHighlights` (2-column discovery tiles)
     - `directoryStudents` (LinkedIn-style full-width feed)
  3. Update `DiscoverViewModel`:
     - Add `searchQuery`, `quickFilter` (`ALL`, `MY_DEPARTMENT`, `SAME_YEAR`, `STUDY_BUDDIES`, `CONNECTED`), `isRefreshing`, `connectionFeedback` (Snackbar + retry), and `pendingUserIds`.
     - Replace `likeProfile` / `passProfile` / `advanceCard` with `sendConnectRequest`, `cancelConnectRequest`, `acceptConnectRequest`, `declineConnectRequest`, and `refreshStudents()`.
  4. Update `NotificationsViewModel` & `FriendsViewModel` to expose `respondFriendRequest(...)` and incoming/sent request counts.
- **Exit Criteria:** Repository and ViewModels compile cleanly and pure ranking/connection-state unit tests pass.

---

## Phase 4: Discover Hybrid UI (`DiscoverScreen`, `StudentProfileSheet` & Hybrid Skeletons)
**Goal:** Replace the Tinder swipe UI with the LinkedIn-style hybrid Discover experience (Horizontal Carousel + 2-Column Grid + Rich List Cards + Profile Bottom Sheet).

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/components/SkeletonLoader.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/discover/DiscoverScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/discover/FiltersScreen.kt` *(minor polish if needed for quick-filter sync)*
- **Tasks:**
  1. **Add Discover Hybrid Skeleton Preset** to `SkeletonLoader.kt` (spotlight row skeleton + 2-column grid skeleton + list card skeleton using `DbuCardDefaults`).
  2. **Rebuild `DiscoverScreen.kt`:**
     - Clean `TopAppBar` (`"Discover"`, notification bell with badge, filter icon).
     - Sticky/top search bar + horizontal `DBUChip` quick-filter row (`All`, `My Department`, `Same Year`, `Study Buddies`, `Friends`).
     - Wrap content in `PullToRefreshBox`.
     - **Section 1 (Horizontal Carousel):** *"From Your Department"* compact `DbuCard` spotlight cards with avatar/photo, shared interest badge, and **`Connect`** button.
     - **Section 2 (2-Column Grid):** *"Explore Campus"* grid cards (using `chunked(2)` rows inside `LazyColumn` so scrolling stays unified and smooth) with portrait photo, name/year, department badge, and status pill.
     - **Section 3 (Rich LinkedIn-Style Feed Cards):** *"More Students on Campus"* full-width `DbuCard` rows with avatar, bio snippet, intent pill, interest tags, and **`Connect`** / **`Requested`** / **`Accept`** / **`Message`** CTA.
     - Empty & Error states via `EmptyStateView` (with `"Clear Filters"` / `"Refresh"` actions).
     - Snackbar feedback (`"Connection request sent to <Name>"`, `"You are now connected with <Name>"`, offline error + `"Retry"`).
  3. **Add `StudentProfileSheet` (`ModalBottomSheet`):**
     - Triggered on tapping any student card; displays photo, bio, department, year, intent, shared interests, optional intro-note input when `status == NONE`, and action buttons (`Connect`, `Cancel Request`, `Accept` / `Decline`, `Message`).
  4. Add Light and Dark `@Preview`s covering spotlight, grid, list card, and bottom sheet states.
- **Exit Criteria:** `DiscoverScreen` compiles cleanly with no Tinder swipe/pass mechanics and renders cleanly in Light/Dark previews.

---

## Phase 5: Actionable Notifications (`NotificationsScreen`)
**Goal:** Allow students to accept or decline incoming friend requests directly from Notifications and jump straight into Chat when a request is accepted.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/notifications/NotificationsScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/navigation/NavHost.kt` *(notification click routing)*
- **Tasks:**
  1. Add `NotificationType.FRIEND_REQUEST` and `NotificationType.REQUEST_ACCEPTED` icons, colors, and empty-state copy (`"When classmates send connection requests or messages, you'll see them here."`).
  2. For unread/pending `FRIEND_REQUEST` notifications, render inline **`Accept`** (`PrimaryGreen`) and **`Decline`** (`OutlinedButton`) buttons right inside the notification card (with per-item loading state).
  3. Tapping a `REQUEST_ACCEPTED` notification opens `ChatScreen` for the newly created connection (`relatedId`).
  4. Verify unread badge updates immediately after handling or reading notifications.
- **Exit Criteria:** Accepting/declining from `NotificationsScreen` updates Room/backend, transitions to Connected state, and routes cleanly to chat.

---

## Phase 6: Rename `Matches` -> `Friends` Tab & Requests Management
**Goal:** Replace dating-centric `"Matches"` naming and UI with a social **Friends** hub (`Friends` | `Requests` segmented switch) while preserving all existing Chat & Video Call routes.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/navigation/Screen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/navigation/NavHost.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/matches/MatchesScreen.kt` *(or refactor to `presentation/screens/friends/FriendsScreen.kt`)*
- **Tasks:**
  1. Update `BottomNavItem`: rename `MATCHES` -> `FRIENDS` (`label = "Friends"`, icon `Icons.Filled.People` / `Icons.Outlined.People`), with an optional badge for pending incoming friend requests + unread messages.
  2. Update `MatchesScreen` -> `FriendsScreen` (with top `SingleChoiceSegmentedButtonRow` switching between **`Friends`** and **`Requests`**):
     - **`Friends` segment:** Search bar + horizontal `"Recently Connected"` strip + `"Messages"` list (reusing existing `ChatScreen` navigation on click and `EmptyStateView` when empty).
     - **`Requests` segment:** `"Incoming Requests"` cards (photo, department, year, optional note, **`Accept`** / **`Decline`**) and `"Sent Requests"` list with **`Cancel`** button.
  3. Remove unused `MatchSuccessScreen` dating celebration popup from `DiscoverScreen` flow (or keep route safely unused until cleanup) so accepted requests notify cleanly via Snackbar / Notification / `Friends` tab.
- **Exit Criteria:** Bottom navigation shows `Discover | Friends | Events | Profile`; accepting requests unlocks `ChatScreen` cleanly.

---

## Phase 7: Unit Tests, Build & On-Device Verification
**Goal:** Verify all new ranking, validation, connection-request, and rollback logic with automated unit tests and test end-to-end on device.

- **Files to add/modify:**
  - `app/src/test/java/com/dbuconnect/data/repository/FriendRequestRepositoryTest.kt` (new)
  - `app/src/test/java/com/dbuconnect/presentation/viewmodels/DiscoverRankingTest.kt` (new)
- **Tasks:**
  1. Unit-test `filterAndRankStudents` (search query, department spotlight priority, quick filters, non-destructive persistence across refreshes).
  2. Unit-test `MockApiService` & `AppRepository` friend request lifecycle (send -> pending, cancel -> none, accept -> creates `Match` + `CONNECTED` status, decline -> clears request, failure rollback).
  3. Run `./gradlew testDebugUnitTest assembleDebug --offline -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`.
  4. Apply `supabase/migrations/004_friend_requests.sql` in Supabase and verify the updated APK on connected wireless ADB phone (`Discover` hybrid layout, `StudentProfileSheet`, `Connect` -> `Notifications` -> `Accept` -> `Friends` -> `Chat` in Light & Dark modes).
