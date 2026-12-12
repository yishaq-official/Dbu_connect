package com.dbuconnect

import com.dbuconnect.data.api.IncomingLikeDto
import com.dbuconnect.data.api.MockApiService
import com.dbuconnect.data.api.SupabaseApiService
import com.dbuconnect.data.api.SupabaseRestApi
import com.dbuconnect.data.models.FilterSettings
import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.ProfileCard
import com.dbuconnect.data.repository.DiscoverRepository
import com.dbuconnect.presentation.common.UiState
import com.dbuconnect.presentation.viewmodels.DiscoverViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class DiscoverViewModelAndMockTest {

    private fun sampleCard(index: Int) = ProfileCard(
        id = "card_$index",
        userId = "user_$index",
        photoUrl = "https://example.com/$index.jpg",
        name = "Student $index",
        age = 20 + index,
        department = "Software Engineering",
        year = 3,
        interests = listOf("Coding", "Coffee"),
        bio = "Bio $index",
        intent = "Friends"
    )

    private class FakeDiscoverRepository(
        private var cards: List<ProfileCard>,
        private var incomingLikes: List<ProfileCard> = emptyList()
    ) : DiscoverRepository {
        private val _filterSettings = MutableStateFlow(FilterSettings())
        override val filterSettings: Flow<FilterSettings> = _filterSettings

        val profileComplete = MutableStateFlow(true)
        override val isProfileComplete: Flow<Boolean> = profileComplete

        val likedUserIds = mutableListOf<String>()
        val passedUserIds = mutableListOf<String>()
        val undoneUserIds = mutableListOf<String>()
        var nextLikeMatch: Match? = null
        var undoError: Throwable? = null

        fun setCards(newCards: List<ProfileCard>) {
            cards = newCards
        }

        fun setIncomingLikes(likes: List<ProfileCard>) {
            incomingLikes = likes
        }

        override suspend fun getDiscoverCards(): Result<List<ProfileCard>> = Result.success(cards)

        override suspend fun getPeopleWhoLikedYou(): Result<List<ProfileCard>> = Result.success(incomingLikes)

        override suspend fun likeProfile(card: ProfileCard): Result<Match?> {
            likedUserIds.add(card.userId)
            return Result.success(nextLikeMatch)
        }

        override suspend fun passProfile(card: ProfileCard): Result<Unit> {
            passedUserIds.add(card.userId)
            return Result.success(Unit)
        }

        override suspend fun undoSwipe(card: ProfileCard): Result<Unit> {
            undoError?.let { return Result.failure(it) }
            undoneUserIds.add(card.userId)
            return Result.success(Unit)
        }

        override suspend fun updateFilterSettings(settings: FilterSettings) {
            _filterSettings.value = settings
        }
    }

    @Test
    fun incompleteProfileGatesLikesButNotPasses() = runBlocking {
        val cards = listOf(sampleCard(0), sampleCard(1), sampleCard(2))
        val repo = FakeDiscoverRepository(cards, incomingLikes = listOf(sampleCard(4)))
        repo.profileComplete.value = false
        val viewModel = DiscoverViewModel(repo, autoInit = false)
        viewModel.performLoadCards()

        // Like (button or swipe) is blocked and the prompt is shown; the card stays on top
        viewModel.performLike(cards[0])
        assertTrue(viewModel.showProfileGate.value)
        assertTrue(repo.likedUserIds.isEmpty())
        assertEquals(0, viewModel.currentIndex.value)
        assertEquals(3, viewModel.remainingCount.value)

        // Liking back from "People Who Liked You" is blocked too
        viewModel.dismissProfileGate()
        viewModel.performLikeBackFromLikesYou(sampleCard(4))
        assertTrue(viewModel.showProfileGate.value)
        assertTrue(repo.likedUserIds.isEmpty())
        assertEquals(listOf("user_4"), viewModel.peopleWhoLikedYou.value.map { it.userId })

        // Passing still works in limited browsing
        viewModel.dismissProfileGate()
        viewModel.performPass(cards[0])
        assertFalse(viewModel.showProfileGate.value)
        assertEquals(listOf("user_0"), repo.passedUserIds)
        assertEquals(2, viewModel.remainingCount.value)

        // Once the profile is complete, likes go through
        repo.profileComplete.value = true
        viewModel.performLike(cards[1])
        assertFalse(viewModel.showProfileGate.value)
        assertEquals(listOf("user_1"), repo.likedUserIds)
    }

    @Test
    fun initialLoadSetsRemainingCountAndDisablesUndo() = runBlocking {
        val cards = listOf(sampleCard(0), sampleCard(1), sampleCard(2))
        val viewModel = DiscoverViewModel(FakeDiscoverRepository(cards), autoInit = false)

        viewModel.performLoadCards()

        assertEquals(3, viewModel.remainingCount.value)
        assertFalse(viewModel.canUndo.value)
        assertEquals(0, viewModel.currentIndex.value)
        assertTrue(viewModel.uiState.value is UiState.Success)
    }

    @Test
    fun likeAndPassUpdateCounterAndUndoRestoresPreviousCardWithoutDuplicates() = runBlocking {
        val cards = listOf(sampleCard(0), sampleCard(1), sampleCard(2))
        val repo = FakeDiscoverRepository(cards)
        val viewModel = DiscoverViewModel(repo, autoInit = false)
        viewModel.performLoadCards()

        viewModel.performPass(cards[0])
        assertEquals(2, viewModel.remainingCount.value)
        assertEquals(1, viewModel.currentIndex.value)
        assertTrue(viewModel.canUndo.value)

        viewModel.performLike(cards[1])
        assertEquals(1, viewModel.remainingCount.value)
        assertEquals(2, viewModel.currentIndex.value)
        assertTrue(viewModel.canUndo.value)

        // Undo the Like on card 1
        viewModel.performUndoLastSwipe()
        assertEquals(2, viewModel.remainingCount.value)
        assertEquals(1, viewModel.currentIndex.value)
        assertEquals(listOf("user_1"), repo.undoneUserIds)
        assertEquals(1, repo.likedUserIds.size)
        assertEquals(1, repo.passedUserIds.size)
        assertTrue(viewModel.canUndo.value)

        // Undo the Pass on card 0
        viewModel.performUndoLastSwipe()
        assertEquals(3, viewModel.remainingCount.value)
        assertEquals(0, viewModel.currentIndex.value)
        assertEquals(listOf("user_1", "user_0"), repo.undoneUserIds)
        assertFalse(viewModel.canUndo.value)

        // Extra undo when history is empty is a no-op
        viewModel.performUndoLastSwipe()
        assertEquals(3, viewModel.remainingCount.value)
        assertEquals(0, viewModel.currentIndex.value)
        assertEquals(2, repo.undoneUserIds.size)
    }

    @Test
    fun undoRestoresCardAfterFinalSwipeReachesEmptyState() = runBlocking {
        val cards = listOf(sampleCard(0))
        val repo = FakeDiscoverRepository(cards)
        val viewModel = DiscoverViewModel(repo, autoInit = false)
        viewModel.performLoadCards()

        viewModel.performPass(cards[0])
        assertTrue(viewModel.uiState.value is UiState.Empty)
        assertEquals(0, viewModel.remainingCount.value)
        assertTrue(viewModel.canUndo.value)

        viewModel.performUndoLastSwipe()
        val state = viewModel.uiState.value
        assertTrue(state is UiState.Success)
        assertEquals(1, viewModel.remainingCount.value)
        assertEquals(0, viewModel.currentIndex.value)
        assertEquals("card_0", (state as UiState.Success).data[viewModel.currentIndex.value].id)
        assertFalse(viewModel.canUndo.value)
    }

    @Test
    fun mutualMatchClearsUndoHistory() = runBlocking {
        val cards = listOf(sampleCard(0), sampleCard(1), sampleCard(2))
        val repo = FakeDiscoverRepository(cards)
        val viewModel = DiscoverViewModel(repo, autoInit = false)
        viewModel.performLoadCards()

        // First swipe without match enables Undo
        viewModel.performPass(cards[0])
        assertTrue(viewModel.canUndo.value)

        // Second swipe produces a mutual match -> clears Undo history
        repo.nextLikeMatch = Match(
            id = "match_1",
            userAId = "current_user",
            userBId = "user_1",
            userName = "Student 1",
            userPhotoUrl = "",
            createdAt = 1000L
        )
        viewModel.performLike(cards[1])

        assertFalse(viewModel.canUndo.value)
        assertEquals(1, viewModel.remainingCount.value)
        viewModel.performUndoLastSwipe()
        assertTrue(repo.undoneUserIds.isEmpty())
    }

    @Test
    fun undoFailureRestoresHistoryAndEmitsErrorMessage() = runBlocking {
        withTimeout(5_000) {
            val cards = listOf(sampleCard(0), sampleCard(1))
            val repo = FakeDiscoverRepository(cards)
            val viewModel = DiscoverViewModel(repo, autoInit = false)
            viewModel.performLoadCards()

            viewModel.performPass(cards[0])
            assertEquals(1, viewModel.currentIndex.value)
            assertTrue(viewModel.canUndo.value)

            repo.undoError = IllegalStateException("Network error")
            var receivedError: String? = null
            val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                receivedError = viewModel.errorMessage.first()
            }

            viewModel.performUndoLastSwipe()
            collector.join()

            assertEquals("Network error", receivedError)
            assertTrue(viewModel.canUndo.value)
            assertEquals(1, viewModel.currentIndex.value)
            assertEquals(1, viewModel.remainingCount.value)
        }
    }

    @Test
    fun mockApiServiceTracksSwipesUndoAndLogoutReset() = runBlocking {
        val api = MockApiService()
        val initial = api.getDiscoverCards(FilterSettings()).getOrThrow()
        assertTrue(initial.size >= 2)

        val firstUserId = initial[0].userId
        val secondUserId = initial[1].userId

        api.passProfile(firstUserId).getOrThrow()
        api.likeProfile(secondUserId).getOrThrow()

        val afterSwipe = api.getDiscoverCards(FilterSettings()).getOrThrow()
        assertFalse(afterSwipe.any { it.userId == firstUserId })
        assertFalse(afterSwipe.any { it.userId == secondUserId })

        api.undoSwipe(secondUserId).getOrThrow()
        val afterUndo = api.getDiscoverCards(FilterSettings()).getOrThrow()
        assertTrue(afterUndo.any { it.userId == secondUserId })
        assertFalse(afterUndo.any { it.userId == firstUserId })

        api.resetSessionState()
        val afterLogout = api.getDiscoverCards(FilterSettings()).getOrThrow()
        assertEquals(initial.size, afterLogout.size)
    }

    @Test
    fun refreshFromEmptyStateReloadsStackAndResetsUndo() = runBlocking {
        val initialCards = listOf(sampleCard(0))
        val repo = FakeDiscoverRepository(initialCards)
        val viewModel = DiscoverViewModel(repo, autoInit = false)
        viewModel.performLoadCards()

        viewModel.performPass(initialCards[0])
        assertTrue(viewModel.uiState.value is UiState.Empty)
        assertEquals(0, viewModel.remainingCount.value)
        assertTrue(viewModel.canUndo.value)

        val refreshedCards = listOf(sampleCard(1), sampleCard(2))
        repo.setCards(refreshedCards)
        viewModel.performLoadCards()

        val state = viewModel.uiState.value
        assertTrue(state is UiState.Success)
        assertEquals(refreshedCards, (state as UiState.Success).data)
        assertEquals(0, viewModel.currentIndex.value)
        assertEquals(2, viewModel.remainingCount.value)
        assertFalse(viewModel.canUndo.value)
    }

    @Test
    fun mockApiServiceFiltersByIntentDepartmentAndYearRange() = runBlocking {
        val api = MockApiService()
        val allCards = api.getDiscoverCards(FilterSettings(yearRange = 1..8)).getOrThrow()
        assertTrue(allCards.isNotEmpty())

        val target = allCards.first()
        val matchingFilters = FilterSettings(
            departments = listOf(target.department),
            yearRange = target.year..target.year,
            intent = target.intent
        )
        val filtered = api.getDiscoverCards(matchingFilters).getOrThrow()
        assertTrue(filtered.isNotEmpty())
        assertTrue(filtered.all {
            it.department == target.department &&
                it.year == target.year &&
                it.intent == target.intent
        })

        val impossibleFilters = FilterSettings(
            departments = listOf("NonExistent Department"),
            yearRange = 1..8,
            intent = ""
        )
        val emptyFiltered = api.getDiscoverCards(impossibleFilters).getOrThrow()
        assertTrue(emptyFiltered.isEmpty())
    }

    @Test
    fun defaultFilterSettingsUseYearRangeOneToEightAndResetRestoresDefaults() = runBlocking {
        val defaults = FilterSettings()
        assertEquals(1..8, defaults.yearRange)
        assertTrue(defaults.departments.isEmpty())
        assertEquals("", defaults.intent)

        val repo = FakeDiscoverRepository(listOf(sampleCard(0)))
        val viewModel = DiscoverViewModel(repo, autoInit = false)
        val custom = FilterSettings(
            departments = listOf("Software Engineering"),
            yearRange = 2..4,
            intent = "Study Buddy"
        )
        viewModel.performUpdateFilters(custom)
        assertEquals(custom, viewModel.filters.value)

        viewModel.performUpdateFilters(FilterSettings())
        assertEquals(1..8, viewModel.filters.value.yearRange)
        assertTrue(viewModel.filters.value.departments.isEmpty())
        assertEquals("", viewModel.filters.value.intent)
    }

    @Test
    fun pullToRefreshPreservesSwipeHistoryAndAllowsUndoAfterRefresh() = runBlocking {
        val card0 = sampleCard(0)
        val card1 = sampleCard(1)
        val card2 = sampleCard(2)
        val repo = FakeDiscoverRepository(listOf(card0, card1, card2))
        val viewModel = DiscoverViewModel(repo, autoInit = false)
        viewModel.performLoadCards()

        // Swipe card0
        viewModel.performPass(card0)
        assertTrue(viewModel.canUndo.value)
        assertEquals(2, viewModel.remainingCount.value)

        // Simulate pull-to-refresh excluding already-swiped card0
        repo.setCards(listOf(card1, card2))
        viewModel.performRefreshCards()

        val refreshedState = viewModel.uiState.value as UiState.Success
        assertEquals(listOf(card1, card2), refreshedState.data)
        assertFalse(refreshedState.data.any { it.id == card0.id })
        assertTrue(viewModel.canUndo.value)
        assertEquals(2, viewModel.remainingCount.value)

        // Undo after refresh restores card0 to the top of the refreshed stack
        viewModel.performUndoLastSwipe()
        val afterUndoState = viewModel.uiState.value as UiState.Success
        assertEquals(card0.id, afterUndoState.data[viewModel.currentIndex.value].id)
        assertEquals(3, viewModel.remainingCount.value)
        assertEquals(listOf("user_0"), repo.undoneUserIds)
        assertFalse(viewModel.canUndo.value)
    }

    @Test
    fun mockApiServiceProvidesIncomingLikesAndUpdatesOnLikeBackAndPass() = runBlocking {
        val api = MockApiService()
        val initialLikes = api.getPeopleWhoLikedYou().getOrThrow()
        assertTrue(initialLikes.isNotEmpty())
        assertTrue(initialLikes.none { it.userId in setOf("user_0", "user_1", "user_2", "user_3") })

        val passedUser = initialLikes[0].userId
        api.passProfile(passedUser).getOrThrow()
        assertFalse(api.getPeopleWhoLikedYou().getOrThrow().any { it.userId == passedUser })

        val likedBackUser = initialLikes[1].userId
        val match = api.likeProfile(likedBackUser).getOrThrow()
        assertTrue(match != null)
        assertFalse(api.getPeopleWhoLikedYou().getOrThrow().any { it.userId == likedBackUser })

        api.resetSessionState()
        assertEquals(initialLikes.size, api.getPeopleWhoLikedYou().getOrThrow().size)
    }

    @Test
    fun likeBackAndPassFromLikesYouUpdateListAndDeck() = runBlocking {
        val card1 = sampleCard(1)
        val card4 = sampleCard(4)
        val card6 = sampleCard(6)
        val repo = FakeDiscoverRepository(
            cards = listOf(card4, card6, card1),
            incomingLikes = listOf(card4, card6)
        )
        val viewModel = DiscoverViewModel(repo, autoInit = false)
        viewModel.performLoadCards()

        assertEquals(2, viewModel.peopleWhoLikedYou.value.size)
        assertEquals(3, viewModel.remainingCount.value)

        viewModel.performPassFromLikesYou(card4)
        assertEquals(listOf(card6), viewModel.peopleWhoLikedYou.value)
        assertEquals(2, viewModel.remainingCount.value)
        assertEquals(listOf("user_4"), repo.passedUserIds)

        repo.nextLikeMatch = Match(
            id = "match_6",
            userAId = "current_user",
            userBId = "user_6",
            userName = card6.name,
            userPhotoUrl = "",
            createdAt = 1234L
        )
        viewModel.performLikeBackFromLikesYou(card6)
        assertTrue(viewModel.peopleWhoLikedYou.value.isEmpty())
        assertEquals(1, viewModel.remainingCount.value)
        assertEquals("match_6", viewModel.matchResult.value?.id)
        assertEquals(listOf("user_6"), repo.likedUserIds)
    }

    @Test
    fun supabaseApiServiceDoesNotFallBackToMockIncomingLikes() = runBlocking {
        val mockApi = MockApiService()
        val stubRestApi = Proxy.newProxyInstance(
            SupabaseRestApi::class.java.classLoader,
            arrayOf(SupabaseRestApi::class.java)
        ) { _, method, _ ->
            error("Unexpected network call to ${method.name}")
        } as SupabaseRestApi

        val supabaseApi = SupabaseApiService(
            api = stubRestApi,
            mockApiService = mockApi
        )

        assertTrue(mockApi.getPeopleWhoLikedYou().getOrThrow().isNotEmpty())
        // RPC unavailable (e.g. migration 003 not applied): fail instead of leaking mock likes
        val supabaseLikes = supabaseApi.getPeopleWhoLikedYou()
        assertTrue(supabaseLikes.isFailure)
    }

    @Test
    fun supabaseApiServiceMapsPeopleWhoLikedMeRpcRows() = runBlocking {
        val calledMethods = mutableListOf<String>()
        val stubRestApi = Proxy.newProxyInstance(
            SupabaseRestApi::class.java.classLoader,
            arrayOf(SupabaseRestApi::class.java)
        ) { _, method, _ ->
            calledMethods.add(method.name)
            when (method.name) {
                "getPeopleWhoLikedMe" -> listOf(
                    IncomingLikeDto(
                        id = "a1",
                        name = "Hana",
                        age = 21,
                        department = "Law",
                        year = 2,
                        bio = "Hi",
                        photos = listOf("https://example.com/a1.jpg"),
                        interests = listOf("Books"),
                        intent = "Friends",
                        likedAt = 2L
                    ),
                    // liker hides department and year
                    IncomingLikeDto(id = "b2", name = "Abel", department = "", year = null)
                )
                else -> error("Unexpected network call to ${method.name}")
            }
        } as SupabaseRestApi

        val supabaseApi = SupabaseApiService(api = stubRestApi, mockApiService = MockApiService())
        val likes = supabaseApi.getPeopleWhoLikedYou().getOrThrow()

        assertEquals(listOf("getPeopleWhoLikedMe"), calledMethods)
        assertEquals(listOf("a1", "b2"), likes.map { it.userId })
        assertEquals("https://example.com/a1.jpg", likes[0].photoUrl)
        assertEquals("Law", likes[0].department)
        assertEquals(2, likes[0].year)
        assertEquals("", likes[1].department)
        assertEquals(0, likes[1].year)
        assertTrue(likes[1].interests.isEmpty())
    }

    @Test
    fun actingOnNonTopProfileFromLikesYouUpdatesDeckWhileKeepingTopCard() = runBlocking {
        val card0 = sampleCard(0)
        val card4 = sampleCard(4)
        val card6 = sampleCard(6)
        val repo = FakeDiscoverRepository(
            cards = listOf(card0, card4, card6),
            incomingLikes = listOf(card4, card6)
        )
        val viewModel = DiscoverViewModel(repo, autoInit = false)
        viewModel.performLoadCards()

        // Normal stack swipe ignores non-top cards
        viewModel.performPass(card4)
        assertTrue(repo.passedUserIds.isEmpty())
        assertEquals(3, viewModel.remainingCount.value)

        // Likes-You actions handle non-top cards cleanly while preserving card0 at top
        viewModel.performPassFromLikesYou(card4)
        assertEquals(listOf("user_4"), repo.passedUserIds)
        assertEquals(listOf(card6), viewModel.peopleWhoLikedYou.value)
        assertEquals(2, viewModel.remainingCount.value)
        assertEquals(card0.id, (viewModel.uiState.value as UiState.Success).data[viewModel.currentIndex.value].id)

        repo.nextLikeMatch = Match(
            id = "match_6",
            userAId = "current_user",
            userBId = "user_6",
            userName = card6.name,
            userPhotoUrl = "",
            createdAt = 5678L
        )
        viewModel.performLikeBackFromLikesYou(card6)
        assertEquals(listOf("user_6"), repo.likedUserIds)
        assertTrue(viewModel.peopleWhoLikedYou.value.isEmpty())
        assertEquals(1, viewModel.remainingCount.value)
        assertEquals("match_6", viewModel.matchResult.value?.id)
        assertEquals(card0.id, (viewModel.uiState.value as UiState.Success).data[viewModel.currentIndex.value].id)
    }

    @Test
    fun refreshFailurePreservesExistingStackAndEmitsError() = runBlocking {
        withTimeout(5_000) {
            val cards = listOf(sampleCard(0), sampleCard(1))
            val repo = object : DiscoverRepository {
                override val filterSettings: Flow<FilterSettings> = MutableStateFlow(FilterSettings())
                var failNextLoad = false
                override suspend fun getDiscoverCards(): Result<List<ProfileCard>> =
                    if (failNextLoad) Result.failure(IllegalStateException("Refresh failed"))
                    else Result.success(cards)
                override suspend fun getPeopleWhoLikedYou(): Result<List<ProfileCard>> = Result.success(emptyList())
                override suspend fun likeProfile(card: ProfileCard): Result<Match?> = Result.success(null)
                override suspend fun passProfile(card: ProfileCard): Result<Unit> = Result.success(Unit)
                override suspend fun undoSwipe(card: ProfileCard): Result<Unit> = Result.success(Unit)
                override suspend fun updateFilterSettings(settings: FilterSettings) = Unit
            }
            val viewModel = DiscoverViewModel(repo, autoInit = false)
            viewModel.performLoadCards()

            repo.failNextLoad = true
            var receivedError: String? = null
            val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                receivedError = viewModel.errorMessage.first()
            }

            viewModel.performRefreshCards()
            collector.join()

            assertEquals("Refresh failed", receivedError)
            assertFalse(viewModel.isRefreshing.value)
            assertTrue(viewModel.uiState.value is UiState.Success)
            assertEquals(2, viewModel.remainingCount.value)
        }
    }

    @Test
    fun mockProfilesProvideMetadataForCardPreviewAndDetails() = runBlocking {
        val api = MockApiService()
        val cards = api.getDiscoverCards(FilterSettings()).getOrThrow()
        assertTrue(cards.isNotEmpty())
        assertTrue(cards.all {
            it.name.isNotBlank() &&
                it.department.isNotBlank() &&
                it.year in 1..8 &&
                it.bio.isNotBlank() &&
                it.interests.isNotEmpty()
        })
    }
}
