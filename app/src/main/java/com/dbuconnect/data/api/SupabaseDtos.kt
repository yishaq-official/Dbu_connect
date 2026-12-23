package com.dbuconnect.data.api

import com.dbuconnect.data.models.BlockedUser
import com.dbuconnect.data.models.ConnectionStatus
import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.FriendRequest
import com.dbuconnect.data.models.FriendRequestStatus
import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.Message
import com.dbuconnect.data.models.MessageStatus
import com.dbuconnect.data.models.ProfileCard
import com.dbuconnect.data.models.RsvpStatus
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.models.StudyGroupInvite
import com.dbuconnect.data.models.StudyGroupInviteCandidate
import com.dbuconnect.data.models.StudyGroupInviteStatus
import com.dbuconnect.data.models.StudyGroupMember
import com.dbuconnect.data.models.StudyGroupMessage
import com.dbuconnect.data.models.User
import com.dbuconnect.data.models.Notification
import com.dbuconnect.data.models.NotificationType
import com.google.gson.annotations.SerializedName

data class EmailPasswordRequest(
    val email: String,
    val password: String
)

data class SignUpRequest(
    val email: String,
    val password: String,
    val data: Map<String, String>
)

data class RecoverRequest(
    val email: String
)

data class ResetUserPasswordRequest(
    @SerializedName("uni_email") val email: String,
    @SerializedName("new_password") val newPassword: String
)

data class SupabaseAuthResponse(
    @SerializedName("access_token") val accessToken: String?,
    @SerializedName("refresh_token") val refreshToken: String? = null,
    val user: SupabaseAuthUser?
)

data class SupabaseAuthUser(
    val id: String,
    val email: String?,
    @SerializedName("user_metadata") val metadata: Map<String, String>?
)

class EmptyRequest

data class ProfileActionRequest(
    @SerializedName("target_user_id") val targetUserId: String
)

data class UpdatePrivacyRequest(
    @SerializedName("show_department") val showDepartment: Boolean,
    @SerializedName("show_year") val showYear: Boolean,
    @SerializedName("hide_profile") val hideProfile: Boolean
)

data class RsvpEventRequest(
    @SerializedName("target_event_id") val eventId: String,
    @SerializedName("new_status") val status: String
)

data class ReportUserRequest(
    @SerializedName("target_user_id") val targetUserId: String,
    @SerializedName("report_reason") val reason: String,
    @SerializedName("report_details") val details: String = ""
)

data class ProfileDto(
    val id: String,
    val name: String,
    val username: String = "",
    val age: Int = 18,
    val department: String = "",
    val year: Int = 1,
    val bio: String = "",
    val photos: List<String> = emptyList(),
    val interests: List<String> = emptyList(),
    val intent: String = "Friends",
    val email: String = "",
    val phone: String = "",
    @SerializedName("is_profile_complete") val isProfileComplete: Boolean = false,
    @SerializedName("is_admin") val isAdmin: Boolean = false
) {
    fun toUser(): User = User(
        id = id,
        name = name,
        username = username,
        age = age,
        department = department,
        year = year,
        bio = bio,
        photos = photos,
        interests = interests,
        intent = intent,
        email = email,
        phone = phone,
        isProfileComplete = isProfileComplete,
        isAdmin = isAdmin
    )

    fun toProfileCard(): ProfileCard {
        val validPhotos = photos.mapIndexed { index, url ->
            getValidPhotoUrl(url, "${id}_$index", name)
        }.ifEmpty {
            listOf(getValidPhotoUrl(null, id, name))
        }
        return ProfileCard(
            id = id,
            userId = id,
            photoUrl = validPhotos.first(),
            name = name,
            username = username,
            age = age,
            department = department,
            year = year,
            interests = interests,
            bio = bio,
            intent = intent,
            photos = validPhotos
        )
    }
}

