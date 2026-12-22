package com.dbuconnect.data.repository

import android.content.Context
import android.net.Uri
import com.dbuconnect.data.api.DBUApiService
import com.dbuconnect.data.api.SupabaseConfig
import com.dbuconnect.data.datastore.AppDataStore
import com.dbuconnect.data.db.*
import com.dbuconnect.data.models.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: DBUApiService,
    private val dataStore: AppDataStore,
    private val userDao: UserDao,
    private val profileCardDao: ProfileCardDao,
    private val matchDao: MatchDao,
    private val messageDao: MessageDao,
    private val eventDao: EventDao,
    private val notificationDao: NotificationDao,
    private val studyGroupDao: StudyGroupDao,
    private val friendRequestDao: FriendRequestDao
) {
    // Auth
    suspend fun login(email: String, password: String): Result<User> {
        val result = api.login(email, password)
        result.onSuccess { user ->
            userDao.insertUser(user)
            dataStore.setLoggedIn(true, user.id)
            dataStore.setProfileComplete(user.isProfileComplete)
        }
        return result
    }

    suspend fun signUp(name: String, email: String, phone: String, password: String): Result<User> {
        val result = api.signUp(name, email, phone, password)
        result.onSuccess { user ->
            userDao.insertUser(user)
            dataStore.setLoggedIn(true, user.id)
            dataStore.setProfileComplete(user.isProfileComplete)
        }
        return result
    }

    suspend fun requestPasswordReset(email: String): Result<com.dbuconnect.data.api.PasswordResetInfo> {
        return api.requestPasswordReset(email)
    }

    suspend fun resetUserPassword(email: String, newPassword: String): Result<Boolean> {
        return api.resetUserPassword(email, newPassword)
    }

    suspend fun logout() {
        dataStore.clearAll()
        userDao.deleteAll()
        matchDao.deleteAll()
        messageDao.deleteAll()
        eventDao.deleteAll()
        profileCardDao.deleteAll()
        notificationDao.deleteAll()
        studyGroupDao.deleteAll()
        friendRequestDao.deleteAll()
    }

    val isLoggedIn: Flow<Boolean> = dataStore.isLoggedIn
    val isProfileComplete: Flow<Boolean> = dataStore.isProfileComplete
    val onboardingCompleted: Flow<Boolean> = dataStore.onboardingCompleted

    suspend fun completeOnboarding() = dataStore.setOnboardingCompleted(true)
    suspend fun setSelectedIntent(intent: String) = dataStore.setSelectedIntent(intent)

    // Profile
    suspend fun getCurrentUser(): User? {
        val userId = dataStore.userId.first() ?: return null
        return userDao.getUser(userId)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeCurrentUser(): Flow<User?> {
        return dataStore.userId.flatMapLatest { id ->
            if (id == null) flowOf(null) else userDao.observeUser(id)
        }
    }

    suspend fun updateProfile(user: User): Result<User> {
        val result = api.updateProfile(user)
        result.onSuccess {
            userDao.updateUser(it)
            dataStore.setProfileComplete(true)
        }
        return result
    }

    // Discover & Connection Requests
    suspend fun getDiscoverCards(): Result<List<ProfileCard>> {
        val filters = dataStore.filterSettings.first()
        val result = api.getDiscoverCards(filters)
        result.onSuccess { cards ->
            val hiddenIds = profileCardDao.getHiddenUserIds().toSet()
            val merged = cards.map { card ->
                if (card.userId in hiddenIds) card.copy(isHidden = true) else card
            }
            profileCardDao.deleteAll()
            profileCardDao.insertCards(merged)
        }
        return result
    }

    fun observeDiscoverCards(): Flow<List<ProfileCard>> = profileCardDao.observeCards()

    suspend fun hideStudent(userId: String) {
        val existing = profileCardDao.getCardByUserId(userId) ?: return
        profileCardDao.updateCard(existing.copy(isHidden = true))
    }

    suspend fun sendFriendRequest(userId: String, note: String = ""): Result<FriendRequest> =
        performSendFriendRequest(
            targetUserId = userId,
            note = note,
            profileCardDao = profileCardDao,
            friendRequestDao = friendRequestDao,
            matchDao = matchDao,
            api = api
        )

    suspend fun cancelFriendRequest(userId: String): Result<Unit> =
        performCancelFriendRequest(
            targetUserId = userId,
            profileCardDao = profileCardDao,
            friendRequestDao = friendRequestDao,
            api = api
        )

    suspend fun respondFriendRequest(requestId: String, accept: Boolean): Result<Match?> =
        performRespondFriendRequest(
            requestId = requestId,
            accept = accept,
            profileCardDao = profileCardDao,
            friendRequestDao = friendRequestDao,
            matchDao = matchDao,
            api = api
        )

    suspend fun refreshFriendRequests(): Result<List<FriendRequest>> {
        val result = api.getFriendRequests()
        result.onSuccess { requests ->
            friendRequestDao.deleteAll()
            friendRequestDao.insertFriendRequests(requests)
        }
        return result
    }

    fun observeFriendRequests(): Flow<List<FriendRequest>> = friendRequestDao.observeFriendRequests()

    fun observeIncomingFriendRequestCount(): Flow<Int> = friendRequestDao.observeIncomingPendingCount()

    suspend fun likeProfile(userId: String): Result<Match?> {
        val reqResult = sendFriendRequest(userId)
        return reqResult.map { req ->
            if (req.status == FriendRequestStatus.ACCEPTED) {
                Match(
                    id = "match_${req.otherUserId}",
                    userAId = req.receiverId,
                    userBId = req.senderId,
                    userName = req.otherUserName,
                    userPhotoUrl = req.otherUserPhotoUrl,
                    createdAt = req.createdAt,
                    isNew = true
                )
            } else {
                null
            }
        }
    }

    suspend fun passProfile(userId: String): Result<Unit> {
        hideStudent(userId)
        return Result.success(Unit)
    }

    // Matches
    suspend fun refreshMatches(): Result<List<Match>> {
        val result = api.getMatches()
        result.onSuccess { matches ->
            matchDao.deleteAll()
            matchDao.insertMatches(matches)
        }
        return result
    }

    fun observeNewMatches(): Flow<List<Match>> = matchDao.observeNewMatches()
    fun observeChats(): Flow<List<Match>> = matchDao.observeChats()
    fun observeAllMatches(): Flow<List<Match>> = matchDao.observeMatches()
    fun observeMatch(matchId: String): Flow<Match?> = matchDao.observeMatch(matchId)

    suspend fun reportUser(userId: String, reason: String, details: String = ""): Result<Unit> {
        return api.reportUser(userId, reason, details)
    }

    suspend fun blockUser(userId: String): Result<Unit> {
        val result = api.blockUser(userId)
        result.onSuccess {
            val card = profileCardDao.getCardByUserId(userId)
            if (card != null) {
                profileCardDao.updateCard(card.copy(isHidden = true))
            }
        }
        return result
    }

    suspend fun getBlockedUsers(): Result<List<BlockedUser>> = api.getBlockedUsers()

    suspend fun unblockUser(userId: String): Result<Unit> {
        val result = api.unblockUser(userId)
        result.onSuccess {
            val card = profileCardDao.getCardByUserId(userId)
            if (card != null && card.isHidden) {
                profileCardDao.updateCard(card.copy(isHidden = false))
            }
        }
        return result
    }

    suspend fun isUsernameAvailable(username: String): Result<Boolean> =
        api.isUsernameAvailable(username)

    suspend fun uploadProfilePhoto(uriString: String): Result<String> {
        val trimmed = uriString.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return Result.success(trimmed)
        }
        if (!SupabaseConfig.isConfigured) {
            return Result.success(trimmed)
        }
        val userId = dataStore.userId.first().orEmpty()
        if (userId.isBlank() || userId == "current_user" || userId == "admin_user") {
            return Result.success(trimmed)
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val image = readPickedImage(trimmed, maxMegabytes = 5, label = "photo")
                api.uploadProfilePhoto(userId, image.bytes, image.mimeType, image.extension).getOrThrow()
            }
        }
    }

    /**
     * Uploads a poster picked for a new event and returns the URL to save on the event.
     * Web URLs are kept as they are. Demo sessions and builds without Supabase keep the
     * local URI, so the poster still shows on this device.
     */
    suspend fun uploadEventPoster(uriString: String): Result<String> {
        val trimmed = uriString.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("No poster selected"))
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return Result.success(trimmed)
        }
        val userId = dataStore.userId.first().orEmpty()
        if (!SupabaseConfig.isConfigured ||
            userId.isBlank() || userId == "current_user" || userId == "admin_user"
        ) {
            return Result.success(trimmed)
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val image = readPickedImage(trimmed, maxMegabytes = 10, label = "poster")
                api.uploadEventPoster(userId, image.bytes, image.mimeType, image.extension).getOrThrow()
            }
        }
    }

    private class PickedImage(val bytes: ByteArray, val mimeType: String, val extension: String)

    /**
     * Reads an image the user picked (a content URI) with its type and file extension.
     * Throws with a readable message when it can't be read or is larger than [maxMegabytes].
     * Call it off the main thread.
     */
    private fun readPickedImage(uriString: String, maxMegabytes: Int, label: String): PickedImage {
        val uri = Uri.parse(uriString)
        val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
        val extension = when {
            mimeType.contains("png", ignoreCase = true) -> "png"
            mimeType.contains("webp", ignoreCase = true) -> "webp"
            else -> "jpg"
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not read selected $label")
        if (bytes.size > maxMegabytes * 1024 * 1024) {
            error("Selected $label exceeds the $maxMegabytes MB limit")
        }
        return PickedImage(bytes, mimeType, extension)
    }

    suspend fun submitSupportFeedback(category: String, message: String): Result<Unit> =
        api.submitSupportFeedback(category, message)

    // Messages
    suspend fun refreshMessages(chatId: String): Result<List<Message>> {
        val result = api.getMessages(chatId)
        result.onSuccess { messages ->
            messageDao.deleteMessagesForChat(chatId)
            messageDao.insertMessages(messages)
        }
        return result
    }

    fun observeMessages(chatId: String): Flow<List<Message>> = messageDao.observeMessages(chatId)

    suspend fun sendMessage(chatId: String, text: String): Result<Message> {
        val result = api.sendMessage(chatId, text)
        result.onSuccess { message ->
            messageDao.insertMessage(message)
        }
        return result
    }

    // Issue #15: update the match row with the last message for immediate list UI update
    suspend fun updateMatchLastMessage(matchId: String, text: String, timestamp: Long) {
        matchDao.updateLastMessage(matchId, text, timestamp)
    }

    // Events
    suspend fun refreshEvents(): Result<List<Event>> {
        val result = api.getEvents()
        result.onSuccess { events ->
            eventDao.deleteAll()
            eventDao.insertEvents(events)
        }
        return result
    }

    fun observeEvents(): Flow<List<Event>> = eventDao.observeEvents()
        .map { events -> partitionAndSortEvents(events).allOrdered }

    fun observeEvent(eventId: String): Flow<Event?> = eventDao.observeEvent(eventId)

    suspend fun createEvent(event: Event): Result<Event> {
        val result = api.createEvent(event)
        result.onSuccess { newEvent ->
            eventDao.insertEvents(listOf(newEvent))
        }
        return result
    }

    suspend fun rsvpEvent(eventId: String, status: RsvpStatus): Result<Event> =
        performOptimisticRsvp(eventId, status, eventDao, api)

    // Privacy & Notification Preferences
    val privacySettings: Flow<PrivacySettings> = dataStore.privacySettings
    val notificationPreferences: Flow<NotificationPreferences> = dataStore.notificationPreferences

    suspend fun updatePrivacySettings(settings: PrivacySettings): Result<Unit> {
        dataStore.updatePrivacySettings(settings)
        return api.updatePrivacy(settings)
    }

    suspend fun updateNotificationPreferences(preferences: NotificationPreferences) {
        dataStore.updateNotificationPreferences(preferences)
    }

    // Filters
    val filterSettings: Flow<FilterSettings> = dataStore.filterSettings

    suspend fun updateFilterSettings(settings: FilterSettings) {
        dataStore.updateFilterSettings(settings)
    }

    // Notifications
    fun observeNotifications(): Flow<List<Notification>> = combine(
        notificationDao.observeNotifications(),
        dataStore.notificationPreferences
    ) { notifications, prefs ->
        filterNotificationsByPreferences(notifications, prefs)
    }

    fun observeUnreadNotificationCount(): Flow<Int> = observeNotifications().map { list ->
        list.count { !it.isRead }
    }

    suspend fun addNotification(notification: Notification) {
        notificationDao.insertNotification(notification)
    }

    suspend fun getNotificationsDirectly(): List<Notification> {
        return notificationDao.getAllNotifications()
    }

    suspend fun refreshNotifications() {
        val result = api.getNotifications()
        result.onSuccess { notifications ->
            notificationDao.deleteAll()
            notificationDao.insertNotifications(notifications)
        }
    }

    suspend fun markNotificationAsRead(id: String) {
        notificationDao.markAsRead(id)
        api.markNotificationAsReadRemote(id)
    }

    suspend fun markAllNotificationsAsRead() {
        val userId = dataStore.userId.first() ?: return
        notificationDao.markAllAsRead()
        api.markAllNotificationsAsReadRemote(userId)
    }

    suspend fun markMessagesAsRead(chatId: String): Result<Unit> {
        val currentUserId = dataStore.userId.first() ?: return Result.failure(Exception("No current user"))
        // Clear locally first for instant UI response
        matchDao.clearUnreadCount(chatId)
        messageDao.markMessagesAsRead(chatId, currentUserId)

        // Also clear unread NEW_MESSAGE notifications for this chat so both tab & bubble update
        notificationDao.getAllNotifications()
            .filter { !it.isRead && it.type == NotificationType.NEW_MESSAGE && it.relatedId == chatId }
            .forEach { notification ->
                notificationDao.markAsRead(notification.id)
                api.markNotificationAsReadRemote(notification.id)
            }

        // Sync with remote server asynchronously
        return api.markMessagesAsRead(chatId, currentUserId)
    }
}

