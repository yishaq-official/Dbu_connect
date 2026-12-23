package com.dbuconnect.data.db

import androidx.room.*
import com.dbuconnect.data.models.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE id = :userId")
    suspend fun getUser(userId: String): User?

    @Query("SELECT * FROM users WHERE id = :userId")
    fun observeUser(userId: String): Flow<User?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User)

    @Update
    suspend fun updateUser(user: User)

    @Query("DELETE FROM users")
    suspend fun deleteAll()
}

@Dao
interface ProfileCardDao {
    @Query("SELECT * FROM profile_cards WHERE isHidden = 0")
    fun observeCards(): Flow<List<ProfileCard>>

    @Query("SELECT * FROM profile_cards WHERE isHidden = 0")
    suspend fun getCards(): List<ProfileCard>

    @Query("SELECT * FROM profile_cards WHERE userId = :userId LIMIT 1")
    suspend fun getCardByUserId(userId: String): ProfileCard?

    @Query("SELECT userId FROM profile_cards WHERE isHidden = 1")
    suspend fun getHiddenUserIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<ProfileCard>)

    @Update
    suspend fun updateCard(card: ProfileCard)

    @Query("DELETE FROM profile_cards WHERE id = :id")
    suspend fun deleteCard(id: String)

    @Query("DELETE FROM profile_cards")
    suspend fun deleteAll()

    /** Swaps the cached list in one transaction, so observers never see it empty in between. */
    @Transaction
    suspend fun replaceAll(cards: List<ProfileCard>) {
        deleteAll()
        insertCards(cards)
    }
}

@Dao
interface FriendRequestDao {
    @Query("SELECT * FROM friend_requests ORDER BY createdAt DESC")
    fun observeFriendRequests(): Flow<List<FriendRequest>>

    @Query("SELECT COUNT(*) FROM friend_requests WHERE isIncoming = 1 AND status = 'PENDING'")
    fun observeIncomingPendingCount(): Flow<Int>

    @Query("SELECT * FROM friend_requests WHERE id = :id")
    suspend fun getFriendRequest(id: String): FriendRequest?

    @Query("SELECT * FROM friend_requests WHERE otherUserId = :otherUserId AND status = 'PENDING' LIMIT 1")
    suspend fun getPendingForUser(otherUserId: String): FriendRequest?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFriendRequest(request: FriendRequest)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFriendRequests(requests: List<FriendRequest>)

    @Update
    suspend fun updateFriendRequest(request: FriendRequest)

    @Query("DELETE FROM friend_requests WHERE id = :id")
    suspend fun deleteFriendRequest(id: String)

    @Query("DELETE FROM friend_requests")
    suspend fun deleteAll()

    /** Swaps the cached list in one transaction, so observers never see it empty in between. */
    @Transaction
    suspend fun replaceAll(requests: List<FriendRequest>) {
        deleteAll()
        insertFriendRequests(requests)
    }
}

@Dao
interface MatchDao {
    @Query("SELECT * FROM matches ORDER BY createdAt DESC")
    fun observeMatches(): Flow<List<Match>>

    @Query("SELECT * FROM matches WHERE id = :matchId")
    fun observeMatch(matchId: String): Flow<Match?>

    @Query("SELECT * FROM matches WHERE isNew = 1")
    fun observeNewMatches(): Flow<List<Match>>

    @Query("SELECT * FROM matches WHERE lastMessage IS NOT NULL ORDER BY lastMessageTime DESC")
    fun observeChats(): Flow<List<Match>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatch(match: Match)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatches(matches: List<Match>)

    @Update
    suspend fun updateMatch(match: Match)

    @Query("UPDATE matches SET lastMessage = :text, lastMessageTime = :timestamp WHERE id = :matchId")
    suspend fun updateLastMessage(matchId: String, text: String, timestamp: Long)

    @Query("UPDATE matches SET unreadCount = 0 WHERE id = :matchId")
    suspend fun clearUnreadCount(matchId: String)

    @Query("DELETE FROM matches")
    suspend fun deleteAll()

