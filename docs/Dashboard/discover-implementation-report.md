# Implementation Report: Discover Hybrid Redesign & Friend Request Flow

**Plan & Proposal:** [discover-current-status-and-proposal.md](./discover-current-status-and-proposal.md) • [discover-implementation-plan.md](./discover-implementation-plan.md)  
**Status:** Implemented across Phases 1–7, verified with 37 passing unit tests, debug APK assembly, and wireless ADB install (`adb-R8YYA1CBFBP-20xhaF._adb-tls-connect._tcp`).

---

## 1. Summary of Changes

Replaced the single-pass Tinder-style swipe stack and blind mutual-like matching flow with a **persistent, searchable LinkedIn-style hybrid Discover experience** and an explicit **Connect Request -> Notification -> Accept / Decline -> Friends & Chat** connection flow.

### Key Behaviors Implemented
- **LinkedIn-Style Hybrid Discover (`DiscoverScreen.kt`, `DiscoverViewModel.kt`):**
  - Replaced `SwipeableProfileCard` and `X` / `★` / `♥` swipe buttons with a persistent `LazyColumn` inside `PullToRefreshBox`, a sticky search bar, and `DBUChip` quick filters (`All`, `My Department`, `Same Year`, `Study Buddies`, `Friends`).
  - Splits unfiltered discovery into three non-overlapping sections ranked by incoming requests, shared department, academic year, and shared interests:
    1. **Horizontal Spotlight Carousel** (*"From Your Department"* / *"Suggested Classmates"*)
    2. **2-Column Discovery Grid** (*"Explore Campus"*)
    3. **Rich Directory Feed** (*"More Students on Campus"*) with bio snippets, interest chips, `Hide suggestion` overflow action, and relationship CTAs.
  - Added `StudentProfileSheet` (`ModalBottomSheet`) on card tap featuring a multi-photo `HorizontalPager`, full bio and interest tags, optional `120`-character intro note input, and context-aware actions (`Connect`, `Requested` / `Cancel`, `Accept` / `Decline`, `Message`).
- **Friend / Connection Request Flow (`Models.kt`, `AppRepository.kt`, `004_friend_requests.sql`):**
  - Introduced `ConnectionStatus` (`NONE`, `REQUEST_SENT`, `REQUEST_RECEIVED`, `CONNECTED`), `FriendRequest`, Room `MIGRATION_6_7`, and optimistic repository operations (`performSendFriendRequest`, `performCancelFriendRequest`, `performRespondFriendRequest`) with automatic rollback on failure.
  - Added `supabase/migrations/004_friend_requests.sql` defining `public.friend_requests`, RLS policies, notification triggers (`FRIEND_REQUEST`, `REQUEST_ACCEPTED`), and RPCs (`get_discover_students_for_current_user`, `get_friend_requests_for_current_user`, `send_friend_request`, `cancel_friend_request`, `respond_friend_request`).
  - Upgraded `MockApiService` to be stateful across profiles, incoming/outgoing requests, accepted friends, and notifications, and updated `SupabaseApiService` to retain persistent cards and route mock IDs cleanly.
- **Actionable Notifications & Renamed `Friends` Hub (`NotificationsScreen.kt`, `FriendsScreen.kt`, `Screen.kt`, `NavHost.kt`):**
  - Added inline **`Accept`** and **`Decline`** buttons directly inside pending `FRIEND_REQUEST` notification rows, plus tap-to-chat navigation on `REQUEST_ACCEPTED`.
  - Renamed the `Matches` bottom navigation item to **`Friends`** (`BottomNavItem.FRIENDS`, `Screen.Friends`), backed by `FriendsScreen` with a `Friends` | `Requests` segmented switch to manage chats, recently connected classmates, incoming requests, and sent requests.

---

## 2. Files Implemented / Modified