internal suspend fun performOptimisticRsvp(
    eventId: String,
    status: RsvpStatus,
    eventDao: EventDao,
    api: DBUApiService
): Result<Event> {
    val snapshot = eventDao.getEvent(eventId)
    if (snapshot != null) {
        eventDao.updateEvent(snapshot.withOptimisticRsvp(status))
    }

    val result = try {
        api.rsvpEvent(eventId, status)
    } catch (cancelled: CancellationException) {
        if (snapshot != null) {
            withContext(NonCancellable) {
                eventDao.updateEvent(snapshot)
            }
        }
        throw cancelled
    } catch (t: Throwable) {
        Result.failure(t)
    }

    result.onSuccess { authoritativeEvent ->
        eventDao.insertEvents(listOf(authoritativeEvent))
    }.onFailure {
        if (snapshot != null) {
            eventDao.updateEvent(snapshot)
        }
    }
    return result
}

internal suspend fun performSendFriendRequest(
    targetUserId: String,
    note: String,
    profileCardDao: ProfileCardDao,
    friendRequestDao: FriendRequestDao,
    matchDao: MatchDao,
    api: DBUApiService
): Result<FriendRequest> {
    val cardSnapshot = profileCardDao.getCardByUserId(targetUserId)
    if (cardSnapshot?.connectionStatus == ConnectionStatus.REQUEST_RECEIVED &&
        !cardSnapshot.pendingRequestId.isNullOrBlank()
    ) {
        val incomingSnapshot = friendRequestDao.getFriendRequest(cardSnapshot.pendingRequestId)
        val acceptResult = performRespondFriendRequest(
            requestId = cardSnapshot.pendingRequestId,
            accept = true,
            profileCardDao = profileCardDao,
            friendRequestDao = friendRequestDao,
            matchDao = matchDao,
            api = api
        )
        return acceptResult.map {
            (incomingSnapshot ?: FriendRequest(
                id = cardSnapshot.pendingRequestId,
                senderId = targetUserId,
                receiverId = "",
                otherUserId = targetUserId,
                otherUserName = cardSnapshot.name,
                otherUserPhotoUrl = cardSnapshot.photoUrl,
                department = cardSnapshot.department,
                year = cardSnapshot.year
            )).copy(status = FriendRequestStatus.ACCEPTED)
        }
    }

    if (cardSnapshot != null) {
        profileCardDao.updateCard(cardSnapshot.copy(connectionStatus = ConnectionStatus.REQUEST_SENT))
    }

    val result = try {
        api.sendFriendRequest(targetUserId, note)
    } catch (cancelled: CancellationException) {
        if (cardSnapshot != null) {
            withContext(NonCancellable) {
                profileCardDao.updateCard(cardSnapshot)
            }
        }
        throw cancelled
    } catch (t: Throwable) {
        Result.failure(t)
    }

    result.onSuccess { created ->
        if (created.status == FriendRequestStatus.ACCEPTED) {
            friendRequestDao.deleteFriendRequest(created.id)
            if (cardSnapshot != null) {
                profileCardDao.updateCard(
                    cardSnapshot.copy(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        pendingRequestId = null
                    )
                )
            }
            api.getMatches().onSuccess { matches ->
                matchDao.deleteAll()
                matchDao.insertMatches(matches)
            }
        } else {
            friendRequestDao.insertFriendRequest(created)
            if (cardSnapshot != null) {
                profileCardDao.updateCard(
                    cardSnapshot.copy(
                        connectionStatus = ConnectionStatus.REQUEST_SENT,
                        pendingRequestId = created.id
                    )
                )
            }
        }
    }.onFailure {
        if (cardSnapshot != null) {
            profileCardDao.updateCard(cardSnapshot)
        }
    }

    return result
}

