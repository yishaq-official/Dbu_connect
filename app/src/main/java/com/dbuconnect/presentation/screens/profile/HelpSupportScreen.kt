package com.dbuconnect.presentation.screens.profile

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.dbuconnect.presentation.components.DBUChip
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.PrimaryButton
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.BorderDefault
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.StatusError
import com.dbuconnect.presentation.theme.SurfaceMuted
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.TextTertiary
import com.dbuconnect.presentation.theme.isAppInDarkTheme
import com.dbuconnect.presentation.viewmodels.ProfileViewModel
import kotlinx.coroutines.launch

private const val SUPPORT_EMAIL = "support@dbu.edu.et"
private const val SUPPORT_PHONE = "+251 11 284 7799"
private const val MAX_FEEDBACK_LENGTH = 500

private val feedbackCategories = listOf("Bug Report", "Feature Idea", "Safety", "Other")

private data class SupportFaqItem(
    val topic: String,
    val question: String,
    val answer: String
)

private val supportFaqs = listOf(
    SupportFaqItem(
        topic = "Connections",
        question = "How do friend requests and connections work?",
        answer = "In Discover, send a connection request with an optional intro note. When your classmate accepts from Notifications or Connections -> Requests, you become connected and can message right away."
    ),
    SupportFaqItem(
        topic = "Study Groups",
        question = "How can I create or join a study group?",
        answer = "Open Campus -> Study Groups to filter by department or course and tap Join on any open group, or tap the + button to start a new study group for your course."
    ),
    SupportFaqItem(
        topic = "Events",
        question = "How do campus events and RSVPs work?",
        answer = "Campus Events sort by upcoming time first. Use the All, This Week, My Department, and Going filters to narrow the list, and tap Going to RSVP and update attendee counts."
    ),
    SupportFaqItem(
        topic = "Privacy",
        question = "How do I hide my profile, department, or year?",
        answer = "Open Profile -> Privacy & Settings. You can hide your card from Discover while keeping existing chats, or choose whether your department and academic year appear on Discover."
    ),
    SupportFaqItem(
        topic = "Safety",
        question = "How do I block, unblock, or report a student?",
        answer = "Tap the menu icon on a student's card in Discover or inside Chat to Block or Report. To manage or unblock someone later, go to Privacy & Settings -> Blocked Users."
    )
)

