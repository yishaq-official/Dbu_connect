package com.dbuconnect.data.repository

import com.dbuconnect.data.api.DBUApiService
import com.dbuconnect.data.datastore.AppDataStore
import com.dbuconnect.data.db.StudyGroupDao
import com.dbuconnect.data.db.StudyGroupInviteDao
import com.dbuconnect.data.db.StudyGroupMessageDao
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.models.StudyGroupInvite
import com.dbuconnect.data.models.StudyGroupInviteCandidate
import com.dbuconnect.data.models.StudyGroupMember
import com.dbuconnect.data.models.StudyGroupMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

enum class StudyGroupViewFilter(val label: String) {
    EXPLORE("Explore"),
    JOINED("Joined"),
    OWNED("Owned")
}

/**
 * Filters [groups] by optional [department], [courseQuery] (matched against courseCode, title, and
 * description), and [joinedOnly] or [viewFilter], preserving owned/joined-first alphabetical order.
 */
fun filterStudyGroups(
    groups: List<StudyGroup>,
    department: String? = null,
    courseQuery: String = "",
    joinedOnly: Boolean = false,
    viewFilter: StudyGroupViewFilter? = null,
    currentUserId: String = ""
): List<StudyGroup> {
    val normalizedDept = department?.trim().orEmpty()
    val normalizedQuery = courseQuery.trim()

    return groups
        .filter { group ->
            val matchesDepartment = normalizedDept.isEmpty() ||
                group.department.equals(normalizedDept, ignoreCase = true)
            val matchesQuery = normalizedQuery.isEmpty() ||
                group.courseCode.contains(normalizedQuery, ignoreCase = true) ||
                group.title.contains(normalizedQuery, ignoreCase = true) ||
                group.description.contains(normalizedQuery, ignoreCase = true)
            val matchesView = when (viewFilter) {
                StudyGroupViewFilter.EXPLORE -> true
                StudyGroupViewFilter.JOINED -> group.isJoined
                StudyGroupViewFilter.OWNED -> currentUserId.isNotBlank() && group.creatorId == currentUserId
                null -> !joinedOnly || group.isJoined
            }
            matchesDepartment && matchesQuery && matchesView
        }
        .sortedWith(
            compareByDescending<StudyGroup> { currentUserId.isNotBlank() && it.creatorId == currentUserId }
                .thenByDescending { it.isJoined }
                .thenBy { it.title.lowercase() }
        )
}

/**
 * Returns an optimistic copy of this [StudyGroup] for joining (`join = true`) or leaving
 * (`join = false`), adjusting [memberCount] safely.
 */
fun StudyGroup.withOptimisticMembership(join: Boolean): StudyGroup = when {
    join && !isJoined -> copy(isJoined = true, memberCount = memberCount + 1)
    !join && isJoined -> copy(isJoined = false, memberCount = (memberCount - 1).coerceAtLeast(0))
    else -> this
}

