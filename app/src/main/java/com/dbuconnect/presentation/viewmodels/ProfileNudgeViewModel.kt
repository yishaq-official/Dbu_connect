package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.models.User
import com.dbuconnect.data.repository.AppRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Issue #12: remembers which users dismissed the completeness nudge. Held in memory
 * only, so the banner comes back on the next app launch ("dismissed for the session").
 * Keyed by user id so a different account on the same device still sees it.
 */
@Singleton
class ProfileNudgeSession @Inject constructor() {
    private val _dismissedUserIds = MutableStateFlow<Set<String>>(emptySet())
    val dismissedUserIds: StateFlow<Set<String>> = _dismissedUserIds.asStateFlow()

    fun dismiss(userId: String) {
        _dismissedUserIds.update { it + userId }
    }
}

/** What the nudge banner shows. */
data class ProfileNudgeState(
    val userId: String,
    val percent: Int,
    val tip: String,
    /** Edit Profile step holding the first missing field. */
    val targetStep: Int
)

/**
 * Pure mapping from the current user to the banner, or null when it should be hidden:
 * no signed-in user, the user dismissed it this session, or the profile is 100% complete.
 */
fun profileNudgeState(user: User?, dismissedUserIds: Set<String>): ProfileNudgeState? {
    if (user == null || user.id in dismissedUserIds) return null
    val completeness = ProfileCompletenessCalculator.calculate(user)
    val next = completeness.nextItem ?: return null
    return ProfileNudgeState(
        userId = user.id,
        percent = completeness.percent,
        tip = next.tip,
        targetStep = next.setupStep
    )
}

@HiltViewModel
class ProfileNudgeViewModel @Inject constructor(
    repository: AppRepository,
    private val session: ProfileNudgeSession
) : ViewModel() {

    // Observes the Room user row, so the banner updates (and disappears at 100%)
    // as soon as Edit Profile saves - for Supabase and mock profiles alike
    val nudge: StateFlow<ProfileNudgeState?> = combine(
        repository.observeCurrentUser(),
        session.dismissedUserIds,
        ::profileNudgeState
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun dismiss() {
        nudge.value?.let { session.dismiss(it.userId) }
    }
}
