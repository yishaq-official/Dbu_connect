package com.dbuconnect.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.ByteArrayOutputStream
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
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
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

    private val cloudinaryClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .callTimeout(300, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun streamUriRequestBody(uri: Uri, contentType: MediaType?, knownLength: Long): RequestBody {
        return object : RequestBody() {
            override fun contentType(): MediaType? = contentType
            override fun contentLength(): Long = if (knownLength > 0L) knownLength else -1L
            override fun writeTo(sink: BufferedSink) {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: error("Could not read selected file")
                inputStream.source().use { source ->
                    sink.writeAll(source)
                }
            }
        }
    }

    private fun compressImageIfNeeded(bytes: ByteArray, mimeType: String, fileName: String): Triple<ByteArray, String, String> {
        if (!mimeType.startsWith("image/", ignoreCase = true) || mimeType.equals("image/gif", ignoreCase = true)) {
            return Triple(bytes, mimeType, fileName)
        }
        // Only compress images larger than 500 KB so small images stay untouched.
        if (bytes.size <= 500 * 1024) {
            return Triple(bytes, mimeType, fileName)
        }
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val maxDim = 1600
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return Triple(bytes, mimeType, fileName)
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            bitmap.recycle()
            val compressed = out.toByteArray()
            if (compressed.isNotEmpty() && compressed.size < bytes.size) {
                val baseName = fileName.substringBeforeLast('.').ifBlank { "image_${System.currentTimeMillis()}" }
                Triple(compressed, "image/jpeg", "$baseName.jpg")
            } else {
                Triple(bytes, mimeType, fileName)
            }
        }.getOrDefault(Triple(bytes, mimeType, fileName))
    }

    private fun resolveDisplayNameAndMime(uri: Uri): Pair<String, String> {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        var displayName: String? = null
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        displayName = cursor.getString(idx)
                    }
                }
            }
        }
        val safeName = displayName?.takeIf { it.isNotBlank() } ?: run {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
            if (!ext.isNullOrBlank()) "upload_${System.currentTimeMillis()}.$ext" else "upload_${System.currentTimeMillis()}"
        }
        return safeName to mimeType
    }

    fun getAttachmentDisplayName(uriString: String): String {
        val uri = Uri.parse(uriString)
        return resolveDisplayNameAndMime(uri).first
    }

    fun getAttachmentType(uriString: String): String {
        val uri = Uri.parse(uriString)
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        return when {
            mime.startsWith("image/") -> "image"
            mime.startsWith("video/") -> "video"
            uriString.contains(".jpg", ignoreCase = true) ||
                uriString.contains(".jpeg", ignoreCase = true) ||
                uriString.contains(".png", ignoreCase = true) ||
                uriString.contains(".webp", ignoreCase = true) ||
                uriString.contains(".gif", ignoreCase = true) -> "image"
            uriString.contains(".mp4", ignoreCase = true) ||
                uriString.contains(".mov", ignoreCase = true) ||
                uriString.contains(".mkv", ignoreCase = true) -> "video"
            else -> "file"
        }
    }

    suspend fun uploadFileToCloudinary(uriString: String, presetName: String = "dbu_chat_uploads"): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            val attachmentType = getAttachmentType(uriString)
            val (fileName, mimeType) = resolveDisplayNameAndMime(uri)
            val maxBytes = if (attachmentType == "video") 50L * 1024L * 1024L else 25L * 1024L * 1024L
            val limitLabel = if (attachmentType == "video") "50 MB" else "25 MB"

            // Read reported size from ContentResolver without loading the whole file into memory.
            var reportedSize = -1L
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }
            }
            if (reportedSize == 0L) {
                error("Selected file is empty")
            }
            if (reportedSize > maxBytes) {
                error("File exceeds the $limitLabel limit")
            }

            // Compress images in memory; stream videos and documents directly to avoid OOM.
            val uploadFileName: String
            val uploadMime: String
            val uploadSizeHint: Long
            val fileBody: RequestBody
            if (attachmentType == "image") {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Could not read selected image")
                if (bytes.isEmpty()) error("Selected image is empty")
                if (bytes.size.toLong() > maxBytes) error("File exceeds the $limitLabel limit")
                val (compressedBytes, compressedMime, compressedName) = compressImageIfNeeded(bytes, mimeType, fileName)
                uploadFileName = compressedName
                uploadMime = compressedMime
                uploadSizeHint = compressedBytes.size.toLong()
                val mediaType = uploadMime.toMediaTypeOrNull() ?: "image/jpeg".toMediaTypeOrNull()
                fileBody = compressedBytes.toRequestBody(mediaType)
            } else {
                uploadFileName = fileName
                uploadMime = mimeType
                uploadSizeHint = reportedSize
                val mediaType = uploadMime.toMediaTypeOrNull() ?: "application/octet-stream".toMediaTypeOrNull()
                fileBody = streamUriRequestBody(uri, mediaType, reportedSize)
            }

            // Route documents (PDF, DOC, ZIP, etc.) to /raw/upload so Cloudinary does not
            // treat PDFs as images (which free accounts often block from delivery with 401).
            val resourcePath = when (attachmentType) {
                "image" -> "image"
                "video" -> "video"
                else -> "raw"
            }

            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", presetName)
                .addFormDataPart("file", uploadFileName, fileBody)
                .build()

            val request = Request.Builder()
                .url("https://api.cloudinary.com/v1_1/de8l6dhzb/$resourcePath/upload")
                .post(requestBody)
                .build()

            try {
                cloudinaryClient.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val detail = runCatching {
                            JSONObject(responseBody).optJSONObject("error")?.optString("message")
                        }.getOrNull().orEmpty()
                        val suffix = if (detail.isNotBlank()) ": $detail" else ""
                        error("Upload failed (${response.code})$suffix")
                    }
                    if (responseBody.isBlank()) {
                        error("Empty response from upload server")
                    }
                    val jsonObject = JSONObject(responseBody)
                    val secureUrl = jsonObject.optString("secure_url")
                    if (secureUrl.isBlank()) {
                        error("Upload response did not include a file URL")
                    }
                    val resourceType = jsonObject.optString("resource_type", resourcePath)
                    val uploadedSize = jsonObject.optLong("bytes", uploadSizeHint.coerceAtLeast(0L))
                        .takeIf { it > 0L } ?: uploadSizeHint.coerceAtLeast(0L)
                    val encodedName = Uri.encode(uploadFileName)
                    "$resourceType|$secureUrl|$uploadedSize|$encodedName"
                }
            } catch (_: SocketTimeoutException) {
                error("Upload timed out. Check your internet connection and try again.")
            }
        }
    }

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
            val deletedIds = dataStore.deletedMessageIds.first()
            val existing = messageDao.getAllMessagesForChatSync(chatId)
            val existingById = existing.associateBy { it.id }
            val pendingLocal = existing.filter { msg ->
                msg.id.startsWith("temp_") &&
                    (msg.status == MessageStatus.SENDING || msg.status == MessageStatus.FAILED) &&
                    msg.id !in deletedIds
            }
            val visibleRemote = messages.filterNot { it.id in deletedIds }
            val desired = visibleRemote + pendingLocal
            val desiredIds = desired.map { it.id }.toSet()

            // Diff-based sync prevents Room from emitting an empty list during polling,
            // eliminating the visible flicker every 3 seconds.
            val toUpsert = desired.filter { msg -> existingById[msg.id] != msg }
            if (toUpsert.isNotEmpty()) {
                messageDao.insertMessages(toUpsert)
            }
            val toDeleteIds = existing.map { it.id }.filter { it !in desiredIds }
            for (staleId in toDeleteIds) {
                messageDao.deleteMessageById(staleId)
            }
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

    suspend fun insertLocalMessage(message: Message) {
        messageDao.insertMessage(message)
    }

    suspend fun deleteLocalMessage(messageId: String) {
        messageDao.deleteMessageById(messageId)
    }

    suspend fun deleteMessage(chatId: String, messageId: String, deleteForBoth: Boolean): Result<Unit> {
        return if (deleteForBoth) {
            val result = api.deleteMessage(messageId, deleteForBoth)
            result.onSuccess {
                messageDao.deleteMessageById(messageId)
            }
            result
        } else {
            dataStore.addDeletedMessageId(messageId)
            messageDao.deleteMessageById(messageId)
            Result.success(Unit)
        }
    }

    suspend fun editMessage(chatId: String, messageId: String, newText: String): Result<Unit> {
        val result = api.editMessage(messageId, newText)
        result.onSuccess {
            messageDao.updateMessageText(messageId, newText)
        }
        return result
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
