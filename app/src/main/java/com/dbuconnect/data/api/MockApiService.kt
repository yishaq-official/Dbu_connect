package com.dbuconnect.data.api

import com.dbuconnect.data.models.*
import kotlinx.coroutines.delay
import java.util.Collections
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MockApiService @Inject constructor() : DBUApiService {

    private val swipedUserIds = Collections.synchronizedSet(mutableSetOf<String>())
    private val sessionMatchedUserIds = Collections.synchronizedSet(mutableSetOf<String>())
    private val incomingLikeUserIds = setOf("user_4", "user_6", "user_8", "user_9")

    private val mockProfiles = listOf(
        ProfileCard(
            id = "card_0",
            userId = "user_0",
            photoUrl = "https://images.unsplash.com/photo-1531123897727-8f129e1688ce?w=400",
            name = "Gelila Birhanu",
            age = 21,
            department = "Medicine (MBBS)",
            year = 3,
            interests = listOf("Music", "Fitness", "Reading", "Coffee"),
            distance = 0.8f,
            bio = "Medical student at Asrat Woldeyes campus. Usually at the library studying or listening to classic music. Let's grab hot tea to survive the chilly Debre Berhan weather!",
            intent = "Friends"
        ),
        ProfileCard(
            id = "card_1",
            userId = "user_1",
            photoUrl = "https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=400",
            name = "Abel Tekle",
            age = 22,
            department = "Software Engineering",
            year = 4,
            interests = listOf("Technology", "Coffee", "Gaming", "Studying"),
            distance = 1.2f,
            bio = "Software Engineering senior. Usually coding at the Computing Lab or finding the best Macchiato spot on campus. Let's team up for final projects!",
            intent = "Study Buddy"
        ),
        ProfileCard(
            id = "card_2",
            userId = "user_2",
            photoUrl = "https://images.unsplash.com/photo-1508214751196-bcfd4ca60f91?w=400",
            name = "Bethlehem Kassahun",
            age = 20,
            department = "Accounting and Finance",
            year = 2,
            interests = listOf("Reading", "Photography", "Art", "Travel"),
            distance = 0.5f,
            bio = "Sophomore studying Accounting. Love reading Ethiopian fiction and photography. Let's find beautiful spots around DBU to take cool pictures!",
            intent = "Friends"
        ),
        ProfileCard(
            id = "card_3",
            userId = "user_3",
            photoUrl = "https://images.unsplash.com/photo-1519085360753-af0119f7cbe7?w=400",
            name = "Naod Kassahun",
            age = 23,
            department = "Civil Engineering",
            year = 5,
            interests = listOf("Sports", "Coffee", "Travel", "Movies"),
            distance = 2.1f,
            bio = "Civil Engineering graduating student. Passionate about structural design. Love football, hiking around the beautiful Debre Berhan hills, and deep conversations.",
            intent = "Dating"
        ),
        ProfileCard(
            id = "card_4",
            userId = "user_4",
            photoUrl = "https://images.unsplash.com/photo-1534751516642-a131ffd10b7f?w=400",
            name = "Senait Hailu",
            age = 22,
            department = "Law (LLB)",
            year = 4,
            interests = listOf("Volunteering", "Reading", "Debate", "Studying"),
            distance = 1.5f,
            bio = "Future lawyer. Love debating, volunteering, and learning about human rights. Looking for friends who enjoy good books and warm tea on campus.",
            intent = "Friends"
        ),
        ProfileCard(
            id = "card_5",
            userId = "user_5",
            photoUrl = "https://images.unsplash.com/photo-1489980508314-941910ded1f4?w=400",
            name = "Kirubel Worku",
            age = 21,
            department = "Computer Science",
            year = 3,
            interests = listOf("Technology", "Coffee", "Debate", "Gaming"),
            distance = 0.9f,
            bio = "Computer Science junior. Building dynamic mobile apps. Let's debate about tech or find the best spots to grab a snack near DBU main gate!",
            intent = "Study Buddy"
        ),
        ProfileCard(
            id = "card_6",
            userId = "user_6",
            photoUrl = "https://images.unsplash.com/photo-1567532939604-b6b5b0db2604?w=400",
            name = "Kidist Lemma",
            age = 20,
            department = "Environmental Science",
            year = 2,
            interests = listOf("Nature", "Volunteering", "Travel", "Movies"),
            distance = 1.1f,
            bio = "Nature lover studying Environmental Science. Passionate about green campus initiatives. Let's hang out near the DBU main quad or plant some trees!",
            intent = "Friends"
        ),
        ProfileCard(
            id = "card_7",
            userId = "user_7",
            photoUrl = "https://images.unsplash.com/photo-1501196354995-cbb51c65aaea?w=400",
            name = "Yared Kassaye",
            age = 22,
            department = "Mechanical Engineering",
            year = 4,
            interests = listOf("Sports", "Music", "Fitness", "Nature"),
            distance = 1.7f,
            bio = "Mechanical Engineering senior. Loves sports, playing acoustic guitar, and fitness. Always up for an outdoor running session in the cold DB morning air!",
            intent = "Dating"
        ),
        ProfileCard(
            id = "card_8",
            userId = "user_8",
            photoUrl = "https://images.unsplash.com/photo-1529626455594-4ff0802cfb7e?w=400",
            name = "Eyerusalem Negash",
            age = 21,
            department = "Pharmacy",
            year = 4,
            interests = listOf("Music", "Cooking", "Studying", "Coffee"),
            distance = 0.6f,
            bio = "Pharmacy student. Almost done! Love baking, listening to classic Ethiopian music, and chatting about healthcare. Let's be friends!",
            intent = "Study Buddy"
        ),
        ProfileCard(
            id = "card_9",
            userId = "user_9",
            photoUrl = "https://images.unsplash.com/photo-1492562080023-ab3db95bfbce?w=400",
            name = "Mikias Solomon",
            age = 21,
            department = "Economics",
            year = 3,
            interests = listOf("Gaming", "Movies", "Sports", "Coffee"),
            distance = 1.4f,
            bio = "Economics junior. Let's talk about finance, watch action movies, or play a quick FIFA match. Looking for chill friends around DBU!",
            intent = "Friends"
        )
    )

    private val mockMatches = listOf(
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
                attendeesFromDept = 15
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
                attendeesFromDept = 8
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
                attendeesFromDept = 20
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
                attendeesFromDept = 30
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
                attendeesFromDept = 42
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
                attendeesFromDept = 24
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
                attendeesFromDept = 6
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
        // Issue #12 demo toggle: an email starting with "incomplete" (e.g. incomplete@gmail.com)
        // signs in with only the required fields filled, so the completeness nudge shows (40%).
        // New sign-ups are also incomplete by default (see signUp below).
        val isDemoIncomplete = !isAdmin && email.trim().lowercase().startsWith("incomplete")

        return Result.success(
            User(
                id = if (isAdmin) "admin_user" else "current_user",
                name = if (isAdmin) "Campus Admin" else "Dani M.",
                age = 21,
                department = "Computer Science",
                year = 3,
                bio = when {
                    isAdmin -> "DBU Connect Administrator"
                    isDemoIncomplete -> ""
                    else -> "Love coding and campus life!"
                },
                photos = if (isDemoIncomplete) emptyList()
                    else listOf("https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=400"),
                interests = if (isDemoIncomplete) emptyList()
                    else listOf("Coffee", "Sports", "Music", "Studying", "Volunteering"),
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
            profile.userId !in swipedUserIds &&
            (filters.intent.isBlank() || profile.intent == filters.intent) &&
            (filters.departments.isEmpty() || profile.department in filters.departments) &&
            (profile.year in filters.yearRange)
        }
        return Result.success(filtered)
    }

    override suspend fun getPeopleWhoLikedYou(): Result<List<ProfileCard>> {
        delay(300)
        val existingMatchUserIds = mockMatches.map { it.userBId }.toSet()
        val incoming = mockProfiles.filter { profile ->
            profile.userId in incomingLikeUserIds &&
                profile.userId !in swipedUserIds &&
                profile.userId !in existingMatchUserIds &&
                profile.userId !in sessionMatchedUserIds
        }
        return Result.success(incoming)
    }

    override suspend fun likeProfile(userId: String): Result<Match?> {
        delay(500)
        swipedUserIds.add(userId)
        val isIncomingLike = userId in incomingLikeUserIds
        return if (isIncomingLike || Math.random() < 0.3) {
            sessionMatchedUserIds.add(userId)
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
        swipedUserIds.add(userId)
        return Result.success(Unit)
    }

    override suspend fun undoSwipe(userId: String): Result<Unit> {
        delay(150)
        swipedUserIds.remove(userId)
        return Result.success(Unit)
    }

    override fun resetSessionState() {
        swipedUserIds.clear()
        sessionMatchedUserIds.clear()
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

    override suspend fun reportUser(userId: String, reason: String, details: String): Result<Unit> {
        delay(300)
        return Result.success(Unit)
    }

    override suspend fun blockUser(userId: String): Result<Unit> {
        delay(300)
        return Result.success(Unit)
    }

    override suspend fun markMessagesAsRead(chatId: String, currentUserId: String): Result<Unit> {
        delay(100)
        return Result.success(Unit)
    }

    override suspend fun getNotifications(): Result<List<Notification>> = Result.success(
        listOf(
            Notification(
                id = "notif_1",
                type = NotificationType.MUTUAL_LIKE,
                title = "It's a Match! 🎉",
                message = "You and Gelila liked each other! Start chatting now.",
                fromUserId = "user_0",
                fromUserName = "Gelila",
                fromUserPhoto = "https://images.unsplash.com/photo-1531123897727-8f129e1688ce?w=500",
                timestamp = System.currentTimeMillis() - 600000,
                isRead = false
            ),
            Notification(
                id = "notif_2",
                type = NotificationType.NEW_MESSAGE,
                title = "Gelila",
                message = "It was good! Yours?",
                fromUserId = "user_0",
                fromUserName = "Gelila",
                fromUserPhoto = "https://images.unsplash.com/photo-1531123897727-8f129e1688ce?w=500",
                timestamp = System.currentTimeMillis() - 540000,
                isRead = false
            )
        )
    )

    override suspend fun markNotificationAsReadRemote(id: String): Result<Unit> = Result.success(Unit)

    override suspend fun markAllNotificationsAsReadRemote(userId: String): Result<Unit> = Result.success(Unit)

    private var mockStudyGroups = listOf(
        StudyGroup(
            id = "sg_1",
            title = "Data Structures & Algorithms Prep",
            courseCode = "CS204",
            department = "Computer Science",
            description = "Weekly problem-solving on trees, graphs, and dynamic programming ahead of midterms.",
            meetingTime = "Mon & Wed • 4:00 PM",
            location = "Main Library Room 204",
            creatorId = "user_1",
            memberCount = 5,
            maxMembers = 8,
            isJoined = true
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
