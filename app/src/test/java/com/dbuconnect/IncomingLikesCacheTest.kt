package com.dbuconnect

import com.dbuconnect.data.db.IncomingLikeDao
import com.dbuconnect.data.models.IncomingLike
import com.dbuconnect.data.models.ProfileCard
import com.dbuconnect.data.models.toIncomingLike
import com.dbuconnect.data.repository.fetchIncomingLikesWithCache
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingLikesCacheTest {

    private class FakeIncomingLikeDao : IncomingLikeDao {
        val rows = linkedMapOf<String, IncomingLike>()

        override suspend fun getAll(): List<IncomingLike> = rows.values.sortedBy { it.position }

        override suspend fun insertAll(likes: List<IncomingLike>) {
            likes.forEach { rows[it.userId] = it }
        }

        override suspend fun deleteByUserId(userId: String) {
            rows.remove(userId)
        }

        override suspend fun deleteAll() {
            rows.clear()
        }
    }

    private fun card(index: Int) = ProfileCard(
        id = "card_$index",
        userId = "user_$index",
        photoUrl = "https://example.com/$index.jpg",
        name = "Student $index",
        age = 20 + index,
        department = "Law",
        year = 2,
        interests = listOf("Books"),
        bio = "Bio $index",
        intent = "Friends"
    )

    @Test
    fun incomingLikeRoundTripsToProfileCard() {
        val original = card(3)
        assertEquals(original, original.toIncomingLike(position = 0).toProfileCard())
    }

    @Test
    fun successfulFetchReplacesCacheAndPreservesOrder() = runBlocking {
        val dao = FakeIncomingLikeDao()
        dao.insertAll(listOf(card(9).toIncomingLike(0)))

        val result = fetchIncomingLikesWithCache(
            remote = { Result.success(listOf(card(2), card(1))) },
            cache = dao
        )

        assertEquals(listOf("user_2", "user_1"), result.getOrThrow().map { it.userId })
        assertEquals(listOf("user_2", "user_1"), dao.getAll().map { it.userId })
    }

    @Test
    fun emptySuccessfulFetchClearsCache() = runBlocking {
        val dao = FakeIncomingLikeDao()
        dao.insertAll(listOf(card(1).toIncomingLike(0)))

        val result = fetchIncomingLikesWithCache(remote = { Result.success(emptyList()) }, cache = dao)

        assertTrue(result.getOrThrow().isEmpty())
        assertTrue(dao.getAll().isEmpty())
    }

    @Test
    fun failedFetchFallsBackToCachedLikes() = runBlocking {
        val dao = FakeIncomingLikeDao()
        dao.insertAll(listOf(card(4).toIncomingLike(0), card(6).toIncomingLike(1)))

        val result = fetchIncomingLikesWithCache(
            remote = { Result.failure(IllegalStateException("offline")) },
            cache = dao
        )

        assertEquals(listOf(card(4), card(6)), result.getOrThrow())
    }

    @Test
    fun failedFetchWithEmptyCacheReturnsFailure() = runBlocking {
        val dao = FakeIncomingLikeDao()

        val result = fetchIncomingLikesWithCache(
            remote = { Result.failure(IllegalStateException("offline")) },
            cache = dao
        )

        assertTrue(result.isFailure)
    }
}
