package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.Notification
import com.dbuconnect.data.models.NotificationType
import org.junit.Assert.assertEquals
import org.junit.Test

class MessagesListTest {

    private fun chat(
        id: String,
        name: String,
        lastMessage: String? = "Hi",
        unread: Int = 0
    ) = Match(
        id = id,
        userAId = "me",
        userBId = "user_$id",
        userName = name,
        userPhotoUrl = "",
        createdAt = 0L,
        lastMessage = lastMessage,
        unreadCount = unread
    )

    private fun notification(
        id: String,
        chatId: String,
        type: NotificationType = NotificationType.NEW_MESSAGE,
        isRead: Boolean = false
    ) = Notification(
        id = id,
        type = type,
        title = "",
        message = "",
        relatedId = chatId,
        timestamp = 0L,
        isRead = isRead
    )

    @Test
    fun `blank search keeps every chat`() {
        val chats = listOf(chat("1", "Sara"), chat("2", "Abel"))
        assertEquals(chats, filterChats(chats, "   "))
    }

    @Test
    fun `search matches name or last message ignoring case`() {
        val chats = listOf(
            chat("1", "Sara Tesfaye", lastMessage = "See you at the library"),
            chat("2", "Abel Kebede", lastMessage = "Lab report done?"),
            chat("3", "Hana", lastMessage = null)
        )
        assertEquals(listOf("1"), filterChats(chats, "sara").map { it.id })
        assertEquals(listOf("1"), filterChats(chats, "LIBRARY").map { it.id })
        assertEquals(listOf("2"), filterChats(chats, " report ").map { it.id })
        assertEquals(emptyList<String>(), filterChats(chats, "zzz").map { it.id })
    }

    @Test
    fun `only unread message notifications with a chat id are counted`() {
        val counts = unreadMessageCountsByChat(
            listOf(
                notification("n1", "1"),
                notification("n2", "1"),
                notification("n3", "2", isRead = true),
                notification("n4", "2", type = NotificationType.FRIEND_REQUEST),
                notification("n5", "")
            )
        )
        assertEquals(mapOf("1" to 2), counts)
    }

    @Test
    fun `merged unread uses the larger count`() {
        val chats = listOf(chat("1", "Sara", unread = 1), chat("2", "Abel", unread = 4))
        val merged = withMergedUnread(chats, mapOf("1" to 3, "2" to 2))
        assertEquals(listOf(3, 4), merged.map { it.unreadCount })
    }

    @Test
    fun `total unread adds every chat and ignores negative counts`() {
        val chats = listOf(chat("1", "Sara", unread = 2), chat("2", "Abel", unread = 0), chat("3", "Hana", unread = -1))
        assertEquals(2, totalUnreadMessages(chats))
        assertEquals(0, totalUnreadMessages(emptyList()))
    }
}
