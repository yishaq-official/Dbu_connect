package com.dbuconnect.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class User(
    @PrimaryKey val id: String,
    val name: String,
    val username: String = "",
    val age: Int,
    val department: String,
    val year: Int,
    val bio: String,
    val photos: List<String>,
    val interests: List<String>,
    val intent: String,
    val email: String = "",
    val phone: String = "",
    val isProfileComplete: Boolean = false,
    val isAdmin: Boolean = false
)

private val USERNAME_REGEX = Regex("^[a-z][a-z0-9_]{2,23}$")

fun normalizeUsername(raw: String): String =
    raw.trim().trimStart('@').lowercase()

fun validateUsernameFormat(raw: String): String? {
    val normalized = normalizeUsername(raw)
    return when {
        normalized.isEmpty() -> "Choose a @username"
        normalized.length < 3 -> "Username must be at least 3 characters"
        normalized.length > 24 -> "Username must be 24 characters or fewer"
        !normalized.first().isLetter() -> "Username must start with a letter (a-z)"
        !USERNAME_REGEX.matches(normalized) -> "Use lowercase letters, numbers, or underscores only"
        else -> null
    }
}

fun suggestUsernameFromName(name: String, email: String = ""): String {
    val base = name.trim().ifBlank { email.substringBefore('@') }.ifBlank { "dbu_student" }
    var cleaned = base.lowercase()
        .replace(Regex("[^a-z0-9_]+"), "_")
        .replace(Regex("_+"), "_")
        .trim('_')
    if (cleaned.isEmpty() || !cleaned.first().isLetter()) {
        cleaned = "u_$cleaned".trimEnd('_')
    }
    while (cleaned.length < 3) {
        cleaned += "0"
    }
    return cleaned.take(24)
}

enum class ConnectionStatus {
    NONE,
    REQUEST_SENT,
    REQUEST_RECEIVED,
    CONNECTED
}

@Entity(tableName = "profile_cards")
data class ProfileCard(
    @PrimaryKey val id: String,
    val userId: String,
    val photoUrl: String,
    val name: String,
    val username: String = "",
    val age: Int,
    val department: String,
    val year: Int,
    val interests: List<String>,
    val distance: Float? = null,
    val bio: String = "",
    val intent: String = "",
    val photos: List<String> = emptyList(),
    val connectionStatus: ConnectionStatus = ConnectionStatus.NONE,
    val pendingRequestId: String? = null,
    val isHidden: Boolean = false
)

enum class FriendRequestStatus {
    PENDING,
    ACCEPTED,
    DECLINED
}

@Entity(tableName = "friend_requests")
data class FriendRequest(
    @PrimaryKey val id: String,
    val senderId: String,
    val receiverId: String,
    val otherUserId: String,
    val otherUserName: String,
    val otherUserUsername: String = "",
    val otherUserPhotoUrl: String = "",
    val department: String = "",
    val year: Int = 1,
    val note: String = "",
    val status: FriendRequestStatus = FriendRequestStatus.PENDING,
    val isIncoming: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "matches")
data class Match(
    @PrimaryKey val id: String,
    val userAId: String,
    val userBId: String,
    val userName: String,
    val userPhotoUrl: String,
    val createdAt: Long,
    val isNew: Boolean = true,
    val lastMessage: String? = null,
    val lastMessageTime: Long? = null,
    val unreadCount: Int = 0,
    val isOnline: Boolean = false
)

@Entity(tableName = "messages")
data class Message(
    @PrimaryKey val id: String,
    val chatId: String,
    val senderId: String,
    val text: String,
    val timestamp: Long,
    val status: MessageStatus = MessageStatus.SENT
)

enum class MessageStatus {
    SENDING, SENT, DELIVERED, READ, FAILED
}

@Entity(tableName = "events")
data class Event(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val dateTime: Long,
    val endTime: Long? = null,
    val location: String,
    val imageUrl: String = "",
    val tags: List<String>,
    val rsvpStatus: RsvpStatus = RsvpStatus.NONE,
    val attendeeCount: Int = 0,
    val attendeesFromDept: Int = 0,
    val organizerId: String = "",
    val organizerName: String = "",
    val interestedCount: Int = 0,
    val attendeePhotos: List<String> = emptyList()
)

enum class RsvpStatus {
    NONE, GOING, INTERESTED, NOT_GOING
}

data class PrivacySettings(
    val showDepartment: Boolean = true,
    val showYear: Boolean = true,
    val hideProfile: Boolean = false
)