data class DiscoverStudentDto(
    val id: String,
    @SerializedName("user_id") val userId: String = id,
    val username: String = "",
    @SerializedName("photo_url") val photoUrl: String = "",
    val photos: List<String> = emptyList(),
    val name: String,
    val age: Int = 20,
    val department: String = "",
    val year: Int = 1,
    val interests: List<String> = emptyList(),
    val bio: String = "",
    val intent: String = "Friends",
    @SerializedName("connection_status") val connectionStatus: String = "NONE",
    @SerializedName("pending_request_id") val pendingRequestId: String? = null
) {
    fun toProfileCard(): ProfileCard {
        val resolvedUserId = userId.ifBlank { id }
        val validPhotos = photos.mapIndexed { index, url ->
            getValidPhotoUrl(url, "${resolvedUserId}_$index", name)
        }.ifEmpty {
            listOf(getValidPhotoUrl(photoUrl.takeIf { it.isNotBlank() }, resolvedUserId, name))
        }
        val parsedStatus = runCatching {
            ConnectionStatus.valueOf(connectionStatus)
        }.getOrDefault(ConnectionStatus.NONE)
        return ProfileCard(
            id = id,
            userId = resolvedUserId,
            photoUrl = validPhotos.first(),
            name = name,
            username = username,
            age = age,
            department = department,
            year = year,
            interests = interests,
            bio = bio,
            intent = intent,
            photos = validPhotos,
            connectionStatus = parsedStatus,
            pendingRequestId = pendingRequestId
        )
    }
}

data class SendFriendRequestBody(
    @SerializedName("target_user_id") val targetUserId: String,
    @SerializedName("request_note") val requestNote: String = ""
)

data class CancelFriendRequestBody(
    @SerializedName("target_user_id") val targetUserId: String
)

data class RespondFriendRequestBody(
    @SerializedName("target_request_id") val targetRequestId: String,
    @SerializedName("accept_request") val acceptRequest: Boolean
)

data class FriendRequestDto(
    val id: String,
    @SerializedName("sender_id") val senderId: String,
    @SerializedName("receiver_id") val receiverId: String,
    @SerializedName("other_user_id") val otherUserId: String = senderId,
    @SerializedName("other_user_name") val otherUserName: String = "",
    @SerializedName("other_user_username") val otherUserUsername: String = "",
    @SerializedName("other_user_photo_url") val otherUserPhotoUrl: String = "",
    val department: String = "",
    val year: Int = 1,
    val note: String = "",
    val status: String = "PENDING",
    @SerializedName("is_incoming") val isIncoming: Boolean = true,
    @SerializedName("created_at") val createdAt: Long = System.currentTimeMillis()
) {
    fun toFriendRequest(): FriendRequest {
        val parsedStatus = runCatching {
            FriendRequestStatus.valueOf(status)
        }.getOrDefault(FriendRequestStatus.PENDING)
        return FriendRequest(
            id = id,
            senderId = senderId,
            receiverId = receiverId,
            otherUserId = otherUserId.ifBlank { senderId },
            otherUserName = otherUserName,
            otherUserUsername = otherUserUsername,
            otherUserPhotoUrl = getValidPhotoUrl(otherUserPhotoUrl.takeIf { it.isNotBlank() }, otherUserId, otherUserName),
            department = department,
            year = year,
            note = note,
            status = parsedStatus,
            isIncoming = isIncoming,
            createdAt = createdAt
        )
    }
}

fun User.toProfileDto(): ProfileDto = ProfileDto(
    id = id,
    name = name,
    username = username,
    age = age,
    department = department,
    year = year,
    bio = bio,
    photos = photos,
    interests = interests,
    intent = intent,
    email = email,
    phone = phone,
    isProfileComplete = isProfileComplete,
    isAdmin = isAdmin
)

