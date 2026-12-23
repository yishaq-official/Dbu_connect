package com.dbuconnect.data.api

import com.dbuconnect.data.datastore.AppDataStore
import com.dbuconnect.data.models.BlockedUser
import com.dbuconnect.data.models.Event
import com.dbuconnect.data.models.FilterSettings
import com.dbuconnect.data.models.FriendRequest
import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.Message
import com.dbuconnect.data.models.MessageStatus
import com.dbuconnect.data.models.PrivacySettings
import com.dbuconnect.data.models.ProfileCard
import com.dbuconnect.data.models.RsvpStatus
import com.dbuconnect.data.models.StudyGroup
import com.dbuconnect.data.models.StudyGroupInvite
import com.dbuconnect.data.models.StudyGroupInviteCandidate
import com.dbuconnect.data.models.StudyGroupMember
import com.dbuconnect.data.models.StudyGroupMessage
import com.dbuconnect.data.models.User
import com.dbuconnect.data.models.Notification
import com.dbuconnect.data.models.NotificationType
import com.dbuconnect.data.models.normalizeUsername
import com.dbuconnect.data.models.suggestUsernameFromName
import com.dbuconnect.data.models.validateUsernameFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SupabaseApiService @Inject constructor(
    private val api: SupabaseRestApi,
    private val dataStore: AppDataStore,
    private val mockApiService: MockApiService,
    private val okHttpClient: OkHttpClient
) : DBUApiService {

    override suspend fun login(email: String, password: String): Result<User> = runCatching {
        val auth = api.login(EmailPasswordRequest(email, password))
        dataStore.setAuthToken(auth.accessToken)
        dataStore.setRefreshToken(auth.refreshToken)

        val authUser = auth.user ?: error("Supabase did not return a user")
        api.getProfiles(idFilter = "eq.${authUser.id}")
            .firstOrNull()
            ?.toUser()
            ?: createProfileFromAuth(authUser, phone = "")
    }

    override suspend fun signUp(
        name: String,
        email: String,
        phone: String,
        password: String
    ): Result<User> = runCatching {
        // Attempt signup
        val authResult = runCatching {
            api.signUp(
                SignUpRequest(
                    email = email,
                    password = password,
                    data = mapOf(
                        "name" to name,
                        "phone" to phone
                    )
                )
            )
        }
        
        // Always attempt login immediately since the DB trigger auto-confirms email
        val loginResult = runCatching {
            val auth = api.login(EmailPasswordRequest(email, password))
            dataStore.setAuthToken(auth.accessToken)
            dataStore.setRefreshToken(auth.refreshToken)
            val authUser = auth.user ?: error("Supabase did not return a user")
            api.getProfiles(idFilter = "eq.${authUser.id}")
                .firstOrNull()
                ?.toUser()
                ?: createProfileFromAuth(
                    authUser.copy(metadata = mapOf("name" to name)),
                    phone = phone
                )
        }
        
        if (loginResult.isSuccess) {
            return@runCatching loginResult.getOrThrow()
        }
        
        // If signup succeeded but login failed with invalid credentials, the email is already registered
        val loginException = loginResult.exceptionOrNull()
        if (authResult.isSuccess && loginException is retrofit2.HttpException) {
            val code = loginException.code()
            val errorBody = runCatching { loginException.response()?.errorBody()?.string() }.getOrNull()
            if (code == 400 && (errorBody?.contains("invalid_grant", ignoreCase = true) == true || 
                               errorBody?.contains("credentials", ignoreCase = true) == true)) {
                throw Exception("This email is already registered. Please sign in instead.")
            }
        }
        
        // Fall back to original exceptions
        if (authResult.isFailure) {
            throw authResult.exceptionOrNull() ?: Exception("Sign up failed")
        }
        throw loginException ?: Exception("Login failed after sign up")
    }

    override suspend fun requestPasswordReset(email: String): Result<PasswordResetInfo> = runCatching {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            // 1. Generate a random 6-digit verification code
            val code = (100000..999999).random().toString()

            // 2. Send email via Resend API
            val resendKey = SupabaseConfig.resendApiKey
            if (resendKey.isNotBlank() && !resendKey.startsWith("re_placeholder")) {
                val client = okhttp3.OkHttpClient()
                val mediaType = "application/json; charset=utf-8".toMediaTypeOrNull()
                val json = """
                    {
                      "from": "DBU Connect <onboarding@resend.dev>",
                      "to": ["$email"],
                      "subject": "DBU Connect - Password Reset Verification Code",
                      "html": "<div style='font-family: sans-serif; padding: 20px; border: 1px solid #eee; border-radius: 10px; max-width: 500px;'><h3>DBU Connect Password Reset</h3><p>A request was made to reset your DBU Connect password. Use the following 6-digit verification code to complete the reset:</p><h1 style='color: #6366f1; letter-spacing: 5px; text-align: center;'>$code</h1><p>If you did not make this request, please ignore this email.</p></div>"
                    }
                """.trimIndent()
                val body = okhttp3.RequestBody.create(mediaType, json)
                val request = okhttp3.Request.Builder()
                    .url("https://api.resend.com/emails")
                    .post(body)
                    .addHeader("Authorization", "Bearer $resendKey")
                    .addHeader("Content-Type", "application/json")
                    .addHeader("User-Agent", "DBU-Connect/1.0")
                    .build()

                val response = client.newCall(request).execute()
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string() ?: ""
                    val errorMessage = if (errorBody.contains("only send testing emails")) {
                        val ownerEmail = errorBody.substringAfter("own email address (").substringBefore(")")
                        "Resend Sandbox: You can only send testing emails to your Resend account owner ($ownerEmail). Verify a custom domain on Resend.com to send to other recipients."
                    } else {
                        "Resend API Error: $errorBody"
                    }
                    throw Exception(errorMessage)
                }
            } else {
                android.util.Log.w("DBU_CONNECT", "Resend API key not configured. Bypassing email sending. Verification code: $code")
            }

            PasswordResetInfo(
                email = email,
                verificationCode = code
            )
        }
    }

    override suspend fun resetUserPassword(email: String, newPassword: String): Result<Boolean> = runCatching {
        api.resetUserPassword(ResetUserPasswordRequest(email, newPassword))
    }

    override suspend fun getDiscoverCards(filters: FilterSettings): Result<List<ProfileCard>> = runCatching {
        val currentUserId = dataStore.userId.first()
        if (isDemoSession(currentUserId)) {
            return@runCatching mockApiService.getDiscoverCards(filters).getOrThrow()
        }

        val sourceCards = api.getDiscoverStudentsForCurrentUser().map { it.toProfileCard() }
        val isDefaultYearRange = filters.yearRange == 1..5

        sourceCards
            .asSequence()
            .filter { card -> filters.intent.isBlank() || card.intent.equals(filters.intent, ignoreCase = true) }
            .filter { card ->
                filters.departments.isEmpty() ||
                    filters.departments.any { it.equals(card.department, ignoreCase = true) }
            }
            .filter { card ->
                if (isDefaultYearRange) {
                    card.year == 0 || card.year in 1..8
                } else {
                    card.year in filters.yearRange
                }
            }
            .toList()
    }

    override suspend fun likeProfile(userId: String): Result<Match?> = runCatching {
        if (userId.startsWith("user_")) {
            mockApiService.likeProfile(userId).getOrThrow()
        } else {
            api.likeProfile(ProfileActionRequest(userId)).firstOrNull()?.toMatch()
        }
    }

    override suspend fun passProfile(userId: String): Result<Unit> = runCatching {
        if (userId.startsWith("user_")) {
            mockApiService.passProfile(userId).getOrThrow()
        } else {
            api.passProfile(ProfileActionRequest(userId))
        }
    }

    override suspend fun sendFriendRequest(userId: String, note: String): Result<FriendRequest> = runSupabaseCatching {
        if (userId.startsWith("user_")) {
            mockApiService.sendFriendRequest(userId, note).getOrThrow()
        } else {
            api.sendFriendRequest(SendFriendRequestBody(userId, note))
                .firstOrNull()?.toFriendRequest()
                ?: error("Failed to send friend request")
        }
    }

    override suspend fun cancelFriendRequest(userId: String): Result<Unit> = runSupabaseCatching {
        if (userId.startsWith("user_")) {
            mockApiService.cancelFriendRequest(userId).getOrThrow()
        } else {
            api.cancelFriendRequest(CancelFriendRequestBody(userId))
        }
    }

    override suspend fun respondFriendRequest(requestId: String, accept: Boolean): Result<Match?> = runSupabaseCatching {
        if (requestId.startsWith("req_")) {
            mockApiService.respondFriendRequest(requestId, accept).getOrThrow()
        } else {
            api.respondFriendRequest(RespondFriendRequestBody(requestId, accept))
                .firstOrNull()?.toMatch()
        }
    }

    override suspend fun getFriendRequests(): Result<List<FriendRequest>> = runCatching {
        val currentUserId = dataStore.userId.first()
        if (isDemoSession(currentUserId)) {
            return@runCatching mockApiService.getFriendRequests().getOrThrow()
        }
        api.getFriendRequestsForCurrentUser().map { it.toFriendRequest() }
    }

    override suspend fun getMatches(): Result<List<Match>> = runCatching {
        val currentUserId = dataStore.userId.first()
        if (isDemoSession(currentUserId)) {
            return@runCatching mockApiService.getMatches().getOrThrow()
        }
        api.getMatchesForCurrentUser().map { it.toMatch() }
    }

    override suspend fun getMessages(chatId: String): Result<List<Message>> = runCatching {
        if (chatId.startsWith("match_")) {
            MockApiService().getMessages(chatId).getOrThrow()
        } else {
            runCatching { api.getMessages(chatFilter = "eq.$chatId").map { it.toMessage() } }.getOrNull() ?: emptyList()
        }
    }

    override suspend fun sendMessage(chatId: String, text: String): Result<Message> = runCatching {
        if (chatId.startsWith("match_")) {
            MockApiService().sendMessage(chatId, text).getOrThrow()
        } else {
            val currentUser = currentUser()
            val message = Message(
                id = UUID.randomUUID().toString(),
                chatId = chatId,
                senderId = currentUser.id,
                text = text,
                timestamp = System.currentTimeMillis(),
                status = MessageStatus.SENT
            )
            api.createMessage(message.toMessageDto()).firstOrNull()?.toMessage() ?: message
        }
    }

    override suspend fun deleteMessage(messageId: String, deleteForBoth: Boolean): Result<Unit> = runCatching {
        if (deleteForBoth && !messageId.startsWith("msg_")) {
            api.deleteMessage(DeleteMessageRequest(messageId))
        }
    }

    override suspend fun editMessage(messageId: String, newText: String): Result<Unit> = runCatching {
        if (!messageId.startsWith("msg_")) {
            api.editMessage(EditMessageRequest(messageId, newText))
        }
    }

    override suspend fun getEvents(): Result<List<Event>> = runSupabaseCatching {
        val currentUserId = dataStore.userId.first()
        if (isDemoSession(currentUserId)) {
            return@runSupabaseCatching mockApiService.getEvents().getOrThrow()
        }
        // Signed-in users only see real events: an empty list stays empty and errors are reported.
        api.getEventsForCurrentUser().map { it.toEvent() }
    }

    override suspend fun createEvent(event: Event): Result<Event> = runCatching {
        val eventToCreate = event.copy(
            id = event.id.ifBlank { UUID.randomUUID().toString() }
        )
        // The insert returns the table row, which has no organizer_name, so keep the local organizer.
        api.createEvent(eventToCreate.toCreateEventRequest()).firstOrNull()?.toEvent()?.let { created ->
            created.copy(
                organizerId = created.organizerId.ifBlank { eventToCreate.organizerId },
                organizerName = created.organizerName.ifBlank { eventToCreate.organizerName }
            )
        } ?: eventToCreate
    }

    override suspend fun rsvpEvent(eventId: String, status: RsvpStatus): Result<Event> = runCatching {
        if (eventId.startsWith("event_")) {
            mockApiService.rsvpEvent(eventId, status).getOrThrow()
        } else {
            api.rsvpEvent(RsvpEventRequest(eventId, status.name)).firstOrNull()?.toEvent()
                ?: error("Event not found")
        }
    }

    override suspend fun updateProfile(user: User): Result<User> = runSupabaseCatching {
        val cleanUser = user.copy(username = normalizeUsername(user.username))
        try {
            api.updateProfile("eq.${cleanUser.id}", cleanUser.toProfileDto())
                .firstOrNull()?.toUser() ?: cleanUser
        } catch (e: retrofit2.HttpException) {
            val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
            if (body.contains("profiles_username_lower_unique", ignoreCase = true) ||
                body.contains("duplicate key", ignoreCase = true)
            ) {
                throw IllegalArgumentException("That @username is already taken")
            }
            throw e
        }
    }

    override suspend fun updatePrivacy(settings: PrivacySettings): Result<Unit> = runCatching {
        api.updatePrivacy(
            UpdatePrivacyRequest(
                showDepartment = settings.showDepartment,
                showYear = settings.showYear,
                hideProfile = settings.hideProfile
            )
        )
    }

    override suspend fun reportUser(userId: String, reason: String, details: String): Result<Unit> = runCatching {
        api.reportUser(ReportUserRequest(userId, reason, details))
    }

    override suspend fun blockUser(userId: String): Result<Unit> = runCatching {
        if (userId.startsWith("user_")) {
            mockApiService.blockUser(userId).getOrThrow()
        } else {
            api.blockUser(ProfileActionRequest(userId))
        }
    }

    override suspend fun getBlockedUsers(): Result<List<BlockedUser>> = runCatching {
        val remote = runCatching {
            api.getBlockedUsers().map { it.toBlockedUser() }
        }.getOrNull() ?: emptyList()
        if (remote.isEmpty()) {
            mockApiService.getBlockedUsers().getOrDefault(emptyList())
        } else {
            remote
        }
    }

    override suspend fun unblockUser(userId: String): Result<Unit> = runCatching {
        if (userId.startsWith("user_")) {
            mockApiService.unblockUser(userId).getOrThrow()
        } else {
            api.unblockUser(ProfileActionRequest(userId))
        }
    }

    override suspend fun uploadProfilePhoto(
        userId: String,
        bytes: ByteArray,
        mimeType: String,
        extension: String
    ): Result<String> = runCatching {
        uploadToBucket(
            bucket = "profile-photos",
            userId = userId,
            filePrefix = "avatar",
            bytes = bytes,
            mimeType = mimeType,
            extension = extension,
            failureLabel = "Photo"
        )
    }

    override suspend fun uploadEventPoster(
        userId: String,
        bytes: ByteArray,
        mimeType: String,
        extension: String
    ): Result<String> = runCatching {
        if (bytes.isEmpty()) throw IllegalArgumentException("Empty image file")
        // Storage policies only let admins add files to event-posters.
        uploadToBucket(
            bucket = "event-posters",
            userId = userId,
            filePrefix = "poster",
            bytes = bytes,
            mimeType = mimeType,
            extension = extension,
            failureLabel = "Poster"
        )
    }

    /** Uploads to `bucket/{userId}/{filePrefix}_*.ext` and returns the file's public URL. */
    private suspend fun uploadToBucket(
        bucket: String,
        userId: String,
        filePrefix: String,
        bytes: ByteArray,
        mimeType: String,
        extension: String,
        failureLabel: String
    ): String = withContext(Dispatchers.IO) {
        val cleanExt = extension.trimStart('.').ifBlank { "jpg" }
        val fileName = "${filePrefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$cleanExt"
        val objectPath = "$userId/$fileName"
        val uploadUrl = "${SupabaseConfig.url}/storage/v1/object/$bucket/$objectPath"
        val body = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
        val request = Request.Builder()
            .url(uploadUrl)
            .post(body)
            .addHeader("x-upsert", "true")
            .addHeader("Content-Type", mimeType)
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errorText = response.body?.string().orEmpty()
                error("$failureLabel upload failed (${response.code}): ${errorText.ifBlank { response.message }}")
            }
        }
        "${SupabaseConfig.url}/storage/v1/object/public/$bucket/$objectPath"
    }

    override suspend fun submitSupportFeedback(category: String, message: String): Result<Unit> = runCatching {
        val userId = dataStore.userId.first().orEmpty()
        if (userId.isBlank() || userId == "current_user" || userId == "admin_user") {
            mockApiService.submitSupportFeedback(category, message).getOrThrow()
        } else {
            api.submitSupportFeedback(
                SupportFeedbackRequest(
                    userId = userId,
                    category = category,
                    message = message.trim()
                )
            )
        }
    }

    override suspend fun markMessagesAsRead(chatId: String, currentUserId: String): Result<Unit> = runCatching {
        if (isDemoSession(dataStore.userId.first())) return@runCatching mockApiService.markMessagesAsRead(chatId, currentUserId).getOrThrow()
        if (!chatId.startsWith("match_")) {
            val rpcResult = runCatching {
                api.markMessagesAsRead(MarkMessagesReadRequest(chatId, currentUserId))
            }
            if (rpcResult.isFailure) {
                api.updateMessagesStatus(
                    chatFilter = "eq.$chatId",
                    senderFilter = "neq.$currentUserId",
                    updates = mapOf("status" to MessageStatus.READ.name)
                )
            }
        }
    }

    override suspend fun getNotifications(): Result<List<Notification>> = runCatching {
        val currentUserId = dataStore.userId.first()
        if (isDemoSession(currentUserId)) {
            return@runCatching mockApiService.getNotifications().getOrThrow()
        }
        api.getNotifications().map { it.toNotification() }
    }

    override suspend fun markNotificationAsReadRemote(id: String): Result<Unit> = runCatching {
        if (id.startsWith("notif_")) {
            mockApiService.markNotificationAsReadRemote(id).getOrThrow()
        } else {
            api.updateNotification("eq.$id", mapOf("is_read" to true))
        }
    }

    override suspend fun markAllNotificationsAsReadRemote(userId: String): Result<Unit> = runCatching {
        mockApiService.markAllNotificationsAsReadRemote(userId)
        if (userId != "current_user" && userId != "admin_user") {
            runCatching { api.markAllNotificationsAsRead("eq.$userId", mapOf("is_read" to true)) }
        }
    }

    override suspend fun getStudyGroups(): Result<List<StudyGroup>> = runSupabaseCatching {
        val currentUserId = dataStore.userId.first()
        if (isDemoSession(currentUserId)) {
            return@runSupabaseCatching mockApiService.getStudyGroups().getOrThrow()
        }
        api.getStudyGroupsForCurrentUser().map { it.toStudyGroup() }
    }

    override suspend fun createStudyGroup(group: StudyGroup): Result<StudyGroup> = runSupabaseCatching {
        api.createStudyGroup(
            CreateStudyGroupRequest(
                title = group.title,
                courseCode = group.courseCode,
                department = group.department,
                description = group.description,
                meetingTime = group.meetingTime,
                location = group.location,
                maxMembers = group.maxMembers,
                isInviteOnly = group.isInviteOnly
            )
        ).firstOrNull()?.toStudyGroup() ?: error("Failed to create study group")
    }

    override suspend fun joinStudyGroup(groupId: String): Result<StudyGroup> = runSupabaseCatching {
        if (groupId.startsWith("sg_")) {
            mockApiService.joinStudyGroup(groupId).getOrThrow()
        } else {
            api.joinStudyGroup(StudyGroupActionRequest(groupId))
                .firstOrNull()?.toStudyGroup()
                ?: error("Study group not found")
        }
    }

    override suspend fun leaveStudyGroup(groupId: String): Result<StudyGroup> = runSupabaseCatching {
        if (groupId.startsWith("sg_")) {
            mockApiService.leaveStudyGroup(groupId).getOrThrow()
        } else {
            api.leaveStudyGroup(StudyGroupActionRequest(groupId))
                .firstOrNull()?.toStudyGroup()
                ?: error("Study group not found")
        }
    }

    override suspend fun getStudyGroupMembers(groupId: String): Result<List<StudyGroupMember>> = runSupabaseCatching {
        if (groupId.startsWith("sg_")) {
            mockApiService.getStudyGroupMembers(groupId).getOrThrow()
        } else {
            api.getStudyGroupMembers(StudyGroupActionRequest(groupId)).map { it.toStudyGroupMember() }
        }
    }

    override suspend fun updateStudyGroup(group: StudyGroup): Result<StudyGroup> = runSupabaseCatching {
        if (group.id.startsWith("sg_")) {
            mockApiService.updateStudyGroup(group).getOrThrow()
        } else {
            api.updateStudyGroup(
                UpdateStudyGroupRequest(
                    targetGroupId = group.id,
                    title = group.title,
                    courseCode = group.courseCode,
                    department = group.department,
                    description = group.description,
                    meetingTime = group.meetingTime,
                    location = group.location,
                    maxMembers = group.maxMembers,
                    isInviteOnly = group.isInviteOnly
                )
            ).firstOrNull()?.toStudyGroup() ?: error("Failed to update study group")
        }
    }

    override suspend fun removeStudyGroupMember(groupId: String, userId: String): Result<Unit> = runSupabaseCatching {
        if (groupId.startsWith("sg_")) {
            mockApiService.removeStudyGroupMember(groupId, userId).getOrThrow()
        } else {
            api.removeStudyGroupMember(StudyGroupMemberActionRequest(groupId, userId))
        }
    }

    override suspend fun transferStudyGroupOwnership(groupId: String, newOwnerId: String): Result<StudyGroup> = runSupabaseCatching {
        if (groupId.startsWith("sg_")) {
            mockApiService.transferStudyGroupOwnership(groupId, newOwnerId).getOrThrow()
        } else {
            api.transferStudyGroupOwnership(TransferStudyGroupOwnerRequest(groupId, newOwnerId))
                .firstOrNull()?.toStudyGroup() ?: error("Failed to transfer ownership")
        }
    }

    override suspend fun deleteStudyGroup(groupId: String): Result<Unit> = runSupabaseCatching {
        if (groupId.startsWith("sg_")) {
            mockApiService.deleteStudyGroup(groupId).getOrThrow()
        } else {
            api.deleteStudyGroup(StudyGroupActionRequest(groupId))
        }
    }

    override suspend fun isUsernameAvailable(username: String): Result<Boolean> = runSupabaseCatching {
        val normalized = normalizeUsername(username)
        if (validateUsernameFormat(normalized) != null) {
            return@runSupabaseCatching false
        }
        val currentUserId = dataStore.userId.first()
        if (isDemoSession(currentUserId)) {
            mockApiService.isUsernameAvailable(normalized).getOrThrow()
        } else {
            api.checkUsernameAvailable(UsernameCheckRequest(normalized))
        }
    }

    private suspend fun createProfileFromAuth(authUser: SupabaseAuthUser, phone: String): User {
        val name = authUser.metadata?.get("name").orEmpty().ifBlank {
            authUser.email?.substringBefore("@").orEmpty()
        }
        val suggested = suggestUsernameFromName(name, authUser.email.orEmpty())
        val shortSuffix = authUser.id.replace("-", "").take(4)
        val initialUsername = if (shortSuffix.isNotBlank()) {
            "${suggested.take(19)}_$shortSuffix"
        } else {
            suggested
        }
        val profile = ProfileDto(
            id = authUser.id,
            name = name,
            username = initialUsername,
            email = authUser.email.orEmpty(),
            phone = phone,
            isProfileComplete = false
        )

        return api.createProfile(profile).firstOrNull()?.toUser() ?: profile.toUser()
    }

    private suspend inline fun <T> runSupabaseCatching(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: retrofit2.HttpException) {
        val rawBody = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
        val parsedMessage = runCatching {
            com.google.gson.JsonParser.parseString(rawBody)
                .asJsonObject
                .get("message")
                ?.takeIf { !it.isJsonNull }
                ?.asString
        }.getOrNull()
        Result.failure(
            Exception(parsedMessage?.takeIf { it.isNotBlank() } ?: "Request failed (${e.code()})", e)
        )
    } catch (t: Throwable) {
        Result.failure(t)
    }

    override suspend fun searchStudentsForInvite(groupId: String, query: String): Result<List<StudyGroupInviteCandidate>> {
        val userId = dataStore.userId.first()
        if (isDemoSession(userId)) {
            return mockApiService.searchStudentsForInvite(groupId, query)
        }
        return runSupabaseCatching {
            api.searchStudentsForInvite(
                SearchInviteStudentsRequest(
                    queryText = normalizeUsername(query),
                    targetGroupId = groupId
                )
            ).map { it.toCandidate() }
        }
    }

    override suspend fun sendStudyGroupInvite(groupId: String, targetUserId: String): Result<StudyGroupInvite> {
        val userId = dataStore.userId.first()
        if (isDemoSession(userId)) {
            return mockApiService.sendStudyGroupInvite(groupId, targetUserId)
        }
        return runSupabaseCatching {
            api.sendStudyGroupInvite(
                SendStudyGroupInviteRequest(
                    targetGroupId = groupId,
                    targetUserId = targetUserId
                )
            ).firstOrNull()?.toStudyGroupInvite()
                ?: error("Study group invite could not be sent")
        }
    }

    override suspend fun getMyStudyGroupInvites(): Result<List<StudyGroupInvite>> {
        val userId = dataStore.userId.first()
        if (isDemoSession(userId)) {
            return mockApiService.getMyStudyGroupInvites()
        }
        return runSupabaseCatching {
            api.getMyStudyGroupInvites().map { it.toStudyGroupInvite() }
        }
    }

    override suspend fun respondStudyGroupInvite(inviteId: String, accept: Boolean): Result<StudyGroupInvite> {
        val userId = dataStore.userId.first()
        if (isDemoSession(userId)) {
            return mockApiService.respondStudyGroupInvite(inviteId, accept)
        }
        return runSupabaseCatching {
            api.respondStudyGroupInvite(
                RespondStudyGroupInviteRequest(
                    inviteId = inviteId,
                    acceptInvite = accept
                )
            ).firstOrNull()?.toStudyGroupInvite()
                ?: error("Could not respond to study group invite")
        }
    }

    override suspend fun getStudyGroupMessages(groupId: String): Result<List<StudyGroupMessage>> {
        val userId = dataStore.userId.first()
        if (isDemoSession(userId)) {
            return mockApiService.getStudyGroupMessages(groupId)
        }
        return runSupabaseCatching {
            api.getStudyGroupMessages(StudyGroupActionRequest(targetGroupId = groupId))
                .map { it.toStudyGroupMessage() }
        }
    }

    override suspend fun sendStudyGroupMessage(
        groupId: String,
        text: String,
        replyToId: String?,
        mentionedUsernames: List<String>
    ): Result<StudyGroupMessage> {
        val userId = dataStore.userId.first()
        if (isDemoSession(userId)) {
            return mockApiService.sendStudyGroupMessage(groupId, text, replyToId, mentionedUsernames)
        }
        return runSupabaseCatching {
            api.sendStudyGroupMessage(
                SendStudyGroupMessageRequest(
                    targetGroupId = groupId,
                    messageText = text.trim(),
                    replyToMessageId = replyToId,
                    mentionedHandles = mentionedUsernames
                )
            ).firstOrNull()?.toStudyGroupMessage()
                ?: error("Message could not be sent")
        }
    }

    override suspend fun pinStudyGroupMessage(
        groupId: String,
        messageId: String,
        pinned: Boolean
    ): Result<StudyGroupMessage> {
        val userId = dataStore.userId.first()
        if (isDemoSession(userId)) {
            return mockApiService.pinStudyGroupMessage(groupId, messageId, pinned)
        }
        return runSupabaseCatching {
            api.pinStudyGroupMessage(
                PinStudyGroupMessageRequest(
                    targetGroupId = groupId,
                    targetMessageId = messageId,
                    pinned = pinned
                )
            ).firstOrNull()?.toStudyGroupMessage()
                ?: error("Could not update pinned message")
        }
    }

    private fun isDemoSession(userId: String?): Boolean =
        userId.isNullOrBlank() || userId == "current_user" || userId == "admin_user"

    private suspend fun currentUser(): User {
        val userId = dataStore.userId.first() ?: error("No signed-in user")
        return api.getProfiles(idFilter = "eq.$userId").firstOrNull()?.toUser()
            ?: error("Signed-in user profile was not found")
    }
}
