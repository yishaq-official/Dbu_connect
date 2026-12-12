# Implementation Plan: Standardize Card Styling Across Discover, Matches, and Events (Issue #32)

**Issue:** `ui(shared): standardize card styling across Discover, Matches, and Events` ([#32](https://github.com/yishaq-official/Dbu_connect/issues/32))  
**Scope:** Subtask #32 only (shared `DbuCard` & `DbuCardDefaults` design tokens, migration of Events cards and skeletons, Discover/Matches alignment or handoff, dynamic text overflow safety, and Light/Dark theme consistency).

---

## 1. Current State & Visual Audit

An audit of `Shape.kt`, `EventsScreen.kt`, `EventDetailScreen.kt`, `DiscoverScreen.kt`, `MatchesScreen.kt`, and `SkeletonLoader.kt` shows several inconsistencies:

1. **Corner radii vary across screens**
   - `Shape.kt` (`DBUShapes`) defines `large = RoundedCornerShape(16.dp)` (`// Cards radius 16dp`) and `extraLarge = RoundedCornerShape(24.dp)`.
   - `EventCard` (`EventsScreen.kt`) uses `24.dp`; `EventDetailScreen.kt` uses `16.dp` on the attendee card and `20.dp` on the info card; `SwipeableProfileCard` (`DiscoverScreen.kt`) uses `16.dp`; `FiltersScreen.kt` uses `20.dp`.
   - `SkeletonLoader.kt` hardcodes `24.dp` for `EventCardSkeleton` and `16.dp` for `ProfileCardSkeleton`.
2. **Dark-mode elevation visibility & missing card borders**
   - Cards rely purely on `shadowElevation` (`1.dp`–`4.dp`) with no `BorderStroke`. In Dark mode (`DarkBackground = #111827`, `DarkSurface = #1F2937`), shadows are barely visible, causing cards to blend into the background.
3. **Matches list lacks card structure & text overflow guards**
   - `ChatListItem` (`MatchesScreen.kt`) is an unstyled `Row` without card elevation/radius/border, and `match.userName` lacks `maxLines` / `TextOverflow.Ellipsis`.
4. **Dynamic text clipping risk**
   - `EventInfoRow` (`EventsScreen.kt`) does not specify `maxLines` / `TextOverflow.Ellipsis` on long location names, and cards need `defaultMinSize` rather than fixed container heights.

---

## 2. Phased Implementation Plan

### Phase 1: Shared `DbuCardDefaults` Design Tokens & `DbuCard` Composable
**Goal:** Define a single source of truth for card radius, elevation, borders, padding, minimum height, and Material 3 Light/Dark surfaces, backed by a reusable `DbuCard` composable.

- **Files to add/modify:**
  - `app/src/main/java/com/dbuconnect/presentation/components/DbuCard.kt` (new)
  - `app/src/main/java/com/dbuconnect/presentation/theme/Shape.kt` *(keep `DBUShapes.large` aligned with `DbuCardDefaults.CornerRadius`)*
- **Tasks:**
  1. **Define `object DbuCardDefaults`:**
     - `val CornerRadius = 16.dp` (aligned with `DBUShapes.large`, or `20.dp` if `DBUShapes.large` is updated alongside it — single consistent value across all cards).
     - `val Shape = RoundedCornerShape(CornerRadius)`
     - `val Elevation = 2.dp` (standard card) and `val FeaturedElevation = 4.dp` (hero/swipeable cards) and `val MutedElevation = 1.dp` (past/inactive cards).
     - `val ContentPadding = PaddingValues(16.dp)` and `val FeaturedContentPadding = PaddingValues(20.dp)`.
     - `val MinCardHeight = 72.dp` (applied via `Modifier.defaultMinSize(minHeight = ...)` so cards never clip dynamic text).
     - `@Composable fun border(isMuted: Boolean = false): BorderStroke`: uses `MaterialTheme.colorScheme.outlineVariant` with subtle alpha in Light mode (`0.45f`) and higher definition in Dark mode (`0.75f` when `isAppInDarkTheme`), ensuring crisp edges in both themes.
     - `@Composable fun containerColor(isMuted: Boolean = false): Color`: maps to `MaterialTheme.colorScheme.surface` (or `surfaceVariant` when muted).
  2. **Create `DbuCard` composable (with clean KDoc for Tsion & Yirgalem):**
     - Supports optional `onClick: (() -> Unit)? = null` (renders clickable `Surface` when non-null, non-clickable `Surface` when `null`).
     - Parameters: `modifier: Modifier = Modifier`, `shape: Shape = DbuCardDefaults.Shape`, `containerColor: Color = DbuCardDefaults.containerColor()`, `elevation: Dp = DbuCardDefaults.Elevation`, `border: BorderStroke? = DbuCardDefaults.border()`, `minHeight: Dp = DbuCardDefaults.MinCardHeight`, `contentPadding: PaddingValues = DbuCardDefaults.ContentPadding`, `onClick: (() -> Unit)? = null`, `content: @Composable ColumnScope.() -> Unit`.
     - Applies `Modifier.fillMaxWidth().defaultMinSize(minHeight = minHeight)` instead of any rigid `.height(...)`.
     - Add KDoc examples showing usage for **Events**, **Discover** (Tsion), and **Matches** (Yirgalem).
- **Phase 1 Exit Criteria:**
  - `DbuCard.kt` compiles cleanly with Material 3 Light/Dark tokens and KDoc handoff examples.

---

### Phase 2: Standardize Events, Event Detail & Skeleton Cards
**Goal:** Migrate Events cards, Event Detail cards, and shared Skeleton loaders to `DbuCard` / `DbuCardDefaults` and harden dynamic text overflow.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/events/EventsScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/events/EventDetailScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/components/SkeletonLoader.kt`
- **Tasks:**
  1. **`EventsScreen.kt` (`EventCard` & `PastEventsHeader`):**
     - Replace `Surface(...)` in `EventCard` with `DbuCard(onClick = onClick, contentPadding = PaddingValues(0.dp), elevation = if (isPast) DbuCardDefaults.MutedElevation else DbuCardDefaults.FeaturedElevation, border = DbuCardDefaults.border(isMuted = isPast), ...)` and apply `DbuCardDefaults.FeaturedContentPadding` to the inner body `Column`.
     - Ensure `EventCard` title keeps `maxLines = 2, overflow = TextOverflow.Ellipsis`, and add `maxLines = 2, overflow = TextOverflow.Ellipsis` to `EventInfoRow`'s `value` text so long locations never clip or distort row height.
     - Align `PastEventsHeader` with `DbuCardDefaults.Shape` and `DbuCardDefaults.border(isMuted = true)`.
  2. **`EventDetailScreen.kt`:**
     - Replace the attendee summary `Surface` and schedule/location `Surface` with `DbuCard`, eliminating mismatched `16.dp` vs `20.dp` radii.
  3. **`SkeletonLoader.kt`:**
     - Update `EventCardSkeleton` and `ProfileCardSkeleton` to use `DbuCardDefaults.Shape`, `DbuCardDefaults.FeaturedElevation`, and `DbuCardDefaults.border()` so loading skeletons match live cards 1:1.
- **Phase 2 Exit Criteria:**
  - All Events screens and skeleton loaders share identical corner radius, elevation, border, and padding tokens, with safe wrapping/ellipsis on long titles and locations.

---

### Phase 3: Standardize Discover & Matches Cards (or Team Handoff)
**Goal:** Bring `SwipeableProfileCard` (`DiscoverScreen`) and `ChatListItem` (`MatchesScreen`) onto `DbuCard` / `DbuCardDefaults` tokens cleanly. *(If Tsion/Yirgalem own separate branches, apply directly or share the diff as a clean handoff.)*

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/screens/discover/DiscoverScreen.kt`
  - `app/src/main/java/com/dbuconnect/presentation/screens/matches/MatchesScreen.kt`
- **Tasks:**
  1. **`DiscoverScreen.kt` (`SwipeableProfileCard`):**
     - Use `DbuCardDefaults.Shape`, `DbuCardDefaults.FeaturedElevation`, and `DbuCardDefaults.border()` on the card `Surface` and image clip.
     - Verify `card.name`, `card.department`, and bio overlay use `maxLines` + `TextOverflow.Ellipsis` so long names/departments never clip.
  2. **`MatchesScreen.kt` (`ChatListItem`):**
     - Wrap `ChatListItem` in `DbuCard(onClick = onClick, minHeight = DbuCardDefaults.MinCardHeight, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp))` with `spacedBy(10.dp)` or `padding(horizontal = 16.dp, vertical = 6.dp)`.
     - Add `maxLines = 1, overflow = TextOverflow.Ellipsis` to `match.userName` alongside `match.lastMessage`.
- **Phase 3 Exit Criteria:**
  - Discover, Matches, and Events cards all share the same visual language (corner radius, border, elevation, and safe text truncation).

---

### Phase 4: Light/Dark Previews, Build & Device Verification
**Goal:** Verify Light and Dark theme visual consistency via Compose previews, tests, and on-device inspection.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/presentation/components/DbuCard.kt` (`@Preview`s for Light & Dark modes, standard/featured/muted/long-text cases)
- **Tasks:**
  1. Add Light and Dark `@Preview`s in `DbuCard.kt` wrapped in `DBUConnectTheme`.
  2. Run unit tests & build:
     - `bash ./gradlew testDebugUnitTest assembleDebug --offline -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`
  3. Install on connected phone (`SM_A065F`) and verify Events, Event Detail, Discover, and Matches in both **Light** and **Dark** themes (via Settings → Dark Mode).
- **Phase 4 Exit Criteria:**
  - All unit tests pass, `assembleDebug` succeeds, and cards look crisp and consistent in both Light and Dark themes without text clipping.

---

## 3. Recommended Improvements Beyond the Minimal Ticket

1. **Theme-aware `1.dp` border in `DbuCardDefaults`:**
   - Shadows alone flatten out in Dark mode; a subtle `outlineVariant` border makes card boundaries immediately legible on `DarkBackground` without adding heaviness in Light mode.
2. **Align `SkeletonLoader.kt` with `DbuCardDefaults`:**
   - Keeping `EventCardSkeleton` and `ProfileCardSkeleton` bound to `DbuCardDefaults.Shape` and `border()` ensures zero visual jump when skeletons transition to real cards.
3. **Zero-padding (`PaddingValues(0.dp)`) support on `DbuCard` for edge-to-edge media headers:**
   - Cards like `EventCard` and `SwipeableProfileCard` have full-bleed top images; letting `DbuCard` take `contentPadding = PaddingValues(0.dp)` cleanly supports both media-first cards and text-only cards (`MatchRow`, `EventDetail` info cards).
