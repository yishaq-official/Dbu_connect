package com.dbuconnect.presentation.screens.discover

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.dbuconnect.data.models.FilterSettings
import com.dbuconnect.data.models.ProfileCard
import com.dbuconnect.presentation.common.UiState
import com.dbuconnect.presentation.components.DBUChip
import com.dbuconnect.presentation.components.DbuCardDefaults
import com.dbuconnect.presentation.components.PrimaryButton
import com.dbuconnect.presentation.components.ProfileGateDialog
import com.dbuconnect.presentation.components.ProfileNudgeBanner
import com.dbuconnect.presentation.components.SecondaryButton
import com.dbuconnect.presentation.theme.*
import com.dbuconnect.presentation.viewmodels.DiscoverViewModel
import com.dbuconnect.presentation.viewmodels.NotificationsViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    onOpenFilters: () -> Unit,
    onMatchFound: (String) -> Unit,
    onNavigateToNotifications: () -> Unit,
    // Issue #8: opens profile setup from the limited-browsing prompt
    onCompleteProfile: () -> Unit = {},
    // Issue #12: opens Edit Profile at the step with the first missing field
    onImproveProfile: (step: Int) -> Unit = { onCompleteProfile() },
    viewModel: DiscoverViewModel = hiltViewModel(),
    notificationsViewModel: NotificationsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val currentIndex by viewModel.currentIndex.collectAsState()
    val matchResult by viewModel.matchResult.collectAsState()
    val unreadNotificationsCount by notificationsViewModel.unreadCount.collectAsState()
    val canUndo by viewModel.canUndo.collectAsState()
    val remainingCount by viewModel.remainingCount.collectAsState()
    val isUpdating by viewModel.isUpdating.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val peopleWhoLikedYou by viewModel.peopleWhoLikedYou.collectAsState()
    val showProfileGate by viewModel.showProfileGate.collectAsState()
    var selectedProfileForDetails by remember { mutableStateOf<ProfileCard?>(null) }
    var isDetailFromLikesYou by remember { mutableStateOf(false) }
    var showLikesYouSheet by remember { mutableStateOf(false) }

    val hasActiveFilters = filters.hasActiveFilters()

    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(matchResult) {
        matchResult?.let { match ->
            onMatchFound(match.id)
            viewModel.clearMatchResult()
        }
    }

    if (showProfileGate) {
        ProfileGateDialog(
            actionDescription = "like profiles and get matches",
            onCompleteProfile = {
                viewModel.dismissProfileGate()
                onCompleteProfile()
            },
            onDismiss = { viewModel.dismissProfileGate() }
        )
    }

    LaunchedEffect(Unit) {
        viewModel.likedNotification.collect { message ->
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.errorMessage.collect { message ->
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = null,
                            tint = PrimaryGreen,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "DBU Connect",
                            fontWeight = FontWeight.Bold,
                            color = PrimaryGreen,
                            fontSize = 20.sp
                        )
                    }
                },
                actions = {
                    BadgedBox(
                        badge = {
                            if (unreadNotificationsCount > 0) {
                                Badge(
                                    containerColor = AccentPink,
                                    contentColor = Color.White
                                ) {
                                    Text(text = "$unreadNotificationsCount")
                                }
                            }
                        },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        IconButton(onClick = onNavigateToNotifications) {
                            Icon(
                                Icons.Outlined.Notifications,
                                contentDescription = "Notifications",
                                tint = TextSecondary
                            )
                        }
                    }
                    BadgedBox(
                        badge = {
                            if (hasActiveFilters) {
                                Badge(containerColor = PrimaryGreen)
                            }
                        },
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        IconButton(onClick = onOpenFilters) {
                            Icon(
                                Icons.Outlined.FilterList,
                                contentDescription = "Filters",
                                tint = if (hasActiveFilters) PrimaryGreen else TextSecondary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundWhite
                )
            )
        },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Issue #12: non-blocking completeness nudge (hidden at 100% or when dismissed)
            ProfileNudgeBanner(onOpenEditProfile = onImproveProfile)

            if (hasActiveFilters) {
                ActiveFiltersStrip(
                    filters = filters,
                    onEditFilters = onOpenFilters,
                    onClearFilters = { viewModel.resetFilters() }
                )
            }

            if (uiState is UiState.Success || uiState is UiState.Empty) {
                DiscoveryStatusBar(
                    remainingCount = remainingCount,
                    likesYouCount = peopleWhoLikedYou.size,
                    canUndo = canUndo,
                    onOpenLikesYou = { showLikesYouSheet = true },
                    onUndo = { viewModel.undoLastSwipe() }
                )
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refreshCards() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (uiState) {
                    is UiState.Loading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = PrimaryGreen
                        )
                    }
                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Failed to load profiles", color = TextSecondary)
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(onClick = { viewModel.loadCards() }) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    is UiState.Empty -> {
                        DiscoverEmptyState(
                            onAdjustFilters = onOpenFilters,
                            onRefresh = { viewModel.loadCards() },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    is UiState.Success -> {
                        val cards = (uiState as UiState.Success<List<ProfileCard>>).data
                        if (currentIndex < cards.size) {
                            val currentCard = cards[currentIndex]
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val viewportHeight = maxHeight
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(viewportHeight)
                                    ) {
                                        SwipeableProfileCard(
                                            card = currentCard,
                                            isBusy = isUpdating,
                                            onLike = { viewModel.likeProfile(currentCard) },
                                            onPass = { viewModel.passProfile(currentCard) },
                                            onShowDetails = {
                                                isDetailFromLikesYou = false
                                                selectedProfileForDetails = currentCard
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedProfileForDetails?.let { detailCard ->
        val openedFromLikesYou = isDetailFromLikesYou
        ProfileDetailBottomSheet(
            card = detailCard,
            onDismiss = {
                selectedProfileForDetails = null
                isDetailFromLikesYou = false
            },
            onPass = {
                selectedProfileForDetails = null
                isDetailFromLikesYou = false
                if (openedFromLikesYou) {
                    viewModel.passFromLikesYou(detailCard)
                } else {
                    viewModel.passProfile(detailCard)
                }
            },
            onLike = {
                selectedProfileForDetails = null
                isDetailFromLikesYou = false
                if (openedFromLikesYou) {
                    viewModel.likeBackFromLikesYou(detailCard)
                } else {
                    viewModel.likeProfile(detailCard)
                }
            }
        )
    }

    if (showLikesYouSheet) {
        PeopleWhoLikedYouBottomSheet(
            profiles = peopleWhoLikedYou,
            isBusy = isUpdating,
            onDismiss = { showLikesYouSheet = false },
            onPass = { card -> viewModel.passFromLikesYou(card) },
            onLikeBack = { card -> viewModel.likeBackFromLikesYou(card) },
            onViewProfile = { card ->
                showLikesYouSheet = false
                isDetailFromLikesYou = true
                selectedProfileForDetails = card
            }
        )
    }
}

private fun FilterSettings.hasActiveFilters(): Boolean =
    departments.isNotEmpty() || yearRange != 1..8 || intent.isNotBlank()

@Composable
private fun ActiveFiltersStrip(
    filters: FilterSettings,
    onEditFilters: () -> Unit,
    onClearFilters: () -> Unit
) {
    val parts = buildList {
        if (filters.departments.isNotEmpty()) {
            add(
                if (filters.departments.size == 1) filters.departments.first()
                else "${filters.departments.size} depts"
            )
        }
        if (filters.yearRange != 1..8) {
            add("Year ${filters.yearRange.first}-${filters.yearRange.last}")
        }
        if (filters.intent.isNotBlank()) {
            add(filters.intent)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = PrimaryGreenContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEditFilters)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.FilterList,
                    contentDescription = null,
                    tint = PrimaryGreenDark,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Active: ${parts.joinToString(" • ")}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = PrimaryGreenDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onClearFilters,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.heightIn(min = 28.dp)
            ) {
                Text(
                    text = "Clear",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PrimaryGreenDark
                )
            }
        }
    }
}

@Composable
private fun DiscoveryStatusBar(
    remainingCount: Int,
    likesYouCount: Int,
    canUndo: Boolean,
    onOpenLikesYou: () -> Unit,
    onUndo: () -> Unit
) {
    val counterLabel = if (remainingCount == 1) {
        "1 profile left"
    } else {
        "$remainingCount profiles left"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Surface(
                shape = RoundedCornerShape(50),
                color = SurfaceMuted
            ) {
                Text(
                    text = counterLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onOpenLikesYou,
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (likesYouCount > 0) AccentPink.copy(alpha = 0.5f) else BorderDefault
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (likesYouCount > 0) AccentPinkContainer else BackgroundWhite,
                    contentColor = if (likesYouCount > 0) AccentPink else TextSecondary
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Icon(
                    imageVector = if (likesYouCount > 0) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "People Who Liked You",
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (likesYouCount > 0) "Liked You ($likesYouCount)" else "Liked You",
                    // Explicit color: the theme typography would otherwise apply TextPrimary,
                    // which turns near-white in dark mode on the fixed light-pink container
                    color = if (likesYouCount > 0) AccentPink else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            OutlinedButton(
                onClick = onUndo,
                enabled = canUndo,
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (canUndo) PrimaryGreen.copy(alpha = 0.5f) else BorderDefault
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = PrimaryGreen,
                    disabledContentColor = TextTertiary
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo last swipe",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Undo",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun SwipeableProfileCard(
    card: ProfileCard,
    isBusy: Boolean,
    onLike: () -> Unit,
    onPass: () -> Unit,
    onShowDetails: () -> Unit
) {
    var offsetX by remember(card.id) { mutableFloatStateOf(0f) }
    var offsetY by remember(card.id) { mutableFloatStateOf(0f) }
    val rotation = offsetX / 40f
    val swipeThreshold = 300f

    // Issue #9: light tick via LocalHapticFeedback, which respects the
    // system's touch-feedback / vibration settings
    val haptic = LocalHapticFeedback.current
    val tick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val likeWithHaptic = { tick(); onLike() }
    val passWithHaptic = { tick(); onPass() }

    val animatedOffsetX by animateFloatAsState(
        targetValue = offsetX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "offsetX"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Card
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .offset { IntOffset(animatedOffsetX.roundToInt(), offsetY.roundToInt()) }
                .graphicsLayer { rotationZ = rotation }
                .pointerInput(card.id, isBusy) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                !isBusy && offsetX > swipeThreshold -> {
                                    onLike()
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                                !isBusy && offsetX < -swipeThreshold -> {
                                    onPass()
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                                else -> {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        },
                        onDragCancel = {
                            offsetX = 0f
                            offsetY = 0f
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        val wasPastThreshold = abs(offsetX) > swipeThreshold
                        offsetX += dragAmount
                        // Tick once each time the drag crosses into LIKE / PASS territory
                        if (!wasPastThreshold && abs(offsetX) > swipeThreshold) tick()
                    }
                }
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = DbuCardDefaults.Shape,
                color = DbuCardDefaults.containerColor(),
                shadowElevation = DbuCardDefaults.FeaturedElevation,
                border = DbuCardDefaults.border()
            ) {
                Box {
                    AsyncImage(
                        model = card.photoUrl,
                        contentDescription = "${card.name}'s photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(DbuCardDefaults.Shape)
                    )

                    // Issue #9: bottom-to-top scrim. Clear over the top of the photo, then
                    // darkening smoothly behind the name, department and bio so white text
                    // stays readable on bright photos. Fixed black (not a theme colour) so it
                    // gives the same contrast in light and dark mode.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.40f to Color.Transparent,
                                    0.60f to Color.Black.copy(alpha = 0.35f),
                                    0.80f to Color.Black.copy(alpha = 0.70f),
                                    1.0f to Color.Black.copy(alpha = 0.90f)
                                )
                            )
                    )

                    // Swipe indicators
                    if (abs(offsetX) > 50) {
                        val isLike = offsetX > 0
                        Surface(
                            modifier = Modifier
                                .padding(24.dp)
                                .align(if (isLike) Alignment.TopStart else Alignment.TopEnd),
                            shape = RoundedCornerShape(8.dp),
                            color = if (isLike) PrimaryGreen.copy(alpha = 0.9f)
                            else StatusError.copy(alpha = 0.9f)
                        ) {
                            Text(
                                text = if (isLike) "LIKE" else "PASS",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        }
                    }

                    // Profile info
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(DbuCardDefaults.FeaturedContentPadding)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${card.name}, ${card.age}",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = card.departmentYearLabel(),
                                    fontSize = 15.sp,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            IconButton(
                                onClick = onShowDetails,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.4f))
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "View profile details",
                                    tint = Color.White
                                )
                            }
                        }

                        if (card.bio.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = card.bio.trim(),
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (card.interests.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                card.interests.take(3).forEach { interest ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.White.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = interest,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            fontSize = 12.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (card.interests.size > 3) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.White.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "+${card.interests.size - 3}",
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            fontSize = 12.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Pass button
            OutlinedIconButton(
                onClick = passWithHaptic,
                enabled = !isBusy,
                modifier = Modifier
                    .size(72.dp)
                    .shadow(elevation = 3.dp, shape = CircleShape),
                shape = CircleShape,
                colors = IconButtonDefaults.outlinedIconButtonColors(
                    containerColor = BackgroundWhite,
                    contentColor = StatusError,
                    disabledContainerColor = BackgroundWhite.copy(alpha = 0.7f),
                    disabledContentColor = TextTertiary
                ),
                border = BorderStroke(1.5.dp, BorderDefault)
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Pass",
                    modifier = Modifier.size(32.dp)
                )
            }

            // Super Like (star) - secondary size
            OutlinedIconButton(
                onClick = likeWithHaptic,
                enabled = !isBusy,
                modifier = Modifier.size(52.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.outlinedIconButtonColors(
                    containerColor = BackgroundWhite
                ),
                border = BorderStroke(1.5.dp, BorderDefault)
            ) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = "Super Like",
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(24.dp)
                )
            }

            // Like button - primary emphasis
            FilledIconButton(
                onClick = likeWithHaptic,
                enabled = !isBusy,
                modifier = Modifier
                    .size(72.dp)
                    .shadow(elevation = 6.dp, shape = CircleShape),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = AccentPink,
                    contentColor = Color.White,
                    disabledContainerColor = AccentPink.copy(alpha = 0.5f),
                    disabledContentColor = Color.White.copy(alpha = 0.7f)
                )
            ) {
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = "Like",
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}

@Composable
private fun DiscoverEmptyState(
    onAdjustFilters: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.size(96.dp),
            shape = CircleShape,
            color = SurfaceMuted
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = PrimaryGreen
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "No more profiles",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "You've seen everyone matching your current preferences. Adjust your filters or refresh to check for new students.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        PrimaryButton(
            text = "Adjust Filters",
            onClick = onAdjustFilters,
            modifier = Modifier.widthIn(max = 260.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        SecondaryButton(
            text = "Refresh",
            onClick = onRefresh,
            modifier = Modifier.widthIn(max = 260.dp)
        )
    }
}

// year <= 0 means the student hides their year (privacy settings)
private fun ProfileCard.departmentYearLabel(): String = listOfNotNull(
    department.takeIf { it.isNotBlank() },
    "Year $year".takeIf { year > 0 }
).joinToString(" • ")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileDetailBottomSheet(
    card: ProfileCard,
    onDismiss: () -> Unit,
    onPass: () -> Unit,
    onLike: () -> Unit
) {
    // Issue #9: same light tick as the main LIKE / PASS buttons
    val haptic = LocalHapticFeedback.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BackgroundWhite,
        dragHandle = { BottomSheetDefaults.DragHandle(color = BorderDefault) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AsyncImage(
                model = card.photoUrl,
                contentDescription = "${card.name}'s photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clip(RoundedCornerShape(16.dp))
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${card.name}, ${card.age}",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Text(
                    text = card.departmentYearLabel(),
                    fontSize = 15.sp,
                    color = TextSecondary
                )

                if (card.intent.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PrimaryGreenContainer
                    ) {
                        Text(
                            text = "Looking for: ${card.intent}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = PrimaryGreenDark,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (card.bio.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "About",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = card.bio.trim(),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = TextSecondary
                    )
                }
            }

            if (card.interests.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Interests",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        card.interests.forEach { interest ->
                            DBUChip(label = interest, selected = true)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SecondaryButton(
                    text = "Pass",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPass()
                    },
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = "Like",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onLike()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeopleWhoLikedYouBottomSheet(
    profiles: List<ProfileCard>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPass: (ProfileCard) -> Unit,
    onLikeBack: (ProfileCard) -> Unit,
    onViewProfile: (ProfileCard) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BackgroundWhite,
        dragHandle = { BottomSheetDefaults.DragHandle(color = BorderDefault) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "People Who Liked You",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Students who already swiped right on you",
                fontSize = 13.sp,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (profiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No pending likes right now. Check back after pulling to refresh!",
                        fontSize = 14.sp,
                        color = TextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(profiles, key = { it.userId }) { profile ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = BackgroundPrimary,
                            border = BorderStroke(1.dp, BorderDefault)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onViewProfile(profile) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = profile.photoUrl,
                                    contentDescription = "${profile.name}'s photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${profile.name}, ${profile.age}",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = profile.departmentYearLabel(),
                                        fontSize = 13.sp,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (profile.intent.isNotBlank()) {
                                        Text(
                                            text = profile.intent,
                                            fontSize = 12.sp,
                                            color = PrimaryGreen,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedIconButton(
                                        onClick = { onPass(profile) },
                                        enabled = !isBusy,
                                        modifier = Modifier.size(40.dp),
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, BorderDefault)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Pass ${profile.name}",
                                            tint = StatusError,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    FilledIconButton(
                                        onClick = { onLikeBack(profile) },
                                        enabled = !isBusy,
                                        modifier = Modifier.size(40.dp),
                                        shape = CircleShape,
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = AccentPink,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Favorite,
                                            contentDescription = "Like ${profile.name} back",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
