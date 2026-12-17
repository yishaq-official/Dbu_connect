package com.dbuconnect.presentation.screens.profile

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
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
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenContainer
import com.dbuconnect.presentation.theme.PrimaryGreenDark
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.StatusError
import com.dbuconnect.presentation.theme.SurfaceMuted
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.ProfileState
import com.dbuconnect.presentation.viewmodels.ProfileViewModel

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onNavigateToBlockedUsers: () -> Unit,
    onLogout: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPasswordResetDialog by remember { mutableStateOf(false) }
    var showNotificationDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.actionMessage) {
        val message = state.actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearActionMessage()
    }

    if (showPasswordResetDialog) {
        val email = state.user?.email.orEmpty()
        AlertDialog(
            onDismissRequest = { showPasswordResetDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.LockReset,
                    contentDescription = null,
                    tint = PrimaryGreen
                )
            },
            title = {
                Text(
                    text = "Reset Password?",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = if (email.isNotBlank()) {
                        "We'll send a verification code or reset instructions to $email."
                    } else {
                        "No email is associated with this account."
                    },
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPasswordResetDialog = false
                        viewModel.requestPasswordResetForCurrentUser()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                ) {
                    Text("Send Reset Email", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordResetDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
            containerColor = BackgroundWhite,
            shape = RoundedCornerShape(16.dp)
        )
    }

    if (showNotificationDialog) {
        NotificationPreferencesDialog(
            currentPreferences = state.notificationPreferences,
            onSave = { updated -> viewModel.updateNotificationPreferences(updated) },
            onDismiss = { showNotificationDialog = false }
        )
    }

    if (showLogoutDialog) {
        LogoutConfirmationDialog(
            onDismiss = { showLogoutDialog = false },
            onConfirm = {
                showLogoutDialog = false
                viewModel.logout()
                onLogout()
            }
        )
    }

    SettingsContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onRequestPasswordReset = { showPasswordResetDialog = true },
        onPrivacyChange = { updated -> viewModel.updatePrivacySetting(updated) },
        onNavigateToBlockedUsers = onNavigateToBlockedUsers,
        onOpenNotifications = { showNotificationDialog = true },
        onRequestLogout = { showLogoutDialog = true }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    state: ProfileState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onRequestPasswordReset: () -> Unit,
    onPrivacyChange: (PrivacySettings) -> Unit,
    onNavigateToBlockedUsers: () -> Unit,
    onOpenNotifications: () -> Unit,
    onRequestLogout: () -> Unit
) {
    val privacy = state.privacySettings
    val user = state.user
    val isDark = isAppInDarkTheme
    val accentGreen = if (isDark) PrimaryGreenLight else PrimaryGreen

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
                        Text(
                            text = "Privacy & Settings",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Account
            ProfileSectionLabel("Account")
            DbuCard(contentPadding = PaddingValues(0.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = getValidPhotoUrl(
                            user?.photos?.firstOrNull(),
                            user?.id.orEmpty(),
                            user?.name.orEmpty()
                        ),
                        contentDescription = "Account avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user?.name?.ifBlank { "DBU Student" } ?: "DBU Student",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = user?.email?.ifBlank { "Signed in account" } ?: "Signed in account",
                            fontSize = 12.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDark) PrimaryGreen.copy(alpha = 0.22f) else PrimaryGreenContainer
                    ) {
                        Text(
                            text = if (user?.isAdmin == true) "Admin" else "Student",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) PrimaryGreenLight else PrimaryGreenDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                HorizontalDivider(
                    color = BorderDefault.copy(alpha = 0.45f),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                ProfileMenuRow(
                    icon = Icons.Outlined.LockReset,
                    title = "Change / Reset Password",
                    subtitle = "Send a password reset email",
                    onClick = onRequestPasswordReset
                )
            }

            // Section 2: Privacy & Visibility
            ProfileSectionLabel("Privacy & Visibility")
            DbuCard(contentPadding = PaddingValues(0.dp)) {
                SettingsToggleRow(
                    icon = Icons.Outlined.VisibilityOff,
                    title = "Hide my profile from Discover",
                    description = "Stop appearing in Discover while keeping active chats",
                    checked = privacy.hideProfile,
                    accentGreen = accentGreen,
                    onCheckedChange = { checked ->
                        onPrivacyChange(privacy.copy(hideProfile = checked))
                    }
                )
                HorizontalDivider(
                    color = BorderDefault.copy(alpha = 0.45f),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                SettingsToggleRow(
                    icon = Icons.Outlined.School,
                    title = "Show my department on Discover",
                    description = "Let classmates see your academic department",
                    checked = privacy.showDepartment,
                    accentGreen = accentGreen,
                    onCheckedChange = { checked ->
                        onPrivacyChange(privacy.copy(showDepartment = checked))
                    }
                )
                HorizontalDivider(
                    color = BorderDefault.copy(alpha = 0.45f),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                SettingsToggleRow(
                    icon = Icons.Outlined.CalendarToday,
                    title = "Show my academic year on Discover",
                    description = "Display your current study year on your card",
                    checked = privacy.showYear,
                    accentGreen = accentGreen,
                    onCheckedChange = { checked ->
                        onPrivacyChange(privacy.copy(showYear = checked))
                    }
                )
            }

            // Section 3: Safety
            ProfileSectionLabel("Safety")
            DbuCard(contentPadding = PaddingValues(0.dp)) {
                ProfileMenuRow(
                    icon = Icons.Outlined.Block,
                    title = "Blocked Users",
                    subtitle = "View and unblock restricted students",
                    onClick = onNavigateToBlockedUsers
                )
            }

            // Section 4: Notifications
            ProfileSectionLabel("Notifications")
            DbuCard(contentPadding = PaddingValues(0.dp)) {
                ProfileMenuRow(
                    icon = Icons.Outlined.Notifications,
                    title = "Notification Preferences",
                    subtitle = activeNotificationSummary(state.notificationPreferences),
                    onClick = onOpenNotifications
                )
            }

            // Log Out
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
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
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

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    accentGreen: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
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
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) accentGreen else TextSecondary,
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
            Text(
                text = description,
                fontSize = 12.sp,
                color = TextSecondary,
                lineHeight = 16.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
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

private fun previewSettingsState(): ProfileState = ProfileState(
    user = User(
        id = "preview-user",
        name = "Abebe Kebede",
        age = 21,
        department = "Computer Science",
        year = 3,
        bio = "",
        photos = listOf("avatar_1"),
        interests = emptyList(),
        intent = "Friends",
        email = "abebe.k@gmail.com",
        isProfileComplete = true
    ),
    privacySettings = PrivacySettings(
        hideProfile = false,
        showDepartment = true,
        showYear = true
    ),
    notificationPreferences = NotificationPreferences(),
    isLoading = false
)

@Preview(name = "Settings Light", showBackground = true)
@Composable
private fun SettingsLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        SettingsContent(
            state = previewSettingsState(),
            onBack = {},
            onRequestPasswordReset = {},
            onPrivacyChange = {},
            onNavigateToBlockedUsers = {},
            onOpenNotifications = {},
            onRequestLogout = {}
        )
    }
}

@Preview(
    name = "Settings Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun SettingsDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        SettingsContent(
            state = previewSettingsState(),
            onBack = {},
            onRequestPasswordReset = {},
            onPrivacyChange = {},
            onNavigateToBlockedUsers = {},
            onOpenNotifications = {},
            onRequestLogout = {}
        )
    }
}