    /** Swaps the cached list in one transaction, so observers never see it empty in between. */
    @Transaction
    suspend fun replaceAll(matches: List<Match>) {
        deleteAll()
        insertMatches(matches)
    }
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    fun observeMessages(chatId: String): Flow<List<Message>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: Message)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<Message>)

    @Update
    suspend fun updateMessage(message: Message)

    @Query("UPDATE messages SET status = 'READ' WHERE chatId = :chatId AND senderId <> :currentUserId")
    suspend fun markMessagesAsRead(chatId: String, currentUserId: String)

    @Query("DELETE FROM messages WHERE chatId = :chatId")
    suspend fun deleteMessagesForChat(chatId: String)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()
    @Query("SELECT * FROM messages WHERE chatId = :chatId")
    suspend fun getAllMessagesForChatSync(chatId: String): List<Message>

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: String)

    @Query("UPDATE messages SET text = :newText WHERE id = :messageId")
    suspend fun updateMessageText(messageId: String, newText: String)
}

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY dateTime ASC")
    fun observeEvents(): Flow<List<Event>>

    @Query("SELECT * FROM events WHERE id = :id")
    fun observeEvent(id: String): Flow<Event?>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun getEvent(id: String): Event?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<Event>)

    @Update
    suspend fun updateEvent(event: Event)

    @Query("DELETE FROM events")
    suspend fun deleteAll()

    /** Swaps the cached list in one transaction, so observers never see it empty in between. */
    @Transaction
    suspend fun replaceAll(events: List<Event>) {
        deleteAll()
        insertEvents(events)
    }
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun observeNotifications(): Flow<List<Notification>>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Query("SELECT * FROM notifications")
    suspend fun getAllNotifications(): List<Notification>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: Notification)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(notifications: List<Notification>)

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markAsRead(id: String)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllAsRead()

    @Query("DELETE FROM notifications")
    suspend fun deleteAll()

    /** Swaps the cached list in one transaction, so observers never see it empty in between. */
    @Transaction
    suspend fun replaceAll(notifications: List<Notification>) {
        deleteAll()
        insertNotifications(notifications)
    }
}

@Dao
interface StudyGroupDao {
    @Query("SELECT * FROM study_groups ORDER BY isJoined DESC, title ASC")
    fun observeStudyGroups(): Flow<List<StudyGroup>>

    @Query("SELECT * FROM study_groups WHERE id = :id")
    fun observeStudyGroup(id: String): Flow<StudyGroup?>

    @Query("SELECT * FROM study_groups WHERE id = :id")
    suspend fun getStudyGroup(id: String): StudyGroup?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyGroups(groups: List<StudyGroup>)

    @Update
    suspend fun updateStudyGroup(group: StudyGroup)

    @Query("DELETE FROM study_groups WHERE id = :id")
    suspend fun deleteStudyGroup(id: String)

    @Query("DELETE FROM study_groups")
    suspend fun deleteAll()
}

@Dao
interface StudyGroupInviteDao {
    @Query("SELECT * FROM study_group_invites WHERE status = 'PENDING' ORDER BY createdAt DESC")
    fun observePendingInvites(): Flow<List<StudyGroupInvite>>

    @Query("SELECT * FROM study_group_invites WHERE id = :id LIMIT 1")
    suspend fun getInvite(id: String): StudyGroupInvite?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvite(invite: StudyGroupInvite)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvites(invites: List<StudyGroupInvite>)

    @Query("DELETE FROM study_group_invites WHERE id = :id")
    suspend fun deleteInvite(id: String)

    @Query("DELETE FROM study_group_invites")
    suspend fun deleteAll()
}

@Dao
interface StudyGroupMessageDao {
    @Query("SELECT * FROM study_group_messages WHERE groupId = :groupId ORDER BY timestamp ASC")
    fun observeMessages(groupId: String): Flow<List<StudyGroupMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: StudyGroupMessage)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<StudyGroupMessage>)

    @Query("DELETE FROM study_group_messages WHERE groupId = :groupId")
    suspend fun deleteMessagesForGroup(groupId: String)

    @Query("UPDATE study_group_messages SET isPinned = 0 WHERE groupId = :groupId")
    suspend fun clearPinnedForGroup(groupId: String)

    @Query("UPDATE study_group_messages SET isPinned = :pinned WHERE id = :messageId")
    suspend fun setPinned(messageId: String, pinned: Boolean)

    @Query("DELETE FROM study_group_messages")
    suspend fun deleteAll()
}
