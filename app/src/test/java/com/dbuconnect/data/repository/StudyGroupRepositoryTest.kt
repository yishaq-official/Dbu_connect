package com.dbuconnect.data.repository

import com.dbuconnect.data.api.DBUApiService
import com.dbuconnect.data.api.MockApiService
import com.dbuconnect.data.api.PasswordResetInfo
import com.dbuconnect.data.db.StudyGroupDao
import com.dbuconnect.data.models.BlockedUser
import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.FilterSettings
import com.dbuconnect.data.models.FriendRequest
import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.Message
import com.dbuconnect.data.models.Notification
import com.dbuconnect.data.models.PrivacySettings
import com.dbuconnect.data.models.ProfileCard
import com.dbuconnect.data.models.RsvpStatus
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.models.StudyGroupInvite
import com.dbuconnect.data.models.StudyGroupInviteCandidate
import com.dbuconnect.data.models.StudyGroupMember
import com.dbuconnect.data.models.StudyGroupMessage
import com.dbuconnect.data.models.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class StudyGroupRepositoryTest {

    private class FakeStudyGroupDao(initial: List<StudyGroup> = emptyList()) : StudyGroupDao {
        private val store = MutableStateFlow(initial.associateBy { it.id })

        override fun observeStudyGroups(): Flow<List<StudyGroup>> =
            store.map { map ->
                map.values.sortedWith(compareByDescending<StudyGroup> { it.isJoined }.thenBy { it.title })
            }

        override fun observeStudyGroup(id: String): Flow<StudyGroup?> =
            store.map { it[id] }

        override suspend fun getStudyGroup(id: String): StudyGroup? = store.value[id]

        override suspend fun insertStudyGroups(groups: List<StudyGroup>) {
            store.value = store.value.toMutableMap().apply {
                groups.forEach { put(it.id, it) }
            }
        }

        override suspend fun updateStudyGroup(group: StudyGroup) {
            store.value = store.value.toMutableMap().apply {
                put(group.id, group)
            }
        }

        override suspend fun deleteStudyGroup(id: String) {
            store.value = store.value.toMutableMap().apply {
                remove(id)
            }
        }

        override suspend fun deleteAll() {
            store.value = emptyMap()
        }
    }

    private class FakeStudyGroupApi(
        private val onGet: suspend () -> Result<List<StudyGroup>> = { Result.success(emptyList()) },
        private val onCreate: suspend (StudyGroup) -> Result<StudyGroup> = { Result.success(it.copy(id = "sg_new")) },
        private val onJoin: suspend (String) -> Result<StudyGroup> = { Result.failure(UnsupportedOperationException()) },
        private val onLeave: suspend (String) -> Result<StudyGroup> = { Result.failure(UnsupportedOperationException()) }
    ) : DBUApiService {
        var joinCalls = 0
        var leaveCalls = 0

        override suspend fun getStudyGroups(): Result<List<StudyGroup>> = onGet()
        override suspend fun createStudyGroup(group: StudyGroup): Result<StudyGroup> = onCreate(group)
        override suspend fun joinStudyGroup(groupId: String): Result<StudyGroup> {
            joinCalls += 1
            return onJoin(groupId)
        }
        override suspend fun leaveStudyGroup(groupId: String): Result<StudyGroup> {
            leaveCalls += 1
            return onLeave(groupId)
        }
        override suspend fun getStudyGroupMembers(groupId: String): Result<List<StudyGroupMember>> = error("Unused")
        override suspend fun updateStudyGroup(group: StudyGroup): Result<StudyGroup> = error("Unused")
        override suspend fun removeStudyGroupMember(groupId: String, userId: String): Result<Unit> = error("Unused")
        override suspend fun transferStudyGroupOwnership(groupId: String, newOwnerId: String): Result<StudyGroup> = error("Unused")
        override suspend fun deleteStudyGroup(groupId: String): Result<Unit> = error("Unused")
        override suspend fun sendFriendRequest(userId: String, note: String): Result<FriendRequest> = error("Unused")
        override suspend fun cancelFriendRequest(userId: String): Result<Unit> = error("Unused")
        override suspend fun respondFriendRequest(requestId: String, accept: Boolean): Result<Match?> = error("Unused")
        override suspend fun getFriendRequests(): Result<List<FriendRequest>> = error("Unused")
        override suspend fun uploadProfilePhoto(userId: String, bytes: ByteArray, mimeType: String, extension: String): Result<String> = error("Unused")
        override suspend fun uploadEventPoster(userId: String, bytes: ByteArray, mimeType: String, extension: String): Result<String> = error("Unused")
        override suspend fun getBlockedUsers(): Result<List<BlockedUser>> = error("Unused")
        override suspend fun unblockUser(userId: String): Result<Unit> = error("Unused")
        override suspend fun submitSupportFeedback(category: String, message: String): Result<Unit> = error("Unused")
        override suspend fun isUsernameAvailable(username: String): Result<Boolean> = error("Unused")
        override suspend fun searchStudentsForInvite(groupId: String, query: String): Result<List<StudyGroupInviteCandidate>> = error("Unused")
        override suspend fun sendStudyGroupInvite(groupId: String, targetUserId: String): Result<StudyGroupInvite> = error("Unused")
        override suspend fun getMyStudyGroupInvites(): Result<List<StudyGroupInvite>> = error("Unused")
        override suspend fun respondStudyGroupInvite(inviteId: String, accept: Boolean): Result<StudyGroupInvite> = error("Unused")
        override suspend fun getStudyGroupMessages(groupId: String): Result<List<StudyGroupMessage>> = error("Unused")
        override suspend fun sendStudyGroupMessage(groupId: String, text: String, replyToId: String?, mentionedUsernames: List<String>): Result<StudyGroupMessage> = error("Unused")
        override suspend fun pinStudyGroupMessage(groupId: String, messageId: String, pinned: Boolean): Result<StudyGroupMessage> = error("Unused")

        override suspend fun login(email: String, password: String): Result<User> = error("Unused")
        override suspend fun signUp(name: String, email: String, phone: String, password: String): Result<User> = error("Unused")
        override suspend fun requestPasswordReset(email: String): Result<PasswordResetInfo> = error("Unused")
        override suspend fun resetUserPassword(email: String, newPassword: String): Result<Boolean> = error("Unused")
        override suspend fun getDiscoverCards(filters: FilterSettings): Result<List<ProfileCard>> = error("Unused")
        override suspend fun likeProfile(userId: String): Result<Match?> = error("Unused")
        override suspend fun passProfile(userId: String): Result<Unit> = error("Unused")
        override suspend fun getMatches(): Result<List<Match>> = error("Unused")
        override suspend fun getMessages(chatId: String): Result<List<Message>> = error("Unused")
        override suspend fun sendMessage(chatId: String, text: String): Result<Message> = error("Unused")
        override suspend fun deleteMessage(messageId: String, deleteForBoth: Boolean): Result<Unit> = error("Unused")
        override suspend fun editMessage(messageId: String, newText: String): Result<Unit> = error("Unused")
        override suspend fun getEvents(): Result<List<Event>> = error("Unused")
        override suspend fun createEvent(event: Event): Result<Event> = error("Unused")
        override suspend fun rsvpEvent(eventId: String, status: RsvpStatus): Result<Event> = error("Unused")
        override suspend fun updateProfile(user: User): Result<User> = error("Unused")
        override suspend fun updatePrivacy(settings: PrivacySettings): Result<Unit> = error("Unused")
        override suspend fun reportUser(userId: String, reason: String, details: String): Result<Unit> = error("Unused")
        override suspend fun blockUser(userId: String): Result<Unit> = error("Unused")
        override suspend fun markMessagesAsRead(chatId: String, currentUserId: String): Result<Unit> = error("Unused")
        override suspend fun getNotifications(): Result<List<Notification>> = error("Unused")
        override suspend fun markNotificationAsReadRemote(id: String): Result<Unit> = error("Unused")
        override suspend fun markAllNotificationsAsReadRemote(userId: String): Result<Unit> = error("Unused")
    }

    private fun group(
        id: String,
        title: String = "Study Group $id",
        courseCode: String = "CS204",
        department: String = "Computer Science",
        description: String = "Algorithms review",
        memberCount: Int = 3,
        maxMembers: Int = 8,
        isJoined: Boolean = false
    ) = StudyGroup(
        id = id,
        title = title,
        courseCode = courseCode,
        department = department,
        description = description,
        meetingTime = "Mon & Wed • 4:00 PM",
        location = "Main Library",
        creatorId = "user_1",
        memberCount = memberCount,
        maxMembers = maxMembers,
        isJoined = isJoined
    )

    @Test
    fun `filterStudyGroups filters by department courseQuery and joinedOnly`() {
        val g1 = group("1", title = "Algorithms Prep", courseCode = "CS204", department = "Computer Science", isJoined = true)
        val g2 = group("2", title = "Design Patterns", courseCode = "SE302", department = "Software Engineering", isJoined = false)
        val g3 = group("3", title = "Database Tuning", courseCode = "CS301", department = "Computer Science", description = "PostgreSQL lab", isJoined = false)

        val csOnly = filterStudyGroups(listOf(g1, g2, g3), department = "computer science")
        assertEquals(listOf("1", "3"), csOnly.map { it.id })

        val courseMatch = filterStudyGroups(listOf(g1, g2, g3), courseQuery = "se302")
        assertEquals(listOf("2"), courseMatch.map { it.id })

        val descriptionMatch = filterStudyGroups(listOf(g1, g2, g3), courseQuery = "postgresql")
        assertEquals(listOf("3"), descriptionMatch.map { it.id })

        val joinedOnly = filterStudyGroups(listOf(g1, g2, g3), joinedOnly = true)
        assertEquals(listOf("1"), joinedOnly.map { it.id })
    }

    @Test
    fun `refreshStudyGroupsWithDao updates cache on success and keeps cached data on failure`() = runBlocking {
        val cached = group("cached_1")
        val dao = FakeStudyGroupDao(listOf(cached))

        val failingApi = FakeStudyGroupApi(onGet = { Result.failure(IOException("Offline")) })
        val failResult = refreshStudyGroupsWithDao(dao, failingApi)
        assertTrue(failResult.isFailure)
        assertEquals(listOf("cached_1"), dao.observeStudyGroups().first().map { it.id })

        val remote = group("remote_1", title = "Remote Group")
        val successApi = FakeStudyGroupApi(onGet = { Result.success(listOf(remote)) })
        val successResult = refreshStudyGroupsWithDao(dao, successApi)
        assertTrue(successResult.isSuccess)
        assertEquals(listOf("remote_1"), dao.observeStudyGroups().first().map { it.id })
    }

    @Test
    fun `performStudyGroupMembershipUpdate writes optimistic join then reconciles`() = runBlocking {
        val initial = group("sg_1", memberCount = 4, maxMembers = 8, isJoined = false)
        val dao = FakeStudyGroupDao(listOf(initial))
        var midFlight: StudyGroup? = null

        val api = FakeStudyGroupApi(
            onJoin = { id ->
                midFlight = dao.getStudyGroup(id)
                Result.success(initial.copy(isJoined = true, memberCount = 6))
            }
        )

        val result = performStudyGroupMembershipUpdate("sg_1", join = true, studyGroupDao = dao, api = api)

        assertTrue(result.isSuccess)
        assertEquals(true, midFlight?.isJoined)
        assertEquals(5, midFlight?.memberCount)

        val saved = dao.getStudyGroup("sg_1")
        assertEquals(true, saved?.isJoined)
        assertEquals(6, saved?.memberCount)
    }

    @Test
    fun `performStudyGroupMembershipUpdate rolls back on failure and blocks joining full groups`() = runBlocking {
        val openGroup = group("sg_open", memberCount = 3, maxMembers = 5, isJoined = false)
        val fullGroup = group("sg_full", memberCount = 5, maxMembers = 5, isJoined = false)
        val dao = FakeStudyGroupDao(listOf(openGroup, fullGroup))
        var midFlightOpen: StudyGroup? = null

        val api = FakeStudyGroupApi(
            onJoin = { id ->
                midFlightOpen = dao.getStudyGroup(id)
                Result.failure(IOException("Offline"))
            }
        )

        val offlineJoin = performStudyGroupMembershipUpdate("sg_open", join = true, studyGroupDao = dao, api = api)
        assertTrue(offlineJoin.isFailure)
        assertEquals(true, midFlightOpen?.isJoined)
        assertEquals(4, midFlightOpen?.memberCount)
        assertEquals(false, dao.getStudyGroup("sg_open")?.isJoined)
        assertEquals(3, dao.getStudyGroup("sg_open")?.memberCount)

        val fullJoin = performStudyGroupMembershipUpdate("sg_full", join = true, studyGroupDao = dao, api = api)
        assertTrue(fullJoin.isFailure)
        assertEquals(1, api.joinCalls)
        assertEquals(false, dao.getStudyGroup("sg_full")?.isJoined)
        assertEquals(5, dao.getStudyGroup("sg_full")?.memberCount)
    }

    @Test
    fun `performStudyGroupMembershipUpdate leaves and clamps memberCount safely`() = runBlocking {
        val joinedZero = group("sg_zero", memberCount = 0, maxMembers = 8, isJoined = true)
        val dao = FakeStudyGroupDao(listOf(joinedZero))
        val api = FakeStudyGroupApi(
            onLeave = { Result.success(joinedZero.copy(isJoined = false, memberCount = 0)) }
        )

        val result = performStudyGroupMembershipUpdate("sg_zero", join = false, studyGroupDao = dao, api = api)
        assertTrue(result.isSuccess)
        assertEquals(false, dao.getStudyGroup("sg_zero")?.isJoined)
        assertEquals(0, dao.getStudyGroup("sg_zero")?.memberCount)
    }

    @Test
    fun `createStudyGroupWithDao validates required fields and persists created group`() = runBlocking {
        val dao = FakeStudyGroupDao()
        val api = FakeStudyGroupApi(
            onCreate = { draft -> Result.success(draft.copy(id = "sg_created")) }
        )

        val invalid = createStudyGroupWithDao(group("", title = "   "), dao, api)
        assertTrue(invalid.isFailure)
        assertTrue(dao.observeStudyGroups().first().isEmpty())

        val valid = createStudyGroupWithDao(group("", title = "Operating Systems Prep", courseCode = "CS305"), dao, api)
        assertTrue(valid.isSuccess)
        assertEquals("sg_created", valid.getOrThrow().id)
        assertEquals(listOf("sg_created"), dao.observeStudyGroups().first().map { it.id })
    }

    @Test
    fun `MockApiService study groups support create join capacity check and leave`() = runBlocking {
        val service = MockApiService()
        val initial = service.getStudyGroups().getOrThrow()
        assertTrue(initial.size >= 6)

        val fullGroup = initial.first { it.memberCount >= it.maxMembers && !it.isJoined }
        val joinFull = service.joinStudyGroup(fullGroup.id)
        assertTrue(joinFull.isFailure)

        val openGroup = initial.first { !it.isJoined && it.memberCount < it.maxMembers }
        val joined = service.joinStudyGroup(openGroup.id).getOrThrow()
        assertTrue(joined.isJoined)
        assertEquals(openGroup.memberCount + 1, joined.memberCount)

        val left = service.leaveStudyGroup(openGroup.id).getOrThrow()
        assertFalse(left.isJoined)
        assertEquals(openGroup.memberCount, left.memberCount)

        val created = service.createStudyGroup(group("", title = "Linear Algebra Group", courseCode = "math201")).getOrThrow()
        assertTrue(created.id.startsWith("sg_"))
        assertEquals("MATH201", created.courseCode)
        assertTrue(created.isJoined)
    }
}
