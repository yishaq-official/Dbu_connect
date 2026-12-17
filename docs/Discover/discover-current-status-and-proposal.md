# Discover Page & Connection Flow — Current Status and Proposed Redesign

**Folder:** `docs/Dashboard/`  
**Scope:** Discover screen (`DiscoverScreen.kt`), Discover state & data flow (`DiscoverViewModel.kt`, `AppRepository.kt`, `SupabaseApiService.kt`, `MockApiService.kt`), and the student connection flow (`MatchesScreen.kt`, `NotificationsScreen.kt`, and Supabase migrations `001` / `002`).

---

## 1. Current App Status (Discover Page & Connections)

### 1.1 UI & Layout (`DiscoverScreen.kt`)
- **Single-Card Swipe Stack:** `DiscoverScreen` renders one full-screen `SwipeableProfileCard` at a time inside a drag-gesture `Box` (horizontal drag threshold `300f`), showing `LIKE` / `PASS` badges on drag.
- **Tinder-Style Action Bar:** Below the card sit three circular icon buttons:
  - **Pass** (`Icons.Filled.Close`)
  - **Super Like** (`Icons.Filled.Star` — currently calls the same `onLike()` callback as Heart)
  - **Like** (`Icons.Filled.Favorite` in `AccentPink`)
- **Header Chrome:** Top bar shows `"DBU Connect"`, a green school icon pill next to two-line `"Campus\nMode"` text, the Notifications bell (`BadgedBox`), and the Filters icon (`FiltersScreen`).
- **Loading / Error / Empty States:** Uses a raw `CircularProgressIndicator` while loading, a basic `Text` + `Button("Retry")` on error, and `EmptyState("No more profiles", ...)` once cards run out.

### 1.2 Data & Persistence Behavior (`DiscoverViewModel.kt`, `AppRepository.kt`, `SupabaseApiService.kt`, `MockApiService.kt`)
- **Single-Pass Card Exhaustion:** `DiscoverViewModel` stores a `currentIndex` integer and calls `advanceCard()` after every like or pass. Once `currentIndex >= cards.size`, `_uiState` transitions to `UiState.Empty` (`"No more profiles"`).
- **Permanent Removal on Action:**
  - `AppRepository.likeProfile(userId)` immediately deletes the profile from Room (`profileCardDao.deleteCard(userId)`).
  - `pass_profile` / `like_profile` RPCs record `'pass'` / `'like'` in `public.profile_actions` and `SupabaseApiService` / `MockApiService` either remove them or exhaust the list.
- **Mock Fallback Loop:**
  - In `SupabaseApiService.getDiscoverCards(filters)`, when Supabase returns zero matching `is_profile_complete = true` profiles, it instantiates `MockApiService().getDiscoverCards(filters)`.
  - That freshly created `MockApiService` has only a small static list (`Gelila Birhanu`, etc.). Once swiped through, the user hits `"No more profiles"` and cannot browse, search, or revisit those students again without reloading from scratch.

### 1.3 Connection Model (`like_profile` / `matches` / `notifications`)
- **Blind Mutual-Like Requirement:**
  - Calling `likeProfile(userId)` inserts a row in `profile_actions` (`action = 'like'`). Chat is **blocked** unless the other student also happens to swipe right on you (`exists (... action = 'like')` in `001_initial_backend.sql`).
  - If they haven't liked you back, `DiscoverViewModel` emits a short toast (`"Liked <Name>! You will match when they like you back."`) and deletes their card from the screen.
- **Notifications (`002_notifications.sql`, `NotificationsScreen.kt`):**
  - `notify_profile_liked()` sends a passive `PROFILE_LIKED` notification (`"Someone Liked You! 💚"` / `"Super Liked You! ⭐"`) with no inline **Accept / Decline** actions.
  - Only when both users like each other does `matches` insert a row and fire `MUTUAL_LIKE`.
- **Navigation Tab (`Screen.kt`, `MatchesScreen.kt`):**
  - The second bottom navigation item is labeled **Matches** (`Icons.Filled.Favorite` / `Icons.Outlined.FavoriteBorder`), reinforcing a dating-app metaphor instead of a campus social & academic network.

### 1.4 Key Pain Points Identified
1. **Disappearing Students:** Swiping past a classmate removes them from sight instead of keeping a browseable campus directory.
2. **Repetitive / Dead-End Mock Cards:** Fallback mock profiles are quickly exhausted and never reappear gracefully.
3. **Dating UI Mismatch:** Giant `X` / `★` / `♥` swipe buttons clash with **Campus Events** and **Study Groups** in the same app.
4. **High-Friction Chat Unlock:** Waiting for a blind mutual like prevents students from sending a simple classmate connection request with context.

---

## 2. Proposed Modifications

### 2.1 Discover Page Redesign: LinkedIn-Style Hybrid Layout
Replace the single-card swipe deck with a **persistent, non-destructive, scrollable campus discovery experience** that mixes three visual layouts so the feed stays engaging rather than turning into a monotonous list or uniform grid:

1. **Cleaner Header + Sticky Search & Quick Filter Chips:**
   - Clean `TopAppBar` title **`Discover`** (removing the cramped two-line `"Campus Mode"` block), keeping the unread **Notifications** bell and **Filters** button.
   - Top search bar (`Search students by name, department, or interest...`).
   - Quick horizontal filter chips (`DBUChip`): **All**, **My Department**, **Same Year**, **Study Buddies**, **Friends / Pending** — synced cleanly with `FiltersScreen`.
2. **Section 1 — Horizontal Spotlight Carousel (*"From Your Department"* / *"Suggested Classmates"*):**
   - `LazyRow` of compact `DbuCard` spotlight cards (~176.dp wide) highlighting classmates in the user's department or with shared interests (e.g., `"3 shared interests"`, `"SE • Year 3"`), with a compact **`Connect`** pill button.
3. **Section 2 — 2-Column Visual Discovery Grid (*"Explore Campus"*):**
   - Visual 2-column grid section showcasing 4–6 diverse students across departments with portrait photo cards, subtle gradient overlay, name + year, major chip, and relationship status icon/pill (`Connect` / `Pending` / `Connected`).
4. **Section 3 — LinkedIn-Style Rich Horizontal Profile Cards (*"More Students on Campus"*):**
   - Full-width `DbuCard` rows featuring avatar, name, department + year, intent badge (`Study Buddy`, `Campus Friend`, `Networking`), short bio preview, up to 3 interest chips, and a clear **`Connect`** / **`Requested`** / **`Accept`** / **`Message`** CTA button.
   - Optional overflow `...` action (**Hide suggestion**) if a user explicitly wants to mute someone, without deleting everyone on browse.
5. **Student Profile Detail Sheet (`StudentProfileSheet`):**
   - Tapping **any** card across the carousel, grid, or list opens a `ModalBottomSheet` displaying full photo gallery, full bio, department, year, intent, shared interests, and relationship actions (including an optional short intro message when sending a connection request).
6. **Modern Loading, Refresh & Empty States:**
   - Wrap the Discover screen in `PullToRefreshBox`, replace the spinner with hybrid skeleton loaders in `SkeletonLoader.kt`, and use standardized `EmptyStateView` when filters return no results.

---

### 2.2 New Connection Model: Connect Request -> Notification -> Accept / Decline -> Chat
Replace mutual-like matching (`likeProfile` / `Match` blind game) with a clear **Friend / Connection Request** workflow inspired by **LinkedIn** and **Instagram/Facebook**:

1. **Explicit 4-State Connection Status (`ConnectionStatus`):**
   - `NONE`: Card displays **`Connect`** (`PrimaryGreen`).
   - `REQUEST_SENT`: Tapping **Connect** sends a connection request (with an optional short intro note like *"Hey, saw we're both in CS Year 3!"*) and updates the card immediately to **`Requested`** (tappable to cancel/withdraw).
   - `REQUEST_RECEIVED`: If that student already requested you, their card shows **`Accept`** / **`Decline`**.
   - `CONNECTED`: Accepted connections unlock messaging immediately; card shows **`Message`** (navigates directly to `ChatScreen`).
2. **Actionable Notifications (`NotificationsScreen` + Badge):**
   - Add `FRIEND_REQUEST` and `REQUEST_ACCEPTED` notification types:
     - **`FRIEND_REQUEST`:** Displays sender's photo, name, department/year, optional intro note, and **inline `Accept` and `Decline` buttons** directly inside the notification row.
     - **`REQUEST_ACCEPTED`:** Notifies the requester (*"<Name> accepted your connection request — say hi!"*) with tap-to-chat navigation.
3. **Rename `Matches` Tab -> `Friends` Tab (`BottomNavItem.FRIENDS`):**
   - Replace the bottom bar item `Matches` (`Icons.Filled.Favorite`) with **`Friends`** (`Icons.Filled.People` / `Icons.Outlined.People`).
   - Inside `FriendsScreen` (replacing `MatchesScreen`), add a top segmented switch **`Friends` | `Requests`**:
     - **`Friends` tab:** Existing connected friends strip + active chats list (preserving `ChatScreen` and `VideoCallScreen` compatibility).
     - **`Requests` tab:** Dedicated inbox for incoming & sent connection requests with **`Accept`**, **`Decline`**, and **`Cancel`** buttons.
4. **Supabase Schema & Privacy Guardrails (`004_friend_requests.sql`):**
   - Add `public.friend_requests` table (`id`, `sender_id`, `receiver_id`, `note`, `status`, timestamps) with RLS policies and unique active pair constraints.
   - Add RPCs (`get_discover_students_for_current_user`, `send_friend_request`, `cancel_friend_request`, `respond_friend_request`, `get_friend_requests_for_current_user`).
   - Accepting a request inserts the connection into `public.matches` so real-time messaging (`messages`) and calling remain 100% compatible without breaking existing chat tables.
   - Declining a request quietly clears it without notifying the sender, and existing **Block / Report / `hide_profile`** protections remain enforced.