data class EventDto(
    val id: String,
    val title: String,
    val description: String,
    @SerializedName("date_time") val dateTime: Long,
    @SerializedName("end_time") val endTime: Long? = null,
    val location: String,
    @SerializedName("image_url") val imageUrl: String = "",
    val tags: List<String> = emptyList(),
    @SerializedName("rsvp_status") val rsvpStatus: String = RsvpStatus.NONE.name,
    @SerializedName("attendee_count") val attendeeCount: Int = 0,
    @SerializedName("attendees_from_dept") val attendeesFromDept: Int = 0,
    // Returned by migration 011. Nullable so older databases without it still parse.
    @SerializedName("organizer_id") val organizerId: String? = null,
    @SerializedName("organizer_name") val organizerName: String? = null,
    @SerializedName("interested_count") val interestedCount: Int? = null,
    @SerializedName("attendee_photos") val attendeePhotos: List<String>? = null
) {
    fun toEvent(): Event = Event(
        id = id,
        title = title,
        description = description,
        dateTime = dateTime,
        endTime = endTime,
        location = location,
        imageUrl = imageUrl,
        tags = tags,
        rsvpStatus = runCatching { RsvpStatus.valueOf(rsvpStatus) }.getOrDefault(RsvpStatus.NONE),
        attendeeCount = attendeeCount,
        attendeesFromDept = attendeesFromDept,
        organizerId = organizerId.orEmpty(),
        organizerName = organizerName.orEmpty(),
        interestedCount = (interestedCount ?: 0).coerceAtLeast(0),
        attendeePhotos = attendeePhotos.orEmpty().filter { it.isNotBlank() }
    )
}

/**
 * Insert body for the events table. Holds table columns only, so RPC-only fields
 * (rsvp_status, counts, organizer_name, attendee_photos) are never sent.
 * A null created_by is left out and the database default (auth.uid()) applies.
 */
data class CreateEventRequest(
    val id: String,
    val title: String,
    val description: String,
    @SerializedName("date_time") val dateTime: Long,
    @SerializedName("end_time") val endTime: Long? = null,
    val location: String,
    @SerializedName("image_url") val imageUrl: String = "",
    val tags: List<String> = emptyList(),
    @SerializedName("created_by") val createdBy: String? = null
)

fun Event.toCreateEventRequest(): CreateEventRequest = CreateEventRequest(
    id = id,
    title = title,
    description = description,
    dateTime = dateTime,
    endTime = endTime,
    location = location,
    imageUrl = imageUrl,
    tags = tags,
    createdBy = organizerId.ifBlank { null }
)

fun Event.toEventDto(): EventDto = EventDto(
    id = id,
    title = title,
    description = description,
    dateTime = dateTime,
    endTime = endTime,
    location = location,
    imageUrl = imageUrl,
    tags = tags,
    rsvpStatus = rsvpStatus.name,
    attendeeCount = attendeeCount,
    attendeesFromDept = attendeesFromDept
)

data class MatchDto(
    val id: String,
    @SerializedName("user_a_id") val userAId: String,
    @SerializedName("user_b_id") val userBId: String,
    @SerializedName("user_name") val userName: String,
    @SerializedName("user_photo_url") val userPhotoUrl: String = "",
    @SerializedName("created_at") val createdAt: Long,
    @SerializedName("is_new") val isNew: Boolean = true,
    @SerializedName("last_message") val lastMessage: String? = null,
    @SerializedName("last_message_time") val lastMessageTime: Long? = null,
    @SerializedName("unread_count") val unreadCount: Int = 0,
    @SerializedName("is_online") val isOnline: Boolean = false
) {
    fun toMatch(): Match = Match(
        id = id,
        userAId = userAId,
        userBId = userBId,
        userName = userName,
        userPhotoUrl = getValidPhotoUrl(userPhotoUrl, id, userName),
        createdAt = createdAt,
        isNew = isNew,
        lastMessage = lastMessage,
        lastMessageTime = lastMessageTime,
        unreadCount = unreadCount,
        isOnline = isOnline
    )
}

data class MessageDto(
    val id: String,
    @SerializedName("chat_id") val chatId: String,
    @SerializedName("sender_id") val senderId: String,
    val text: String,
    val timestamp: Long,
    val status: String = MessageStatus.SENT.name
) {
    fun toMessage(): Message = Message(
        id = id,
        chatId = chatId,
        senderId = senderId,
        text = text,
        timestamp = timestamp,
        status = runCatching { MessageStatus.valueOf(status.trim().uppercase()) }.getOrDefault(MessageStatus.SENT)
    )
}

