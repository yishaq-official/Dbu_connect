package com.dbuconnect.data.api

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MockMarkMessagesReadTest {

    @Test
    fun `marking a chat read keeps its unread count at zero after the next getMatches`() = runBlocking {
        val api = MockApiService()
        val before = api.getMatches().getOrThrow()
        val unreadChat = before.first { it.unreadCount > 0 }
        val othersBefore = before.filter { it.id != unreadChat.id }.associate { it.id to it.unreadCount }

        api.markMessagesAsRead(unreadChat.id, currentUserId = "current_user").getOrThrow()
        val after = api.getMatches().getOrThrow()

        assertEquals(0, after.first { it.id == unreadChat.id }.unreadCount)
        assertEquals(othersBefore, after.filter { it.id != unreadChat.id }.associate { it.id to it.unreadCount })
    }

    @Test
    fun `marking an unknown chat read changes nothing`() = runBlocking {
        val api = MockApiService()
        val before = api.getMatches().getOrThrow()

        api.markMessagesAsRead("no_such_chat", currentUserId = "current_user").getOrThrow()

        assertEquals(before, api.getMatches().getOrThrow())
        assertTrue(before.any { it.unreadCount > 0 })
    }
}
