package com.dbuconnect.presentation.screens.profile

import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.dbuconnect.data.api.getValidPhotoUrl
import com.dbuconnect.data.models.User
import com.dbuconnect.presentation.components.DBUChip
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.PrimaryButton
import com.dbuconnect.presentation.screens.setup.DBUSelectorBottomSheet
import com.dbuconnect.presentation.screens.setup.collegesDepartments
import com.dbuconnect.presentation.screens.setup.dbuAllInterests
import com.dbuconnect.presentation.screens.setup.getDepartmentDuration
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
import com.dbuconnect.presentation.theme.TextTertiary
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.ProfileState
import com.dbuconnect.presentation.viewmodels.ProfileViewModel

private val editProfileIntents = listOf("Friends", "Study Buddy", "Networking", "Dating")
private const val MAX_PROFILE_PHOTOS = 4
private const val MAX_BIO_LENGTH = 160

@Composable
fun EditProfileScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var replacingSlotIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        viewModel.resetEditFieldsFromUser()
    }

    LaunchedEffect(state.saveSuccess) {
        if (state.saveSuccess) {
            viewModel.clearSaveSuccess()
            onSaved()
        }
    }

    LaunchedEffect(state.error) {
        val message = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val targetIndex = replacingSlotIndex
        replacingSlotIndex = null
        if (uri != null) {
            if (targetIndex != null && targetIndex in state.editPhotos.indices) {
                val updated = state.editPhotos.toMutableList()
                updated[targetIndex] = uri.toString()
                viewModel.updatePhotos(updated)
            } else {
                viewModel.addPhoto(uri.toString())
            }
        }
    }

    EditProfileContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onBack = {
            viewModel.resetEditFieldsFromUser()
            onBack()
        },
        onAddPhotoClick = {
            replacingSlotIndex = null
            photoPickerLauncher.launch("image/*")
        },
        onReplacePhotoClick = { index ->
            replacingSlotIndex = index
            photoPickerLauncher.launch("image/*")
        },
        onRemovePhotoAt = viewModel::removePhotoAt,
        onNameChange = viewModel::updateName,
        onUsernameChange = viewModel::updateUsername,
        onAgeChange = viewModel::updateAge,
        onDepartmentSelected = { dept ->
            viewModel.updateDepartment(dept)
            val maxYears = getDepartmentDuration(dept)
            if (state.editYear > maxYears) {
                viewModel.updateYear(maxYears)
            } else if (state.editYear < 1) {
                viewModel.updateYear(1)
            }
        },
        onClearDepartment = { viewModel.updateDepartment("") },
        onYearSelected = viewModel::updateYear,
        onIntentSelected = viewModel::updateIntent,
        onBioChange = viewModel::updateBio,
        onToggleInterest = viewModel::toggleInterest,
        onSaveClick = { viewModel.saveEditedProfile() }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProfileContent(
    state: ProfileState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onAddPhotoClick: () -> Unit,
    onReplacePhotoClick: (Int) -> Unit,
    onRemovePhotoAt: (Int) -> Unit,
    onNameChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onAgeChange: (Int) -> Unit,
    onDepartmentSelected: (String) -> Unit,
    onClearDepartment: () -> Unit,
    onYearSelected: (Int) -> Unit,
    onIntentSelected: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onToggleInterest: (String) -> Unit,
    onSaveClick: () -> Unit
) {
    val isDark = isAppInDarkTheme
    val accentGreen = if (isDark) PrimaryGreenLight else PrimaryGreen

    var selectedCollege by remember(state.user?.id) {
        mutableStateOf(resolveCollegeForDepartment(state.editDepartment))
    }
    LaunchedEffect(state.editDepartment) {
        if (state.editDepartment.isNotBlank() && selectedCollege.isBlank()) {
            selectedCollege = resolveCollegeForDepartment(state.editDepartment)
        }
    }

    var ageText by remember(state.user?.id) {
        mutableStateOf(if (state.editAge > 0) state.editAge.toString() else "")
    }
    LaunchedEffect(state.editAge) {
        val currentInt = ageText.toIntOrNull() ?: 0
        if (state.editAge > 0 && currentInt != state.editAge) {
            ageText = state.editAge.toString()
        }
    }

    var showCollegeSheet by remember { mutableStateOf(false) }
    var showDepartmentSheet by remember { mutableStateOf(false) }
    var showYearSheet by remember { mutableStateOf(false) }

    val departmentsForCollege = collegesDepartments[selectedCollege].orEmpty()
    val yearDuration = getDepartmentDuration(state.editDepartment)
    val availableYears = (1..yearDuration).toList()

    val intentChoices = remember(state.editIntent) {
        if (state.editIntent.isNotBlank() && !editProfileIntents.contains(state.editIntent)) {
            editProfileIntents + state.editIntent
        } else {
            editProfileIntents
        }
    }
    val allInterestOptions = remember(state.editInterests) {
        (dbuAllInterests + state.editInterests).distinct()
    }

    if (showCollegeSheet) {
        DBUSelectorBottomSheet(
            title = "Select College",
            items = collegesDepartments.keys.toList(),
            onItemSelected = { college ->
                if (college != selectedCollege) {
                    selectedCollege = college
                    onClearDepartment()
                }
            },
            onDismiss = { showCollegeSheet = false }
        )
    }
    if (showDepartmentSheet) {
        DBUSelectorBottomSheet(
            title = "Select Department",
            items = departmentsForCollege,
            onItemSelected = onDepartmentSelected,
            onDismiss = { showDepartmentSheet = false }
        )
    }
    if (showYearSheet) {
        DBUSelectorBottomSheet(
            title = "Select Academic Year",
            items = availableYears.map { "Year $it" },
            onItemSelected = { label ->
                val year = label.substringAfter("Year ").toIntOrNull() ?: 1
                onYearSelected(year)
            },
            onDismiss = { showYearSheet = false }
        )
    }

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
                            text = "Edit Profile",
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
        bottomBar = {
            Surface(
                color = BackgroundWhite,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, BorderDefault.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    PrimaryButton(
                        text = if (state.isSaving) "Saving Changes..." else "Save Changes",
                        isLoading = state.isSaving,
                        onClick = onSaveClick
                    )
                }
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
            // 1. Photos Card
            EditSectionLabel("Photos (${state.editPhotos.size}/$MAX_PROFILE_PHOTOS)")
            DbuCard {
                Text(
                    text = "Tap an empty slot to add a photo, or tap an existing photo to replace it.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (rowIndex in 0..1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            for (colIndex in 0..1) {
                                val slotIndex = rowIndex * 2 + colIndex
                                val photo = state.editPhotos.getOrNull(slotIndex)
                                EditPhotoSlot(
                                    photo = photo,
                                    userId = state.user?.id.orEmpty(),
                                    userName = state.editName.ifBlank { state.user?.name.orEmpty() },
                                    isMain = slotIndex == 0,
                                    accentGreen = accentGreen,
                                    onAddOrReplace = {
                                        if (photo != null) {
                                            onReplacePhotoClick(slotIndex)
                                        } else {
                                            onAddPhotoClick()
                                        }
                                    },
                                    onRemove = { onRemovePhotoAt(slotIndex) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Basic Info Card
            EditSectionLabel("Basic Info")
            DbuCard {
                OutlinedTextField(
                    value = state.editName,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Full Name *") },
                    placeholder = { Text("Your full name", color = TextTertiary) },
                    isError = state.nameError != null,
                    supportingText = state.nameError?.let { { Text(it, color = StatusError) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = editFieldColors()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = state.editUsername,
                    onValueChange = onUsernameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Username *") },
                    prefix = {
                        Text(
                            text = "@",
                            fontWeight = FontWeight.SemiBold,
                            color = accentGreen
                        )
                    },
                    placeholder = { Text("abebe_cs", color = TextTertiary) },
                    isError = state.usernameError != null,
                    supportingText = {
                        when {
                            state.usernameError != null -> Text(state.usernameError, color = StatusError)
                            state.isCheckingUsername -> Text("Checking availability...", color = TextSecondary)
                            state.isUsernameAvailable == true && state.editUsername.isNotBlank() ->
                                Text("@${state.editUsername} is available", color = accentGreen)
                            else -> Text(
                                "Lowercase letters, numbers, and underscores (3–24 chars)",
                                color = TextSecondary
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = editFieldColors()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = ageText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(2)
                        ageText = digits
                        onAgeChange(digits.toIntOrNull() ?: 0)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Age *") },
                    placeholder = { Text("18 - 65", color = TextTertiary) },
                    isError = state.ageError != null,
                    supportingText = state.ageError?.let { { Text(it, color = StatusError) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = editFieldColors()
                )
            }

            // 3. Academic Details Card
            EditSectionLabel("Academic Details")
            DbuCard {
                SelectorFieldBox(
                    value = selectedCollege,
                    label = "College",
                    placeholder = "Select your college",
                    enabled = true,
                    onClick = { showCollegeSheet = true }
                )

                Spacer(modifier = Modifier.height(12.dp))

                SelectorFieldBox(
                    value = state.editDepartment,
                    label = "Department *",
                    placeholder = if (selectedCollege.isBlank()) {
                        "Select college first"
                    } else {
                        "Select your department"
                    },
                    enabled = selectedCollege.isNotBlank(),
                    errorMessage = state.departmentError,
                    onClick = { showDepartmentSheet = true }
                )

                Spacer(modifier = Modifier.height(12.dp))

                SelectorFieldBox(
                    value = if (state.editYear > 0) "Year ${state.editYear}" else "",
                    label = "Academic Year *",
                    placeholder = "Select year",
                    enabled = true,
                    errorMessage = state.yearError,
                    onClick = { showYearSheet = true }
                )
            }

            // 4. Connection Intent & Bio Card
            EditSectionLabel("Looking For & Bio")
            DbuCard {
                Text(
                    text = "Connection Intent",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    intentChoices.forEach { intent ->
                        DBUChip(
                            label = intent,
                            selected = state.editIntent.equals(intent, ignoreCase = true),
                            onClick = { onIntentSelected(intent) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = state.editBio,
                    onValueChange = { value ->
                        if (value.length <= MAX_BIO_LENGTH) {
                            onBioChange(value)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    label = { Text("Bio") },
                    placeholder = {
                        Text(
                            "Share what you're studying, hobbies, or what kind of campus connections you'd enjoy...",
                            color = TextTertiary
                        )
                    },
                    isError = state.bioError != null,
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = state.bioError.orEmpty(),
                                color = StatusError
                            )
                            Text(
                                text = "${state.editBio.length}/$MAX_BIO_LENGTH",
                                color = if (state.bioError != null) StatusError else TextSecondary
                            )
                        }
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = editFieldColors()
                )
            }

            // 5. Interests Card
            EditSectionLabel("Interests (${state.editInterests.size} selected)")
            DbuCard {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allInterestOptions.forEach { interest ->
                        DBUChip(
                            label = interest,
                            selected = state.editInterests.contains(interest),
                            onClick = { onToggleInterest(interest) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun EditSectionLabel(title: String) {
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextSecondary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun EditPhotoSlot(
    photo: String?,
    userId: String,
    userName: String,
    isMain: Boolean,
    accentGreen: Color,
    onAddOrReplace: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isAppInDarkTheme
    val resolvedModel: Any? = remember(photo, userId, userName) {
        when {
            photo.isNullOrBlank() -> null
            photo.startsWith("content://") || photo.startsWith("file://") -> Uri.parse(photo)
            else -> getValidPhotoUrl(photo, userId, userName)
        }
    }

    Box(
        modifier = modifier
            .height(132.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceMuted)
            .border(
                width = if (isMain && resolvedModel != null) 2.dp else 1.dp,
                color = if (isMain && resolvedModel != null) accentGreen else BorderDefault,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onAddOrReplace),
        contentAlignment = Alignment.Center
    ) {
        if (resolvedModel != null) {
            AsyncImage(
                model = resolvedModel,
                contentDescription = if (isMain) "Main profile photo" else "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            if (isMain) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDark) PrimaryGreen else PrimaryGreenContainer,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "Main",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) Color.White else PrimaryGreenDark,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = "Replace photo",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(26.dp)
                    .clickable(onClick = onRemove),
                shape = CircleShape,
                color = StatusError.copy(alpha = 0.92f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove photo",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.AddAPhoto,
                    contentDescription = "Add photo",
                    tint = accentGreen,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isMain) "Main Photo" else "Add Photo",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SelectorFieldBox(
    value: String,
    label: String,
    placeholder: String,
    enabled: Boolean,
    errorMessage: String? = null,
    onClick: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
            placeholder = { Text(placeholder, color = TextTertiary) },
            isError = errorMessage != null,
            supportingText = errorMessage?.let { { Text(it, color = StatusError) } },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    tint = TextSecondary
                )
            },
            shape = RoundedCornerShape(12.dp),
            colors = editFieldColors()
        )
        if (enabled) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(onClick = onClick)
            )
        }
    }
}

@Composable
private fun editFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PrimaryGreen,
    unfocusedBorderColor = BorderDefault,
    focusedContainerColor = BackgroundWhite,
    unfocusedContainerColor = BackgroundWhite,
    disabledContainerColor = SurfaceMuted,
    disabledBorderColor = BorderDefault.copy(alpha = 0.5f),
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)

private fun resolveCollegeForDepartment(department: String): String {
    if (department.isBlank()) return ""
    return collegesDepartments.entries
        .firstOrNull { (_, departments) -> departments.contains(department) }
        ?.key
        .orEmpty()
}

private fun previewEditProfileState(): ProfileState = ProfileState(
    user = User(
        id = "preview-user",
        name = "Abebe Kebede",
        username = "abebe_cs",
        age = 21,
        department = "Computer Science",
        year = 3,
        bio = "Building Android apps at DBU.",
        photos = listOf("avatar_1", "avatar_2"),
        interests = listOf("Technology", "Coffee"),
        intent = "Study Buddy",
        email = "abebe.k@gmail.com",
        isProfileComplete = true
    ),
    editName = "Abebe Kebede",
    editUsername = "abebe_cs",
    editAge = 21,
    editDepartment = "Computer Science",
    editYear = 3,
    editIntent = "Study Buddy",
    editBio = "Building Android apps at DBU.",
    editInterests = listOf("Technology", "Coffee"),
    editPhotos = listOf("avatar_1", "avatar_2"),
    isLoading = false
)

@Preview(name = "Edit Profile Light", showBackground = true)
@Composable
private fun EditProfileLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        EditProfileContent(
            state = previewEditProfileState(),
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onAddPhotoClick = {},
            onReplacePhotoClick = {},
            onRemovePhotoAt = {},
            onNameChange = {},
            onUsernameChange = {},
            onAgeChange = {},
            onDepartmentSelected = {},
            onClearDepartment = {},
            onYearSelected = {},
            onIntentSelected = {},
            onBioChange = {},
            onToggleInterest = {},
            onSaveClick = {}
        )
    }
}

@Preview(
    name = "Edit Profile Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun EditProfileDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        EditProfileContent(
            state = previewEditProfileState(),
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onAddPhotoClick = {},
            onReplacePhotoClick = {},
            onRemovePhotoAt = {},
            onNameChange = {},
            onUsernameChange = {},
            onAgeChange = {},
            onDepartmentSelected = {},
            onClearDepartment = {},
            onYearSelected = {},
            onIntentSelected = {},
            onBioChange = {},
            onToggleInterest = {},
            onSaveClick = {}
        )
    }
}