| File | Action | Summary of Changes |
| :--- | :--- | :--- |
| `docs/Dashboard/discover-current-status-and-proposal.md` | Created | Audited pre-redesign Discover/connection status and documented proposed architecture. |
| `docs/Dashboard/discover-implementation-plan.md` | Created | Divided the redesign into 7 focused implementation phases. |
| `docs/Dashboard/discover-implementation-report.md` | Created | Final implementation report covering all phases, files, and verification results. |
| `app/src/main/java/com/dbuconnect/data/models/Models.kt` | Modified | Added `ConnectionStatus`, `FriendRequestStatus`, `FriendRequest`, `ProfileCard` gallery/status/hidden fields, and `NotificationType.FRIEND_REQUEST` / `REQUEST_ACCEPTED`. |
| `app/src/main/java/com/dbuconnect/data/models/Converters.kt` | Modified | Added Room type converters for `ConnectionStatus` and `FriendRequestStatus`, plus safe fallback parsing on `toNotificationType`. |
| `app/src/main/java/com/dbuconnect/data/db/Daos.kt` | Modified | Added hidden-aware queries (`getCardByUserId`, `getHiddenUserIds`, `updateCard`) to `ProfileCardDao` and created `FriendRequestDao`. |
| `app/src/main/java/com/dbuconnect/data/db/DBUDatabase.kt` | Modified | Added `FriendRequest` entity, bumped database version to `7`, added `friendRequestDao()`, and defined `MIGRATION_6_7`. |
| `app/src/main/java/com/dbuconnect/di/AppModule.kt` | Modified | Registered `MIGRATION_6_7` and provided `FriendRequestDao`. |
| `supabase/migrations/004_friend_requests.sql` | Created | Added `friend_requests` table, RLS, notification type expansion, triggers, and Discover/Friend Request RPCs. |
| `app/src/main/java/com/dbuconnect/data/api/SupabaseDtos.kt` | Modified | Added `DiscoverStudentDto`, `FriendRequestDto`, request payload DTOs, and multi-photo `toProfileCard()` mapping. |
| `app/src/main/java/com/dbuconnect/data/api/SupabaseRestApi.kt` | Modified | Added Retrofit endpoints for Discover and Friend Request RPCs. |
| `app/src/main/java/com/dbuconnect/data/api/DBUApiService.kt` | Modified | Added `sendFriendRequest`, `cancelFriendRequest`, `respondFriendRequest`, and `getFriendRequests`. |
| `app/src/main/java/com/dbuconnect/data/api/MockApiService.kt` | Modified | Made mock profiles, incoming/outgoing friend requests, matches, and `FRIEND_REQUEST`/`REQUEST_ACCEPTED` notifications stateful. |
| `app/src/main/java/com/dbuconnect/data/api/SupabaseApiService.kt` | Modified | Switched Discover to `get_discover_students_for_current_user` (with `getProfiles` + injected `mockApiService` fallback) and wired request/notification methods. |
| `app/src/main/java/com/dbuconnect/data/repository/AppRepository.kt` | Modified | Injected `FriendRequestDao`, kept Discover cards persistent (preserving `isHidden`), cleared requests on `logout()`, and added optimistic send/cancel/respond helpers with rollback. |
| `app/src/main/java/com/dbuconnect/presentation/viewmodels/DiscoverViewModel.kt` | Modified | Added `filterAndRankStudents`, `buildDiscoverSections`, `DiscoverQuickFilter`, `SavedStateHandle` search/filter state, `friendsByUserId`, and request actions. |
| `app/src/main/java/com/dbuconnect/presentation/viewmodels/FriendsViewModel.kt` | Created | Added state management for friends, chats, incoming/sent requests, search, and `accept`/`decline`/`cancel` actions. |
| `app/src/main/java/com/dbuconnect/presentation/viewmodels/NotificationsViewModel.kt` | Modified | Added `activePendingRequestIds`, `pendingNotificationIds`, `actionFeedback`, and `respondToFriendRequestNotification`. |
| `app/src/main/java/com/dbuconnect/presentation/components/SkeletonLoader.kt` | Modified | Added `DiscoverFeedSkeleton` plus Light and Dark `@Preview`s. |
| `app/src/main/java/com/dbuconnect/presentation/screens/discover/DiscoverScreen.kt` | Modified | Replaced swipe stack with hybrid Discover feed/carousel/grid, `StudentProfileSheet`, `EmptyStateView`, retryable `Snackbar`, and Light/Dark `@Preview`s. |
| `app/src/main/java/com/dbuconnect/presentation/screens/discover/FiltersScreen.kt` | Modified | Replaced deprecated `Icons.Filled.ArrowBack` with `Icons.AutoMirrored.Filled.ArrowBack`. |
| `app/src/main/java/com/dbuconnect/presentation/screens/notifications/NotificationsScreen.kt` | Modified | Added inline `Accept` / `Decline` controls for pending `FRIEND_REQUEST` rows, `SnackbarHost`, `EmptyStateView`, and AutoMirrored icons. |
| `app/src/main/java/com/dbuconnect/presentation/screens/friends/FriendsScreen.kt` | Created | Built `Friends` / `Requests` segmented hub replacing `MatchesScreen`, including request cards with intro notes and Light/Dark `@Preview`s. |
| `app/src/main/java/com/dbuconnect/presentation/screens/profile/ProfileScreen.kt` | Modified | Updated notification preference titles and Help FAQ copy from Matches/Likes to Connections/Friend Requests. |
| `app/src/main/java/com/dbuconnect/presentation/navigation/Screen.kt` | Modified | Replaced `Screen.Matches` / `BottomNavItem.MATCHES` with `Screen.Friends` / `BottomNavItem.FRIENDS` and removed `Screen.MatchSuccess`. |
| `app/src/main/java/com/dbuconnect/presentation/navigation/NavHost.kt` | Modified | Wired `FriendsScreen`, `DiscoverScreen` chat/friends callbacks, notification routing for `FRIEND_REQUEST`/`REQUEST_ACCEPTED`, and removed legacy `MatchSuccess` route. |
| `app/src/main/java/com/dbuconnect/presentation/screens/matches/MatchesScreen.kt` | Removed | Deleted legacy Matches screen replaced by `FriendsScreen`. |
| `app/src/main/java/com/dbuconnect/presentation/screens/matches/MatchSuccessScreen.kt` | Removed | Deleted legacy mutual-like celebration screen. |
| `app/src/main/java/com/dbuconnect/presentation/viewmodels/MatchesViewModel.kt` | Removed | Deleted legacy `MatchesViewModel` replaced by `FriendsViewModel`. |
| `app/src/test/java/com/dbuconnect/data/repository/AppRepositoryRsvpTest.kt` | Modified | Added new `DBUApiService` method stubs to `FakeRsvpApi`. |
| `app/src/test/java/com/dbuconnect/data/repository/StudyGroupRepositoryTest.kt` | Modified | Added new `DBUApiService` method stubs to `FakeStudyGroupApi`. |
| `app/src/test/java/com/dbuconnect/presentation/viewmodels/DiscoverRankingTest.kt` | Created | Added 3 unit tests for student relevance ranking, quick/search filtering, and hybrid section splitting. |
| `app/src/test/java/com/dbuconnect/data/repository/FriendRequestRepositoryTest.kt` | Created | Added 3 unit tests covering optimistic request send/cancel/respond, failure rollback, and persistent `MockApiService` behavior. |

