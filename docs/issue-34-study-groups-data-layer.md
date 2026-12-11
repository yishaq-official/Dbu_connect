# Implementation Plan: Study Groups Data Layer (Issue #34)

**Issue:** `feat(study-groups): data layer — Room entities, Supabase repository, and Mock data` ([#34](https://github.com/yishaq-official/Dbu_connect/issues/34), parent [#33](https://github.com/yishaq-official/Dbu_connect/issues/33))  
**Scope:** Subtask #34 only (`StudyGroup` model, Room entity/DAO + `MIGRATION_5_6`, Supabase SQL migration + DTOs/Retrofit endpoints, realistic DBU offline Mock data, `StudyGroupRepository`, Hilt wiring, and unit tests).

---

## 1. Current State & Architecture Alignment

1. **Model & Room pattern (`Models.kt`, `Daos.kt`, `DBUDatabase.kt`)**
   - All core models (`User`, `ProfileCard`, `Match`, `Message`, `Event`, `Notification`) live in `app/src/main/java/com/dbuconnect/data/models/Models.kt` and act directly as Room `@Entity` data classes.
   - `DBUDatabase` (`app/src/main/java/com/dbuconnect/data/db/DBUDatabase.kt`) is currently at `version = 5` using explicit `Migration` objects (`MIGRATION_1_2` through `MIGRATION_4_5`) instead of `fallbackToDestructiveMigration()` (Issue #23). Adding `study_groups` requires bumping to `version = 6` with `MIGRATION_5_6` and registering it in `AppModule.kt`.
2. **API & Supabase pattern (`DBUApiService.kt`, `SupabaseRestApi.kt`, `SupabaseDtos.kt`, `SupabaseApiService.kt`, `MockApiService.kt`)**
   - `AppModule.provideApiService()` switches cleanly between `SupabaseApiService` (when `SupabaseConfig.isConfigured`) and `MockApiService` (offline/demo mode), both implementing `DBUApiService`.
   - `supabase/migrations/001_initial_backend.sql` and `002_notifications.sql` follow a consistent pattern: core table + join table + RLS policies + `security definer` RPCs returning computed user-relative flags (like `is_joined` / `member_count`).
3. **Department names consistency**
   - `ProfileSetupScreen.kt` defines official DBU departments (`"Computer Science"`, `"Software Engineering"`, `"Civil Engineering"`, `"Electrical and Computer Engineering"`, `"Information Technology"`, `"Medicine (MBBS)"`, etc.). Mock study groups should use these exact department names so department filtering works seamlessly.

---

## 2. Phased Implementation Plan

### Phase 1: `StudyGroup` Domain/Room Entity, `StudyGroupDao` & Room Migration (`v5 → v6`)
**Goal:** Define the `StudyGroup` model/entity, DAO queries for local observation and filtering, and non-destructive Room schema migration.

- **Files to modify:**
  - `app/src/main/java/com/dbuconnect/data/models/Models.kt`
  - `app/src/main/java/com/dbuconnect/data/db/Daos.kt`
  - `app/src/main/java/com/dbuconnect/data/db/DBUDatabase.kt`
  - `app/src/main/java/com/dbuconnect/di/AppModule.kt`
- **Tasks:**
  1. **Add `@Entity(tableName = "study_groups") data class StudyGroup` to `Models.kt`:**
     - Fields:
       - `@PrimaryKey val id: String`
       - `val title: String`
       - `val courseCode: String`
       - `val department: String`
       - `val description: String = ""`
       - `val meetingTime: String` *(flexible campus schedule format such as `"Mon & Wed • 4:00 PM"`)*
       - `val location: String`
       - `val creatorId: String = ""`
       - `val memberCount: Int = 1`
       - `val maxMembers: Int = 8`
       - `val isJoined: Boolean = false`
  2. **Add `StudyGroupDao` to `Daos.kt`:**
     - `observeStudyGroups(): Flow<List<StudyGroup>>` (`ORDER BY isJoined DESC, title ASC`)
     - `observeStudyGroup(id: String): Flow<StudyGroup?>`
     - `getStudyGroup(id: String): StudyGroup?`
     - `insertStudyGroups(groups: List<StudyGroup>)` (`OnConflictStrategy.REPLACE`)
     - `updateStudyGroup(group: StudyGroup)`
     - `deleteAll()`
  3. **Update `DBUDatabase.kt` & `AppModule.kt`:**
     - Add `StudyGroup::class` to `@Database(entities = [...], version = 6)`.
     - Add `abstract fun studyGroupDao(): StudyGroupDao`.
     - Implement `MIGRATION_5_6` executing `CREATE TABLE IF NOT EXISTS study_groups (...)` with exact Room column types and defaults.
     - Register `DBUDatabase.MIGRATION_5_6` in `AppModule.provideDatabase()` and add `@Provides fun provideStudyGroupDao(db: DBUDatabase): StudyGroupDao = db.studyGroupDao()`.
- **Phase 1 Exit Criteria:**
  - Room schema compiles cleanly at `version = 6` with explicit `MIGRATION_5_6` and `StudyGroupDao` provided via Hilt.

---

### Phase 2: Supabase Backend Schema, DTOs, Retrofit API & Realistic Mock Data
**Goal:** Add full backend schema/RPCs, API contracts, Supabase integration, and rich DBU offline mock data.

- **Files to add/modify:**
  - `supabase/migrations/003_study_groups.sql` (new)
  - `app/src/main/java/com/dbuconnect/data/api/DBUApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseDtos.kt`
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseRestApi.kt`
  - `app/src/main/java/com/dbuconnect/data/api/SupabaseApiService.kt`
  - `app/src/main/java/com/dbuconnect/data/api/MockApiService.kt`
- **Tasks:**
  1. **Author `supabase/migrations/003_study_groups.sql`:**
     - Tables: `public.study_groups` and `public.study_group_members(group_id, user_id, joined_at)`.
     - RLS enabled on both tables for `authenticated` users.
     - RPC functions (`security definer`, granted to `authenticated`):
       - `get_study_groups_for_current_user()` (computes `member_count` and `is_joined` for `auth.uid()`).
       - `create_study_group(group_title, group_course_code, group_department, group_description, group_meeting_time, group_location, group_max_members)` (inserts group + creator membership atomically).
       - `join_study_group(target_group_id uuid)` (validates group exists & `member_count < max_members`, inserts membership, returns updated row).
       - `leave_study_group(target_group_id uuid)` (removes membership for `auth.uid()`, updates count, returns updated row).
  2. **Extend `DBUApiService`:**
     - `suspend fun getStudyGroups(): Result<List<StudyGroup>>`
     - `suspend fun createStudyGroup(group: StudyGroup): Result<StudyGroup>`
     - `suspend fun joinStudyGroup(groupId: String): Result<StudyGroup>`
     - `suspend fun leaveStudyGroup(groupId: String): Result<StudyGroup>`
  3. **Implement DTOs & `SupabaseRestApi` / `SupabaseApiService`:**
     - `StudyGroupDto` (`toStudyGroup()`), `CreateStudyGroupRequest`, `StudyGroupActionRequest`.
     - Wire RPC endpoints in `SupabaseRestApi` and implement methods in `SupabaseApiService` (including fallback to `@Singleton MockApiService` if remote list is empty/unseeded or for mock IDs, matching the pattern used by `getEvents()` / `rsvpEvent()`).
  4. **Populate realistic DBU sample study groups in `MockApiService.kt`:**
     - Add 6–7 realistic groups across DBU departments (`Computer Science`, `Software Engineering`, `Electrical and Computer Engineering`, `Civil Engineering`, `Medicine (MBBS)`, `Information Technology`), realistic course codes (`CS204`, `SE302`, `ECE210`, `CE305`, `MBBS201`, `IT204`), campus locations (`Main Library Room 204`, `Engineering Block B-12`, `Asrat Woldeyes Reading Hall`, etc.), varied `isJoined` states, and one full group (`memberCount == maxMembers`) to test capacity guards.
     - Implement in-memory `getStudyGroups()`, `createStudyGroup()`, `joinStudyGroup()` (fails gracefully with `"Study group is full"` when `memberCount >= maxMembers`), and `leaveStudyGroup()`.
- **Phase 2 Exit Criteria:**
  - Both `SupabaseApiService` and `MockApiService` satisfy `DBUApiService` study-group operations with consistent domain models.

---

### Phase 3: `StudyGroupRepository`, Filtering Logic & Logout Cleanup
**Goal:** Build `StudyGroupRepository` with offline Room caching, department/course filtering, optimistic join/leave with rollback, and clean Hilt injection.

- **Files to add/modify:**
  - `app/src/main/java/com/dbuconnect/data/repository/StudyGroupRepository.kt` (new)
  - `app/src/main/java/com/dbuconnect/data/repository/AppRepository.kt` *(clear `studyGroupDao.deleteAll()` on `logout()`)*
- **Tasks:**
  1. **Create `@Singleton class StudyGroupRepository @Inject constructor(...)`:**
     - Injects `api: DBUApiService`, `dataStore: AppDataStore`, `studyGroupDao: StudyGroupDao`.
     - `observeStudyGroups(department: String? = null, courseQuery: String = "", joinedOnly: Boolean = false): Flow<List<StudyGroup>>`:
       - Observes Room `studyGroupDao.observeStudyGroups()` and filters cleanly in-memory using a pure helper `filterStudyGroups(groups, department, courseQuery, joinedOnly)` (matching `department` case-insensitively and matching `courseQuery` against `courseCode`, `title`, and `description`).
     - `observeStudyGroup(id: String): Flow<StudyGroup?> = studyGroupDao.observeStudyGroup(id)`
     - `refreshStudyGroups(): Result<List<StudyGroup>>`: fetches from `api.getStudyGroups()` and replaces Room cache on success (preserving cached Room data on offline failure).
     - `createStudyGroup(title, courseCode, department, description, meetingTime, location, maxMembers): Result<StudyGroup>`:
       - Validates inputs/bounds, attaches `creatorId = dataStore.userId.first().orEmpty()`, calls `api.createStudyGroup(...)`, and inserts created group into `studyGroupDao`.
     - `joinStudyGroup(groupId: String)` and `leaveStudyGroup(groupId: String)`:
       - Optimistically updates `isJoined` & `memberCount` in `studyGroupDao` (checking `memberCount < maxMembers` before optimistic join), reconciles with `api` response on success, and rolls back to Room `snapshot` on API failure or cancellation (matching `performOptimisticRsvp` in `AppRepository`).
  2. **Clear `study_groups` table on `AppRepository.logout()`:**
     - Inject `StudyGroupDao` into `AppRepository` and call `studyGroupDao.deleteAll()` inside `logout()` so user-specific `isJoined` state does not leak across accounts.
- **Phase 3 Exit Criteria:**
  - `StudyGroupRepository` is Hilt-injectable anywhere in ViewModels (ready for the Study Groups UI & Create Study Group subtasks) and preserves offline Room data cleanly.

---

### Phase 4: Unit Tests & Build Verification
**Goal:** Verify Room migration SQL/schema consistency, repository filtering, optimistic join/leave + rollback, capacity limits, and offline Mock layer behavior.

- **Files to add:**
  - `app/src/test/java/com/dbuconnect/data/repository/StudyGroupRepositoryTest.kt` (new)
- **Tasks:**
  1. Write unit tests covering:
     - `filterStudyGroups`: department match, course-code/title/description search, `joinedOnly` filter, and combined filters.
     - `StudyGroupRepository` (via fake `StudyGroupDao` + fake `DBUApiService`, or `performStudyGroupMembershipUpdate` helper matching `AppRepositoryRsvpTest`):
       - `refreshStudyGroups()` caches fetched groups into DAO and leaves cached data intact on offline failure.
       - `joinStudyGroup()` increments `memberCount` and sets `isJoined = true` optimistically, reconciles with server, and rejects/rolls back when full or offline.
       - `leaveStudyGroup()` decrements `memberCount` cleanly (clamped `>= 0`) and rolls back on failure.
       - `createStudyGroup()` validates/persists new group into DAO.
     - `MockApiService` study group tests: realistic initial groups present, `createStudyGroup`, `joinStudyGroup` capacity enforcement, and `leaveStudyGroup`.
  2. Run `testDebugUnitTest` and `assembleDebug`:
     - `bash ./gradlew testDebugUnitTest assembleDebug --offline -Dorg.gradle.java.home=/home/eaglex/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2`
- **Phase 4 Exit Criteria:**
  - All unit tests and `assembleDebug` pass with zero errors.

---

## 3. Recommended Improvements Beyond the Minimal Ticket

1. **Optimistic join/leave with capacity guard & snapshot rollback:**
   - Reusing the Room snapshot/rollback pattern from `AppRepository.rsvpEvent` makes joining/leaving feel instant while protecting against offline failures or full groups.
2. **Clear `studyGroupDao` on logout:**
   - Since `isJoined` is user-specific, wiping `study_groups` in `AppRepository.logout()` prevents one student's joined badges from appearing if another student logs in on the same phone.
3. **Keep `meetingTime` as a `String` (e.g., `"Mon & Wed • 4:00 PM"`):**
   - Unlike one-off `Event`s, student study groups typically meet weekly or on recurring campus slots; storing `meetingTime: String` keeps both the Supabase schema and the upcoming Create Study Group form intuitive without rigid epoch-only constraints.
4. **Apply `supabase/migrations/003_study_groups.sql` in Supabase SQL Editor before testing online:**
   - Include clean idempotent DDL (`create table if not exists`, `drop policy if exists`, `create or replace function`) so running the migration against your live Supabase project (`hyxknslobfjabpwkcztk`) is one-click safe.
