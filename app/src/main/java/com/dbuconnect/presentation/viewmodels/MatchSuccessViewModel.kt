package com.dbuconnect.presentation.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbuconnect.data.api.getValidPhotoUrl
import com.dbuconnect.data.models.Match
import com.dbuconnect.data.models.User
import com.dbuconnect.data.repository.AppRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MatchSuccessState(
    val matchName: String = "Someone",
    val matchPhotoUrl: String = "",
    val userPhotoUrl: String = ""
)

/** Issue #10: what the celebration shows for a match and the signed-in user. */
fun matchSuccessState(match: Match?, currentUser: User?): MatchSuccessState {
    val matchName = match?.userName?.takeIf { it.isNotBlank() } ?: "Someone"
    val matchId = match?.userBId?.takeIf { it.isNotBlank() } ?: "match"
    return MatchSuccessState(
        matchName = matchName,
        matchPhotoUrl = getValidPhotoUrl(match?.userPhotoUrl, matchId, matchName),
        userPhotoUrl = getValidPhotoUrl(
            currentUser?.photos?.firstOrNull(),
            currentUser?.id ?: "current_user",
            currentUser?.name?.takeIf { it.isNotBlank() } ?: "Me"
        )
    )
}

/**
 * Issue #10: loads both people's avatars for the match celebration. The match is
 * already in Room by the time Discover navigates here (AppRepository.likeProfile
 * inserts it before the match result is emitted).
 */
@HiltViewModel
class MatchSuccessViewModel @Inject constructor(
    private val repository: AppRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val matchId: String = savedStateHandle["matchId"] ?: ""

    private val _state = MutableStateFlow(matchSuccessState(match = null, currentUser = null))
    val state: StateFlow<MatchSuccessState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val currentUser = repository.getCurrentUser()
            repository.observeMatch(matchId).collect { match ->
                _state.value = matchSuccessState(match, currentUser)
            }
        }
    }
}
