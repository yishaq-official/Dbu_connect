package com.dbuconnect.presentation.screens.profile

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.dbuconnect.data.api.getValidPhotoUrl
import com.dbuconnect.data.models.NotificationPreferences
import com.dbuconnect.data.models.PrivacySettings
import com.dbuconnect.data.models.User
import com.dbuconnect.presentation.components.DBUChip
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.DbuCardDefaults
import com.dbuconnect.presentation.components.SkeletonBox
import com.dbuconnect.presentation.screens.onboarding.DBULogo
import com.dbuconnect.presentation.theme.*
import com.dbuconnect.presentation.viewmodels.ProfileState
import com.dbuconnect.presentation.viewmodels.ProfileViewModel

@Composable
fun ProfileScreen(
    onNavigateToEditProfile: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToFriends: () -> Unit = {},
    onNavigateToStudyGroups: () -> Unit = {},
    onNavigateToEvents: () -> Unit = {},
    profileUpdatedMessage: String? = null,
    onClearProfileUpdatedMessage: () -> Unit = {},
    onLogout: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(profileUpdatedMessage) {
        val message = profileUpdatedMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onClearProfileUpdatedMessage()
    }

    var showPreviewSheet by remember { mutableStateOf(false) }
    var showNotificationDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    if (showPreviewSheet && state.user != null) {
        PublicProfilePreviewSheet(
            user = state.user!!,
            privacy = state.privacySettings,
            onDismiss = { showPreviewSheet = false },
            onEditProfile = {
                showPreviewSheet = false
                onNavigateToEditProfile()
            }
        )
    }
    if (showNotificationDialog) {
        NotificationPreferencesDialog(onDismiss = { showNotificationDialog = false })
    }
    if (showHelpDialog) {
        HelpSupportDialog(onDismiss = { showHelpDialog = false })
    }
    if (showAboutDialog) {
        AboutDbuConnectDialog(onDismiss = { showAboutDialog = false })
    }
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Logout,
                    contentDescription = null,
                    tint = StatusError
                )
            },
            title = {
                Text(
                    text = "Log Out of DBU Connect?",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "You can sign back in anytime with your email and password.",
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout()
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) {
                    Text("Log Out", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = BackgroundWhite,
            shape = RoundedCornerShape(16.dp)
        )
    }

    ProfileContent(
        state = state,
        isDarkMode = isAppInDarkTheme,
        snackbarHostState = snackbarHostState,
        onPreviewProfile = { if (state.user != null) showPreviewSheet = true },
        onNavigateToEditProfile = onNavigateToEditProfile,
        onNavigateToSettings = onNavigateToSettings,
        onNavigateToFriends = onNavigateToFriends,
        onNavigateToStudyGroups = onNavigateToStudyGroups,
        onNavigateToEvents = onNavigateToEvents,
        onOpenNotifications = { showNotificationDialog = true },
        onToggleDarkMode = { ThemeManager.toggleDarkMode(context) },
        onOpenHelp = { showHelpDialog = true },
        onOpenAbout = { showAboutDialog = true },
        onRequestLogout = { showLogoutDialog = true }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileContent(
    state: ProfileState,
    isDarkMode: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onPreviewProfile: () -> Unit,
    onNavigateToEditProfile: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToFriends: () -> Unit,
    onNavigateToStudyGroups: () -> Unit,
    onNavigateToEvents: () -> Unit,
    onOpenNotifications: () -> Unit,
    onToggleDarkMode: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAbout: () -> Unit,
    onRequestLogout: () -> Unit
) {
    val accentGreen = if (isDarkMode) PrimaryGreenLight else PrimaryGreen

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier.shadow(
                    elevation = 2.dp,
                    spotColor = Color.Black.copy(alpha = 0.05f)
                )
            ) {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = PrimaryGreenContainer,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = PrimaryGreen,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Profile",
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 22.sp
                            )
                        }
                    },
                    actions = {
                        if (state.user != null) {
                            IconButton(onClick = onPreviewProfile) {
                                Icon(
                                    imageVector = Icons.Outlined.Visibility,
                                    contentDescription = "Preview Public Profile",
                                    tint = accentGreen
                                )
                            }
                        }
                        IconButton(onClick = onNavigateToSettings) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings & Privacy",
                                tint = TextSecondary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPrimary)
                )
                HorizontalDivider(color = BorderDefault.copy(alpha = 0.45f))
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        if (state.isLoading && state.user == null) {
            ProfileSkeletonContent(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ProfileHeaderCard(
                    user = state.user,
                    privacy = state.privacySettings,
                    isDarkMode = isDarkMode,
                    onEditProfile = onNavigateToEditProfile
                )

                CampusActivityBar(
                    friendsCount = state.friendsCount,
                    studyGroupsCount = state.studyGroupsCount,
                    eventsGoingCount = state.eventsGoingCount,
                    isDarkMode = isDarkMode,
                    onFriendsClick = onNavigateToFriends,
                    onStudyGroupsClick = onNavigateToStudyGroups,
                    onEventsClick = onNavigateToEvents
                )

                // Section 1: Your Profile
                ProfileSectionLabel("Your Profile")
                DbuCard(contentPadding = PaddingValues(0.dp)) {
                    ProfileMenuRow(
                        icon = Icons.Outlined.Edit,
                        title = "Edit Profile",
                        subtitle = "Photos, bio, academic info & interests",
                        onClick = onNavigateToEditProfile
                    )
                    HorizontalDivider(
                        color = BorderDefault.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    ProfileMenuRow(
                        icon = Icons.Outlined.RemoveRedEye,
                        title = "Preview Public Profile",
                        subtitle = if (state.privacySettings.hideProfile) {
                            "Profile currently hidden from Discover"
                        } else {
                            "See how classmates view your card"
                        },
                        onClick = onPreviewProfile
                    )
                }

                // Section 2: Privacy & Preferences
                ProfileSectionLabel("Privacy & Preferences")
                DbuCard(contentPadding = PaddingValues(0.dp)) {
                    ProfileMenuRow(
                        icon = Icons.Outlined.Shield,
                        title = "Privacy Center & Safety",
                        subtitle = "Visibility, account & blocked users",
                        onClick = onNavigateToSettings
                    )
                    HorizontalDivider(
                        color = BorderDefault.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    ProfileMenuRow(
                        icon = Icons.Outlined.Notifications,
                        title = "Notification Preferences",
                        subtitle = activeNotificationSummary(state.notificationPreferences),
                        onClick = onOpenNotifications
                    )
                    HorizontalDivider(
                        color = BorderDefault.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onToggleDarkMode)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = SurfaceMuted,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isDarkMode) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                                    contentDescription = null,
                                    tint = if (isDarkMode) PrimaryGreenLight else TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Appearance",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            Text(
                                text = if (isDarkMode) "Dark mode enabled" else "Light mode enabled",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = { onToggleDarkMode() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PrimaryGreen,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = BorderDefault
                            )
                        )
                    }
                }

                // Section 3: Support
                ProfileSectionLabel("Support")
                DbuCard(contentPadding = PaddingValues(0.dp)) {
                    ProfileMenuRow(
                        icon = Icons.Outlined.HelpOutline,
                        title = "Help & Support",
                        subtitle = "FAQs, contact campus support & feedback",
                        onClick = onOpenHelp
                    )
                    HorizontalDivider(
                        color = BorderDefault.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    ProfileMenuRow(
                        icon = Icons.Outlined.Info,
                        title = "About DBU Connect",
                        subtitle = "Version 1.0.0 • Debre Berhan University",
                        onClick = onOpenAbout
                    )
                }

                // Log Out button inside outlined card/surface
                OutlinedButton(
                    onClick = onRequestLogout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Log Out",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeaderCard(
    user: User?,
    privacy: PrivacySettings,
    isDarkMode: Boolean,
    onEditProfile: () -> Unit
) {
    val accentGreen = if (isDarkMode) PrimaryGreenLight else PrimaryGreen
    val displayName = user?.name?.takeIf { it.isNotBlank() } ?: "DBU Student"
    val nameWithAge = if (user != null && user.age > 0) "$displayName, ${user.age}" else displayName
    val academicLine = buildAcademicLine(user?.department.orEmpty(), user?.year ?: 0)

    DbuCard(
        elevation = DbuCardDefaults.FeaturedElevation,
        contentPadding = DbuCardDefaults.FeaturedContentPadding
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clickable(onClick = onEditProfile)
            ) {
                AsyncImage(
                    model = getValidPhotoUrl(
                        user?.photos?.firstOrNull(),
                        user?.id.orEmpty(),
                        displayName
                    ),
                    contentDescription = "Profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .border(2.5.dp, accentGreen, CircleShape)
                )
                Surface(
                    modifier = Modifier
                        .size(28.dp)
                        .align(Alignment.BottomEnd),
                    shape = CircleShape,
                    color = PrimaryGreen,
                    shadowElevation = 2.dp,
                    border = BorderStroke(2.dp, BackgroundWhite)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit photo",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = nameWithAge,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = academicLine,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (!user?.email.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = accentGreen,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = user!!.email,
                            fontSize = 12.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    if (!user?.intent.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isDarkMode) PrimaryGreen.copy(alpha = 0.22f) else PrimaryGreenContainer
                        ) {
                            Text(
                                text = user!!.intent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkMode) PrimaryGreenLight else PrimaryGreenDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (privacy.hideProfile) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SurfaceMuted
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VisibilityOff,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Hidden",
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Bio snippet or prompt
        val bioText = user?.bio?.trim().orEmpty()
        Surface(
            onClick = onEditProfile,
            shape = RoundedCornerShape(12.dp),
            color = SurfaceMuted,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (bioText.isNotEmpty()) {
                    bioText
                } else {
                    "Tap to add a short bio so classmates get to know you..."
                },
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = if (bioText.isNotEmpty()) TextPrimary else TextTertiary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }

        if (!user?.interests.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                user!!.interests.forEach { interest ->
                    DBUChip(label = interest, selected = true)
                }
            }
        }

        if ((user?.photos?.size ?: 0) > 1) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                user!!.photos.take(4).forEachIndexed { idx, rawPhoto ->
                    AsyncImage(
                        model = getValidPhotoUrl(rawPhoto, user.id, user.name),
                        contentDescription = "Profile photo ${idx + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (idx == 0) 1.5.dp else 1.dp,
                                color = if (idx == 0) accentGreen else BorderDefault,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable(onClick = onEditProfile)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${user.photos.size} photos",
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun CampusActivityBar(
    friendsCount: Int,
    studyGroupsCount: Int,
    eventsGoingCount: Int,
    isDarkMode: Boolean,
    onFriendsClick: () -> Unit,
    onStudyGroupsClick: () -> Unit,
    onEventsClick: () -> Unit
) {
    val accentGreen = if (isDarkMode) PrimaryGreenLight else PrimaryGreen

    DbuCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CampusStatItem(
                count = friendsCount,
                label = "Friends",
                accentColor = accentGreen,
                onClick = onFriendsClick,
                modifier = Modifier.weight(1f)
            )
            VerticalDivider(
                modifier = Modifier.height(34.dp),
                color = BorderDefault.copy(alpha = 0.6f)
            )
            CampusStatItem(
                count = studyGroupsCount,
                label = "Study Groups",
                accentColor = accentGreen,
                onClick = onStudyGroupsClick,
                modifier = Modifier.weight(1f)
            )
            VerticalDivider(
                modifier = Modifier.height(34.dp),
                color = BorderDefault.copy(alpha = 0.6f)
            )
            CampusStatItem(
                count = eventsGoingCount,
                label = "Events Going",
                accentColor = accentGreen,
                onClick = onEventsClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CampusStatItem(
    count: Int,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = accentColor
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileSectionLabel(title: String) {
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextSecondary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = SurfaceMuted,
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = TextTertiary
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PublicProfilePreviewSheet(
    user: User,
    privacy: PrivacySettings,
    onDismiss: () -> Unit,
    onEditProfile: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val gallery = remember(user.photos, user.id, user.name) {
        if (user.photos.isNotEmpty()) {
            user.photos.map { getValidPhotoUrl(it, user.id, user.name) }
        } else {
            listOf(getValidPhotoUrl(null, user.id, user.name))
        }
    }
    val pagerState = rememberPagerState(pageCount = { gallery.size })
    val isDark = isAppInDarkTheme
    val displayName = user.name.ifBlank { "DBU Student" }
    val titleLine = if (user.age > 0) "$displayName, ${user.age}" else displayName

    val visibleDepartment = if (privacy.showDepartment) user.department else ""
    val visibleYear = if (privacy.showYear) user.year else 0
    val visibleAcademicLine = when {
        visibleDepartment.isNotBlank() && visibleYear > 0 -> "$visibleDepartment • Year $visibleYear"
        visibleDepartment.isNotBlank() -> visibleDepartment
        visibleYear > 0 -> "Year $visibleYear"
        else -> "Academic details hidden by privacy settings"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BackgroundWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Public Discover Preview",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary
                )
                TextButton(onClick = onEditProfile) {
                    Text(
                        text = "Edit",
                        color = if (isDark) PrimaryGreenLight else PrimaryGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (privacy.hideProfile) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusWarning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VisibilityOff,
                            contentDescription = null,
                            tint = StatusWarning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Your profile is currently hidden from Discover. Toggle visibility in Privacy Center to appear again.",
                            fontSize = 12.sp,
                            color = TextPrimary,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    AsyncImage(
                        model = gallery[page],
                        contentDescription = "$displayName's photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (gallery.size > 1) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(gallery.size) { index ->
                            Box(
                                modifier = Modifier
                                    .size(if (pagerState.currentPage == index) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (pagerState.currentPage == index) {
                                            Color.White
                                        } else {
                                            Color.White.copy(alpha = 0.5f)
                                        }
                                    )
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleLine,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = visibleAcademicLine,
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                }
                if (user.intent.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDark) PrimaryGreen.copy(alpha = 0.2f) else PrimaryGreenContainer
                    ) {
                        Text(
                            text = user.intent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) PrimaryGreenLight else PrimaryGreenDark,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (user.bio.isNotBlank()) {
                Text(
                    text = user.bio,
                    fontSize = 14.sp,
                    color = TextPrimary,
                    lineHeight = 20.sp
                )
            }

            if (user.interests.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    user.interests.forEach { interest ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SurfaceMuted
                        ) {
                            Text(
                                text = interest,
                                fontSize = 12.sp,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSkeletonContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        DbuCard(contentPadding = DbuCardDefaults.FeaturedContentPadding) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkeletonBox(modifier = Modifier.size(84.dp), shape = CircleShape)
                Spacer(modifier = Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.65f).height(20.dp))
                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.8f).height(14.dp))
                    SkeletonBox(modifier = Modifier.width(96.dp).height(22.dp))
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            SkeletonBox(modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(12.dp))
        }
        SkeletonBox(modifier = Modifier.fillMaxWidth().height(74.dp), shape = RoundedCornerShape(16.dp))
        SkeletonBox(modifier = Modifier.fillMaxWidth().height(132.dp), shape = RoundedCornerShape(16.dp))
        SkeletonBox(modifier = Modifier.fillMaxWidth().height(190.dp), shape = RoundedCornerShape(16.dp))
    }
}

private fun buildAcademicLine(department: String, year: Int): String = when {
    department.isNotBlank() && year > 0 -> "$department • Year $year"
    department.isNotBlank() -> department
    year > 0 -> "Year $year • Set your department"
    else -> "Set your department & academic year"
}

private fun activeNotificationSummary(prefs: NotificationPreferences): String {
    val enabled = listOf(
        prefs.directMessages,
        prefs.friendRequests,
        prefs.requestAccepted,
        prefs.eventsAndGroups
    ).count { it }
    return when (enabled) {
        4 -> "All categories enabled"
        0 -> "All categories muted"
        else -> "$enabled of 4 categories enabled"
    }
}

private fun previewProfileState(): ProfileState = ProfileState(
    user = User(
        id = "preview-user",
        name = "Abebe Kebede",
        age = 21,
        department = "Computer Science",
        year = 3,
        bio = "Building Android apps at DBU and looking for study partners for Algorithms.",
        photos = listOf("avatar_1", "avatar_2"),
        interests = listOf("Coding", "Coffee", "Football", "Hackathons"),
        intent = "Study Buddy",
        email = "abebe.k@gmail.com",
        isProfileComplete = true
    ),
    privacySettings = PrivacySettings(
        hideProfile = false,
        showDepartment = true,
        showYear = true
    ),
    notificationPreferences = NotificationPreferences(),
    friendsCount = 14,
    studyGroupsCount = 3,
    eventsGoingCount = 5,
    isLoading = false
)

@Preview(name = "Profile Hub Light", showBackground = true)
@Composable
private fun ProfileContentLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        ProfileContent(
            state = previewProfileState(),
            isDarkMode = false,
            onPreviewProfile = {},
            onNavigateToEditProfile = {},
            onNavigateToSettings = {},
            onNavigateToFriends = {},
            onNavigateToStudyGroups = {},
            onNavigateToEvents = {},
            onOpenNotifications = {},
            onToggleDarkMode = {},
            onOpenHelp = {},
            onOpenAbout = {},
            onRequestLogout = {}
        )
    }
}

@Preview(
    name = "Profile Hub Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ProfileContentDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        ProfileContent(
            state = previewProfileState(),
            isDarkMode = true,
            onPreviewProfile = {},
            onNavigateToEditProfile = {},
            onNavigateToSettings = {},
            onNavigateToFriends = {},
            onNavigateToStudyGroups = {},
            onNavigateToEvents = {},
            onOpenNotifications = {},
            onToggleDarkMode = {},
            onOpenHelp = {},
            onOpenAbout = {},
            onRequestLogout = {}
        )
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val privacy = state.privacySettings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundWhite)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        // Top bar with back button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Spacer(modifier = Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Header
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DBULogo()
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Settings & Privacy",
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 24.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "Account",
                fontSize = 13.sp,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderDefault),
                color = BackgroundWhite
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Person, contentDescription = null, tint = TextSecondary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Account", fontSize = 16.sp, color = TextPrimary)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Visibility",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderDefault),
                color = BackgroundWhite
            ) {
                Column {
                    SettingsToggle(
                        icon = Icons.Outlined.Visibility,
                        title = "Hide profile",
                        checked = privacy.hideProfile,
                        onCheckedChange = {
                            viewModel.updatePrivacySetting(privacy.copy(hideProfile = it))
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Safety",
                fontSize = 13.sp,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderDefault),
                color = BackgroundWhite
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Block, contentDescription = null, tint = TextSecondary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Blocked List", fontSize = 16.sp, color = TextPrimary)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Notifications",
                fontSize = 13.sp,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderDefault),
                color = BackgroundWhite
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Notifications, contentDescription = null, tint = TextSecondary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Notification Preferences", fontSize = 16.sp, color = TextPrimary)
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Logout
            TextButton(
                onClick = {
                    viewModel.logout()
                    onLogout()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Log Out",
                    color = StatusError,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun SettingsToggle(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PrimaryGreen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = BorderDefault
            )
        )
    }
}

// ──────────────────── Dialogs ────────────────────

@Composable
private fun NotificationToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Text(text = description, fontSize = 12.sp, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PrimaryGreen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = BorderDefault
            )
        )
    }
}

@Composable
private fun NotificationPreferencesDialog(
    onDismiss: () -> Unit
) {
    var directMessages by remember { mutableStateOf(true) }
    var newMatches by remember { mutableStateOf(true) }
    var eventInvites by remember { mutableStateOf(true) }
    var likesActivity by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Notification Preferences",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NotificationToggleRow(
                    title = "Direct Messages",
                    description = "Get notified when someone sends you a message",
                    checked = directMessages,
                    onCheckedChange = { directMessages = it }
                )
                NotificationToggleRow(
                    title = "New Connections",
                    description = "Get notified when a classmate accepts your connection request",
                    checked = newMatches,
                    onCheckedChange = { newMatches = it }
                )
                NotificationToggleRow(
                    title = "Event Invitations",
                    description = "Get notified about campus events and RSVPs",
                    checked = eventInvites,
                    onCheckedChange = { eventInvites = it }
                )
                NotificationToggleRow(
                    title = "Friend Requests",
                    description = "Get notified when someone sends you a connection request",
                    checked = likesActivity,
                    onCheckedChange = { likesActivity = it }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Save", color = PrimaryGreen, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = BackgroundWhite,
        shape = RoundedCornerShape(16.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HelpSupportDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var feedbackText by remember { mutableStateOf("") }
    var expandedFaqIndex by remember { mutableIntStateOf(-1) }

    val faqs = listOf(
        "How do connections work?" to "Send a connection request from Discover (with an optional intro note). Once the student accepts in Notifications or Requests, you become friends and can chat immediately in the Friends tab.",
        "Can I hide my profile?" to "Yes! Go to the Privacy Center from your profile home page and toggle 'Hide Profile'. You won't appear in Discover, but you can still message existing friends.",
        "How can I report a user?" to "To report someone, tap the three dots in the top-right corner of their profile or chat screen and select Report, or email us at support@dbu.edu.et."
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Help & Support",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // FAQs Section
                Text(
                    text = "Frequently Asked Questions",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryGreen
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    faqs.forEachIndexed { index, (question, answer) ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedFaqIndex = if (expandedFaqIndex == index) -1 else index
                                },
                            colors = CardDefaults.cardColors(containerColor = SurfaceMuted),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = question,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (expandedFaqIndex == index) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (expandedFaqIndex == index) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = answer,
                                        fontSize = 12.sp,
                                        color = TextSecondary,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = BorderDefault)

                // Contact Section
                Text(
                    text = "Contact Support",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryGreen
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Email, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "support@dbu.edu.et", fontSize = 13.sp, color = TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Phone, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "+251 11 284 7799", fontSize = 13.sp, color = TextPrimary)
                    }
                }

                HorizontalDivider(color = BorderDefault)

                // Send Feedback Section
                Text(
                    text = "Send Us Feedback",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryGreen
                )

                OutlinedTextField(
                    value = feedbackText,
                    onValueChange = { feedbackText = it },
                    placeholder = { Text("Tell us how we can improve...", fontSize = 12.sp, color = TextTertiary) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryGreen,
                        unfocusedBorderColor = BorderDefault
                    )
                )

                Button(
                    onClick = {
                        if (feedbackText.isNotBlank()) {
                            Toast.makeText(context, "Thank you for your feedback!", Toast.LENGTH_SHORT).show()
                            feedbackText = ""
                            onDismiss()
                        }
                    },
                    enabled = feedbackText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Submit Feedback", color = Color.White)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = TextSecondary)
            }
        },
        containerColor = BackgroundWhite,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
private fun AboutDbuConnectDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DBULogo()
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "DBU Connect",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Version 1.0.0 (Stable)",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "DBU Connect is the official social connection, matchmaking, and event discovery platform designed specifically for students of Debre Berhan University. Securely verified via university email, the platform enables students to safely network, find study groups, join campus activities, and build meaningful peer-to-peer connections.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = PrimaryGreenContainer),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Built securely with Supabase & Kotlin",
                        fontSize = 12.sp,
                        color = PrimaryGreen,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "© 2026 Debre Berhan University.\nAll rights reserved.",
                    fontSize = 11.sp,
                    color = TextTertiary,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PrimaryGreen, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = BackgroundWhite,
        shape = RoundedCornerShape(16.dp)
    )
}