---

## 3. Verification Results

- **Gradle Build & Unit Tests:**
  - Command: `bash ./gradlew testDebugUnitTest assembleDebug --offline -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`
  - Result: `BUILD SUCCESSFUL` (`app/build/outputs/apk/debug/app-debug.apk`, 25M)
  - Unit tests (`app/build/test-results/testDebugUnitTest/TEST-*.xml` — 37/37 passed, 0 skipped, 0 failures, 0 errors):
    - `com.dbuconnect.data.models.EventSortingTest`: 12/12 passed
    - `com.dbuconnect.data.repository.AppRepositoryRsvpTest`: 2/2 passed
    - `com.dbuconnect.data.repository.FriendRequestRepositoryTest`: 3/3 passed
    - `com.dbuconnect.data.repository.StudyGroupRepositoryTest`: 7/7 passed
    - `com.dbuconnect.presentation.viewmodels.CreateStudyGroupValidationTest`: 4/4 passed
    - `com.dbuconnect.presentation.viewmodels.DiscoverRankingTest`: 3/3 passed
    - `com.dbuconnect.presentation.viewmodels.StudyGroupsUiHelpersTest`: 4/4 passed
    - `com.example.dbu_connect1.ExampleUnitTest`: 1/1 passed
- **Device Installation:**
  - Command: `adb -s adb-R8YYA1CBFBP-20xhaF._adb-tls-connect._tcp install -r app/build/outputs/apk/debug/app-debug.apk`
  - Result: `Performing Streamed Install` -> `Success` (exit code `0`)
- **Live Supabase Note:**
  - To enable live remote friend requests and Discover RPCs outside offline/mock fallback, execute [004_friend_requests.sql](../../supabase/migrations/004_friend_requests.sql) in the Supabase SQL Editor.
