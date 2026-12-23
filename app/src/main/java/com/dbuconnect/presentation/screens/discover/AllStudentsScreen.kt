package com.dbuconnect.presentation.screens.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dbuconnect.presentation.components.EmptyStateView
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.viewmodels.DiscoverViewModel
import com.dbuconnect.presentation.viewmodels.countSharedInterests

/**
 * The full student list behind "See All" on the Discover rows. It shares [DiscoverViewModel]
 * with Discover, so it lists the same students (in the same order) that the rows come from.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllStudentsScreen(
    viewModel: DiscoverViewModel,
    onBack: () -> Unit,
    onMessageStudent: (String) -> Unit,
    onOpenMessages: () -> Unit
) {
    val sections by viewModel.sections.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val pendingUserIds by viewModel.pendingUserIds.collectAsState()
    val friendsByUserId by viewModel.friendsByUserId.collectAsState()
    val connectionFeedback by viewModel.connectionFeedback.collectAsState()
    val students = sections.allMatchingStudents

    var selectedStudentId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedStudent = remember(selectedStudentId, students) {
        selectedStudentId?.let { id -> students.find { it.userId == id } }
    }
    val snackbarHostState = remember { SnackbarHostState() }

    ConnectionFeedbackSnackbarEffect(
        feedback = connectionFeedback,
        snackbarHostState = snackbarHostState,
        onClear = viewModel::clearFeedback,
        onRetry = viewModel::retryConnectRequest
    )

    fun openChat(userId: String) {
        val match = friendsByUserId[userId]
        if (match != null) onMessageStudent(match.id) else onOpenMessages()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (students.isEmpty()) "All Students" else "All Students (${students.size})",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPrimary)
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = BackgroundPrimary
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (students.isEmpty()) {
                item(key = "all_students_empty") {
                    EmptyStateView(
                        icon = Icons.Outlined.PeopleOutline,
                        title = "No students to show yet",
                        description = "Pull to refresh on Discover or check back soon as more DBU students join.",
                        primaryActionText = "Back to Discover",
                        onPrimaryAction = onBack,
                        compact = true
                    )
                }
            }
            items(students, key = { "all_${it.userId}" }) { student ->
                DiscoverDirectoryCard(
                    student = student,
                    sharedInterestsCount = countSharedInterests(student, currentUser),
                    isPending = student.userId in pendingUserIds,
                    onClick = { selectedStudentId = student.userId },
                    onConnect = { viewModel.sendConnectRequest(student) },
                    onCancelRequest = { viewModel.cancelConnectRequest(student) },
                    onAccept = { viewModel.respondToStudentRequest(student, accept = true) },
                    onDecline = { viewModel.respondToStudentRequest(student, accept = false) },
                    onMessage = { openChat(student.userId) },
                    onHide = { viewModel.hideStudent(student.userId) }
                )
            }
        }
    }

    selectedStudent?.let { student ->
        StudentProfileSheet(
            student = student,
            sharedInterestsCount = countSharedInterests(student, currentUser),
            isPending = student.userId in pendingUserIds,
            onDismiss = { selectedStudentId = null },
            onSendRequest = { note -> viewModel.sendConnectRequest(student, note) },
            onCancelRequest = { viewModel.cancelConnectRequest(student) },
            onAcceptRequest = { viewModel.respondToStudentRequest(student, accept = true) },
            onDeclineRequest = {
                viewModel.respondToStudentRequest(student, accept = false)
                selectedStudentId = null
            },
            onMessage = {
                selectedStudentId = null
                openChat(student.userId)
            },
            onHideStudent = {
                viewModel.hideStudent(student.userId)
                selectedStudentId = null
            }
        )
    }
}