internal suspend fun performCancelFriendRequest(
    targetUserId: String,
    profileCardDao: ProfileCardDao,
    friendRequestDao: FriendRequestDao,
    api: DBUApiService
): Result<Unit> {
    val cardSnapshot = profileCardDao.getCardByUserId(targetUserId)
    val requestSnapshot = friendRequestDao.getPendingForUser(targetUserId)

    if (cardSnapshot != null) {
        profileCardDao.updateCard(
            cardSnapshot.copy(
                connectionStatus = ConnectionStatus.NONE,
                pendingRequestId = null
            )
        )
    }
    if (requestSnapshot != null) {
        friendRequestDao.deleteFriendRequest(requestSnapshot.id)
    }

    val result = try {
        api.cancelFriendRequest(targetUserId)
    } catch (cancelled: CancellationException) {
        withContext(NonCancellable) {
            if (cardSnapshot != null) profileCardDao.updateCard(cardSnapshot)
            if (requestSnapshot != null) friendRequestDao.insertFriendRequest(requestSnapshot)
        }
        throw cancelled
    } catch (t: Throwable) {
        Result.failure(t)
    }

    result.onFailure {
        if (cardSnapshot != null) profileCardDao.updateCard(cardSnapshot)
        if (requestSnapshot != null) friendRequestDao.insertFriendRequest(requestSnapshot)
    }
    return result
}

