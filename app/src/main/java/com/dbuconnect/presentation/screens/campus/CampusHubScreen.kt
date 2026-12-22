package com.dbuconnect.presentation.screens.campus

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.dbuconnect.presentation.screens.events.EventsContent
import com.dbuconnect.presentation.screens.studygroups.StudyGroupsContent
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenContainer
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.components.DbuMainHeader
import com.dbuconnect.presentation.viewmodels.EventsViewModel
import com.dbuconnect.presentation.viewmodels.NotificationsViewModel
import com.dbuconnect.presentation.viewmodels.StudyGroupsViewModel

enum class CampusHubTab(
    val label: String,
    val title: String,
    val icon: ImageVector
) {
    EVENTS(
        label = "Events",
        title = "Campus Events",
        icon = Icons.Outlined.Event
    ),
    STUDY_GROUPS(
        label = "Study Groups",
        title = "Study Groups",
        icon = Icons.Outlined.Groups
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusHubScreen(
    onNavigateToCreateEvent: () -> Unit,
    onNavigateToEditProfile: () -> Unit = {},
    onEventClick: (String) -> Unit = {},
    onNavigateToCreateStudyGroup: (() -> Unit)? = null,
    onOpenStudyGroupChat: (String) -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    createdStudyGroupMessage: String? = null,
    onClearCreatedStudyGroupMessage: () -> Unit = {},
    initialTab: CampusHubTab = CampusHubTab.EVENTS,
    eventsViewModel: EventsViewModel = hiltViewModel(),
    studyGroupsViewModel: StudyGroupsViewModel = hiltViewModel(),
    notificationsViewModel: NotificationsViewModel = hiltViewModel()
) {
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    val currentUser by eventsViewModel.currentUser.collectAsState()
    val unreadNotificationsCount by notificationsViewModel.unreadCount.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        topBar = {
            CampusHubTopBar(
                selectedTab = selectedTab,
                unreadNotificationsCount = unreadNotificationsCount,
                onNavigateToNotifications = onNavigateToNotifications,
                onNavigateToSettings = onNavigateToSettings,
                onSelectTab = { selectedTab = it }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            when (selectedTab) {
                CampusHubTab.EVENTS -> {
                    if (currentUser?.isAdmin == true) {
                        FloatingActionButton(
                            onClick = onNavigateToCreateEvent,
                            containerColor = PrimaryGreen,
                            contentColor = Color.White,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Create Event")
                        }
                    }
                }

                CampusHubTab.STUDY_GROUPS -> {
                    if (onNavigateToCreateStudyGroup != null) {
                        FloatingActionButton(
                            onClick = onNavigateToCreateStudyGroup,
                            containerColor = PrimaryGreen,
                            contentColor = Color.White,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Create Study Group")
                        }
                    }
                }
            }
        },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (selectedTab) {
                CampusHubTab.EVENTS -> {
                    EventsContent(
                        viewModel = eventsViewModel,
                        snackbarHostState = snackbarHostState,
                        onNavigateToEditProfile = onNavigateToEditProfile,
                        onEventClick = onEventClick
                    )
                }

                CampusHubTab.STUDY_GROUPS -> {
                    StudyGroupsContent(
                        viewModel = studyGroupsViewModel,
                        snackbarHostState = snackbarHostState,
                        onNavigateToEditProfile = onNavigateToEditProfile,
                        onOpenStudyGroupChat = onOpenStudyGroupChat,
                        createdGroupMessage = createdStudyGroupMessage,
                        onClearCreatedGroupMessage = onClearCreatedStudyGroupMessage
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampusHubTopBar(
    selectedTab: CampusHubTab,
    unreadNotificationsCount: Int,
    onNavigateToNotifications: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onSelectTab: (CampusHubTab) -> Unit
) {
    DbuMainHeader(
        title = selectedTab.title,
        unreadNotificationsCount = unreadNotificationsCount,
        onNavigateToNotifications = onNavigateToNotifications,
        onNavigateToSettings = onNavigateToSettings,
        icon = if (selectedTab == CampusHubTab.EVENTS) {
            Icons.Outlined.School
        } else {
            Icons.Outlined.Groups
        },
        bottomContent = {
            Surface(color = BackgroundPrimary) {
                Column {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
                    ) {
                        CampusHubTab.entries.forEachIndexed { index, tab ->
                            val isSelected = selectedTab == tab
                            SegmentedButton(
                                selected = isSelected,
                                onClick = { onSelectTab(tab) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = CampusHubTab.entries.size
                                ),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = PrimaryGreen,
                                    activeContentColor = Color.White,
                                    activeBorderColor = PrimaryGreen,
                                    inactiveContainerColor = BackgroundWhite,
                                    inactiveContentColor = TextSecondary,
                                    inactiveBorderColor = BorderDefault
                                ),
                                icon = {
                                    SegmentedButtonDefaults.Icon(
                                        active = isSelected,
                                        inactiveContent = {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(SegmentedButtonDefaults.IconSize)
                                            )
                                        }
                                    )
                                }
                            ) {
                                Text(
                                    text = tab.label,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    color = LocalContentColor.current
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = BorderDefault.copy(alpha = 0.45f))
                }
            }
        }
    )
}

@Preview(name = "Campus Hub Header Light", showBackground = true)
@Composable
private fun CampusHubHeaderLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        CampusHubTopBar(
            selectedTab = CampusHubTab.STUDY_GROUPS,
            unreadNotificationsCount = 2,
            onNavigateToNotifications = {},
            onNavigateToSettings = {},
            onSelectTab = {}
        )
    }
}

@Preview(
    name = "Campus Hub Header Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun CampusHubHeaderDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        CampusHubTopBar(
            selectedTab = CampusHubTab.STUDY_GROUPS,
            unreadNotificationsCount = 2,
            onNavigateToNotifications = {},
            onNavigateToSettings = {},
            onSelectTab = {}
        )
    }
}