@Composable
fun HelpSupportScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var selectedCategory by remember { mutableStateOf(feedbackCategories.first()) }
    var feedbackText by remember { mutableStateOf("") }

    LaunchedEffect(state.actionMessage) {
        val message = state.actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearActionMessage()
    }

    LaunchedEffect(state.feedbackSubmitted) {
        if (state.feedbackSubmitted) {
            feedbackText = ""
            viewModel.clearFeedbackState()
        }
    }

    HelpSupportContent(
        selectedCategory = selectedCategory,
        feedbackText = feedbackText,
        feedbackError = state.feedbackError,
        isSubmittingFeedback = state.isSubmittingFeedback,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onEmailSupport = {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$SUPPORT_EMAIL")
                putExtra(Intent.EXTRA_SUBJECT, "DBU Connect Support")
            }
            launchIntentOrCopy(
                context = context,
                intent = intent,
                copyLabel = "Support Email",
                copyValue = SUPPORT_EMAIL,
                fallbackMessage = "No email app found — copied $SUPPORT_EMAIL",
                onShowMessage = { msg ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                }
            )
        },
        onCallSupport = {
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = Uri.parse("tel:+251112847799")
            }
            launchIntentOrCopy(
                context = context,
                intent = intent,
                copyLabel = "Support Phone",
                copyValue = SUPPORT_PHONE,
                fallbackMessage = "No phone dialer found — copied $SUPPORT_PHONE",
                onShowMessage = { msg ->
                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                }
            )
        },
        onCategorySelected = { selectedCategory = it },
        onFeedbackChange = { updated ->
            if (updated.length <= MAX_FEEDBACK_LENGTH) {
                feedbackText = updated
                if (state.feedbackError != null) {
                    viewModel.clearFeedbackState()
                }
            }
        },
        onSubmitFeedback = {
            viewModel.submitSupportFeedback(selectedCategory, feedbackText)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HelpSupportContent(
    selectedCategory: String,
    feedbackText: String,
    feedbackError: String?,
    isSubmittingFeedback: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onEmailSupport: () -> Unit,
    onCallSupport: () -> Unit,
    onCategorySelected: (String) -> Unit,
    onFeedbackChange: (String) -> Unit,
    onSubmitFeedback: () -> Unit
) {
    val isDark = isAppInDarkTheme
    val accentGreen = if (isDark) PrimaryGreenLight else PrimaryGreen

    var searchQuery by remember { mutableStateOf("") }
    var expandedIndex by remember { mutableIntStateOf(-1) }

    val filteredFaqs = remember(searchQuery) {
        val query = searchQuery.trim().lowercase()
        if (query.isEmpty()) {
            supportFaqs
        } else {
            supportFaqs.filter { item ->
                item.topic.lowercase().contains(query) ||
                    item.question.lowercase().contains(query) ||
                    item.answer.lowercase().contains(query)
            }
        }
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
                            text = "Help & Support",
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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Contact Campus Support
            ProfileSectionLabel("Contact Campus Support")
            DbuCard(contentPadding = PaddingValues(0.dp)) {
                ContactSupportRow(
                    icon = Icons.Outlined.Email,
                    title = "Email Support",
                    value = SUPPORT_EMAIL,
                    accentGreen = accentGreen,
                    onClick = onEmailSupport
                )
                HorizontalDivider(
                    color = BorderDefault.copy(alpha = 0.45f),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                ContactSupportRow(
                    icon = Icons.Outlined.Phone,
                    title = "Call Student Support",
                    value = SUPPORT_PHONE,
                    accentGreen = accentGreen,
                    onClick = onCallSupport
                )
            }

            // Section 2: Searchable FAQs
            ProfileSectionLabel("Frequently Asked Questions")
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    expandedIndex = -1
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search FAQs (e.g. privacy, events, block)", color = TextTertiary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = TextSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryGreen,
                    unfocusedBorderColor = BorderDefault,
                    focusedContainerColor = BackgroundWhite,
                    unfocusedContainerColor = BackgroundWhite,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )

            DbuCard(contentPadding = PaddingValues(0.dp)) {
                if (filteredFaqs.isEmpty()) {
                    Text(
                        text = "No matching help topics found. You can still send your question below.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    filteredFaqs.forEachIndexed { index, faq ->
                        val isExpanded = expandedIndex == index
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandedIndex = if (isExpanded) -1 else index
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = faq.topic,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accentGreen
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = faq.question,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                                    tint = TextSecondary
                                )
                            }
                            if (isExpanded) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = faq.answer,
                                    fontSize = 13.sp,
                                    color = TextSecondary,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                        if (index < filteredFaqs.lastIndex) {
                            HorizontalDivider(
                                color = BorderDefault.copy(alpha = 0.45f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }

            // Section 3: Send Feedback / Report Issue
            ProfileSectionLabel("Send Feedback or Report Issue")
            DbuCard {
                Text(
                    text = "Category",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    feedbackCategories.forEach { category ->
                        DBUChip(
                            label = category,
                            selected = selectedCategory == category,
                            onClick = { onCategorySelected(category) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = feedbackText,
                    onValueChange = onFeedbackChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp),
                    label = { Text("Message") },
                    placeholder = {
                        Text(
                            "Describe an issue, bug, or idea to improve DBU Connect...",
                            color = TextTertiary
                        )
                    },
                    isError = feedbackError != null,
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = feedbackError.orEmpty(),
                                color = StatusError
                            )
                            Text(
                                text = "${feedbackText.length}/$MAX_FEEDBACK_LENGTH",
                                color = if (feedbackError != null) StatusError else TextSecondary
                            )
                        }
                    },
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryGreen,
                        unfocusedBorderColor = BorderDefault,
                        focusedContainerColor = BackgroundWhite,
                        unfocusedContainerColor = BackgroundWhite,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                PrimaryButton(
                    text = if (isSubmittingFeedback) "Submitting..." else "Submit Feedback",
                    isLoading = isSubmittingFeedback,
                    onClick = onSubmitFeedback
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ContactSupportRow(
    icon: ImageVector,
    title: String,
    value: String,
    accentGreen: Color,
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
                    tint = accentGreen,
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
                text = value,
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = TextTertiary
        )
    }
}

private fun launchIntentOrCopy(
    context: Context,
    intent: Intent,
    copyLabel: String,
    copyValue: String,
    fallbackMessage: String,
    onShowMessage: (String) -> Unit
) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(copyLabel, copyValue))
        onShowMessage(fallbackMessage)
    }
}

@Preview(name = "Help Support Light", showBackground = true)
@Composable
private fun HelpSupportLightPreview() {
    DBUConnectTheme(darkTheme = false) {
        HelpSupportContent(
            selectedCategory = "Bug Report",
            feedbackText = "Events filter resets when switching back?",
            feedbackError = null,
            isSubmittingFeedback = false,
            onBack = {},
            onEmailSupport = {},
            onCallSupport = {},
            onCategorySelected = {},
            onFeedbackChange = {},
            onSubmitFeedback = {}
        )
    }
}

@Preview(
    name = "Help Support Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun HelpSupportDarkPreview() {
    DBUConnectTheme(darkTheme = true) {
        HelpSupportContent(
            selectedCategory = "Feature Idea",
            feedbackText = "",
            feedbackError = null,
            isSubmittingFeedback = false,
            onBack = {},
            onEmailSupport = {},
            onCallSupport = {},
            onCategorySelected = {},
            onFeedbackChange = {},
            onSubmitFeedback = {}
        )
    }
}
