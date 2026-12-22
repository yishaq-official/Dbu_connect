package com.dbuconnect.data.repository

import com.dbuconnect.data.api.DBUApiService
import com.dbuconnect.data.api.MockApiService
import com.dbuconnect.data.api.PasswordResetInfo
import com.dbuconnect.data.db.FriendRequestDao
import com.dbuconnect.data.db.MatchDao
import com.dbuconnect.data.db.ProfileCardDao
import com.dbuconnect.data.models.BlockedUser
import com.dbuconnect.data.models.ConnectionStatus
import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.FilterSettings
import com.dbuconnect.data.models.FriendRequest
import com.dbuconnect.data.models.FriendRequestStatus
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class FriendRequestRepositoryTest {

    private class FakeProfileCardDao(initial: List<ProfileCard> = emptyList()) : ProfileCardDao {
        private val store = MutableStateFlow(initial.associateBy { it.id })

        override fun observeCards(): Flow<List<ProfileCard>> =
            store.map { it.values.filterNot(ProfileCard::isHidden) }

        override suspend fun getCards(): List<ProfileCard> =
            store.value.values.filterNot(ProfileCard::isHidden)

        override suspend fun getCardByUserId(userId: String): ProfileCard? =
            store.value.values.find { it.userId == userId }

        override suspend fun getHiddenUserIds(): List<String> =
            store.value.values.filter(ProfileCard::isHidden).map(ProfileCard::userId)

        override suspend fun insertCards(cards: List<ProfileCard>) {
            store.value = store.value.toMutableMap().apply {
                cards.forEach { put(it.id, it) }
            }
        }

        override suspend fun updateCard(card: ProfileCard) {
            store.value = store.value.toMutableMap().apply { put(card.id, card) }
        }

        override suspend fun deleteCard(id: String) {
            store.value = store.value.toMutableMap().apply { remove(id) }
        }

        override suspend fun deleteAll() {
            store.value = emptyMap()
        }
    }

    private class FakeFriendRequestDao(initial: List<FriendRequest> = emptyList()) : FriendRequestDao {
        private val store = MutableStateFlow(initial.associateBy { it.id })

        override fun observeFriendRequests(): Flow<List<FriendRequest>> =
            store.map { it.values.sortedByDescending(FriendRequest::createdAt) }

        override fun observeIncomingPendingCount(): Flow<Int> =
            store.map { map ->
                map.values.count { it.isIncoming && it.status == FriendRequestStatus.PENDING }
            }

        override suspend fun getFriendRequest(id: String): FriendRequest? = store.value[id]

        override suspend fun getPendingForUser(otherUserId: String): FriendRequest? =
            store.value.values.find {
                it.otherUserId == otherUserId && it.status == FriendRequestStatus.PENDING
            }

        override suspend fun insertFriendRequest(request: FriendRequest) {
            store.value = store.value.toMutableMap().apply { put(request.id, request) }
        }

        override suspend fun insertFriendRequests(requests: List<FriendRequest>) {
            store.value = store.value.toMutableMap().apply {
                requests.forEach { put(it.id, it) }
            }
        }

        override suspend fun updateFriendRequest(request: FriendRequest) {
            store.value = store.value.toMutableMap().apply { put(request.id, request) }
        }

        override suspend fun deleteFriendRequest(id: String) {
            store.value = store.value.toMutableMap().apply { remove(id) }
        }

        override suspend fun deleteAll() {
            store.value = emptyMap()
        }
    }

    private class FakeMatchDao(initial: List<Match> = emptyList()) : MatchDao {
        private val store = MutableStateFlow(initial.associateBy { it.id })

        override fun observeMatches(): Flow<List<Match>> =
            store.map { it.values.sortedByDescending(Match::createdAt) }

        override fun observeMatch(matchId: String): Flow<Match?> = store.map { it[matchId] }

        override fun observeNewMatches(): Flow<List<Match>> =
            store.map { it.values.filter(Match::isNew) }

        override fun observeChats(): Flow<List<Match>> =
            store.map { it.values.filter { m -> m.lastMessage != null } }

        override suspend fun insertMatch(match: Match) {
            store.value = store.value.toMutableMap().apply { put(match.id, match) }
        }

        override suspend fun insertMatches(matches: List<Match>) {
            store.value = store.value.toMutableMap().apply {
                matches.forEach { put(it.id, it) }
            }
        }

        override suspend fun updateMatch(match: Match) {
            store.value = store.value.toMutableMap().apply { put(match.id, match) }
        }

        override suspend fun updateLastMessage(matchId: String, text: String, timestamp: Long) = Unit
        override suspend fun clearUnreadCount(matchId: String) = Unit
        override suspend fun deleteAll() {
            store.value = emptyMap()
        }
    }

    private class FakeFriendApi(
        private val onSend: suspend (String, String) -> Result<FriendRequest> = { _, _ -> Result.failure(IOException("Offline")) },
        private val onCancel: suspend (String) -> Result<Unit> = { Result.success(Unit) },
        private val onRespond: suspend (String, Boolean) -> Result<Match?> = { _, _ -> Result.success(null) }
    ) : DBUApiService {
        override suspend fun sendFriendRequest(userId: String, note: String): Result<FriendRequest> = onSend(userId, note)
        override suspend fun cancelFriendRequest(userId: String): Result<Unit> = onCancel(userId)
        override suspend fun respondFriendRequest(requestId: String, accept: Boolean): Result<Match?> = onRespond(requestId, accept)
        override suspend fun getFriendRequests(): Result<List<FriendRequest>> = Result.success(emptyList())
        override suspend fun getMatches(): Result<List<Match>> = Result.success(emptyList())

        override suspend fun login(email: String, password: String): Result<User> = error("Unused")
        override suspend fun signUp(name: String, email: String, phone: String, password: String): Result<User> = error("Unused")
        override suspend fun requestPasswordReset(email: String): Result<PasswordResetInfo> = error("Unused")
        override suspend fun resetUserPassword(email: String, newPassword: String): Result<Boolean> = error("Unused")
        override suspend fun getDiscoverCards(filters: FilterSettings): Result<List<ProfileCard>> = error("Unused")
        override suspend fun likeProfile(userId: String): Result<Match?> = error("Unused")
        override suspend fun passProfile(userId: String): Result<Unit> = error("Unused")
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
        override suspend fun getStudyGroups(): Result<List<StudyGroup>> = error("Unused")
        override suspend fun createStudyGroup(group: StudyGroup): Result<StudyGroup> = error("Unused")
        override suspend fun joinStudyGroup(groupId: String): Result<StudyGroup> = error("Unused")
        override suspend fun leaveStudyGroup(groupId: String): Result<StudyGroup> = error("Unused")
        override suspend fun getStudyGroupMembers(groupId: String): Result<List<StudyGroupMember>> = error("Unused")
        override suspend fun updateStudyGroup(group: StudyGroup): Result<StudyGroup> = error("Unused")
        override suspend fun removeStudyGroupMember(groupId: String, userId: String): Result<Unit> = error("Unused")
        override suspend fun transferStudyGroupOwnership(groupId: String, newOwnerId: String): Result<StudyGroup> = error("Unused")
        override suspend fun deleteStudyGroup(groupId: String): Result<Unit> = error("Unused")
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
    }

    private fun sampleCard(
        userId: String = "u_1",
        status: ConnectionStatus = ConnectionStatus.NONE,
        pendingRequestId: String? = null
    ) = ProfileCard(
        id = "card_$userId",
        userId = userId,
        photoUrl = "",
        name = "Kirubel Worku",
        age = 21,
        department = "Computer Science",
        year = 3,
        interests = listOf("Technology"),
        connectionStatus = status,
        pendingRequestId = pendingRequestId
    )

    @Test
    fun `performSendFriendRequest updates Room optimistically then reconciles and rolls back on failure`() = runBlocking {
        val cardDao = FakeProfileCardDao(listOf(sampleCard("u_1")))
        val requestDao = FakeFriendRequestDao()
        val matchDao = FakeMatchDao()

        var midFlightStatus: ConnectionStatus? = null
        val successApi = FakeFriendApi(
            onSend = { userId, note ->
                midFlightStatus = cardDao.getCardByUserId(userId)?.connectionStatus
                Result.success(
                    FriendRequest(
                        id = "req_42",
                        senderId = "me",
                        receiverId = userId,
                        otherUserId = userId,
                        otherUserName = "Kirubel Worku",
                        note = note,
                        status = FriendRequestStatus.PENDING,
                        isIncoming = false
                    )
                )
            }
        )

        val ok = performSendFriendRequest("u_1", "Study CS204?", cardDao, requestDao, matchDao, successApi)
        assertTrue(ok.isSuccess)
        assertEquals(ConnectionStatus.REQUEST_SENT, midFlightStatus)
        assertEquals("req_42", cardDao.getCardByUserId("u_1")?.pendingRequestId)
        assertEquals("Study CS204?", requestDao.getFriendRequest("req_42")?.note)

        val failingCancelApi = FakeFriendApi(onCancel = { Result.failure(IOException("Offline")) })
        val cancelFail = performCancelFriendRequest("u_1", cardDao, requestDao, failingCancelApi)
        assertTrue(cancelFail.isFailure)
        assertEquals(ConnectionStatus.REQUEST_SENT, cardDao.getCardByUserId("u_1")?.connectionStatus)
        assertEquals("req_42", requestDao.getFriendRequest("req_42")?.id)
    }

    @Test
    fun `performRespondFriendRequest connects and inserts match on accept and rolls back on failure`() = runBlocking {
        val req = FriendRequest(
            id = "req_in_1",
            senderId = "u_2",
            receiverId = "me",
            otherUserId = "u_2",
            otherUserName = "Senait Hailu",
            department = "Law",
            year = 4,
            isIncoming = true
        )
        val cardDao = FakeProfileCardDao(
            listOf(sampleCard("u_2", status = ConnectionStatus.REQUEST_RECEIVED, pendingRequestId = "req_in_1"))
        )
        val requestDao = FakeFriendRequestDao(listOf(req))
        val matchDao = FakeMatchDao()

        val failingApi = FakeFriendApi(onRespond = { _, _ -> Result.failure(IOException("Timeout")) })
        val failResult = performRespondFriendRequest("req_in_1", accept = true, cardDao, requestDao, matchDao, failingApi)
        assertTrue(failResult.isFailure)
        assertEquals(ConnectionStatus.REQUEST_RECEIVED, cardDao.getCardByUserId("u_2")?.connectionStatus)
        assertEquals("req_in_1", requestDao.getFriendRequest("req_in_1")?.id)
        assertTrue(matchDao.observeMatches().first().isEmpty())

        val acceptApi = FakeFriendApi(
            onRespond = { _, _ ->
                Result.success(
                    Match(
                        id = "match_u_2",
                        userAId = "u_2",
                        userBId = "me",
                        userName = "Senait Hailu",
                        userPhotoUrl = "",
                        createdAt = 1234L,
                        isNew = true
                    )
                )
            }
        )
        val acceptResult = performRespondFriendRequest("req_in_1", accept = true, cardDao, requestDao, matchDao, acceptApi)
        assertTrue(acceptResult.isSuccess)
        assertEquals(ConnectionStatus.CONNECTED, cardDao.getCardByUserId("u_2")?.connectionStatus)
        assertNull(cardDao.getCardByUserId("u_2")?.pendingRequestId)
        assertNull(requestDao.getFriendRequest("req_in_1"))
        assertEquals(listOf("match_u_2"), matchDao.observeMatches().first().map { it.id })
    }

    @Test
    fun `MockApiService keeps discover cards persistent across send cancel and accept`() = runBlocking {
        val service = MockApiService()
        val initialCards = service.getDiscoverCards(FilterSettings()).getOrThrow()
        assertTrue(initialCards.size >= 8)

        val target = initialCards.first { it.connectionStatus == ConnectionStatus.NONE }
        val sent = service.sendFriendRequest(target.userId, "Let's study!").getOrThrow()
        assertEquals(ConnectionStatus.REQUEST_SENT, service.getDiscoverCards(FilterSettings()).getOrThrow().first { it.userId == target.userId }.connectionStatus)
        assertTrue(service.getFriendRequests().getOrThrow().any { it.id == sent.id })

        service.cancelFriendRequest(target.userId).getOrThrow()
        assertEquals(ConnectionStatus.NONE, service.getDiscoverCards(FilterSettings()).getOrThrow().first { it.userId == target.userId }.connectionStatus)

        val incoming = service.getFriendRequests().getOrThrow().first { it.isIncoming }
        val match = service.respondFriendRequest(incoming.id, accept = true).getOrThrow()
        assertEquals(incoming.otherUserId, match?.userBId)
        assertEquals(ConnectionStatus.CONNECTED, service.getDiscoverCards(FilterSettings()).getOrThrow().first { it.userId == incoming.otherUserId }.connectionStatus)
    }
}