fun Message.toMessageDto(): MessageDto = MessageDto(
    id = id,
    chatId = chatId,
    senderId = senderId,
    text = text,
    timestamp = timestamp,
    status = status.name
)

fun getFallbackPhotoUrl(id: String, name: String): String {
    val fallbackPhotos = listOf(
        "https://images.unsplash.com/photo-1531123897727-8f129e1688ce?w=500",
        "https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=500",
        "https://images.unsplash.com/photo-1508214751196-bcfd4ca60f91?w=500",
        "https://images.unsplash.com/photo-1519085360753-af0119f7cbe7?w=500",
        "https://images.unsplash.com/photo-1534751516642-a131ffd10b7f?w=500",
        "https://images.unsplash.com/photo-1489980508314-941910ded1f4?w=500",
        "https://images.unsplash.com/photo-1567532939604-b6b5b0db2604?w=500",
        "https://images.unsplash.com/photo-1501196354995-cbb51c65aaea?w=500",
        "https://images.unsplash.com/photo-1529626455594-4ff0802cfb7e?w=500",
        "https://images.unsplash.com/photo-1492562080023-ab3db95bfbce?w=500"
    )
    val hash = kotlin.math.abs(id.hashCode() + name.hashCode())
    val index = hash % fallbackPhotos.size
    return fallbackPhotos[index]
}

fun getValidPhotoUrl(url: String?, id: String, name: String): String {
    if (url.isNullOrBlank() || url.startsWith("content://") || url.startsWith("file://") || !url.startsWith("http")) {
        return getFallbackPhotoUrl(id, name)
    }
    return url
}

data class NotificationDto(
    val id: String,
    val type: String,
    val title: String,
    val message: String,
    @SerializedName("from_user_id") val fromUserId: String?,
    @SerializedName("from_user_name") val fromUserName: String,
    @SerializedName("from_user_photo") val fromUserPhoto: String,
    @SerializedName("related_id") val relatedId: String?,
    @SerializedName("is_read") val isRead: Boolean,
    @SerializedName("created_at") val createdAt: String
) {
    fun toNotification(): Notification {
        val notificationType = try {
            com.dbuconnect.data.models.NotificationType.valueOf(type)
        } catch (e: Exception) {
            com.dbuconnect.data.models.NotificationType.MUTUAL_LIKE
        }

        val parsedTimestamp = try {
            val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
            format.timeZone = java.util.TimeZone.getTimeZone("UTC")
            format.parse(createdAt.substringBefore("."))?.time ?: System.currentTimeMillis()
        } catch (e: Exception) {
            System.currentTimeMillis()
        }

        return Notification(
            id = id,
            type = notificationType,
            title = title,
            message = message,
            fromUserId = fromUserId.orEmpty(),
            fromUserName = fromUserName,
            fromUserPhoto = getValidPhotoUrl(fromUserPhoto, id, fromUserName),
            relatedId = relatedId.orEmpty(),
            timestamp = parsedTimestamp,
            isRead = isRead
        )
    }
}

data class CreateStudyGroupRequest(
    @SerializedName("group_title") val title: String,
    @SerializedName("group_course_code") val courseCode: String,
    @SerializedName("group_department") val department: String,
    @SerializedName("group_description") val description: String,
    @SerializedName("group_meeting_time") val meetingTime: String,
    @SerializedName("group_location") val location: String,
    @SerializedName("group_max_members") val maxMembers: Int,
    @SerializedName("group_is_invite_only") val isInviteOnly: Boolean = false
)

data class UpdateStudyGroupRequest(
    @SerializedName("target_group_id") val targetGroupId: String,
    @SerializedName("group_title") val title: String,
    @SerializedName("group_course_code") val courseCode: String,
    @SerializedName("group_department") val department: String,
    @SerializedName("group_description") val description: String,
    @SerializedName("group_meeting_time") val meetingTime: String,
    @SerializedName("group_location") val location: String,
    @SerializedName("group_max_members") val maxMembers: Int,
    @SerializedName("group_is_invite_only") val isInviteOnly: Boolean = false
)

