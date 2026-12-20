package com.dbuconnect.data.models

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class Converters {
    private val gson = Gson()

    @TypeConverter
    fun fromStringList(value: List<String>): String = gson.toJson(value)

    @TypeConverter
    fun toStringList(value: String): List<String> {
        val type = object : TypeToken<List<String>>() {}.type
        return gson.fromJson(value, type) ?: emptyList()
    }

    @TypeConverter
    fun fromMessageStatus(status: MessageStatus): String = status.name

    @TypeConverter
    fun toMessageStatus(value: String): MessageStatus = MessageStatus.valueOf(value)

    @TypeConverter
    fun fromRsvpStatus(status: RsvpStatus): String = status.name

    @TypeConverter
    fun toRsvpStatus(value: String): RsvpStatus = RsvpStatus.valueOf(value)

    @TypeConverter
    fun fromNotificationType(type: NotificationType): String = type.name

    @TypeConverter
    fun toNotificationType(value: String): NotificationType =
        runCatching { NotificationType.valueOf(value) }.getOrDefault(NotificationType.NEW_MESSAGE)

    @TypeConverter
    fun fromConnectionStatus(status: ConnectionStatus): String = status.name

    @TypeConverter
    fun toConnectionStatus(value: String): ConnectionStatus =
        runCatching { ConnectionStatus.valueOf(value) }.getOrDefault(ConnectionStatus.NONE)

    @TypeConverter
    fun fromFriendRequestStatus(status: FriendRequestStatus): String = status.name

    @TypeConverter
    fun toFriendRequestStatus(value: String): FriendRequestStatus =
        runCatching { FriendRequestStatus.valueOf(value) }.getOrDefault(FriendRequestStatus.PENDING)

    @TypeConverter
    fun fromStudyGroupInviteStatus(status: StudyGroupInviteStatus): String = status.name

    @TypeConverter
    fun toStudyGroupInviteStatus(value: String): StudyGroupInviteStatus =
        runCatching { StudyGroupInviteStatus.valueOf(value) }.getOrDefault(StudyGroupInviteStatus.PENDING)
}
