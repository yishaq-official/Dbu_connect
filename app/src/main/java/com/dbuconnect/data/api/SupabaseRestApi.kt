package com.dbuconnect.data.api

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query

interface SupabaseRestApi {
    @POST("auth/v1/token?grant_type=password")
    suspend fun login(@Body request: EmailPasswordRequest): SupabaseAuthResponse

    @POST("auth/v1/signup")
    suspend fun signUp(@Body request: SignUpRequest): SupabaseAuthResponse

    @POST("auth/v1/recover")
    suspend fun recoverPassword(@Body request: RecoverRequest)

    @GET("rest/v1/profiles")
    suspend fun getProfiles(
        @Query("select") select: String = "*",
        @Query("id") idFilter: String? = null,
        @Query("email") emailFilter: String? = null,
        @Query("is_profile_complete") completeFilter: String? = null
    ): List<ProfileDto>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/profiles")
    suspend fun createProfile(@Body profile: ProfileDto): List<ProfileDto>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/profiles")
    suspend fun updateProfile(
        @Query("id") idFilter: String,
        @Body profile: ProfileDto
    ): List<ProfileDto>

    @POST("rest/v1/rpc/get_events_for_current_user")
    suspend fun getEventsForCurrentUser(@Body request: EmptyRequest = EmptyRequest()): List<EventDto>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/events")
    suspend fun createEvent(@Body event: CreateEventRequest): List<EventDto>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/events")
    suspend fun updateEvent(
        @Query("id") idFilter: String,
        @Body event: EventDto
    ): List<EventDto>

    @POST("rest/v1/rpc/get_matches_for_current_user")
    suspend fun getMatchesForCurrentUser(@Body request: EmptyRequest = EmptyRequest()): List<MatchDto>

    @POST("rest/v1/rpc/like_profile")
    suspend fun likeProfile(@Body request: ProfileActionRequest): List<MatchDto>

    @POST("rest/v1/rpc/pass_profile")
    suspend fun passProfile(@Body request: ProfileActionRequest)

    @POST("rest/v1/rpc/update_privacy_settings")
    suspend fun updatePrivacy(@Body request: UpdatePrivacyRequest)

    @POST("rest/v1/rpc/rsvp_event")
    suspend fun rsvpEvent(@Body request: RsvpEventRequest): List<EventDto>

    @POST("rest/v1/rpc/block_user")
    suspend fun blockUser(@Body request: ProfileActionRequest)

    @POST("rest/v1/rpc/report_user")
    suspend fun reportUser(@Body request: ReportUserRequest)

    @POST("rest/v1/rpc/reset_user_password")
    suspend fun resetUserPassword(@Body request: ResetUserPasswordRequest): Boolean

    @GET("rest/v1/messages")
    suspend fun getMessages(
        @Query("select") select: String = "*",
        @Query("chat_id") chatFilter: String,
        @Query("order") order: String = "timestamp.asc"
    ): List<MessageDto>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/messages")
    suspend fun createMessage(@Body message: MessageDto): List<MessageDto>

    @PATCH("rest/v1/messages")
    suspend fun updateMessagesStatus(
        @Query("chat_id") chatFilter: String,
        @Query("sender_id") senderFilter: String,
        @Body updates: Map<String, String>
    )

    @POST("rest/v1/rpc/get_notifications_for_current_user")
    suspend fun getNotifications(): List<NotificationDto>

    @PATCH("rest/v1/notifications")
    suspend fun updateNotification(
        @Query("id") idFilter: String,
        @Body updates: Map<String, Boolean>
    )

    @PATCH("rest/v1/notifications")
    suspend fun markAllNotificationsAsRead(
        @Query("user_id") userIdFilter: String,
        @Body updates: Map<String, Boolean>
    )

    @POST("rest/v1/rpc/get_study_groups_for_current_user")
    suspend fun getStudyGroupsForCurrentUser(@Body request: EmptyRequest = EmptyRequest()): List<StudyGroupDto>

    @POST("rest/v1/rpc/create_study_group")
    suspend fun createStudyGroup(@Body request: CreateStudyGroupRequest): List<StudyGroupDto>

    @POST("rest/v1/rpc/join_study_group")
    suspend fun joinStudyGroup(@Body request: StudyGroupActionRequest): List<StudyGroupDto>

