package com.dbuconnect.data.api

import com.dbuconnect.data.models.*

data class PasswordResetInfo(
    val email: String,
    val verificationCode: String
)

interface DBUApiService {
    suspend fun login(email: String, password: String): Result<User>
    suspend fun signUp(name: String, email: String, phone: String, password: String): Result<User>
    suspend fun requestPasswordReset(email: String): Result<PasswordResetInfo>
    suspend fun resetUserPassword(email: String, newPassword: String): Result<Boolean>
    suspend fun getDiscoverCards(filters: FilterSettings): Result<List<ProfileCard>>
    suspend fun likeProfile(userId: String): Result<Match?>
    suspend fun passProfile(userId: String): Result<Unit>
    suspend fun getMatches(): Result<List<Match>>
    suspend fun getMessages(chatId: String): Result<List<Message>>
    suspend fun sendMessage(chatId: String, text: String): Result<Message>
    suspend fun deleteMessage(messageId: String, deleteForBoth: Boolean): Result<Unit>
    suspend fun editMessage(messageId: String, newText: String): Result<Unit>
    suspend fun getEvents(): Result<List<Event>>
    suspend fun createEvent(event: Event): Result<Event>
    suspend fun rsvpEvent(eventId: String, status: RsvpStatus): Result<Event>
    suspend fun updateProfile(user: User): Result<User>
    suspend fun updatePrivacy(settings: PrivacySettings): Result<Unit>
    suspend fun reportUser(userId: String, reason: String, details: String = ""): Result<Unit>
    suspend fun blockUser(userId: String): Result<Unit>
    suspend fun markMessagesAsRead(chatId: String, currentUserId: String): Result<Unit>
    suspend fun getNotifications(): Result<List<Notification>>
    suspend fun markNotificationAsReadRemote(id: String): Result<Unit>
    suspend fun markAllNotificationsAsReadRemote(userId: String): Result<Unit>
    suspend fun getStudyGroups(): Result<List<StudyGroup>>
    suspend fun createStudyGroup(group: StudyGroup): Result<StudyGroup>
    suspend fun joinStudyGroup(groupId: String): Result<StudyGroup>
    suspend fun leaveStudyGroup(groupId: String): Result<StudyGroup>
    suspend fun getStudyGroupMembers(groupId: String): Result<List<StudyGroupMember>>
    suspend fun updateStudyGroup(group: StudyGroup): Result<StudyGroup>
    suspend fun removeStudyGroupMember(groupId: String, userId: String): Result<Unit>
    suspend fun transferStudyGroupOwnership(groupId: String, newOwnerId: String): Result<StudyGroup>
    suspend fun deleteStudyGroup(groupId: String): Result<Unit>
    suspend fun sendFriendRequest(userId: String, note: String = ""): Result<FriendRequest>
    suspend fun cancelFriendRequest(userId: String): Result<Unit>
    suspend fun respondFriendRequest(requestId: String, accept: Boolean): Result<Match?>
    suspend fun getFriendRequests(): Result<List<FriendRequest>>
    suspend fun uploadProfilePhoto(userId: String, bytes: ByteArray, mimeType: String, extension: String): Result<String>
    /** Uploads an event poster and returns its public URL. Only admins may upload posters. */
    suspend fun uploadEventPoster(userId: String, bytes: ByteArray, mimeType: String, extension: String): Result<String>
    suspend fun getBlockedUsers(): Result<List<BlockedUser>>
    suspend fun unblockUser(userId: String): Result<Unit>
    suspend fun submitSupportFeedback(category: String, message: String): Result<Unit>
    suspend fun isUsernameAvailable(username: String): Result<Boolean>
    suspend fun searchStudentsForInvite(groupId: String, query: String): Result<List<StudyGroupInviteCandidate>>
    suspend fun sendStudyGroupInvite(groupId: String, targetUserId: String): Result<StudyGroupInvite>
    suspend fun getMyStudyGroupInvites(): Result<List<StudyGroupInvite>>
    suspend fun respondStudyGroupInvite(inviteId: String, accept: Boolean): Result<StudyGroupInvite>
    suspend fun getStudyGroupMessages(groupId: String): Result<List<StudyGroupMessage>>
    suspend fun sendStudyGroupMessage(
        groupId: String,
        text: String,
        replyToId: String? = null,
        mentionedUsernames: List<String> = emptyList()
    ): Result<StudyGroupMessage>
    suspend fun pinStudyGroupMessage(groupId: String, messageId: String, pinned: Boolean): Result<StudyGroupMessage>
}