data class StudyGroupActionRequest(
    @SerializedName("target_group_id") val targetGroupId: String
)

data class StudyGroupMemberActionRequest(
    @SerializedName("target_group_id") val targetGroupId: String,
    @SerializedName("target_user_id") val targetUserId: String
)

data class TransferStudyGroupOwnerRequest(
    @SerializedName("target_group_id") val targetGroupId: String,
    @SerializedName("new_owner_id") val newOwnerId: String
)

data class StudyGroupDto(
    val id: String,
    val title: String,
    @SerializedName("course_code") val courseCode: String,
    val department: String,
    val description: String = "",
    @SerializedName("meeting_time") val meetingTime: String,
    val location: String,
    @SerializedName("creator_id") val creatorId: String = "",
    @SerializedName("member_count") val memberCount: Int = 1,
    @SerializedName("max_members") val maxMembers: Int = 8,
    @SerializedName("is_joined") val isJoined: Boolean = false,
    @SerializedName("is_invite_only") val isInviteOnly: Boolean = false
) {
    fun toStudyGroup(): StudyGroup = StudyGroup(
        id = id,
        title = title,
        courseCode = courseCode,
        department = department,
        description = description,
        meetingTime = meetingTime,
        location = location,
        creatorId = creatorId,
        memberCount = memberCount,
        maxMembers = maxMembers,
        isJoined = isJoined,
        isInviteOnly = isInviteOnly
    )
}

data class StudyGroupMemberDto(
    @SerializedName("user_id") val userId: String,
    val name: String,
    val username: String = "",
    val department: String = "",
    val year: Int = 1,
    @SerializedName("photo_url") val photoUrl: String = "",
    @SerializedName("is_owner") val isOwner: Boolean = false,
    @SerializedName("joined_at") val joinedAt: Long = 0L
) {
    fun toStudyGroupMember(): StudyGroupMember = StudyGroupMember(
        userId = userId,
        name = name,
        username = username,
        department = department,
        year = year,
        photoUrl = getValidPhotoUrl(photoUrl.takeIf { it.isNotBlank() }, userId, name),
        isOwner = isOwner,
        joinedAt = joinedAt
    )
}

data class BlockedUserDto(
    val id: String,
    val name: String,
    val username: String = "",
    val department: String = "",
    val year: Int = 1,
    @SerializedName("photo_url") val photoUrl: String = "",
    @SerializedName("blocked_at") val blockedAt: Long = 0L
) {
    fun toBlockedUser(): BlockedUser = BlockedUser(
        id = id,
        name = name,
        username = username,
        department = department,
        year = year,
        photoUrl = getValidPhotoUrl(photoUrl.takeIf { it.isNotBlank() }, id, name),
        blockedAt = blockedAt
    )
}

data class UsernameCheckRequest(
    val candidate: String
)

data class SupportFeedbackRequest(
    @SerializedName("user_id") val userId: String,
    val category: String,
    val message: String,
    @SerializedName("app_version") val appVersion: String = "1.0.0"
)

data class SearchInviteStudentsRequest(
    @SerializedName("query_text") val queryText: String = "",
    @SerializedName("target_group_id") val targetGroupId: String
)

data class SendStudyGroupInviteRequest(
    @SerializedName("target_group_id") val targetGroupId: String,
    @SerializedName("target_user_id") val targetUserId: String
)

data class RespondStudyGroupInviteRequest(
    @SerializedName("invite_id") val inviteId: String,
    @SerializedName("accept_invite") val acceptInvite: Boolean
)

data class StudyGroupInviteCandidateDto(
    @SerializedName("user_id") val userId: String,
    val name: String,
    val username: String = "",
    val department: String = "",
    val year: Int = 1,
    @SerializedName("photo_url") val photoUrl: String = "",
    @SerializedName("is_friend") val isFriend: Boolean = false,
    @SerializedName("is_already_member") val isAlreadyMember: Boolean = false,
    @SerializedName("has_pending_invite") val hasPendingInvite: Boolean = false
) {
    fun toCandidate(): StudyGroupInviteCandidate = StudyGroupInviteCandidate(
        userId = userId,
        name = name,
        username = username,
        department = department,
        year = year,
        photoUrl = getValidPhotoUrl(photoUrl.takeIf { it.isNotBlank() }, userId, name),
        isFriend = isFriend,
        isAlreadyMember = isAlreadyMember,
        hasPendingInvite = hasPendingInvite
    )
}

