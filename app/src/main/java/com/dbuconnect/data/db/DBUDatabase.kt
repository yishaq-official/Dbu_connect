package com.dbuconnect.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dbuconnect.data.models.*

@Database(
    entities = [
        User::class,
        ProfileCard::class,
        Match::class,
        Message::class,
        Event::class,
        Notification::class,
        StudyGroup::class,
        StudyGroupInvite::class,
        StudyGroupMessage::class,
        FriendRequest::class
    ],
    version = 12,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class DBUDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun profileCardDao(): ProfileCardDao
    abstract fun matchDao(): MatchDao
    abstract fun messageDao(): MessageDao
    abstract fun eventDao(): EventDao
    abstract fun notificationDao(): NotificationDao
    abstract fun studyGroupDao(): StudyGroupDao
    abstract fun studyGroupInviteDao(): StudyGroupInviteDao
    abstract fun studyGroupMessageDao(): StudyGroupMessageDao
    abstract fun friendRequestDao(): FriendRequestDao

    companion object {
        /**
         * Issue #23: Proper migration from version 1 -> 2 instead of
         * fallbackToDestructiveMigration() which silently wipes all data.
         * Add new migrations here as the schema evolves.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // V2 added lastMessageTime to matches and status to messages.
                // These are safe ALTER TABLE operations that preserve data.
                db.execSQL(
                    "ALTER TABLE matches ADD COLUMN lastMessageTime INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE messages ADD COLUMN status TEXT NOT NULL DEFAULT 'SENT'"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE users ADD COLUMN recoveryEmail TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS notifications (
                        id TEXT NOT NULL PRIMARY KEY,
                        type TEXT NOT NULL,
                        title TEXT NOT NULL,
                        message TEXT NOT NULL,
                        fromUserId TEXT NOT NULL DEFAULT '',
                        fromUserName TEXT NOT NULL DEFAULT '',
                        fromUserPhoto TEXT NOT NULL DEFAULT '',
                        relatedId TEXT NOT NULL DEFAULT '',
                        timestamp INTEGER NOT NULL,
                        isRead INTEGER NOT NULL DEFAULT 0
                    )"""
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS users_new (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        age INTEGER NOT NULL,
                        department TEXT NOT NULL,
                        year INTEGER NOT NULL,
                        bio TEXT NOT NULL,
                        photos TEXT NOT NULL,
                        interests TEXT NOT NULL,
                        intent TEXT NOT NULL,
                        email TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        isProfileComplete INTEGER NOT NULL,
                        isAdmin INTEGER NOT NULL
                    )"""
                )
                db.execSQL(
                    """INSERT INTO users_new (id, name, age, department, year, bio, photos, interests, intent, email, phone, isProfileComplete, isAdmin)
                       SELECT id, name, age, department, year, bio, photos, interests, intent, email, phone, isProfileComplete, isAdmin FROM users"""
                )
                db.execSQL("DROP TABLE users")
                db.execSQL("ALTER TABLE users_new RENAME TO users")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS study_groups (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        courseCode TEXT NOT NULL,
                        department TEXT NOT NULL,
                        description TEXT NOT NULL,
                        meetingTime TEXT NOT NULL,
                        location TEXT NOT NULL,
                        creatorId TEXT NOT NULL,
                        memberCount INTEGER NOT NULL,
                        maxMembers INTEGER NOT NULL,
                        isJoined INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE profile_cards ADD COLUMN photos TEXT NOT NULL DEFAULT '[]'"
                )
                db.execSQL(
                    "ALTER TABLE profile_cards ADD COLUMN connectionStatus TEXT NOT NULL DEFAULT 'NONE'"
                )
                db.execSQL(
                    "ALTER TABLE profile_cards ADD COLUMN pendingRequestId TEXT"
                )
                db.execSQL(
                    "ALTER TABLE profile_cards ADD COLUMN isHidden INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS friend_requests (
                        id TEXT NOT NULL PRIMARY KEY,
                        senderId TEXT NOT NULL,
                        receiverId TEXT NOT NULL,
                        otherUserId TEXT NOT NULL,
                        otherUserName TEXT NOT NULL,
                        otherUserPhotoUrl TEXT NOT NULL,
                        department TEXT NOT NULL,
                        year INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        status TEXT NOT NULL,
                        isIncoming INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN username TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE profile_cards ADD COLUMN username TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE friend_requests ADD COLUMN otherUserUsername TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE study_groups ADD COLUMN isInviteOnly INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS study_group_invites (
                        id TEXT NOT NULL PRIMARY KEY,
                        groupId TEXT NOT NULL,
                        groupTitle TEXT NOT NULL,
                        courseCode TEXT NOT NULL,
                        department TEXT NOT NULL,
                        inviterId TEXT NOT NULL,
                        inviterName TEXT NOT NULL,
                        inviterUsername TEXT NOT NULL,
                        inviterPhotoUrl TEXT NOT NULL,
                        status TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS study_group_messages (
                        id TEXT NOT NULL PRIMARY KEY,
                        groupId TEXT NOT NULL,
                        senderId TEXT NOT NULL,
                        senderName TEXT NOT NULL,
                        senderUsername TEXT NOT NULL,
                        senderPhotoUrl TEXT NOT NULL,
                        senderIsOwner INTEGER NOT NULL,
                        text TEXT NOT NULL,
                        replyToId TEXT,
                        replyToSenderName TEXT NOT NULL,
                        replyToText TEXT NOT NULL,
                        mentionedUsernames TEXT NOT NULL,
                        isPinned INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL
                    )"""
                )
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE events ADD COLUMN organizerId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE events ADD COLUMN organizerName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE events ADD COLUMN interestedCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE events ADD COLUMN attendeePhotos TEXT NOT NULL DEFAULT '[]'")
            }
        }
    }
}
