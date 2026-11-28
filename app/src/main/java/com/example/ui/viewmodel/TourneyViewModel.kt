package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ApprovalMode
import com.example.data.model.ContentVisibility
import com.example.data.model.Game
import com.example.data.model.MatchStatus
import com.example.data.model.RegistrationMethod
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.TournamentFormat
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentRegistration
import com.example.data.model.TournamentStanding
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.TournamentRepository
import com.example.data.remote.UserCommunityRepository
import com.example.data.remote.unwrapFirestoreMessage
import com.example.service.ArenaNotificationHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class TourneyViewModel(
    private val tourneyRepo: TournamentRepository,
    private val userRepo: UserCommunityRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _selectedTournamentId = MutableStateFlow<String?>(null)

    val currentUserProfile: StateFlow<UserProfile?> = userRepo.observeUserProfile(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val games: StateFlow<List<Game>> = tourneyRepo.observeApprovedGames()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myTeams: StateFlow<List<Team>> = userRepo.observeMyTeams(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val followingUids: StateFlow<Set<String>> = userRepo.observeFollowing(currentUserId)
        .map { list -> list.map { it.targetUid }.toSet() }
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val publicTournaments: StateFlow<UiState<List<Tournament>>> = tourneyRepo.observePublicTournaments()
        .map<List<Tournament>, UiState<List<Tournament>>> { UiState.Success(it) }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load tournaments"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val organizedTournaments: StateFlow<UiState<List<Tournament>>> =
        tourneyRepo.observeMyOrganizedTournaments(currentUserId)
            .map<List<Tournament>, UiState<List<Tournament>>> { UiState.Success(it) }
            .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load organized tournaments"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val authorizedTournaments: StateFlow<List<Tournament>> =
        tourneyRepo.observeAuthorizedTournaments(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val selectedTournament: StateFlow<Tournament?> = _selectedTournamentId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(null) else tourneyRepo.observeTournament(id)
        }
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val approvedRegistrations: StateFlow<List<TournamentRegistration>> = selectedTournament
        .flatMapLatest { t ->
            if (t == null) flowOf(emptyList())
            else tourneyRepo.observeApprovedRegistrations(t.id)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val hostRegistrations: StateFlow<List<TournamentRegistration>> = selectedTournament
        .flatMapLatest { t ->
            if (t == null || t.hostUid != currentUserId) flowOf(emptyList())
            else tourneyRepo.observeHostRegistrations(t.id, currentUserId)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myRegistrations: StateFlow<List<TournamentRegistration>> = selectedTournament
        .flatMapLatest { t ->
            if (t == null) flowOf(emptyList())
            else tourneyRepo.observeMyRegistrations(t.id, currentUserId)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val matches: StateFlow<List<TournamentMatch>> = selectedTournament
        .flatMapLatest { t ->
            if (t == null) flowOf(emptyList())
            else tourneyRepo.observeMatches(t, currentUserId)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val standings: StateFlow<List<TournamentStanding>> = selectedTournament
        .flatMapLatest { t ->
            if (t == null) flowOf(emptyList())
            else tourneyRepo.observeStandings(t, currentUserId)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun selectTournament(tournamentId: String?) {
        _selectedTournamentId.value = tournamentId
    }

    fun createTournament(
        title: String,
        game: Game,
        description: String,
        coverKey: String,
        format: TournamentFormat,
        registrationMethod: RegistrationMethod,
        approvalMode: ApprovalMode,
        visibility: ContentVisibility,
        maxParticipants: Long,
        startDateMillis: Long,
        registrationDeadlineMillis: Long,
        rulesText: String,
        prizeDetails: String,
        onCreated: (tournamentId: String, privateCode: String?) -> Unit
    ) {
        viewModelScope.launch {
            val hostName = currentUserProfile.value?.username?.ifBlank { currentUserProfile.value?.displayName } ?: "Organizer"
            tourneyRepo.createTournament(
                hostUsername = hostName,
                title = title,
                game = game,
                description = description,
                coverKey = coverKey,
                format = format,
                registrationMethod = registrationMethod,
                approvalMode = approvalMode,
                visibility = visibility,
                maxParticipants = maxParticipants,
                startDateMillis = startDateMillis,
                registrationDeadlineMillis = registrationDeadlineMillis,
                rulesText = rulesText,
                prizeDetails = prizeDetails
            ).onSuccess { (id, code) ->
                _events.tryEmit("Tournament published!")
                onCreated(id, code)
            }.onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to create tournament") }
        }
    }

    fun registerIndividual(tournament: Tournament, note: String) {
        viewModelScope.launch {
            val profile = currentUserProfile.value
            val name = profile?.displayName?.ifBlank { profile.username } ?: "Competitor"
            tourneyRepo.registerForTournament(
                tournament = tournament,
                applicantName = name,
                note = note.takeIf { it.isNotBlank() }
            ).onSuccess { status ->
                ArenaNotificationHelper.subscribeToTournamentTopic(tournament.id)
                _events.tryEmit("Registration submitted (${status.name})")
            }.onFailure { _events.tryEmit(it.localizedMessage ?: "Registration failed") }
        }
    }

    fun registerTeam(tournament: Tournament, team: Team, note: String) {
        viewModelScope.launch {
            tourneyRepo.registerForTournament(
                tournament = tournament,
                applicantName = team.leaderName,
                teamId = team.id,
                teamName = "[${team.tag}] ${team.name}",
                rosterNames = team.memberNames,
                note = note.takeIf { it.isNotBlank() }
            ).onSuccess { status ->
                ArenaNotificationHelper.subscribeToTournamentTopic(tournament.id)
                _events.tryEmit("Team registration submitted (${status.name})")
            }.onFailure { _events.tryEmit(it.localizedMessage ?: "Team registration failed") }
        }
    }

    fun reviewRegistration(tournamentId: String, registration: TournamentRegistration, approve: Boolean) {
        viewModelScope.launch {
            tourneyRepo.reviewRegistration(tournamentId, registration, approve)
                .onSuccess {
                    _events.tryEmit(if (approve) "Participant approved" else "Application rejected")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Review action failed") }
        }
    }

    fun generateBracketOrSchedule(tournament: Tournament) {
        viewModelScope.launch {
            tourneyRepo.generateScheduleAndBrackets(tournament, approvedRegistrations.value)
                .onSuccess { count ->
                    _events.tryEmit("Generated $count matches & brackets!")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not generate schedule") }
        }
    }

    fun updateMatchResult(
        tournament: Tournament,
        match: TournamentMatch,
        scoreA: Long,
        scoreB: Long,
        status: MatchStatus,
        announcement: String
    ) {
        viewModelScope.launch {
            tourneyRepo.updateMatchResult(tournament, match, scoreA, scoreB, status, announcement)
                .onSuccess { _events.tryEmit("Match updated") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Match update failed") }
        }
    }

    fun updateTournamentStatus(tournamentId: String, status: TournamentStatus) {
        viewModelScope.launch {
            tourneyRepo.updateTournamentStatus(tournamentId, status)
                .onSuccess { _events.tryEmit("Tournament status: ${status.name}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Status update failed") }
        }
    }

    fun likeTournament(tournamentId: String) {
        viewModelScope.launch {
            tourneyRepo.likeTournament(tournamentId)
        }
    }

    fun toggleFollowOrganizer(organizerUid: String, organizerUsername: String) {
        viewModelScope.launch {
            val myName = currentUserProfile.value?.username ?: "Player"
            val isFollowing = organizerUid in followingUids.value
            if (isFollowing) userRepo.unfollowUser(organizerUid)
            else userRepo.followUser(myName, organizerUid, organizerUsername)
        }
    }

    fun loadPrivateCodeForTournament(tournament: Tournament, onLoaded: (String) -> Unit) {
        viewModelScope.launch {
            tourneyRepo.getOrCreatePrivateCode(tournament)
                .onSuccess { onLoaded(it) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Unable to load private code") }
        }
    }

    fun regeneratePrivateCodeForTournament(tournament: Tournament, onRegenerated: (String) -> Unit) {
        viewModelScope.launch {
            tourneyRepo.regeneratePrivateCode(tournament)
                .onSuccess {
                    _events.tryEmit("New tournament code & QR generated!")
                    onRegenerated(it)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to regenerate code") }
        }
    }

    fun registerNewGame(name: String, category: String, description: String, platform: String, coverKey: String) {
        viewModelScope.launch {
            tourneyRepo.registerGame(name, category, description, platform, coverKey)
                .onSuccess { _events.tryEmit("Game '$name' added to Vish Arena directory!") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not register game") }
        }
    }
}
