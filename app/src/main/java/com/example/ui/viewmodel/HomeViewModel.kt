package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Broadcast
import com.example.data.model.BroadcastStatus
import com.example.data.model.Game
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.BroadcastRepository
import com.example.data.remote.TournamentRepository
import com.example.data.remote.UserCommunityRepository
import com.example.data.remote.unwrapFirestoreMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val userRepo: UserCommunityRepository,
    private val tourneyRepo: TournamentRepository,
    private val broadcastRepo: BroadcastRepository,
    private val currentUserId: String
) : ViewModel() {

    init {
        viewModelScope.launch(Dispatchers.IO) {
            userRepo.ensureUserProfileInitialized()
            tourneyRepo.seedStarterGamesIfEmpty()
        }
    }

    val currentUserProfile: StateFlow<UserProfile?> = userRepo.observeUserProfile(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val unreadNotificationsCount: StateFlow<Int> = userRepo.observeNotifications(currentUserId)
        .map { list -> list.count { !it.readStatus } }
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val liveBroadcasts: StateFlow<UiState<List<Broadcast>>> = broadcastRepo.observePublicBroadcasts()
        .map<List<Broadcast>, UiState<List<Broadcast>>> { list ->
            UiState.Success(list.filter { it.status == BroadcastStatus.LIVE.name })
        }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load live broadcasts")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val tournaments: StateFlow<UiState<List<Tournament>>> = tourneyRepo.observePublicTournaments()
        .map<List<Tournament>, UiState<List<Tournament>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load tournaments")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val games: StateFlow<UiState<List<Game>>> = tourneyRepo.observeApprovedGames()
        .map<List<Game>, UiState<List<Game>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load games")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val publicUsers: StateFlow<List<UserProfile>> = userRepo.observePublicUsers()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val publicTeams: StateFlow<List<Team>> = userRepo.observePublicTeams()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
}
