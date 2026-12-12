package com.dbuconnect.data.repository

import com.dbuconnect.data.api.DBUApiService
import com.dbuconnect.data.datastore.AppDataStore
import com.dbuconnect.data.db.*
import com.dbuconnect.data.models.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches incoming likes from [remote] and mirrors them into the Room cache.
 * If the remote call fails, falls back to the cached list (when there is one).
 */
internal suspend fun fetchIncomingLikesWithCache(
    remote: suspend () -> Result<List<ProfileCard>>,
    cache: IncomingLikeDao
): Result<List<ProfileCard>> {
    val result = remote()
    result.onSuccess { incoming ->
        cache.deleteAll()
        cache.insertAll(incoming.mapIndexed { index, card -> card.toIncomingLike(index) })
    }
    if (result.isSuccess) return result
    val cached = cache.getAll().map { it.toProfileCard() }
    return if (cached.isNotEmpty()) Result.success(cached) else result
}

interface DiscoverRepository {
    val filterSettings: Flow<FilterSettings>

    /** Issue #8: likes are gated until the profile is complete. */
    val isProfileComplete: Flow<Boolean> get() = flowOf(true)

    suspend fun getDiscoverCards(): Result<List<ProfileCard>>
    suspend fun getPeopleWhoLikedYou(): Result<List<ProfileCard>>
    suspend fun likeProfile(card: ProfileCard): Result<Match?>
    suspend fun passProfile(card: ProfileCard): Result<Unit>
    suspend fun undoSwipe(card: ProfileCard): Result<Unit>
    suspend fun updateFilterSettings(settings: FilterSettings)
}

@Singleton
class AppRepository @Inject constructor(
    private val api: DBUApiService,
    private val dataStore: AppDataStore,
    private val userDao: UserDao,
    private val profileCardDao: ProfileCardDao,
    private val matchDao: MatchDao,
    private val messageDao: MessageDao,
    private val eventDao: EventDao,
    private val notificationDao: NotificationDao,
    private val studyGroupDao: StudyGroupDao,
    private val incomingLikeDao: IncomingLikeDao
) : DiscoverRepository {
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
        api.resetSessionState()
        dataStore.clearAll()
        userDao.deleteAll()
        matchDao.deleteAll()
        messageDao.deleteAll()
        eventDao.deleteAll()
        profileCardDao.deleteAll()
        notificationDao.deleteAll()
        studyGroupDao.deleteAll()
        incomingLikeDao.deleteAll()
    }

    val isLoggedIn: Flow<Boolean> = dataStore.isLoggedIn
    override val isProfileComplete: Flow<Boolean> = dataStore.isProfileComplete
    val isLimitedBrowsing: Flow<Boolean> = dataStore.isLimitedBrowsing
    val onboardingCompleted: Flow<Boolean> = dataStore.onboardingCompleted

    suspend fun completeOnboarding() = dataStore.setOnboardingCompleted(true)
    suspend fun startLimitedBrowsing() = dataStore.setLimitedBrowsing(true)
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

    // Discover
    override suspend fun getDiscoverCards(): Result<List<ProfileCard>> {
        val filters = dataStore.filterSettings.first()
        val result = api.getDiscoverCards(filters)
        result.onSuccess { cards ->
            profileCardDao.deleteAll()
            profileCardDao.insertCards(cards)
        }
        return result
    }

    override suspend fun getPeopleWhoLikedYou(): Result<List<ProfileCard>> {
        val result = fetchIncomingLikesWithCache(
            remote = { api.getPeopleWhoLikedYou() },
            cache = incomingLikeDao
        )
        return result.map { incoming ->
            val matchedUserIds = matchDao.observeMatches()
                .first()
                .flatMap { listOf(it.userAId, it.userBId) }
                .toSet()
            incoming.filter { it.userId !in matchedUserIds }
        }
    }

    fun observeDiscoverCards(): Flow<List<ProfileCard>> = profileCardDao.observeCards()

    override suspend fun likeProfile(card: ProfileCard): Result<Match?> {
        val result = api.likeProfile(card.userId)
        result.onSuccess { match ->
            profileCardDao.deleteCard(card.id)
            incomingLikeDao.deleteByUserId(card.userId)
            match?.let { matchDao.insertMatch(it) }
        }
        return result
    }

    suspend fun likeProfile(userId: String): Result<Match?> {
        val result = api.likeProfile(userId)
        result.onSuccess { match ->
            profileCardDao.deleteCardByUserId(userId)
            incomingLikeDao.deleteByUserId(userId)
            match?.let { matchDao.insertMatch(it) }
        }
        return result
    }

    override suspend fun passProfile(card: ProfileCard): Result<Unit> {
        val result = api.passProfile(card.userId)
        result.onSuccess {
            profileCardDao.deleteCard(card.id)
            incomingLikeDao.deleteByUserId(card.userId)
        }
        return result
    }

    suspend fun passProfile(userId: String): Result<Unit> {
        val result = api.passProfile(userId)
        result.onSuccess {
            profileCardDao.deleteCardByUserId(userId)
            incomingLikeDao.deleteByUserId(userId)
        }
        return result
    }

    override suspend fun undoSwipe(card: ProfileCard): Result<Unit> {
        val result = api.undoSwipe(card.userId)
        result.onSuccess {
            profileCardDao.insertCard(card)
        }
        return result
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
        return api.blockUser(userId)
    }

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

    // Privacy
    val privacySettings: Flow<PrivacySettings> = dataStore.privacySettings

    suspend fun updatePrivacySettings(settings: PrivacySettings) {
        dataStore.updatePrivacySettings(settings)
        api.updatePrivacy(settings)
    }

    // Filters
    override val filterSettings: Flow<FilterSettings> = dataStore.filterSettings

    override suspend fun updateFilterSettings(settings: FilterSettings) {
        dataStore.updateFilterSettings(settings)
    }

    // Notifications
    fun observeNotifications(): Flow<List<Notification>> = notificationDao.observeNotifications()
    fun observeUnreadNotificationCount(): Flow<Int> = notificationDao.observeUnreadCount()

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
