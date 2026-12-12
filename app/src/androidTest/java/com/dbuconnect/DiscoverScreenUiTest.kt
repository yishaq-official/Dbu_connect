package com.dbuconnect

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dbuconnect.data.api.MockApiService
import com.dbuconnect.data.datastore.AppDataStore
import com.dbuconnect.data.db.DBUDatabase
import com.dbuconnect.data.models.FilterSettings
import com.dbuconnect.data.repository.AppRepository
import com.dbuconnect.presentation.screens.discover.DiscoverScreen
import com.dbuconnect.presentation.screens.discover.FiltersScreen
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.viewmodels.DiscoverViewModel
import com.dbuconnect.presentation.viewmodels.NotificationsViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiscoverScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: DBUDatabase
    private lateinit var mockApi: MockApiService
    private lateinit var repository: AppRepository
    private lateinit var discoverViewModel: DiscoverViewModel
    private lateinit var notificationsViewModel: NotificationsViewModel

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, DBUDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dataStore = AppDataStore(context)
        runBlocking { dataStore.updateFilterSettings(FilterSettings()) }
        mockApi = MockApiService()
        repository = AppRepository(
            api = mockApi,
            dataStore = dataStore,
            userDao = db.userDao(),
            profileCardDao = db.profileCardDao(),
            matchDao = db.matchDao(),
            messageDao = db.messageDao(),
            eventDao = db.eventDao(),
            notificationDao = db.notificationDao(),
            studyGroupDao = db.studyGroupDao(),
            incomingLikeDao = db.incomingLikeDao()
        )
        discoverViewModel = DiscoverViewModel(repository)
        notificationsViewModel = NotificationsViewModel(repository)
    }

    @After
    fun tearDown() {
        mockApi.resetSessionState()
        db.close()
    }

    private fun waitForDiscoverLoaded() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("profiles left", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun discoveryCardsOmitCampusModeAndDistanceAndOpenProfileDetails() {
        composeRule.setContent {
            DBUConnectTheme {
                DiscoverScreen(
                    onOpenFilters = {},
                    onMatchFound = {},
                    onNavigateToNotifications = {},
                    viewModel = discoverViewModel,
                    notificationsViewModel = notificationsViewModel
                )
            }
        }
        waitForDiscoverLoaded()

        composeRule.onNodeWithText("Campus\nMode").assertDoesNotExist()
        composeRule.onNodeWithText("km", substring = true).assertDoesNotExist()

        composeRule.onNodeWithContentDescription("View profile details").performClick()
        composeRule.onNodeWithText("About").assertIsDisplayed()
        composeRule.onNodeWithText("Interests").assertIsDisplayed()
    }

    @Test
    fun passLikeUndoAndCounterWorkAndButtonsMeetTouchTargetSize() {
        composeRule.setContent {
            DBUConnectTheme {
                DiscoverScreen(
                    onOpenFilters = {},
                    onMatchFound = {},
                    onNavigateToNotifications = {},
                    viewModel = discoverViewModel,
                    notificationsViewModel = notificationsViewModel
                )
            }
        }
        waitForDiscoverLoaded()

        composeRule.onNodeWithContentDescription("Pass")
            .assertWidthIsAtLeast(72.dp)
            .assertHeightIsAtLeast(72.dp)
        composeRule.onNodeWithContentDescription("Like")
            .assertWidthIsAtLeast(72.dp)
            .assertHeightIsAtLeast(72.dp)

        composeRule.onNodeWithText("Undo").assertIsNotEnabled()
        composeRule.onNodeWithText("10 profiles left").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Pass").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("9 profiles left").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Undo").assertIsEnabled()

        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("10 profiles left").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Undo").assertIsNotEnabled()
    }

    @Test
    fun emptyStateActionsAndNarrowScreenRenderCleanly() {
        runBlocking {
            discoverViewModel.performUpdateFilters(
                FilterSettings(departments = listOf("NonExistent Dept"))
            )
        }

        composeRule.setContent {
            DBUConnectTheme {
                Box(modifier = Modifier.size(width = 320.dp, height = 568.dp)) {
                    DiscoverScreen(
                        onOpenFilters = {},
                        onMatchFound = {},
                        onNavigateToNotifications = {},
                        viewModel = discoverViewModel,
                        notificationsViewModel = notificationsViewModel
                    )
                }
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("No more profiles").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Adjust Filters").assertIsDisplayed()
        composeRule.onNodeWithText("Refresh").assertIsDisplayed()
        composeRule.onNodeWithText("0 profiles left").assertIsDisplayed()
        composeRule.onNodeWithText("Undo").assertIsDisplayed()
    }

    @Test
    fun peopleWhoLikedYouSheetSupportsPassAndLikeBack() {
        composeRule.setContent {
            DBUConnectTheme {
                DiscoverScreen(
                    onOpenFilters = {},
                    onMatchFound = {},
                    onNavigateToNotifications = {},
                    viewModel = discoverViewModel,
                    notificationsViewModel = notificationsViewModel
                )
            }
        }
        waitForDiscoverLoaded()

        composeRule.onNodeWithText("Liked You (4)").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("People Who Liked You").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("People Who Liked You").assertIsDisplayed()

        // Pass a specific incoming admirer and verify they are removed
        composeRule.onNodeWithContentDescription("Pass Senait Hailu").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Liked You (3)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Pass Senait Hailu").assertDoesNotExist()

        // Like Back a specific incoming admirer and verify they are removed
        composeRule.onNodeWithContentDescription("Like Kidist Lemma back").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("Liked You (2)").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Like Kidist Lemma back").assertDoesNotExist()
    }

    @Test
    fun pullToRefreshAndHorizontalSwipeBothRespond() {
        composeRule.setContent {
            DBUConnectTheme {
                DiscoverScreen(
                    onOpenFilters = {},
                    onMatchFound = {},
                    onNavigateToNotifications = {},
                    viewModel = discoverViewModel,
                    notificationsViewModel = notificationsViewModel
                )
            }
        }
        waitForDiscoverLoaded()

        composeRule.onNodeWithText("Gelila Birhanu", substring = true).performTouchInput {
            swipeDown()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("10 profiles left").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Gelila Birhanu", substring = true).performTouchInput {
            swipeRight()
        }
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithText("9 profiles left").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun filtersScreenResetRestoresDefaultState() {
        runBlocking {
            discoverViewModel.performUpdateFilters(
                FilterSettings(departments = listOf("Software Engineering"), yearRange = 2..4, intent = "Study Buddy")
            )
        }

        composeRule.setContent {
            DBUConnectTheme {
                FiltersScreen(
                    onBack = {},
                    viewModel = discoverViewModel
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Reset").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Reset").assertIsEnabled().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            try {
                composeRule.onNodeWithText("Reset").assertIsNotEnabled()
                true
            } catch (_: AssertionError) {
                false
            }
        }
        composeRule.onNodeWithText("Apply Filters").assertIsDisplayed()
    }
}