data class NotificationPreferences(
    val directMessages: Boolean = true,
    val friendRequests: Boolean = true,
    val requestAccepted: Boolean = true,
    val eventsAndGroups: Boolean = true
)

data class BlockedUser(
    val id: String,
    val name: String,
    val username: String = "",
    val department: String = "",
    val year: Int = 1,
    val photoUrl: String = "",
    val blockedAt: Long = 0L
)

fun filterNotificationsByPreferences(
    notifications: List<Notification>,
    prefs: NotificationPreferences
): List<Notification> = notifications.filter { notification ->
    when (notification.type) {
        NotificationType.NEW_MESSAGE -> prefs.directMessages
        NotificationType.FRIEND_REQUEST,
        NotificationType.PROFILE_LIKED -> prefs.friendRequests
        NotificationType.REQUEST_ACCEPTED,
        NotificationType.MUTUAL_LIKE -> prefs.requestAccepted
        NotificationType.EVENT_REMINDER,
        NotificationType.STUDY_GROUP_INVITE,
        NotificationType.STUDY_GROUP_MENTION -> prefs.eventsAndGroups
        NotificationType.INCOMING_CALL,
        NotificationType.CALL_ACCEPTED,
        NotificationType.CALL_REJECTED -> true
    }
}

data class FilterSettings(
    val departments: List<String> = emptyList(),
    val yearRange: IntRange = 1..5,
    val intent: String = ""
)

enum class NotificationType {
    MUTUAL_LIKE,
    NEW_MESSAGE,
    PROFILE_LIKED,
    FRIEND_REQUEST,
    REQUEST_ACCEPTED,
    EVENT_REMINDER,
    STUDY_GROUP_INVITE,
    STUDY_GROUP_MENTION,
    INCOMING_CALL,
    CALL_ACCEPTED,
    CALL_REJECTED
}

@Entity(tableName = "notifications")
data class Notification(
    @PrimaryKey val id: String,
    val type: NotificationType,
    val title: String,
    val message: String,
    val fromUserId: String = "",
    val fromUserName: String = "",
    val fromUserPhoto: String = "",
    val relatedId: String = "",
    val timestamp: Long,
    val isRead: Boolean = false
)

@Entity(tableName = "study_groups")
data class StudyGroup(
    @PrimaryKey val id: String,
    val title: String,
    val courseCode: String,
    val department: String,
    val description: String = "",
    val meetingTime: String,
    val location: String,
    val creatorId: String = "",
    val memberCount: Int = 1,
    val maxMembers: Int = 8,
    val isJoined: Boolean = false,
    val isInviteOnly: Boolean = false
)

data class StudyGroupMember(
    val userId: String,
    val name: String,
    val username: String = "",
    val department: String = "",
    val year: Int = 1,
    val photoUrl: String = "",
    val isOwner: Boolean = false,
    val joinedAt: Long = 0L
)

enum class StudyGroupInviteStatus {
    PENDING,
    ACCEPTED,
    DECLINED
}

@Entity(tableName = "study_group_invites")
data class StudyGroupInvite(
    @PrimaryKey val id: String,
    val groupId: String,
    val groupTitle: String,
    val courseCode: String,
    val department: String = "",
    val inviterId: String,
    val inviterName: String,
    val inviterUsername: String = "",
    val inviterPhotoUrl: String = "",
    val status: StudyGroupInviteStatus = StudyGroupInviteStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis()
)

data class StudyGroupInviteCandidate(
    val userId: String,
    val name: String,
    val username: String = "",
    val department: String = "",
    val year: Int = 1,
    val photoUrl: String = "",
    val isFriend: Boolean = false,
    val isAlreadyMember: Boolean = false,
    val hasPendingInvite: Boolean = false
)

private val MENTION_REGEX = Regex("@([a-zA-Z][a-zA-Z0-9_]{2,23})")

fun extractMentions(text: String): List<String> =
    MENTION_REGEX.findAll(text)
        .map { it.groupValues[1].lowercase() }
        .distinct()
        .toList()

@Entity(tableName = "study_group_messages")
data class StudyGroupMessage(
    @PrimaryKey val id: String,
    val groupId: String,
    val senderId: String,
    val senderName: String,
    val senderUsername: String = "",
    val senderPhotoUrl: String = "",
    val senderIsOwner: Boolean = false,
    val text: String,
    val replyToId: String? = null,
    val replyToSenderName: String = "",
    val replyToText: String = "",
    val mentionedUsernames: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