data class StudyGroupInviteDto(
    val id: String,
    @SerializedName("group_id") val groupId: String,
    @SerializedName("group_title") val groupTitle: String = "",
    @SerializedName("course_code") val courseCode: String = "",
    val department: String = "",
    @SerializedName("inviter_id") val inviterId: String = "",
    @SerializedName("inviter_name") val inviterName: String = "",
    @SerializedName("inviter_username") val inviterUsername: String = "",
    @SerializedName("inviter_photo_url") val inviterPhotoUrl: String = "",
    val status: String = "PENDING",
    @SerializedName("created_at") val createdAt: Long = System.currentTimeMillis()
) {
    fun toStudyGroupInvite(): StudyGroupInvite {
        val parsedStatus = runCatching {
            StudyGroupInviteStatus.valueOf(status)
        }.getOrDefault(StudyGroupInviteStatus.PENDING)
        return StudyGroupInvite(
            id = id,
            groupId = groupId,
            groupTitle = groupTitle,
            courseCode = courseCode,
            department = department,
            inviterId = inviterId,
            inviterName = inviterName,
            inviterUsername = inviterUsername,
            inviterPhotoUrl = getValidPhotoUrl(inviterPhotoUrl.takeIf { it.isNotBlank() }, inviterId, inviterName),
            status = parsedStatus,
            createdAt = createdAt
        )
    }
}

data class SendStudyGroupMessageRequest(
    @SerializedName("target_group_id") val targetGroupId: String,
    @SerializedName("message_text") val messageText: String,
    @SerializedName("reply_to_message_id") val replyToMessageId: String? = null,
    @SerializedName("mentioned_handles") val mentionedHandles: List<String> = emptyList()
)

data class PinStudyGroupMessageRequest(
    @SerializedName("target_group_id") val targetGroupId: String,
    @SerializedName("target_message_id") val targetMessageId: String,
    val pinned: Boolean
)

data class StudyGroupMessageDto(
    val id: String,
    @SerializedName("group_id") val groupId: String,
    @SerializedName("sender_id") val senderId: String,
    @SerializedName("sender_name") val senderName: String = "",
    @SerializedName("sender_username") val senderUsername: String = "",
    @SerializedName("sender_photo_url") val senderPhotoUrl: String = "",
    @SerializedName("sender_is_owner") val senderIsOwner: Boolean = false,
    val text: String,
    @SerializedName("reply_to_id") val replyToId: String? = null,
    @SerializedName("reply_to_sender_name") val replyToSenderName: String = "",
    @SerializedName("reply_to_text") val replyToText: String = "",
    @SerializedName("mentioned_usernames") val mentionedUsernames: List<String> = emptyList(),
    @SerializedName("is_pinned") val isPinned: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toStudyGroupMessage(): StudyGroupMessage = StudyGroupMessage(
        id = id,
        groupId = groupId,
        senderId = senderId,
        senderName = senderName,
        senderUsername = senderUsername,
        senderPhotoUrl = getValidPhotoUrl(senderPhotoUrl.takeIf { it.isNotBlank() }, senderId, senderName),
        senderIsOwner = senderIsOwner,
        text = text,
        replyToId = replyToId,
        replyToSenderName = replyToSenderName,
        replyToText = replyToText,
        mentionedUsernames = mentionedUsernames,
        isPinned = isPinned,
        timestamp = timestamp
    )
}
data class EditMessageRequest(
    val p_message_id: String,
    val p_new_text: String
)

data class DeleteMessageRequest(
    val p_message_id: String
)

data class MarkMessagesReadRequest(
    val p_chat_id: String,
    val p_user_id: String
)
