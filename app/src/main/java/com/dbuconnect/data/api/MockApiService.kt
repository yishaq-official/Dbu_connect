package com.dbuconnect.data.api

import com.dbuconnect.data.models.*
import kotlinx.coroutines.delay
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MockApiService @Inject constructor() : DBUApiService {

    private var mockProfiles = listOf(
        ProfileCard(
            id = "card_0",
            userId = "user_0",
            photoUrl = "https://images.unsplash.com/photo-1531123897727-8f129e1688ce?w=400",
            name = "Gelila Birhanu",
            username = "gelila_b",
            age = 21,
            department = "Medicine (MBBS)",
            year = 3,
            interests = listOf("Music", "Fitness", "Reading", "Coffee"),
            distance = 0.8f,
            bio = "Medical student at Asrat Woldeyes campus. Usually at the library studying or listening to classic music. Let's grab hot tea to survive the chilly Debre Berhan weather!",
            intent = "Friends",
            photos = listOf("https://images.unsplash.com/photo-1531123897727-8f129e1688ce?w=400"),
            connectionStatus = ConnectionStatus.CONNECTED
        ),
        ProfileCard(
            id = "card_1",
            userId = "user_1",
            photoUrl = "https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=400",
            name = "Abel Tekle",
            username = "abel_tekle",
            age = 22,
            department = "Software Engineering",
            year = 4,
            interests = listOf("Technology", "Coffee", "Gaming", "Studying"),
            distance = 1.2f,
            bio = "Software Engineering senior. Usually coding at the Computing Lab or finding the best Macchiato spot on campus. Let's team up for final projects!",
            intent = "Study Buddy",
            photos = listOf("https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=400"),
            connectionStatus = ConnectionStatus.CONNECTED
        ),
        ProfileCard(
            id = "card_2",
            userId = "user_2",
            photoUrl = "https://images.unsplash.com/photo-1508214751196-bcfd4ca60f91?w=400",
            name = "Bethlehem Kassahun",
            username = "beth_kassahun",
            age = 20,
            department = "Accounting and Finance",
            year = 2,
            interests = listOf("Reading", "Photography", "Art", "Travel"),
            distance = 0.5f,
            bio = "Sophomore studying Accounting. Love reading Ethiopian fiction and photography. Let's find beautiful spots around DBU to take cool pictures!",
            intent = "Friends",
            photos = listOf("https://images.unsplash.com/photo-1508214751196-bcfd4ca60f91?w=400"),
            connectionStatus = ConnectionStatus.CONNECTED
        ),
        ProfileCard(
            id = "card_3",
            userId = "user_3",
            photoUrl = "https://images.unsplash.com/photo-1519085360753-af0119f7cbe7?w=400",
            name = "Naod Kassahun",
            username = "naod_civil",
            age = 23,
            department = "Civil Engineering",
            year = 5,
            interests = listOf("Sports", "Coffee", "Travel", "Movies"),
            distance = 2.1f,
            bio = "Civil Engineering graduating student. Passionate about structural design. Love football, hiking around the beautiful Debre Berhan hills, and deep conversations.",
            intent = "Networking",
            photos = listOf("https://images.unsplash.com/photo-1519085360753-af0119f7cbe7?w=400"),
            connectionStatus = ConnectionStatus.CONNECTED
        ),
        ProfileCard(
            id = "card_4",
            userId = "user_4",
            photoUrl = "https://images.unsplash.com/photo-1534751516642-a131ffd10b7f?w=400",
            name = "Senait Hailu",
            username = "senait_law",
            age = 22,
            department = "Law (LLB)",
            year = 4,
            interests = listOf("Volunteering", "Reading", "Debate", "Studying"),
            distance = 1.5f,
            bio = "Future lawyer. Love debating, volunteering, and learning about human rights. Looking for friends who enjoy good books and warm tea on campus.",
            intent = "Friends",
            photos = listOf("https://images.unsplash.com/photo-1534751516642-a131ffd10b7f?w=400"),
            connectionStatus = ConnectionStatus.REQUEST_RECEIVED,
            pendingRequestId = "req_incoming_1"
        ),
        ProfileCard(
            id = "card_5",
            userId = "user_5",
            photoUrl = "https://images.unsplash.com/photo-1489980508314-941910ded1f4?w=400",
            name = "Kirubel Worku",
            username = "kirubel_cs",
            age = 21,
            department = "Computer Science",
            year = 3,
            interests = listOf("Technology", "Coffee", "Debate", "Gaming"),
            distance = 0.9f,
            bio = "Computer Science junior. Building dynamic mobile apps. Let's debate about tech or find the best spots to grab a snack near DBU main gate!",
            intent = "Study Buddy",
            photos = listOf("https://images.unsplash.com/photo-1489980508314-941910ded1f4?w=400"),
            connectionStatus = ConnectionStatus.NONE
        ),
        ProfileCard(
            id = "card_6",
            userId = "user_6",
            photoUrl = "https://images.unsplash.com/photo-1567532939604-b6b5b0db2604?w=400",
            name = "Kidist Lemma",
            username = "kidist_env",
            age = 20,
            department = "Environmental Science",
            year = 2,
            interests = listOf("Nature", "Volunteering", "Travel", "Movies"),
            distance = 1.1f,
            bio = "Nature lover studying Environmental Science. Passionate about green campus initiatives. Let's hang out near the DBU main quad or plant some trees!",
            intent = "Friends",
            photos = listOf("https://images.unsplash.com/photo-1567532939604-b6b5b0db2604?w=400"),
            connectionStatus = ConnectionStatus.NONE
        ),
        ProfileCard(
            id = "card_7",
            userId = "user_7",
            photoUrl = "https://images.unsplash.com/photo-1501196354995-cbb51c65aaea?w=400",
            name = "Yared Kassaye",
            username = "yared_mech",
            age = 22,
            department = "Mechanical Engineering",
            year = 4,
            interests = listOf("Sports", "Music", "Fitness", "Nature"),
            distance = 1.7f,
            bio = "Mechanical Engineering senior. Loves sports, playing acoustic guitar, and fitness. Always up for an outdoor running session in the cold DB morning air!",
            intent = "Friends",
            photos = listOf("https://images.unsplash.com/photo-1501196354995-cbb51c65aaea?w=400"),
            connectionStatus = ConnectionStatus.NONE
        ),
        ProfileCard(
            id = "card_8",
            userId = "user_8",
            photoUrl = "https://images.unsplash.com/photo-1529626455594-4ff0802cfb7e?w=400",
            name = "Eyerusalem Negash",
            username = "eyerus_pharm",
            age = 21,
            department = "Pharmacy",
            year = 4,
            interests = listOf("Music", "Cooking", "Studying", "Coffee"),
            distance = 0.6f,
            bio = "Pharmacy student. Almost done! Love baking, listening to classic Ethiopian music, and chatting about healthcare. Let's be friends!",
            intent = "Study Buddy",
            photos = listOf("https://images.unsplash.com/photo-1529626455594-4ff0802cfb7e?w=400"),
            connectionStatus = ConnectionStatus.REQUEST_RECEIVED,
            pendingRequestId = "req_incoming_2"
        ),
        ProfileCard(
            id = "card_9",
            userId = "user_9",
            photoUrl = "https://images.unsplash.com/photo-1492562080023-ab3db95bfbce?w=400",
            name = "Mikias Solomon",
            username = "mikias_econ",
            age = 21,
            department = "Economics",
            year = 3,
            interests = listOf("Gaming", "Movies", "Sports", "Coffee"),
            distance = 1.4f,
            bio = "Economics junior. Let's talk about finance, watch action movies, or play a quick FIFA match. Looking for chill friends around DBU!",
            intent = "Friends",
            photos = listOf("https://images.unsplash.com/photo-1492562080023-ab3db95bfbce?w=400"),
            connectionStatus = ConnectionStatus.NONE
        )
    )

    private var mockMatches = listOf(
        Match(
            id = "match_0",
            userAId = "current_user",
            userBId = "user_0",
            userName = "Gelila Birhanu",
            userPhotoUrl = "https://images.unsplash.com/photo-1531123897727-8f129e1688ce?w=400",
            createdAt = System.currentTimeMillis() - 3600000L,
            isNew = true,
            lastMessage = "It was good! Yours?",
            lastMessageTime = System.currentTimeMillis() - 1800000L,
            unreadCount = 2,
            isOnline = true
        ),
        Match(
            id = "match_1",
            userAId = "current_user",
            userBId = "user_1",
            userName = "Abel Tekle",
            userPhotoUrl = "https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=400",
            createdAt = System.currentTimeMillis() - 7200000L,
            isNew = true,
            lastMessage = "Hey! Are you going to the campus event?",
            lastMessageTime = System.currentTimeMillis() - 3600000L,
            unreadCount = 1,
            isOnline = true
        ),
        Match(
            id = "match_2",
            userAId = "current_user",
            userBId = "user_2",
            userName = "Bethlehem Kassahun",
            userPhotoUrl = "https://images.unsplash.com/photo-1508214751196-bcfd4ca60f91?w=400",
            createdAt = System.currentTimeMillis() - 10800000L,
            isNew = false,
            lastMessage = "Meet at the main library?",
            lastMessageTime = System.currentTimeMillis() - 5400000L,
            unreadCount = 0,
            isOnline = false
        ),
        Match(
            id = "match_3",
            userAId = "current_user",
            userBId = "user_3",
            userName = "Naod Kassahun",
            userPhotoUrl = "https://images.unsplash.com/photo-1519085360753-af0119f7cbe7?w=400",
            createdAt = System.currentTimeMillis() - 14400000L,
            isNew = false,
            lastMessage = "Coffee soon?",
            lastMessageTime = System.currentTimeMillis() - 7200000L,
            unreadCount = 0,
            isOnline = true
        )
    )

    private val mockMessages = listOf(
        Message("msg_1", "match_0", "current_user", "Hey Gelila! How was your clinic practice today?", System.currentTimeMillis() - 600000, MessageStatus.READ),
        Message("msg_2", "match_0", "user_0", "It was good! Yours?", System.currentTimeMillis() - 540000, MessageStatus.READ),
        Message("msg_3", "match_1", "user_1", "Hey! Are you going to the campus event?", System.currentTimeMillis() - 480000, MessageStatus.READ),
        Message("msg_4", "match_1", "current_user", "Yeah, I will be there in 10 minutes.", System.currentTimeMillis() - 420000, MessageStatus.READ)
    )

    private fun relativeTimeMillis(
        days: Long = 0L,
        hours: Long = 0L,
        baseMillis: Long = System.currentTimeMillis()
    ): Long = baseMillis + TimeUnit.DAYS.toMillis(days) + TimeUnit.HOURS.toMillis(hours)

    private var mockEvents = buildInitialMockEvents()

    /** Attendee preview photos taken from the mock student profiles above (max 3, like the RPC). */
    private fun mockAttendeePhotos(vararg profileIndexes: Int): List<String> =
        profileIndexes
            .toList()
            .mapNotNull { index -> mockProfiles.getOrNull(index)?.photoUrl?.takeIf { it.isNotBlank() } }
            .take(3)

    private fun buildInitialMockEvents(): List<Event> {
        val now = System.currentTimeMillis()
        return listOf(
            Event(
                id = "event_1",
                title = "Annual Engineering Social",
                description = "Join us for the Annual Engineering Social! This is a great opportunity to connect with fellow students, faculty, and local industry professionals in a relaxed setting. Enjoy free food, outdoor games, and a chance to learn about upcoming department projects.",
                dateTime = relativeTimeMillis(days = 3, baseMillis = now),
                endTime = relativeTimeMillis(days = 3, hours = 3, baseMillis = now),
                location = "Main Quad",
                imageUrl = "https://images.unsplash.com/photo-1523580494863-6f3031224c94?w=600",
                tags = listOf("Engineering", "Social", "Networking"),
                attendeeCount = 142,
                attendeesFromDept = 15,
                organizerId = "admin_user",
                organizerName = "Engineering & Tech Club",
                interestedCount = 38,
                attendeePhotos = mockAttendeePhotos(1, 5, 7)
            ),
            Event(
                id = "event_2",
                title = "Campus Coffee Meetup",
                description = "A casual coffee meetup for all students. Meet new friends, discover study partners, and enjoy great conversations over freshly brewed coffee.",
                dateTime = relativeTimeMillis(days = 5, baseMillis = now),
                endTime = relativeTimeMillis(days = 5, hours = 2, baseMillis = now),
                location = "Student Center Café",
                imageUrl = "https://images.unsplash.com/photo-1511920170033-f8396924c348?w=600",
                tags = listOf("Social", "Coffee", "Casual"),
                attendeeCount = 67,
                attendeesFromDept = 8,
                organizerId = "admin_user",
                organizerName = "Student Union",
                interestedCount = 21,
                attendeePhotos = mockAttendeePhotos(0, 2, 8)
            ),
            Event(
                id = "event_3",
                title = "Study Group: Data Structures",
                description = "Weekly study group for Data Structures and Algorithms. All CS students welcome!",
                dateTime = relativeTimeMillis(days = 2, baseMillis = now),
                endTime = relativeTimeMillis(days = 2, hours = 2, baseMillis = now),
                location = "Library Room 204",
                imageUrl = "https://images.unsplash.com/photo-1522202176988-66273c2fd55f?w=600",
                tags = listOf("Study", "CS", "Academic"),
                attendeeCount = 28,
                attendeesFromDept = 20,
                organizerId = "admin_user",
                organizerName = "Computer Science Department",
                interestedCount = 12,
                attendeePhotos = mockAttendeePhotos(5, 1)
            ),
            Event(
                id = "event_4",
                title = "Sports Day: Volleyball Tournament",
                description = "Annual inter-department volleyball tournament. Form your team and compete!",
                dateTime = relativeTimeMillis(days = 7, baseMillis = now),
                endTime = relativeTimeMillis(days = 7, hours = 4, baseMillis = now),
                location = "Sports Complex",
                imageUrl = "https://images.unsplash.com/photo-1574629810360-7efbbe195018?w=600",
                tags = listOf("Sports", "Tournament", "Fun"),
                attendeeCount = 200,
                attendeesFromDept = 30,
                organizerId = "admin_user",
                organizerName = "DBU Sports Office",
                interestedCount = 54,
                attendeePhotos = mockAttendeePhotos(3, 7, 9)
            ),
            Event(
                id = "event_5",
                title = "Freshmen Welcome Orientation",
                description = "Campus tour, student club booths, and Q&A session for new students.",
                dateTime = relativeTimeMillis(days = -2, baseMillis = now),
                endTime = relativeTimeMillis(days = -2, hours = 3, baseMillis = now),
                location = "Main Auditorium",
                imageUrl = "https://images.unsplash.com/photo-1540575467063-178a50c2df87?w=600",
                tags = listOf("Campus", "Orientation"),
                attendeeCount = 310,
                attendeesFromDept = 42,
                organizerId = "admin_user",
                organizerName = "Office of Student Affairs",
                interestedCount = 75,
                attendeePhotos = mockAttendeePhotos(2, 4, 6)
            ),
            Event(
                id = "event_6",
                title = "Tech Club Hackathon Kickoff",
                description = "Live team formation and project pitching session happening right now.",
                dateTime = relativeTimeMillis(hours = -1, baseMillis = now),
                endTime = relativeTimeMillis(hours = 2, baseMillis = now),
                location = "Innovation Lab",
                imageUrl = "https://images.unsplash.com/photo-1515187029135-18ee286d815b?w=600",
                tags = listOf("Tech", "CS", "Workshop"),
                attendeeCount = 85,
                attendeesFromDept = 24,
                organizerId = "admin_user",
                organizerName = "Engineering & Tech Club",
                interestedCount = 19,
                attendeePhotos = mockAttendeePhotos(5, 7)
            ),
            Event(
                id = "event_7",
                title = "Debate Society Open Night",
                description = "An evening of parliamentary debate and public speaking practice.",
                dateTime = relativeTimeMillis(days = -5, baseMillis = now),
                location = "Humanities Hall 102",
                imageUrl = "https://images.unsplash.com/photo-1475721027785-f74eccf877e2?w=600",
                tags = listOf("Academic", "Debate"),
                attendeeCount = 54,
                attendeesFromDept = 6,
                organizerId = "admin_user",
                organizerName = "Debate Society",
                interestedCount = 9,
                attendeePhotos = mockAttendeePhotos(4)
            )
        )
    }

    private fun Float.Companion.random(range: ClosedFloatingPointRange<Float>): Float {
        return range.start + Math.random().toFloat() * (range.endInclusive - range.start)
    }

    private fun ClosedFloatingPointRange<Float>.random(): Float {
        return start + Math.random().toFloat() * (endInclusive - start)
    }

    override suspend fun login(email: String, password: String): Result<User> {
        delay(1200)

        val isAdmin = email.lowercase() == "admin@dbu.edu.et"

        return Result.success(
            User(
                id = if (isAdmin) "admin_user" else "current_user",
                name = if (isAdmin) "Campus Admin" else "Dani M.",
                username = if (isAdmin) "dbu_admin" else "dani_m",
                age = 21,
                department = "Computer Science",
                year = 3,
                bio = if (isAdmin) "DBU Connect Administrator" else "Love coding and campus life!",
                photos = listOf("https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=400"),
                interests = listOf("Coffee", "Sports", "Music", "Studying", "Volunteering"),
                intent = "Friends",
                email = email,
                isProfileComplete = true,
                isAdmin = isAdmin
            )
        )
    }

    override suspend fun requestPasswordReset(email: String): Result<PasswordResetInfo> {
        delay(500)
        val isValidEmail = email.trim().contains("@")
        return if (isValidEmail) {
            Result.success(
                PasswordResetInfo(
                    email = email.trim(),
                    verificationCode = "123456"
                )
            )
        } else {
            Result.failure(Exception("Please enter a valid email address."))
        }
    }

    override suspend fun resetUserPassword(email: String, newPassword: String): Result<Boolean> {
        delay(500)
        return Result.success(true)
    }

    override suspend fun signUp(
        name: String,
        email: String,
        phone: String,
        password: String
    ): Result<User> {
        delay(1200)

        return Result.success(
            User(
                id = "user_${UUID.randomUUID()}",
                name = name,
                username = suggestUsernameFromName(name, email),
                age = 18,
                department = "",
                year = 1,
                bio = "",
                photos = emptyList(),
                interests = emptyList(),
                intent = "Friends",
                email = email,
                phone = phone,
                isProfileComplete = false
            )
        )
    }

    override suspend fun getDiscoverCards(filters: FilterSettings): Result<List<ProfileCard>> {
        delay(800)
        val filtered = mockProfiles.filter { profile ->
            (filters.intent.isBlank() || profile.intent == filters.intent) &&
            (filters.departments.isEmpty() || profile.department in filters.departments) &&
            (profile.year in filters.yearRange)
        }
        return Result.success(filtered)
    }

    override suspend fun likeProfile(userId: String): Result<Match?> {
        delay(500)
        // 30% chance of match
        return if (Math.random() < 0.3) {
            val match = Match(
                id = UUID.randomUUID().toString(),
                userAId = "current_user",
                userBId = userId,
                userName = mockProfiles.find { it.userId == userId }?.name ?: "Unknown",
                userPhotoUrl = mockProfiles.find { it.userId == userId }?.photoUrl ?: "",
                createdAt = System.currentTimeMillis(),
                isNew = true
            )
            Result.success(match)
        } else {
            Result.success(null)
        }
    }

    override suspend fun passProfile(userId: String): Result<Unit> {
        delay(200)
        return Result.success(Unit)
    }

    override suspend fun getMatches(): Result<List<Match>> {
        delay(600)
        return Result.success(mockMatches)
    }

    override suspend fun getMessages(chatId: String): Result<List<Message>> {
        delay(400)
        return Result.success(mockMessages.filter { it.chatId == chatId })
    }

    override suspend fun sendMessage(chatId: String, text: String): Result<Message> {
        delay(300)
        val message = Message(
            id = UUID.randomUUID().toString(),
            chatId = chatId,
            senderId = "current_user",
            text = text,
            timestamp = System.currentTimeMillis(),
            status = MessageStatus.SENT
        )
        return Result.success(message)
    }

    override suspend fun deleteMessage(messageId: String, deleteForBoth: Boolean): Result<Unit> {
        delay(300)
        return Result.success(Unit)
    }

    override suspend fun editMessage(messageId: String, newText: String): Result<Unit> {
        delay(300)
        return Result.success(Unit)
    }

    override suspend fun getEvents(): Result<List<Event>> {
        delay(600)
        return Result.success(partitionAndSortEvents(mockEvents).allOrdered)
    }

    override suspend fun createEvent(event: Event): Result<Event> {
        delay(800)
        val newEvent = event.copy(id = "event_${System.currentTimeMillis()}")
        val mutableEvents = mockEvents.toMutableList()
        mutableEvents.add(0, newEvent)
        mockEvents = mutableEvents
        return Result.success(newEvent)
    }

    override suspend fun rsvpEvent(eventId: String, status: RsvpStatus): Result<Event> {
        delay(400)
        val index = mockEvents.indexOfFirst { it.id == eventId }
        if (index == -1) return Result.failure(Exception("Event not found"))

        val updated = mockEvents[index].withOptimisticRsvp(status)
        mockEvents = mockEvents.toMutableList().apply { set(index, updated) }
        return Result.success(updated)
    }

    override suspend fun updateProfile(user: User): Result<User> {
        delay(800)
        return Result.success(user)
    }

    override suspend fun updatePrivacy(settings: PrivacySettings): Result<Unit> {
        delay(300)
        return Result.success(Unit)
    }

    private var mockBlockedUsers = listOf<BlockedUser>()
    private var mockSupportFeedback = listOf<Pair<String, String>>()

    override suspend fun reportUser(userId: String, reason: String, details: String): Result<Unit> {
        delay(300)
        return Result.success(Unit)
    }

    override suspend fun blockUser(userId: String): Result<Unit> {
        delay(300)
        val profile = mockProfiles.find { it.userId == userId }
        if (profile != null && mockBlockedUsers.none { it.id == userId }) {
            mockBlockedUsers = listOf(
                BlockedUser(
                    id = profile.userId,
                    name = profile.name,
                    department = profile.department,
                    year = profile.year,
                    photoUrl = profile.photoUrl,
                    blockedAt = System.currentTimeMillis()
                )
            ) + mockBlockedUsers
        }
        return Result.success(Unit)
    }

    override suspend fun getBlockedUsers(): Result<List<BlockedUser>> {
        delay(250)
        return Result.success(mockBlockedUsers)
    }

    override suspend fun unblockUser(userId: String): Result<Unit> {
        delay(250)
        mockBlockedUsers = mockBlockedUsers.filterNot { it.id == userId }
        return Result.success(Unit)
    }

    override suspend fun uploadProfilePhoto(
        userId: String,
        bytes: ByteArray,
        mimeType: String,
        extension: String
    ): Result<String> {
        delay(300)
        if (bytes.isEmpty()) return Result.failure(IllegalArgumentException("Empty image file"))
        return Result.success("https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=500")
    }

    override suspend fun uploadEventPoster(
        userId: String,
        bytes: ByteArray,
        mimeType: String,
        extension: String
    ): Result<String> {
        delay(300)
        if (bytes.isEmpty()) return Result.failure(IllegalArgumentException("Empty image file"))
        // Demo sessions keep the poster's local URI (the repository never uploads it), and
        // there is no stock poster to fall back on, so a direct call has nothing to return.
        return Result.failure(UnsupportedOperationException("Poster upload needs a signed-in account"))
    }

    override suspend fun submitSupportFeedback(category: String, message: String): Result<Unit> {
        delay(300)
        if (message.isBlank()) return Result.failure(IllegalArgumentException("Please enter feedback details"))
        mockSupportFeedback = mockSupportFeedback + (category to message.trim())
        return Result.success(Unit)
    }

    override suspend fun isUsernameAvailable(username: String): Result<Boolean> {
        val normalized = normalizeUsername(username)
        if (validateUsernameFormat(normalized) != null) return Result.success(false)
        val taken = mockProfiles.any { it.username.equals(normalized, ignoreCase = true) } ||
            normalized == "dbu_admin"
        return Result.success(!taken)
    }

    override suspend fun markMessagesAsRead(chatId: String, currentUserId: String): Result<Unit> {
        delay(100)
        // Keep the chat read, so the next getMatches() doesn't bring the unread count back
        mockMatches = mockMatches.map { match ->
            if (match.id == chatId && match.unreadCount != 0) match.copy(unreadCount = 0) else match
        }
        return Result.success(Unit)
    }

    private var mockFriendRequests = listOf(
        FriendRequest(
            id = "req_incoming_1",
            senderId = "user_4",
            receiverId = "current_user",
            otherUserId = "user_4",
            otherUserName = "Senait Hailu",
            otherUserUsername = "senait_law",
            otherUserPhotoUrl = "https://images.unsplash.com/photo-1534751516642-a131ffd10b7f?w=400",
            department = "Law (LLB)",
            year = 4,
            note = "Hey! Would love to connect and grab warm tea near the main library.",
            status = FriendRequestStatus.PENDING,
            isIncoming = true,
            createdAt = System.currentTimeMillis() - 900_000L
        ),
        FriendRequest(
            id = "req_incoming_2",
            senderId = "user_8",
            receiverId = "current_user",
            otherUserId = "user_8",
            otherUserName = "Eyerusalem Negash",
            otherUserUsername = "eyerus_pharm",
            otherUserPhotoUrl = "https://images.unsplash.com/photo-1529626455594-4ff0802cfb7e?w=400",
            department = "Pharmacy",
            year = 4,
            note = "Saw we share studying and coffee interests!",
            status = FriendRequestStatus.PENDING,
            isIncoming = true,
            createdAt = System.currentTimeMillis() - 3_600_000L
        )
    )

    private var mockNotifications = listOf(
        Notification(
            id = "notif_req_1",
            type = NotificationType.FRIEND_REQUEST,
            title = "New Connection Request",
            message = "Senait Hailu: \"Hey! Would love to connect and grab warm tea near the main library.\"",
            fromUserId = "user_4",
            fromUserName = "Senait Hailu",
            fromUserPhoto = "https://images.unsplash.com/photo-1534751516642-a131ffd10b7f?w=400",
            relatedId = "req_incoming_1",
            timestamp = System.currentTimeMillis() - 900_000L,
            isRead = false
        ),
        Notification(
            id = "notif_1",
            type = NotificationType.REQUEST_ACCEPTED,
            title = "Connection Accepted",
            message = "Gelila Birhanu accepted your friend request — say hi!",
            fromUserId = "user_0",
            fromUserName = "Gelila Birhanu",
            fromUserPhoto = "https://images.unsplash.com/photo-1531123897727-8f129e1688ce?w=500",
            relatedId = "match_0",
            timestamp = System.currentTimeMillis() - 1_800_000L,
            isRead = false
        ),
        Notification(
            id = "notif_2",
            type = NotificationType.NEW_MESSAGE,
            title = "Gelila Birhanu",
            message = "It was good! Yours?",
            fromUserId = "user_0",
            fromUserName = "Gelila Birhanu",
            fromUserPhoto = "https://images.unsplash.com/photo-1531123897727-8f129e1688ce?w=500",
            relatedId = "match_0",
            timestamp = System.currentTimeMillis() - 540_000L,
            isRead = false
        )
    )

    override suspend fun getNotifications(): Result<List<Notification>> =
        Result.success(mockNotifications.sortedByDescending { it.timestamp })

    override suspend fun markNotificationAsReadRemote(id: String): Result<Unit> {
        mockNotifications = mockNotifications.map { if (it.id == id) it.copy(isRead = true) else it }
        return Result.success(Unit)
    }

    override suspend fun markAllNotificationsAsReadRemote(userId: String): Result<Unit> {
        mockNotifications = mockNotifications.map { it.copy(isRead = true) }
        return Result.success(Unit)
    }

    override suspend fun getFriendRequests(): Result<List<FriendRequest>> {
        delay(300)
        return Result.success(
            mockFriendRequests
                .filter { it.status == FriendRequestStatus.PENDING }
                .sortedByDescending { it.createdAt }
        )
    }

    override suspend fun sendFriendRequest(userId: String, note: String): Result<FriendRequest> {
        delay(300)
        val profile = mockProfiles.find { it.userId == userId }
            ?: return Result.failure(Exception("Student not found"))

        val incoming = mockFriendRequests.find {
            it.otherUserId == userId && it.isIncoming && it.status == FriendRequestStatus.PENDING
        }
        if (incoming != null) {
            respondFriendRequest(incoming.id, accept = true)
            return Result.success(incoming.copy(status = FriendRequestStatus.ACCEPTED))
        }

        val existing = mockFriendRequests.find {
            it.otherUserId == userId && !it.isIncoming && it.status == FriendRequestStatus.PENDING
        }
        if (existing != null) {
            return Result.success(existing)
        }

        val created = FriendRequest(
            id = "req_${System.currentTimeMillis()}",
            senderId = "current_user",
            receiverId = userId,
            otherUserId = userId,
            otherUserName = profile.name,
            otherUserPhotoUrl = profile.photoUrl,
            department = profile.department,
            year = profile.year,
            note = note.trim(),
            status = FriendRequestStatus.PENDING,
            isIncoming = false,
            createdAt = System.currentTimeMillis()
        )
        mockFriendRequests = listOf(created) + mockFriendRequests
        mockProfiles = mockProfiles.map {
            if (it.userId == userId) {
                it.copy(connectionStatus = ConnectionStatus.REQUEST_SENT, pendingRequestId = created.id)
            } else {
                it
            }
        }
        return Result.success(created)
    }

    override suspend fun cancelFriendRequest(userId: String): Result<Unit> {
        delay(250)
        mockFriendRequests = mockFriendRequests.filterNot {
            it.otherUserId == userId && !it.isIncoming && it.status == FriendRequestStatus.PENDING
        }
        mockProfiles = mockProfiles.map {
            if (it.userId == userId && it.connectionStatus == ConnectionStatus.REQUEST_SENT) {
                it.copy(connectionStatus = ConnectionStatus.NONE, pendingRequestId = null)
            } else {
                it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun respondFriendRequest(requestId: String, accept: Boolean): Result<Match?> {
        delay(300)
        val request = mockFriendRequests.find { it.id == requestId && it.status == FriendRequestStatus.PENDING }
            ?: return Result.failure(Exception("Friend request not found"))

        mockFriendRequests = mockFriendRequests.filterNot { it.id == requestId }
        mockNotifications = mockNotifications.map {
            if (it.relatedId == requestId && it.type == NotificationType.FRIEND_REQUEST) {
                it.copy(isRead = true)
            } else {
                it
            }
        }

        if (!accept) {
            mockProfiles = mockProfiles.map {
                if (it.userId == request.otherUserId) {
                    it.copy(connectionStatus = ConnectionStatus.NONE, pendingRequestId = null)
                } else {
                    it
                }
            }
            return Result.success(null)
        }

        val existingMatch = mockMatches.find {
            it.userBId == request.otherUserId || it.userAId == request.otherUserId
        }
        val createdMatch = existingMatch ?: Match(
            id = "match_${System.currentTimeMillis()}",
            userAId = "current_user",
            userBId = request.otherUserId,
            userName = request.otherUserName,
            userPhotoUrl = request.otherUserPhotoUrl,
            createdAt = System.currentTimeMillis(),
            isNew = true
        ).also { created ->
            mockMatches = listOf(created) + mockMatches
        }

        mockProfiles = mockProfiles.map {
            if (it.userId == request.otherUserId) {
                it.copy(connectionStatus = ConnectionStatus.CONNECTED, pendingRequestId = null)
            } else {
                it
            }
        }
        return Result.success(createdMatch)
    }

    private var mockStudyGroups = listOf(
        StudyGroup(
            id = "sg_1",
            title = "Data Structures & Algorithms Prep",
            courseCode = "CS204",
            department = "Computer Science",
            description = "Weekly problem-solving on trees, graphs, and dynamic programming ahead of midterms.",
            meetingTime = "Mon & Wed • 4:00 PM",
            location = "Main Library Room 204",
            creatorId = "current_user",
            memberCount = 5,
            maxMembers = 8,
            isJoined = true,
            isInviteOnly = false
        ),
        StudyGroup(
            id = "sg_2",
            title = "Software Architecture & Design Patterns",
            courseCode = "SE302",
            department = "Software Engineering",
            description = "Reviewing MVVM, clean architecture, and UML case studies with past exam questions.",
            meetingTime = "Tue & Thu • 3:30 PM",
            location = "ICT Center Lab 2",
            creatorId = "user_2",
            memberCount = 4,
            maxMembers = 10,
            isJoined = false
        ),
        StudyGroup(
            id = "sg_3",
            title = "Signals & Systems Problem Solving",
            courseCode = "ECE210",
            department = "Electrical and Computer Engineering",
            description = "Focused Fourier and Laplace transform practice group.",
            meetingTime = "Wed & Fri • 2:00 PM",
            location = "Engineering Block B-12",
            creatorId = "user_3",
            memberCount = 6,
            maxMembers = 6,
            isJoined = false
        ),
        StudyGroup(
            id = "sg_4",
            title = "Structural Analysis II Review",
            courseCode = "CE305",
            department = "Civil Engineering",
            description = "Solving beam deflection, truss analysis, and indeterminate structure assignments together.",
            meetingTime = "Sat • 10:00 AM",
            location = "Engineering Study Hall 3",
            creatorId = "user_4",
            memberCount = 3,
            maxMembers = 8,
            isJoined = false
        ),
        StudyGroup(
            id = "sg_5",
            title = "Clinical Anatomy Peer Review",
            courseCode = "MBBS201",
            department = "Medicine (MBBS)",
            description = "Flashcard drills and anatomy atlas review for second-year medical students.",
            meetingTime = "Mon, Wed & Fri • 6:00 PM",
            location = "Asrat Woldeyes Reading Hall",
            creatorId = "user_0",
            memberCount = 7,
            maxMembers = 10,
            isJoined = true
        ),
        StudyGroup(
            id = "sg_6",
            title = "Database Systems & SQL Lab",
            courseCode = "IT204",
            department = "Information Technology",
            description = "Normalization exercises, indexing, and PostgreSQL query tuning practice.",
            meetingTime = "Thu • 4:30 PM",
            location = "ICT Center Lab 1",
            creatorId = "user_5",
            memberCount = 4,
            maxMembers = 8,
            isJoined = false
        )
    )

    override suspend fun getStudyGroups(): Result<List<StudyGroup>> {
        delay(500)
        return Result.success(mockStudyGroups.sortedWith(compareByDescending<StudyGroup> { it.isJoined }.thenBy { it.title }))
    }

    override suspend fun createStudyGroup(group: StudyGroup): Result<StudyGroup> {
        delay(600)
        val created = group.copy(
            id = "sg_${System.currentTimeMillis()}",
            courseCode = group.courseCode.trim().uppercase(),
            creatorId = group.creatorId.ifBlank { "current_user" },
            memberCount = 1,
            isJoined = true
        )
        mockStudyGroups = listOf(created) + mockStudyGroups
        return Result.success(created)
    }

    override suspend fun joinStudyGroup(groupId: String): Result<StudyGroup> =
        updateMockStudyGroupMembership(groupId, join = true)

    override suspend fun leaveStudyGroup(groupId: String): Result<StudyGroup> =
        updateMockStudyGroupMembership(groupId, join = false)

    override suspend fun getStudyGroupMembers(groupId: String): Result<List<StudyGroupMember>> {
        delay(200)
        val group = mockStudyGroups.find { it.id == groupId }
            ?: return Result.failure(Exception("Study group not found"))
        val members = buildList {
            add(
                StudyGroupMember(
                    userId = group.creatorId,
                    name = if (group.creatorId == "current_user") "Dani M." else mockProfiles.find { it.userId == group.creatorId }?.name ?: "Group Owner",
                    username = if (group.creatorId == "current_user") "dani_m" else mockProfiles.find { it.userId == group.creatorId }?.username ?: "owner",
                    department = group.department,
                    year = 3,
                    photoUrl = mockProfiles.find { it.userId == group.creatorId }?.photoUrl.orEmpty(),
                    isOwner = true
                )
            )
            mockProfiles
                .filter { it.userId != group.creatorId }
                .take((group.memberCount - 1).coerceAtLeast(0))
                .forEach { profile ->
                    add(
                        StudyGroupMember(
                            userId = profile.userId,
                            name = profile.name,
                            username = profile.username,
                            department = profile.department,
                            year = profile.year,
                            photoUrl = profile.photoUrl,
                            isOwner = false
                        )
                    )
                }
        }
        return Result.success(members)
    }

    override suspend fun updateStudyGroup(group: StudyGroup): Result<StudyGroup> {
        delay(350)
        val index = mockStudyGroups.indexOfFirst { it.id == group.id }
        if (index == -1) return Result.failure(Exception("Study group not found"))
        val current = mockStudyGroups[index]
        val updated = current.copy(
            title = group.title.trim(),
            courseCode = group.courseCode.trim().uppercase(),
            department = group.department.trim(),
            description = group.description.trim(),
            meetingTime = group.meetingTime.trim(),
            location = group.location.trim(),
            maxMembers = group.maxMembers.coerceAtLeast(current.memberCount),
            isInviteOnly = group.isInviteOnly
        )
        mockStudyGroups = mockStudyGroups.toMutableList().apply { set(index, updated) }
        return Result.success(updated)
    }

    override suspend fun removeStudyGroupMember(groupId: String, userId: String): Result<Unit> {
        delay(250)
        val index = mockStudyGroups.indexOfFirst { it.id == groupId }
        if (index == -1) return Result.failure(Exception("Study group not found"))
        val current = mockStudyGroups[index]
        mockStudyGroups = mockStudyGroups.toMutableList().apply {
            set(index, current.copy(memberCount = (current.memberCount - 1).coerceAtLeast(1)))
        }
        return Result.success(Unit)
    }

    override suspend fun transferStudyGroupOwnership(groupId: String, newOwnerId: String): Result<StudyGroup> {
        delay(250)
        val index = mockStudyGroups.indexOfFirst { it.id == groupId }
        if (index == -1) return Result.failure(Exception("Study group not found"))
        val updated = mockStudyGroups[index].copy(creatorId = newOwnerId)
        mockStudyGroups = mockStudyGroups.toMutableList().apply { set(index, updated) }
        return Result.success(updated)
    }

    override suspend fun deleteStudyGroup(groupId: String): Result<Unit> {
        delay(250)
        mockStudyGroups = mockStudyGroups.filterNot { it.id == groupId }
        return Result.success(Unit)
    }

    private var mockStudyGroupInvites = listOf(
        StudyGroupInvite(
            id = "sgi_mock_1",
            groupId = "sg_2",
            groupTitle = "Software Architecture & Design Patterns",
            courseCode = "SE302",
            department = "Software Engineering",
            inviterId = "user_2",
            inviterName = "Hanna Tadesse",
            inviterUsername = "hanna_t",
            inviterPhotoUrl = "https://images.unsplash.com/photo-1508214751196-bcfd4ca60f91?w=500",
            status = StudyGroupInviteStatus.PENDING,
            createdAt = System.currentTimeMillis() - 900_000L
        )
    )

    private val sentGroupInvitesByGroup = mutableMapOf<String, MutableSet<String>>()

    override suspend fun searchStudentsForInvite(groupId: String, query: String): Result<List<StudyGroupInviteCandidate>> {
        delay(200)
        val group = mockStudyGroups.find { it.id == groupId }
            ?: return Result.failure(Exception("Study group not found"))
        val cleaned = normalizeUsername(query)
        val friendIds = mockMatches.flatMap { listOf(it.userAId, it.userBId) }.toSet()
        val memberIds = mockProfiles
            .filter { it.userId != group.creatorId }
            .take((group.memberCount - 1).coerceAtLeast(0))
            .map { it.userId }
            .toSet() + group.creatorId
        val invitedIds = sentGroupInvitesByGroup[groupId].orEmpty()

        val candidates = mockProfiles
            .filter { profile ->
                cleaned.isEmpty() ||
                    profile.username.lowercase().contains(cleaned) ||
                    profile.name.lowercase().contains(cleaned) ||
                    profile.department.lowercase().contains(cleaned)
            }
            .map { profile ->
                StudyGroupInviteCandidate(
                    userId = profile.userId,
                    name = profile.name,
                    username = profile.username,
                    department = profile.department,
                    year = profile.year,
                    photoUrl = profile.photoUrl,
                    isFriend = profile.userId in friendIds,
                    isAlreadyMember = profile.userId in memberIds,
                    hasPendingInvite = profile.userId in invitedIds
                )
            }
            .sortedWith(
                compareByDescending<StudyGroupInviteCandidate> { it.isFriend }
                    .thenBy { it.isAlreadyMember }
                    .thenBy { it.hasPendingInvite }
                    .thenBy { it.name }
            )
        return Result.success(candidates)
    }

    override suspend fun sendStudyGroupInvite(groupId: String, targetUserId: String): Result<StudyGroupInvite> {
        delay(250)
        val group = mockStudyGroups.find { it.id == groupId }
            ?: return Result.failure(Exception("Study group not found"))
        val target = mockProfiles.find { it.userId == targetUserId }
            ?: return Result.failure(Exception("Student not found"))
        sentGroupInvitesByGroup.getOrPut(groupId) { mutableSetOf() }.add(targetUserId)
        val invite = StudyGroupInvite(
            id = "sgi_${System.currentTimeMillis()}",
            groupId = group.id,
            groupTitle = group.title,
            courseCode = group.courseCode,
            department = group.department,
            inviterId = "current_user",
            inviterName = "Dani M.",
            inviterUsername = "dani_m",
            inviterPhotoUrl = "",
            status = StudyGroupInviteStatus.PENDING,
            createdAt = System.currentTimeMillis()
        )
        return Result.success(invite)
    }

    override suspend fun getMyStudyGroupInvites(): Result<List<StudyGroupInvite>> {
        delay(200)
        return Result.success(mockStudyGroupInvites.filter { it.status == StudyGroupInviteStatus.PENDING })
    }

    override suspend fun respondStudyGroupInvite(inviteId: String, accept: Boolean): Result<StudyGroupInvite> {
        delay(250)
        val invite = mockStudyGroupInvites.find { it.id == inviteId }
            ?: return Result.failure(Exception("Invite not found"))
        val updatedInvite = invite.copy(
            status = if (accept) StudyGroupInviteStatus.ACCEPTED else StudyGroupInviteStatus.DECLINED
        )
        if (accept) {
            updateMockStudyGroupMembership(invite.groupId, join = true).getOrElse {
                return Result.failure(it)
            }
        }
        mockStudyGroupInvites = mockStudyGroupInvites.filterNot { it.id == inviteId }
        mockNotifications = mockNotifications.map {
            if (it.relatedId == inviteId && it.type == NotificationType.STUDY_GROUP_INVITE) {
                it.copy(isRead = true)
            } else it
        }
        return Result.success(updatedInvite)
    }

    private val mockGroupMessagesByGroup = mutableMapOf(
        "sg_1" to mutableListOf(
            StudyGroupMessage(
                id = "sgm_1",
                groupId = "sg_1",
                senderId = "current_user",
                senderName = "Dani M.",
                senderUsername = "dani_m",
                senderIsOwner = true,
                text = "Welcome! Please review Lecture 5 (Trees & Graphs) before Wednesday's session.",
                isPinned = true,
                timestamp = System.currentTimeMillis() - 7_200_000L
            ),
            StudyGroupMessage(
                id = "sgm_2",
                groupId = "sg_1",
                senderId = "user_2",
                senderName = "Hanna Tadesse",
                senderUsername = "hanna_t",
                senderPhotoUrl = "https://images.unsplash.com/photo-1508214751196-bcfd4ca60f91?w=500",
                text = "@dani_m should we also cover Dijkstra's algorithm on the whiteboard?",
                mentionedUsernames = listOf("dani_m"),
                timestamp = System.currentTimeMillis() - 3_600_000L
            ),
            StudyGroupMessage(
                id = "sgm_3",
                groupId = "sg_1",
                senderId = "current_user",
                senderName = "Dani M.",
                senderUsername = "dani_m",
                senderIsOwner = true,
                text = "Yes! Bring two practice problems from the past exam PDF.",
                replyToId = "sgm_2",
                replyToSenderName = "Hanna Tadesse",
                replyToText = "@dani_m should we also cover Dijkstra's algorithm on the whiteboard?",
                timestamp = System.currentTimeMillis() - 1_800_000L
            )
        )
    )

    override suspend fun getStudyGroupMessages(groupId: String): Result<List<StudyGroupMessage>> {
        delay(200)
        return Result.success(
            mockGroupMessagesByGroup[groupId]?.sortedBy { it.timestamp }.orEmpty()
        )
    }

    override suspend fun sendStudyGroupMessage(
        groupId: String,
        text: String,
        replyToId: String?,
        mentionedUsernames: List<String>
    ): Result<StudyGroupMessage> {
        delay(200)
        val group = mockStudyGroups.find { it.id == groupId }
            ?: return Result.failure(Exception("Study group not found"))
        val list = mockGroupMessagesByGroup.getOrPut(groupId) { mutableListOf() }
        val replyTarget = replyToId?.let { id -> list.find { it.id == id } }
        val message = StudyGroupMessage(
            id = "sgm_${System.currentTimeMillis()}",
            groupId = groupId,
            senderId = "current_user",
            senderName = "Dani M.",
            senderUsername = "dani_m",
            senderIsOwner = group.creatorId == "current_user",
            text = text.trim(),
            replyToId = replyTarget?.id,
            replyToSenderName = replyTarget?.senderName.orEmpty(),
            replyToText = replyTarget?.text.orEmpty(),
            mentionedUsernames = mentionedUsernames,
            timestamp = System.currentTimeMillis()
        )
        list.add(message)
        return Result.success(message)
    }

    override suspend fun pinStudyGroupMessage(
        groupId: String,
        messageId: String,
        pinned: Boolean
    ): Result<StudyGroupMessage> {
        delay(150)
        val list = mockGroupMessagesByGroup[groupId]
            ?: return Result.failure(Exception("No messages found"))
        val index = list.indexOfFirst { it.id == messageId }
        if (index == -1) return Result.failure(Exception("Message not found"))
        if (pinned) {
            for (i in list.indices) {
                if (list[i].isPinned) {
                    list[i] = list[i].copy(isPinned = false)
                }
            }
        }
        val updated = list[index].copy(isPinned = pinned)
        list[index] = updated
        return Result.success(updated)
    }

    private suspend fun updateMockStudyGroupMembership(groupId: String, join: Boolean): Result<StudyGroup> {
        delay(350)
        val index = mockStudyGroups.indexOfFirst { it.id == groupId }
        if (index == -1) return Result.failure(Exception("Study group not found"))

        val current = mockStudyGroups[index]
        val updated = if (join) {
            if (current.isJoined) {
                current
            } else {
                if (current.memberCount >= current.maxMembers) {
                    return Result.failure(Exception("This study group is already full."))
                }
                current.copy(isJoined = true, memberCount = current.memberCount + 1)
            }
        } else {
            if (!current.isJoined) {
                current
            } else {
                current.copy(isJoined = false, memberCount = (current.memberCount - 1).coerceAtLeast(0))
            }
        }
        mockStudyGroups = mockStudyGroups.toMutableList().apply { set(index, updated) }
        return Result.success(updated)
    }
}