@Singleton
class StudyGroupRepository @Inject constructor(
    private val api: DBUApiService,
    private val dataStore: AppDataStore,
    private val studyGroupDao: StudyGroupDao,
    private val studyGroupInviteDao: StudyGroupInviteDao,
    private val studyGroupMessageDao: StudyGroupMessageDao
) {
    fun observeStudyGroups(
        department: String? = null,
        courseQuery: String = "",
        joinedOnly: Boolean = false,
        viewFilter: StudyGroupViewFilter? = null,
        currentUserId: String = ""
    ): Flow<List<StudyGroup>> = studyGroupDao.observeStudyGroups()
        .map { groups ->
            filterStudyGroups(
                groups = groups,
                department = department,
                courseQuery = courseQuery,
                joinedOnly = joinedOnly,
                viewFilter = viewFilter,
                currentUserId = currentUserId
            )
        }

    fun observeStudyGroup(id: String): Flow<StudyGroup?> = studyGroupDao.observeStudyGroup(id)

    suspend fun refreshStudyGroups(): Result<List<StudyGroup>> =
        refreshStudyGroupsWithDao(studyGroupDao, api)

    suspend fun createStudyGroup(
        title: String,
        courseCode: String,
        department: String,
        description: String,
        meetingTime: String,
        location: String,
        maxMembers: Int = 8
    ): Result<StudyGroup> {
        val currentUserId = dataStore.userId.first().orEmpty()
        val draft = StudyGroup(
            id = "",
            title = title.trim(),
            courseCode = courseCode.trim().uppercase(),
            department = department.trim(),
            description = description.trim(),
            meetingTime = meetingTime.trim(),
            location = location.trim(),
            creatorId = currentUserId,
            memberCount = 1,
            maxMembers = maxMembers.coerceIn(2, 100),
            isJoined = true
        )
        return createStudyGroupWithDao(draft, studyGroupDao, api)
    }

    suspend fun joinStudyGroup(groupId: String): Result<StudyGroup> =
        performStudyGroupMembershipUpdate(groupId, join = true, studyGroupDao = studyGroupDao, api = api)

    suspend fun leaveStudyGroup(groupId: String): Result<StudyGroup> =
        performStudyGroupMembershipUpdate(groupId, join = false, studyGroupDao = studyGroupDao, api = api)

    suspend fun toggleMembership(group: StudyGroup): Result<StudyGroup> =
        if (group.isJoined) leaveStudyGroup(group.id) else joinStudyGroup(group.id)

    suspend fun getStudyGroupMembers(groupId: String): Result<List<StudyGroupMember>> =
        api.getStudyGroupMembers(groupId)

    suspend fun updateStudyGroup(group: StudyGroup): Result<StudyGroup> {
        val result = api.updateStudyGroup(group)
        result.onSuccess { updated ->
            studyGroupDao.insertStudyGroups(listOf(updated))
        }
        return result
    }

    suspend fun removeStudyGroupMember(groupId: String, userId: String): Result<Unit> {
        val result = api.removeStudyGroupMember(groupId, userId)
        result.onSuccess {
            val current = studyGroupDao.getStudyGroup(groupId)
            if (current != null) {
                studyGroupDao.updateStudyGroup(
                    current.copy(memberCount = (current.memberCount - 1).coerceAtLeast(1))
                )
            }
        }
        return result
    }

    suspend fun transferStudyGroupOwnership(groupId: String, newOwnerId: String): Result<StudyGroup> {
        val result = api.transferStudyGroupOwnership(groupId, newOwnerId)
        result.onSuccess { updated ->
            studyGroupDao.insertStudyGroups(listOf(updated))
        }
        return result
    }

    suspend fun deleteStudyGroup(groupId: String): Result<Unit> {
        val result = api.deleteStudyGroup(groupId)
        result.onSuccess {
            studyGroupDao.deleteStudyGroup(groupId)
        }
        return result
    }

    fun observePendingInvites(): Flow<List<StudyGroupInvite>> =
        studyGroupInviteDao.observePendingInvites()

    suspend fun refreshPendingInvites(): Result<List<StudyGroupInvite>> {
        val result = api.getMyStudyGroupInvites()
        result.onSuccess { invites ->
            studyGroupInviteDao.deleteAll()
            studyGroupInviteDao.insertInvites(invites)
        }
        return result
    }

    suspend fun searchStudentsForInvite(groupId: String, query: String): Result<List<StudyGroupInviteCandidate>> =
        api.searchStudentsForInvite(groupId, query)

    suspend fun sendStudyGroupInvite(groupId: String, targetUserId: String): Result<StudyGroupInvite> =
        api.sendStudyGroupInvite(groupId, targetUserId)

    suspend fun respondStudyGroupInvite(inviteId: String, accept: Boolean): Result<StudyGroupInvite> {
        val result = api.respondStudyGroupInvite(inviteId, accept)
        result.onSuccess {
            studyGroupInviteDao.deleteInvite(inviteId)
            if (accept) {
                refreshStudyGroups()
            }
        }
        return result
    }

    fun observeStudyGroupMessages(groupId: String): Flow<List<StudyGroupMessage>> =
        studyGroupMessageDao.observeMessages(groupId)

    suspend fun refreshStudyGroupMessages(groupId: String): Result<List<StudyGroupMessage>> {
        val result = api.getStudyGroupMessages(groupId)
        result.onSuccess { messages ->
            studyGroupMessageDao.deleteMessagesForGroup(groupId)
            studyGroupMessageDao.insertMessages(messages)
        }
        return result
    }

    suspend fun sendStudyGroupMessage(
        groupId: String,
        text: String,
        replyToId: String? = null,
        mentionedUsernames: List<String> = emptyList()
    ): Result<StudyGroupMessage> {
        val result = api.sendStudyGroupMessage(groupId, text, replyToId, mentionedUsernames)
        result.onSuccess { message ->
            studyGroupMessageDao.insertMessage(message)
        }
        return result
    }

    suspend fun pinStudyGroupMessage(
        groupId: String,
        messageId: String,
        pinned: Boolean
    ): Result<StudyGroupMessage> {
        val result = api.pinStudyGroupMessage(groupId, messageId, pinned)
        result.onSuccess { updated ->
            if (pinned) {
                studyGroupMessageDao.clearPinnedForGroup(groupId)
            }
            studyGroupMessageDao.insertMessage(updated)
        }
        return result
    }
}

internal suspend fun refreshStudyGroupsWithDao(
    studyGroupDao: StudyGroupDao,
    api: DBUApiService
): Result<List<StudyGroup>> {
    val result = api.getStudyGroups()
    result.onSuccess { groups ->
        studyGroupDao.deleteAll()
        studyGroupDao.insertStudyGroups(groups)
    }
    return result
}

internal suspend fun createStudyGroupWithDao(
    draft: StudyGroup,
    studyGroupDao: StudyGroupDao,
    api: DBUApiService
): Result<StudyGroup> {
    if (draft.title.isBlank() || draft.courseCode.isBlank() || draft.department.isBlank() ||
        draft.meetingTime.isBlank() || draft.location.isBlank()
    ) {
        return Result.failure(IllegalArgumentException("Please fill in all required study group fields."))
    }
    val result = api.createStudyGroup(draft)
    result.onSuccess { created ->
        studyGroupDao.insertStudyGroups(listOf(created))
    }
    return result
}

internal suspend fun performStudyGroupMembershipUpdate(
    groupId: String,
    join: Boolean,
    studyGroupDao: StudyGroupDao,
    api: DBUApiService
): Result<StudyGroup> {
    val snapshot = studyGroupDao.getStudyGroup(groupId)
    if (join && snapshot != null && !snapshot.isJoined && snapshot.memberCount >= snapshot.maxMembers) {
        return Result.failure(IllegalStateException("This study group is already full."))
    }

    if (snapshot != null) {
        studyGroupDao.updateStudyGroup(snapshot.withOptimisticMembership(join))
    }

    val result = try {
        if (join) api.joinStudyGroup(groupId) else api.leaveStudyGroup(groupId)
    } catch (cancelled: CancellationException) {
        if (snapshot != null) {
            withContext(NonCancellable) {
                studyGroupDao.updateStudyGroup(snapshot)
            }
        }
        throw cancelled
    } catch (t: Throwable) {
        Result.failure(t)
    }

    result.onSuccess { authoritative ->
        studyGroupDao.insertStudyGroups(listOf(authoritative))
    }.onFailure {
        if (snapshot != null) {
            studyGroupDao.updateStudyGroup(snapshot)
        }
    }
    return result
}
