package com.dbuconnect.presentation.screens.discover

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dbuconnect.data.models.ConnectionStatus
import com.dbuconnect.data.models.ProfileCard
import com.dbuconnect.presentation.components.DbuCard
import com.dbuconnect.presentation.components.SkeletonBox
import com.dbuconnect.presentation.components.rememberShimmerBrush
import com.dbuconnect.presentation.theme.BackgroundPrimary
import com.dbuconnect.presentation.theme.DBUConnectTheme
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.PrimaryGreenLight
import com.dbuconnect.presentation.theme.SurfaceMuted
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary
import com.dbuconnect.presentation.theme.isAppInDarkTheme

/** Width of a student card in the horizontal Discover rows. */
internal val DiscoverStudentCardWidth: Dp = 156.dp

/**
 * A student card: round photo (or initial), name, department and year, and the connect button
 * (Connect, Requested, Accept or Message, from the connection status). It is
 * [DiscoverStudentCardWidth] wide by default, for the horizontal rows; pass another width or a
 * weight to size it, for example in a grid.
 */
@Composable
internal fun RecommendedProfileCard(
    student: ProfileCard,
    isPending: Boolean,
    onClick: () -> Unit,
    onConnect: () -> Unit,
    onCancelRequest: () -> Unit,
    onAccept: () -> Unit,
    onMessage: () -> Unit,
    modifier: Modifier = Modifier.width(DiscoverStudentCardWidth)
) {
    val accent = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen

    DbuCard(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StudentPhoto(
                name = student.name,
                photoUrl = student.photoUrl,
                size = 76.dp,
                modifier = Modifier.border(2.dp, accent.copy(alpha = 0.6f), CircleShape)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = student.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            // Two lines are reserved so the buttons line up across a row.
            Text(
                text = formatDiscoverAcademicInfo(student.department, student.year, shortYear = false),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = TextSecondary,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            CompactConnectionButton(
                status = student.connectionStatus,
                isPending = isPending,
                onConnect = onConnect,
                onCancelRequest = onCancelRequest,
                onAccept = onAccept,
                onMessage = onMessage,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** First letter of the student's name, for the photo placeholder; "?" when the name is blank. */
internal fun studentInitial(name: String): String =
    name.trim().firstOrNull()?.uppercase() ?: "?"

/**
 * A round student photo. The student's initial is drawn underneath, so it shows when there
 * is no photo, while it loads, and when it fails to load. The circle is never empty.
 */
@Composable
internal fun StudentPhoto(
    name: String,
    photoUrl: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val accent = if (isAppInDarkTheme) PrimaryGreenLight else PrimaryGreen
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(SurfaceMuted)
            .then(modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = studentInitial(name),
            fontSize = (size.value * 0.37f).sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        AsyncImage(
            model = photoUrl.ifBlank { null },
            contentDescription = "$name's photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    }
}

/** One horizontal row of [RecommendedProfileCard]s; the caller keeps it to at most 10 students. */
@Composable
internal fun DiscoverStudentRow(
    students: List<ProfileCard>,
    keyPrefix: String,
    pendingUserIds: Set<String>,
    onStudentClick: (ProfileCard) -> Unit,
    onConnect: (ProfileCard) -> Unit,
    onCancelRequest: (ProfileCard) -> Unit,
    onAcceptRequest: (ProfileCard) -> Unit,
    onMessage: (ProfileCard) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(end = 8.dp)
    ) {
        items(students, key = { "${keyPrefix}_${it.userId}" }) { student ->
            RecommendedProfileCard(
                student = student,
                isPending = student.userId in pendingUserIds,
                onClick = { onStudentClick(student) },
                onConnect = { onConnect(student) },
                onCancelRequest = { onCancelRequest(student) },
                onAccept = { onAcceptRequest(student) },
                onMessage = { onMessage(student) }
            )
        }
    }
}

/**
 * Placeholder for a student row while the students load. It uses the real card's layout and
 * text sizes, so the row keeps its height and nothing below it moves when the cards arrive.
 */
@Composable
internal fun DiscoverStudentRowSkeleton(
    modifier: Modifier = Modifier,
    cardCount: Int = 3
) {
    val brush = rememberShimmerBrush()
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Loading students" },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(end = 8.dp),
        userScrollEnabled = false
    ) {
        items(cardCount) {
            StudentCardSkeleton(brush = brush)
        }
    }
}

@Composable
private fun StudentCardSkeleton(brush: Brush) {
    DbuCard(
        modifier = Modifier.width(DiscoverStudentCardWidth),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SkeletonBox(modifier = Modifier.size(76.dp), shape = CircleShape, brush = brush)
            Spacer(modifier = Modifier.height(10.dp))
            // Same text styles as RecommendedProfileCard, drawn transparent, so the heights match.
            Text(
                text = " ",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(brush)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = " ",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                minLines = 2,
                maxLines = 2,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(brush)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                // An invisible button reserves the real button's height.
                CompactConnectionButton(
                    status = ConnectionStatus.NONE,
                    isPending = false,
                    onConnect = {},
                    onCancelRequest = {},
                    onAccept = {},
                    onMessage = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(0f)
                )
                SkeletonBox(
                    modifier = Modifier.matchParentSize(),
                    shape = RoundedCornerShape(12.dp),
                    brush = brush
                )
            }
        }
    }
}

private val previewRecommendedStudents = listOf(
    ProfileCard(
        id = "r0",
        userId = "u0",
        photoUrl = "",
        name = "Kirubel Worku",
        age = 21,
        department = "Computer Science",
        year = 3,
        interests = emptyList()
    ),
    ProfileCard(
        id = "r1",
        userId = "u1",
        photoUrl = "",
        name = "Bethlehem Kassahun",
        age = 20,
        department = "Accounting and Finance",
        year = 2,
        interests = emptyList(),
        connectionStatus = ConnectionStatus.REQUEST_SENT
    ),
    ProfileCard(
        id = "r2",
        userId = "u2",
        photoUrl = "",
        name = "Senait Hailu",
        age = 22,
        department = "Law (LLB)",
        year = 4,
        interests = emptyList(),
        connectionStatus = ConnectionStatus.REQUEST_RECEIVED
    )
)

@Composable
private fun RecommendedProfileCardPreviewContent(darkTheme: Boolean) {
    DBUConnectTheme(darkTheme = darkTheme) {
        Surface(color = BackgroundPrimary) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .heightIn(min = 240.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                previewRecommendedStudents.forEach { student ->
                    RecommendedProfileCard(
                        student = student,
                        isPending = false,
                        onClick = {},
                        onConnect = {},
                        onCancelRequest = {},
                        onAccept = {},
                        onMessage = {}
                    )
                }
            }
        }
    }
}

@Preview(name = "Recommended profile cards - light", showBackground = true, widthDp = 520)
@Composable
private fun RecommendedProfileCardLightPreview() {
    RecommendedProfileCardPreviewContent(darkTheme = false)
}

@Preview(
    name = "Recommended profile cards - dark",
    showBackground = true,
    widthDp = 520,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun RecommendedProfileCardDarkPreview() {
    RecommendedProfileCardPreviewContent(darkTheme = true)
}
