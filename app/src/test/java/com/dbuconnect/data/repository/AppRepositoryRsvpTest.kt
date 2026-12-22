package com.dbuconnect.data.repository

import com.dbuconnect.data.api.DBUApiService
import com.dbuconnect.data.api.PasswordResetInfo
import com.dbuconnect.data.db.EventDao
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AppRepositoryRsvpTest {

    private class FakeEventDao(initial: List<Event> = emptyList()) : EventDao {
        private val store = MutableStateFlow(initial.associateBy { it.id })
        val recordedStates = mutableListOf<Event>()

        override fun observeEvents(): Flow<List<Event>> =
            store.map { it.values.sortedBy { event -> event.dateTime } }

        override fun observeEvent(id: String): Flow<Event?> =
            store.map { it[id] }

        override suspend fun getEvent(id: String): Event? = store.value[id]

        override suspend fun insertEvents(events: List<Event>) {
            recordedStates += events
            store.value = store.value.toMutableMap().apply {
                events.forEach { put(it.id, it) }
            }
        }

        override suspend fun updateEvent(event: Event) {
            recordedStates += event
            store.value = store.value.toMutableMap().apply {
                put(event.id, event)
            }
        }

        override suspend fun deleteAll() {
            store.value = emptyMap()
        }
    }

    private class FakeRsvpApi(
        private val onRsvp: suspend (String, RsvpStatus) -> Result<Event>
    ) : DBUApiService {
        override suspend fun rsvpEvent(eventId: String, status: RsvpStatus): Result<Event> =
            onRsvp(eventId, status)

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
    }

    private fun sampleEvent(
        id: String = "evt_1",
        rsvpStatus: RsvpStatus = RsvpStatus.NONE,
        attendeeCount: Int = 10
    ) = Event(
        id = id,
        title = "Campus Hackathon",
        description = "Build together",
        dateTime = 1_000_000L,
        location = "Innovation Lab",
        tags = listOf("CS"),
        rsvpStatus = rsvpStatus,
        attendeeCount = attendeeCount
    )

    @Test
    fun `performOptimisticRsvp updates Room optimistically then reconciles with server`() = runBlocking {
        val initial = sampleEvent(rsvpStatus = RsvpStatus.NONE, attendeeCount = 10)
        val dao = FakeEventDao(listOf(initial))
        var observedDuringApiCall: Event? = null

        val api = FakeRsvpApi { eventId, status ->
            observedDuringApiCall = dao.observeEvent(eventId).first()
            Result.success(initial.copy(rsvpStatus = status, attendeeCount = 12))
        }

        val result = performOptimisticRsvp("evt_1", RsvpStatus.GOING, dao, api)

        assertTrue(result.isSuccess)
        assertEquals(RsvpStatus.GOING, observedDuringApiCall?.rsvpStatus)
        assertEquals(11, observedDuringApiCall?.attendeeCount)

        val finalEvent = dao.observeEvent("evt_1").first()
        assertEquals(RsvpStatus.GOING, finalEvent?.rsvpStatus)
        assertEquals(12, finalEvent?.attendeeCount)
    }

    @Test
    fun `performOptimisticRsvp rolls back Room state when API returns failure`() = runBlocking {
        val initial = sampleEvent(rsvpStatus = RsvpStatus.GOING, attendeeCount = 42)
        val dao = FakeEventDao(listOf(initial))
        var observedDuringApiCall: Event? = null

        val api = FakeRsvpApi { eventId, _ ->
            observedDuringApiCall = dao.observeEvent(eventId).first()
            Result.failure(IOException("Offline"))
        }

        val result = performOptimisticRsvp("evt_1", RsvpStatus.NONE, dao, api)

        assertTrue(result.isFailure)
        assertEquals(RsvpStatus.NONE, observedDuringApiCall?.rsvpStatus)
        assertEquals(41, observedDuringApiCall?.attendeeCount)

        val rolledBack = dao.observeEvent("evt_1").first()
        assertEquals(RsvpStatus.GOING, rolledBack?.rsvpStatus)
        assertEquals(42, rolledBack?.attendeeCount)
    }
}