internal suspend fun performRespondFriendRequest(
    requestId: String,
    accept: Boolean,
    profileCardDao: ProfileCardDao,
    friendRequestDao: FriendRequestDao,
    matchDao: MatchDao,
    api: DBUApiService
): Result<Match?> {
    val requestSnapshot = friendRequestDao.getFriendRequest(requestId)
    val cardSnapshot = requestSnapshot?.let { profileCardDao.getCardByUserId(it.otherUserId) }

    friendRequestDao.deleteFriendRequest(requestId)
    if (cardSnapshot != null) {
        profileCardDao.updateCard(
            cardSnapshot.copy(
                connectionStatus = if (accept) ConnectionStatus.CONNECTED else ConnectionStatus.NONE,
                pendingRequestId = null
            )
        )
    }

    val result = try {
        api.respondFriendRequest(requestId, accept)
    } catch (cancelled: CancellationException) {
        withContext(NonCancellable) {
            if (requestSnapshot != null) friendRequestDao.insertFriendRequest(requestSnapshot)
            if (cardSnapshot != null) profileCardDao.updateCard(cardSnapshot)
        }
        throw cancelled
    } catch (t: Throwable) {
        Result.failure(t)
    }

    result.onSuccess { match ->
        if (accept && match != null) {
            matchDao.insertMatch(match)
        }
    }.onFailure {
        if (requestSnapshot != null) friendRequestDao.insertFriendRequest(requestSnapshot)
        if (cardSnapshot != null) profileCardDao.updateCard(cardSnapshot)
    }
    return result
}
