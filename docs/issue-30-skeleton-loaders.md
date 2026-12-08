# Implementation Plan: Reusable Jetpack Compose Skeleton Loaders (Issue #30)

**Issue:** `ui(shared): build reusable Jetpack Compose skeleton loaders` ([#30](https://github.com/yishaq-official/Dbu_connect/issues/30))  
**Scope:** Subtask #30 only (pure-Compose shimmer modifier/primitives, dark-mode-aware colors, presets for Event Cards, Profile/Discovery Cards, and Match/Notification List Rows, and applying the Event skeleton loader to `EventsScreen` during initial load).

---

## 1. Current State & Codebase Context

1. **Shared UI package convention**
   - Shared UI composables currently live in `app/src/main/java/com/dbuconnect/presentation/components/SharedComponents.kt` (rather than `ui/components/`), so `SkeletonLoader.kt` should live in `app/src/main/java/com/dbuconnect/presentation/components/SkeletonLoader.kt`.
2. **Dark mode & theme architecture**
   - `DBUConnectTheme` (`app/src/main/java/com/dbuconnect/presentation/theme/Theme.kt`) manages both `MaterialTheme.colorScheme` (`LightColorScheme` / `DarkColorScheme`) and `isAppInDarkTheme` (`Color.kt`), supporting both system dark mode and `ThemeManager.userDarkModeOverride`.
   - Skeleton base/highlight colors must read `isAppInDarkTheme` (or `MaterialTheme.colorScheme`) so placeholders adapt smoothly in both Light and Dark mode.
3. **Current loading spinners**
   - `EventsScreen.kt` (`is UiState.Loading`) renders a centered `CircularProgressIndicator(color = PrimaryGreen)` inside a `300.dp` box.
   - `DiscoverScreen.kt`, `MatchesScreen.kt`, and `ChatScreen.kt` also use `CircularProgressIndicator` during loading; this issue requires building all three preset families and applying the Event skeleton loader to `EventsScreen` on initial load.

---

## 2. Phased Implementation Plan

### Phase 1: Core Shimmer Brush, Modifier & Base Primitives
**Goal:** Build the reusable pure-Compose shimmer animation, theme-adaptive palette, `Modifier.shimmerEffect()`, and primitive placeholder shapes.

- **File to add:**
  - `app/src/main/java/com/dbuconnect/presentation/components/SkeletonLoader.kt` (new)
- **Tasks:**
  1. **Theme-aware shimmer color palette (`rememberShimmerColors()`):**
     - **Light mode:** Base `Color(0xFFE5E7EB)` (`BorderDefault` light), highlight `Color(0xFFF3F4F6)` / `Color(0xFFF9FAFB)` for subtle contrast on `BackgroundWhite` cards.
     - **Dark mode (`isAppInDarkTheme`):** Base `Color(0xFF2B3544)` / `DarkCard` (`Color(0xFF374151)`), highlight `Color(0xFF4B5563)` (`DarkBorder`) so shimmer never flashes bright white on `DarkSurface` / `DarkBackground`.
  2. **Pure Compose shimmer animation & modifier:**
     - Create `rememberShimmerBrush(colors: List<Color> = rememberShimmerColors()): Brush` using `rememberInfiniteTransition(label = "shimmer")` + `animateFloat(...)` (`tween(durationMillis = 1100, easing = LinearEasing)`) + `Brush.linearGradient(...)`.
     - Create `fun Modifier.shimmerEffect(shape: Shape = RoundedCornerShape(8.dp)): Modifier` using `composed` + `onGloballyPositioned` (measuring component `IntSize`) + `.clip(shape)` + `.background(brush)` so any Box/composable can become a shimmer placeholder without third-party dependencies.
     - Sharing a single `Brush` parameter across composite presets (`EventCardSkeleton`, `ProfileCardSkeleton`, etc.) keeps all skeleton bones sweeping in sync.
  3. **Base skeleton primitives:**
     - `SkeletonBox(modifier: Modifier, shape: Shape = RoundedCornerShape(8.dp), brush: Brush? = null)`
     - `SkeletonCircle(size: Dp, modifier: Modifier = Modifier, brush: Brush? = null)`
     - `SkeletonTextLine(widthFraction: Float = 1f, height: Dp = 14.dp, brush: Brush? = null)`
- **Phase 1 Exit Criteria:**
  - `SkeletonLoader.kt` compiles cleanly with zero third-party dependencies and adapts colors automatically via `isAppInDarkTheme`.

---

### Phase 2: Screen-Matched Skeleton Presets
**Goal:** Implement ready-to-use skeleton presets accurately mirroring the real layouts of Event Cards, Profile/Discovery Cards, and Match/Notification List Rows.

- **File to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/components/SkeletonLoader.kt`
- **Tasks:**
  1. **Event Card Skeleton (`EventCardSkeleton` & `EventListSkeleton`):**
     - Mirrors `EventCard` in `EventsScreen.kt`:
       - Outer `Surface` with `RoundedCornerShape(24.dp)`, `BackgroundWhite`, `shadowElevation = 4.dp`.
       - Top `180.dp` image rectangle (`SkeletonBox`).
       - `20.dp` padded body: 2 tag pills (`RoundedCornerShape(8.dp)`), title bar (`22.dp` height, `0.78f` width) + optional second line (`0.5f`), three `40.dp` circle + 2-line info rows (Date, Time, Location), `HorizontalDivider`, and bottom row with attendee pill placeholder on left + `110.dp × 44.dp` button placeholder on right.
     - `EventListSkeleton(count: Int = 3)` helper rendering spaced `EventCardSkeleton` items.
  2. **Profile / Discovery Card Skeleton (`ProfileCardSkeleton`):**
     - Mirrors `SwipeableProfileCard` in `DiscoverScreen.kt`:
       - `16.dp` outer padding, `Surface(shape = RoundedCornerShape(16.dp), shadowElevation = 4.dp)` filling the card viewport.
       - Full-card shimmer surface with bottom-aligned overlay blocks for name/age bar, department/year bar, and 3 interest chip pills (`RoundedCornerShape(50)`), plus circular action-button placeholders below.
  3. **Match & Notification List Row Skeletons:**
     - `MatchRowSkeleton` (mirrors `ChatListItem` in `MatchesScreen.kt`): `56.dp` `SkeletonCircle` avatar, `12.dp` gap, column with name bar (`0.45f`) + message preview bar (`0.72f`), and trailing timestamp bar (`42.dp × 12.dp`).
     - `NewMatchAvatarSkeleton` + `MatchListSkeleton(rowCount: Int = 5)` (optional horizontal row of `72.dp` circles + vertical `MatchRowSkeleton` rows).
     - `NotificationRowSkeleton` & `NotificationListSkeleton(count: Int = 6)` (mirrors `NotificationItem` in `NotificationsScreen.kt`): `50.dp` `SkeletonCircle` avatar, `12.dp` gap, title bar (`0.55f`), 2-line message bars (`0.9f` / `0.65f`), and timestamp bar (`56.dp × 10.dp`).
- **Phase 2 Exit Criteria:**
  - All three preset families (`EventCardSkeleton`, `ProfileCardSkeleton`, `MatchRowSkeleton`/`NotificationRowSkeleton` and list helpers) exist in `SkeletonLoader.kt` and match their target screen proportions.

---

### Phase 3: Apply Event Skeleton Loader to `EventsScreen`
**Goal:** Replace the initial-load `CircularProgressIndicator` on `EventsScreen` with the Event skeleton loader while preserving pull-to-refresh and filter behavior.

- **File to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/events/EventsScreen.kt`
- **Tasks:**
  1. In `EventsScreen` (`when (uiState) { is UiState.Loading -> ... }`):
     - Replace the centered `CircularProgressIndicator` box with `items(count = 3, key = { "skeleton_$it" }) { EventCardSkeleton() }` directly inside the `LazyColumn` (keeping the filter chip row visible or showing skeleton cards right underneath with matching `24.dp` spacing).
  2. Verify state transitions:
     - Initial launch (`rawEvents` empty + `UiState.Loading`) displays 3 shimmering `EventCardSkeleton` cards.
     - Pull-to-refresh while events are already loaded continues to show the loaded events + `PullToRefreshBox` indicator (no skeleton flicker on refresh).
     - Error/empty states (`UiState.Error`, `isDepartmentMissing`, empty filter results) remain unaffected.
- **Phase 3 Exit Criteria:**
  - `EventsScreen` displays `EventCardSkeleton` items during initial load with smooth transition to real `EventCard`s.

---

### Phase 4: Compose Previews, Build & Verification
**Goal:** Add light/dark Compose previews for visual inspection, verify compilation/tests, and inspect on device if connected.

- **Files to verify / update:**
  - `app/src/main/java/com/dbuconnect/presentation/components/SkeletonLoader.kt` (`@Preview` in Light and Dark themes)
- **Tasks:**
  1. Add `@Preview(name = "Event Skeleton Light")` and `@Preview(name = "Event Skeleton Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)` (plus previews for Profile Card and Match/Notification rows) wrapped in `DBUConnectTheme`.
  2. Run unit tests & debug APK build:
     - `bash ./gradlew testDebugUnitTest assembleDebug --offline -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`
  3. Install and verify on device (when ADB wireless debugging is connected) in both Light and Dark mode (via in-app Dark Mode setting / system theme) to confirm shimmer speed, contrast, and initial-load transition on `EventsScreen`.
- **Phase 4 Exit Criteria:**
  - All unit tests and `assembleDebug` pass; previews and/or on-device rendering confirm clean Light and Dark mode shimmer appearance.

---

## 3. Recommended Improvements Beyond the Minimal Ticket

1. **Synchronized shimmer brush across multi-bone cards and lists:**
   - Passing a single `rememberShimmerBrush()` down from `EventCardSkeleton` / `EventListSkeleton` ensures all bars and circles shimmer in one cohesive wave instead of out-of-phase animations per box.
2. **Use `SurfaceMuted` / `DarkCard` + `isAppInDarkTheme` consistency:**
   - Reading `isAppInDarkTheme` ensures skeletons respond to the app's in-app `ThemeManager.userDarkModeOverride` toggle, not only `isSystemInDarkTheme()`.
3. **Reuse presets on Discover, Matches, and Notifications in a follow-up:**
   - Once #30 is verified on `EventsScreen`, swapping the remaining `CircularProgressIndicator` spinners in `DiscoverScreen`, `MatchesScreen`, and `NotificationsScreen` to `ProfileCardSkeleton`, `MatchListSkeleton`, and `NotificationListSkeleton` will take only a few lines per screen.
