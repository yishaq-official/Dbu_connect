package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchSuccessStateTest {

    private val match = Match(
        id = "match_1",
        userAId = "current_user",
        userBId = "user_4",
        userName = "Hana",
        userPhotoUrl = "https://example.com/hana.jpg",
        createdAt = 0L
    )

    private val me = User(
        id = "current_user",
        name = "Dani",
        age = 21,
        department = "Computer Science",
        year = 3,
        bio = "",
        photos = listOf("https://example.com/dani.jpg"),
        interests = emptyList(),
        intent = "Friends"
    )

    @Test
    fun showsBothRealAvatarsAndTheMatchName() {
        val state = matchSuccessState(match, me)

        assertEquals("Hana", state.matchName)
        assertEquals("https://example.com/hana.jpg", state.matchPhotoUrl)
        assertEquals("https://example.com/dani.jpg", state.userPhotoUrl)
    }

    @Test
    fun fallsBackGracefullyWhileLoadingOrWithoutPhotos() {
        val loading = matchSuccessState(match = null, currentUser = null)
        assertEquals("Someone", loading.matchName)
        assertTrue(loading.matchPhotoUrl.startsWith("http"))
        assertTrue(loading.userPhotoUrl.startsWith("http"))

        // A local (content://) photo or a missing one uses the generated avatar
        val noPhotos = matchSuccessState(
            match.copy(userName = " ", userPhotoUrl = ""),
            me.copy(photos = listOf("content://media/1"))
        )
        assertEquals("Someone", noPhotos.matchName)
        assertTrue(noPhotos.matchPhotoUrl.startsWith("http"))
        assertTrue(noPhotos.userPhotoUrl.startsWith("http"))
    }
}
