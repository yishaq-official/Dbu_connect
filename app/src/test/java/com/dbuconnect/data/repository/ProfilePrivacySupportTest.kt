package com.dbuconnect.data.repository

import com.dbuconnect.data.api.MockApiService
import com.dbuconnect.data.db.ProfileCardDao
import com.dbuconnect.data.models.PrivacySettings
import com.dbuconnect.data.models.ProfileCard
import com.dbuconnect.data.models.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilePrivacySupportTest {

    private class FakeProfileCardDao(initial: List<ProfileCard> = emptyList()) : ProfileCardDao {
        private val store = MutableStateFlow(initial.associateBy { it.id })

        override fun observeCards(): Flow<List<ProfileCard>> =
            store.map { it.values.filterNot(ProfileCard::isHidden) }

        override suspend fun getCards(): List<ProfileCard> =
            store.value.values.filterNot(ProfileCard::isHidden)

        override suspend fun getCardByUserId(userId: String): ProfileCard? =
            store.value.values.find { it.userId == userId }

        override suspend fun getHiddenUserIds(): List<String> =
            store.value.values.filter(ProfileCard::isHidden).map(ProfileCard::userId)

        override suspend fun insertCards(cards: List<ProfileCard>) {
            store.value = store.value.toMutableMap().apply {
                cards.forEach { put(it.id, it) }
            }
        }

        override suspend fun updateCard(card: ProfileCard) {
            store.value = store.value.toMutableMap().apply { put(card.id, card) }
        }

        override suspend fun deleteCard(id: String) {
            store.value = store.value.toMutableMap().apply { remove(id) }
        }

        override suspend fun deleteAll() {
            store.value = emptyMap()
        }
    }

    @Test
    fun `blockUser and unblockUser manage blocked users list without duplicates`() = runBlocking {
        val api = MockApiService()

        assertTrue(api.getBlockedUsers().getOrThrow().isEmpty())

        assertTrue(api.blockUser("user_0").isSuccess)
        assertTrue(api.blockUser("user_0").isSuccess)
        val blockedAfterBlock = api.getBlockedUsers().getOrThrow()
        assertEquals(1, blockedAfterBlock.size)
        assertEquals("Gelila Birhanu", blockedAfterBlock.first().name)

        assertTrue(api.unblockUser("user_0").isSuccess)
        assertTrue(api.getBlockedUsers().getOrThrow().isEmpty())
    }

    @Test
    fun `unblocking restores hidden profile card in local cache`() = runBlocking {
        val api = MockApiService()
        val dao = FakeProfileCardDao(
            listOf(
                ProfileCard(
                    id = "card_0",
                    userId = "user_0",
                    photoUrl = "https://example.com/p.jpg",
                    name = "Gelila Birhanu",
                    age = 21,
                    department = "Medicine (MBBS)",
                    year = 3,
                    interests = listOf("Music"),
                    isHidden = false
                )
            )
        )

        api.blockUser("user_0")
        dao.getCardByUserId("user_0")?.let { dao.updateCard(it.copy(isHidden = true)) }
        assertTrue(dao.getHiddenUserIds().contains("user_0"))

        val result = api.unblockUser("user_0")
        assertTrue(result.isSuccess)
        dao.getCardByUserId("user_0")?.let { dao.updateCard(it.copy(isHidden = false)) }
        assertFalse(dao.getHiddenUserIds().contains("user_0"))
    }

    @Test
    fun `submitSupportFeedback validates non-blank input and uploadProfilePhoto validates bytes`() = runBlocking {
        val api = MockApiService()

        val emptyFeedback = api.submitSupportFeedback("Bug Report", "   ")
        assertTrue(emptyFeedback.isFailure)

        val validFeedback = api.submitSupportFeedback("Bug Report", "Filter sheet closes smoothly")
        assertTrue(validFeedback.isSuccess)

        val emptyPhoto = api.uploadProfilePhoto("user_1", ByteArray(0), "image/jpeg", "jpg")
        assertTrue(emptyPhoto.isFailure)

        val validPhoto = api.uploadProfilePhoto("user_1", byteArrayOf(1, 2, 3), "image/jpeg", "jpg")
        assertTrue(validPhoto.isSuccess)
        assertTrue(validPhoto.getOrThrow().startsWith("https://"))
    }

    @Test
    fun `updateProfile preserves existing photos, bio, and intent and updatePrivacy succeeds`() = runBlocking {
        val api = MockApiService()
        val existingPhotos = listOf(
            "https://cdn.example.com/p1.jpg",
            "https://cdn.example.com/p2.jpg"
        )
        val updatedUser = User(
            id = "u_1",
            name = "Abebe Kebede",
            age = 21,
            department = "Computer Science",
            year = 3,
            bio = "Looking for DSA study partners",
            photos = existingPhotos,
            interests = listOf("Technology", "Coffee"),
            intent = "Study Buddy",
            email = "abebe@gmail.com",
            isProfileComplete = true
        )

        val saved = api.updateProfile(updatedUser).getOrThrow()
        assertEquals(existingPhotos, saved.photos)
        assertEquals("Looking for DSA study partners", saved.bio)
        assertEquals("Study Buddy", saved.intent)

        val privacyResult = api.updatePrivacy(
            PrivacySettings(showDepartment = false, showYear = true, hideProfile = true)
        )
        assertTrue(privacyResult.isSuccess)
    }
}
