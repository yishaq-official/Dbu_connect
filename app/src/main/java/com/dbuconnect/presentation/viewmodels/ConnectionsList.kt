package com.dbuconnect.presentation.viewmodels

import com.dbuconnect.data.models.ConnectionStatus
import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.ProfileCard

/**
 * One person in the Connections list.
 *
 * [department] is empty and [year] is 0 when the person's student card isn't cached, and [card]
 * is null then too. [connectedAt] is when the connection was made (the match's creation time).
 */
internal data class ConnectionEntry(
    val chatId: String,
    val userId: String,
    val name: String,
    val photoUrl: String,
    val department: String,
    val year: Int = 0,
    val isOnline: Boolean,
    val connectedAt: Long = 0L,
    val card: ProfileCard?
)

/**
 * Builds the connections list from the user's matches and the cached student cards.
 *
 * The person in each match is the user who isn't [currentUserId]. When the current id is unknown,
 * the side that has a cached card is used. Each person appears once, newest connection first
 * (ties sorted by name), and [query] matches the name or the department.
 */
internal fun buildConnections(
    matches: List<Match>,
    cards: List<ProfileCard>,
    currentUserId: String?,
    query: String = ""
): List<ConnectionEntry> {
    val cardsByUserId = cards.associateBy { it.userId }
    val trimmed = query.trim()
    return matches
        .sortedByDescending { it.createdAt }
        .map { match ->
            val friendId = friendUserId(match, currentUserId, cardsByUserId)
            val card = cardsByUserId[friendId]
            ConnectionEntry(
                chatId = match.id,
                userId = friendId,
                name = match.userName.ifBlank { card?.name.orEmpty() },
                photoUrl = match.userPhotoUrl.ifBlank { card?.photoUrl.orEmpty() },
                department = card?.department?.trim().orEmpty(),
                year = card?.year ?: 0,
                isOnline = match.isOnline,
                connectedAt = match.createdAt,
                card = card
            )
        }
        // The newest match is kept when the same person appears more than once.
        .distinctBy { it.userId }
        .filter { entry ->
            trimmed.isEmpty() ||
                entry.name.contains(trimmed, ignoreCase = true) ||
                entry.department.contains(trimmed, ignoreCase = true)
        }
        .sortedWith(
            compareByDescending<ConnectionEntry> { it.connectedAt }
                .thenBy { it.name.lowercase() }
        )
}

/** How the Connections tab lays people out: a horizontal [row] on top, then a 2-column [grid]. */
internal data class ConnectionsLayout(
    val row: List<ConnectionEntry> = emptyList(),
    val grid: List<ConnectionEntry> = emptyList()
)

/** With this many people or fewer, everyone goes in the grid. */
internal const val CONNECTIONS_GRID_ONLY_MAX = 3

/**
 * Splits [connections] (already newest first) into the row and the grid. The first half goes in
 * the row (the extra person, when the count is odd) and the rest in the grid, so each person
 * appears once. With [CONNECTIONS_GRID_ONLY_MAX] people or fewer, or while [isSearching],
 * everyone goes in the grid.
 */
internal fun splitConnections(
    connections: List<ConnectionEntry>,
    isSearching: Boolean
): ConnectionsLayout {
    if (isSearching || connections.size <= CONNECTIONS_GRID_ONLY_MAX) {
        return ConnectionsLayout(grid = connections)
    }
    val rowCount = (connections.size + 1) / 2
    return ConnectionsLayout(
        row = connections.take(rowCount),
        grid = connections.drop(rowCount)
    )
}

/**
 * The student card to show for a connection, in the cards and the profile sheet. It uses the
 * cached card when there is one, or a minimal card built from the match otherwise. Either way
 * the status is CONNECTED, so the card and the sheet offer Message.
 */
internal fun ConnectionEntry.toProfileCard(): ProfileCard {
    val cached = card
    return if (cached != null) {
        cached.copy(
            name = cached.name.ifBlank { name },
            photoUrl = cached.photoUrl.ifBlank { photoUrl },
            connectionStatus = ConnectionStatus.CONNECTED,
            pendingRequestId = null
        )
    } else {
        ProfileCard(
            id = "connection_$userId",
            userId = userId,
            photoUrl = photoUrl,
            name = name,
            age = 0,
            department = department,
            year = year,
            interests = emptyList(),
            connectionStatus = ConnectionStatus.CONNECTED
        )
    }
}

private fun friendUserId(
    match: Match,
    currentUserId: String?,
    cardsByUserId: Map<String, ProfileCard>
): String = when {
    currentUserId != null && match.userAId == currentUserId -> match.userBId
    currentUserId != null && match.userBId == currentUserId -> match.userAId
    match.userBId in cardsByUserId -> match.userBId
    match.userAId in cardsByUserId -> match.userAId
    else -> match.userBId
}