    @POST("rest/v1/rpc/leave_study_group")
    suspend fun leaveStudyGroup(@Body request: StudyGroupActionRequest): List<StudyGroupDto>

    @POST("rest/v1/rpc/get_study_group_members")
    suspend fun getStudyGroupMembers(@Body request: StudyGroupActionRequest): List<StudyGroupMemberDto>

    @POST("rest/v1/rpc/update_study_group")
    suspend fun updateStudyGroup(@Body request: UpdateStudyGroupRequest): List<StudyGroupDto>

    @POST("rest/v1/rpc/remove_study_group_member")
    suspend fun removeStudyGroupMember(@Body request: StudyGroupMemberActionRequest)

    @POST("rest/v1/rpc/transfer_study_group_ownership")
    suspend fun transferStudyGroupOwnership(@Body request: TransferStudyGroupOwnerRequest): List<StudyGroupDto>

    @POST("rest/v1/rpc/delete_study_group")
    suspend fun deleteStudyGroup(@Body request: StudyGroupActionRequest)

    @POST("rest/v1/rpc/get_discover_students_for_current_user")
    suspend fun getDiscoverStudentsForCurrentUser(@Body request: EmptyRequest = EmptyRequest()): List<DiscoverStudentDto>

    @POST("rest/v1/rpc/get_friend_requests_for_current_user")
    suspend fun getFriendRequestsForCurrentUser(@Body request: EmptyRequest = EmptyRequest()): List<FriendRequestDto>

    @POST("rest/v1/rpc/send_friend_request")
    suspend fun sendFriendRequest(@Body request: SendFriendRequestBody): List<FriendRequestDto>

    @POST("rest/v1/rpc/cancel_friend_request")
    suspend fun cancelFriendRequest(@Body request: CancelFriendRequestBody)

    @POST("rest/v1/rpc/respond_friend_request")
    suspend fun respondFriendRequest(@Body request: RespondFriendRequestBody): List<MatchDto>

    @POST("rest/v1/rpc/get_blocked_users_for_current_user")
    suspend fun getBlockedUsers(@Body request: EmptyRequest = EmptyRequest()): List<BlockedUserDto>

    @POST("rest/v1/rpc/unblock_user")
    suspend fun unblockUser(@Body request: ProfileActionRequest)

    @POST("rest/v1/support_feedback")
    suspend fun submitSupportFeedback(@Body request: SupportFeedbackRequest)

    @POST("rest/v1/rpc/check_username_available")
    suspend fun checkUsernameAvailable(@Body request: UsernameCheckRequest): Boolean

    @POST("rest/v1/rpc/search_students_for_invite")
    suspend fun searchStudentsForInvite(@Body request: SearchInviteStudentsRequest): List<StudyGroupInviteCandidateDto>

    @POST("rest/v1/rpc/send_study_group_invite")
    suspend fun sendStudyGroupInvite(@Body request: SendStudyGroupInviteRequest): List<StudyGroupInviteDto>

    @POST("rest/v1/rpc/get_my_study_group_invites")
    suspend fun getMyStudyGroupInvites(@Body request: EmptyRequest = EmptyRequest()): List<StudyGroupInviteDto>

    @POST("rest/v1/rpc/respond_study_group_invite")
    suspend fun respondStudyGroupInvite(@Body request: RespondStudyGroupInviteRequest): List<StudyGroupInviteDto>

    @POST("rest/v1/rpc/get_study_group_messages")
    suspend fun getStudyGroupMessages(@Body request: StudyGroupActionRequest): List<StudyGroupMessageDto>

    @POST("rest/v1/rpc/send_study_group_message")
    suspend fun sendStudyGroupMessage(@Body request: SendStudyGroupMessageRequest): List<StudyGroupMessageDto>

    @POST("rest/v1/rpc/pin_study_group_message")
    suspend fun pinStudyGroupMessage(@Body request: PinStudyGroupMessageRequest): List<StudyGroupMessageDto>

    @POST("rest/v1/rpc/edit_message")
    suspend fun editMessage(@Body request: EditMessageRequest)

    @POST("rest/v1/rpc/delete_message")
    suspend fun deleteMessage(@Body request: DeleteMessageRequest)

    @POST("rest/v1/rpc/mark_messages_read")
    suspend fun markMessagesAsRead(@Body request: MarkMessagesReadRequest)
}
