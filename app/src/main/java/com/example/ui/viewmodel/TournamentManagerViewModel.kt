package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ApprovalMode
import com.example.data.model.Broadcast
import com.example.data.model.CompetitionType
import com.example.data.model.DisputeStatus
import com.example.data.model.Game
import com.example.data.model.MatchDispute
import com.example.data.model.MatchStatus
import com.example.data.model.OrganizerActivationMode
import com.example.data.model.OrganizerProfile
import com.example.data.model.OrganizerStatus
import com.example.data.model.PlatformSettings
import com.example.data.model.RegistrationMethod
import com.example.data.model.RegistrationStatus
import com.example.data.model.Team
import com.example.data.model.Tournament
import com.example.data.model.TournamentAnnouncement
import com.example.data.model.TournamentChatMessage
import com.example.data.model.TournamentFormat
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentRegistration
import com.example.data.model.TournamentStanding
import com.example.data.model.TournamentStatus
import com.example.data.model.TournamentVisibility
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.BroadcastRepository
import com.example.data.remote.TournamentManagerRepository
import com.example.data.remote.TournamentRepository
import com.example.data.remote.UserCommunityRepository
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ManagerDashboardStats(
    val totalTournaments: Int = 0,
    val draftTournaments: Int = 0,
    val pendingApprovals: Int = 0,
    val activeTournaments: Int = 0,
    val upcomingTournaments: Int = 0,
    val completedTournaments: Int = 0,
    val registeredTeams: Int = 0,
    val registeredPlayers: Int = 0,
    val pendingApplications: Int = 0,
    val scheduledMatches: Int = 0,
    val liveMatches: Int = 0,
    val completedMatches: Int = 0,
    val openDisputes: Int = 0
)

data class ManagerActivityItem(
    val id: String,
    val category: String,
    val title: String,
    val subtitle: String,
    val timestampMs: Long,
    val tournamentId: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class TournamentManagerViewModel(
    private val managerRepo: TournamentManagerRepository,
    private val tourneyRepo: TournamentRepository,
    private val broadcastRepo: BroadcastRepository,
    private val userRepo: UserCommunityRepository,
    val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    private val _selectedTournamentId = MutableStateFlow<String?>(null)
    val selectedTournamentId: StateFlow<String?> = _selectedTournamentId.asStateFlow()

    private val _detailTournament = MutableStateFlow<Tournament?>(null)

    val userProfile: StateFlow<UserProfile?> = userRepo.observeUserProfile(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val organizerProfile: StateFlow<OrganizerProfile?> = managerRepo.observeMyOrganizerProfile(currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val organizerPolicy: StateFlow<PlatformSettings> = managerRepo.observeOrganizerPolicy()
        .catch { emit(PlatformSettings()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings())

    val isAdmin: StateFlow<Boolean> = userRepo.observeIsAdmin(currentUserId)
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val allOrganizerProfiles: StateFlow<List<OrganizerProfile>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) managerRepo.observeAllOrganizerProfiles() else flowOf(emptyList())
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val publicUsers: StateFlow<List<UserProfile>> = userRepo.observePublicUsers()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val games: StateFlow<List<Game>> = tourneyRepo.observeApprovedGames()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val publicTeams: StateFlow<List<Team>> = userRepo.observePublicTeams()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val publicBroadcasts: StateFlow<List<Broadcast>> = broadcastRepo.observePublicBroadcasts()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myBroadcasts: StateFlow<List<Broadcast>> = broadcastRepo.observeMyBroadcasts(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myManagedTournaments: StateFlow<List<Tournament>> = combine(
        tourneyRepo.observeMyOrganizedTournaments(currentUserId).catch { emit(emptyList()) },
        managerRepo.observeAssignedManagerTournaments(currentUserId).catch { emit(emptyList()) },
        isAdmin.flatMapLatest { admin ->
            if (admin) tourneyRepo.observeAllTournamentsForAdmin().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }
    ) { hosted, assigned, adminAll ->
        (hosted + assigned + adminAll)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val selectedTournament: StateFlow<Tournament?> = combine(
        myManagedTournaments,
        _selectedTournamentId
    ) { list, selectedId ->
        list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val allRegistrations: StateFlow<List<TournamentRegistration>> = myManagedTournaments
        .flatMapLatest { list ->
            val top = list.take(10)
            if (top.isEmpty()) flowOf(emptyList())
            else combine(top.map { t ->
                managerRepo.observeTournamentRegistrations(t.id, t.hostUid)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                        emit(emptyList())
                    }
            }) { arrays -> arrays.flatMap { it } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allMatches: StateFlow<List<TournamentMatch>> = combine(myManagedTournaments, isAdmin) { list, admin -> list to admin }
        .flatMapLatest { (list, admin) ->
            val top = list.take(10)
            if (top.isEmpty()) flowOf(emptyList())
            else combine(top.map { t ->
                tourneyRepo.observeMatches(t, currentUserId, isAdmin = admin)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                        emit(emptyList())
                    }
            }) { arrays -> arrays.flatMap { it } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allDisputes: StateFlow<List<MatchDispute>> = combine(myManagedTournaments, isAdmin) { list, admin -> list to admin }
        .flatMapLatest { (list, admin) ->
            val top = list.take(10)
            if (top.isEmpty()) flowOf(emptyList())
            else combine(top.map { t ->
                managerRepo.observeTournamentDisputes(t, currentUserId, isAdmin = admin)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                        emit(emptyList())
                    }
            }) { arrays -> arrays.flatMap { it } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allAnnouncements: StateFlow<List<TournamentAnnouncement>> = combine(myManagedTournaments, isAdmin) { list, admin -> list to admin }
        .flatMapLatest { (list, admin) ->
            val top = list.take(10)
            if (top.isEmpty()) flowOf(emptyList())
            else combine(top.map { t ->
                managerRepo.observeTournamentAnnouncements(t, currentUserId, isAdmin = admin)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                        emit(emptyList())
                    }
            }) { arrays -> arrays.flatMap { it } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val selectedTournamentChat: StateFlow<List<TournamentChatMessage>> = combine(selectedTournament, isAdmin) { t, admin -> t to admin }
        .flatMapLatest { (t, admin) ->
            if (t == null) flowOf(emptyList()) else managerRepo.observeTournamentChat(t, currentUserId, isAdmin = admin)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val selectedTournamentStandings: StateFlow<List<TournamentStanding>> = combine(selectedTournament, isAdmin) { t, admin -> t to admin }
        .flatMapLatest { (t, admin) ->
            if (t == null) flowOf(emptyList()) else tourneyRepo.observeStandings(t, currentUserId, isAdmin = admin)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val detailDisputes: StateFlow<List<MatchDispute>> = combine(_detailTournament, isAdmin) { t, admin -> t to admin }
        .flatMapLatest { (t, admin) ->
            if (t == null) flowOf(emptyList()) else managerRepo.observeTournamentDisputes(t, currentUserId, isAdmin = admin)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val detailAnnouncements: StateFlow<List<TournamentAnnouncement>> = combine(_detailTournament, isAdmin) { t, admin -> t to admin }
        .flatMapLatest { (t, admin) ->
            if (t == null) flowOf(emptyList()) else managerRepo.observeTournamentAnnouncements(t, currentUserId, isAdmin = admin)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val detailChat: StateFlow<List<TournamentChatMessage>> = combine(_detailTournament, isAdmin) { t, admin -> t to admin }
        .flatMapLatest { (t, admin) ->
            if (t == null) flowOf(emptyList()) else managerRepo.observeTournamentChat(t, currentUserId, isAdmin = admin)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dashboardStats: StateFlow<ManagerDashboardStats> = combine(
        myManagedTournaments,
        allRegistrations,
        allMatches,
        allDisputes
    ) { tournaments, regs, matches, disputes ->
        ManagerDashboardStats(
            totalTournaments = tournaments.size,
            draftTournaments = tournaments.count { it.status == TournamentStatus.DRAFT.name },
            pendingApprovals = tournaments.count { it.status == TournamentStatus.PENDING_APPROVAL.name },
            activeTournaments = tournaments.count { it.status == TournamentStatus.ONGOING.name },
            upcomingTournaments = tournaments.count { it.status == TournamentStatus.UPCOMING.name },
            completedTournaments = tournaments.count { it.status == TournamentStatus.COMPLETED.name },
            registeredTeams = regs.count { !it.teamId.isNullOrBlank() && it.status != RegistrationStatus.CANCELLED.name && it.status != RegistrationStatus.WITHDRAWN.name },
            registeredPlayers = regs.count { it.teamId.isNullOrBlank() && it.status != RegistrationStatus.CANCELLED.name && it.status != RegistrationStatus.WITHDRAWN.name },
            pendingApplications = regs.count { it.status == RegistrationStatus.PENDING.name || it.status == RegistrationStatus.WAITLISTED.name },
            scheduledMatches = matches.count { it.status == MatchStatus.SCHEDULED.name || it.status == MatchStatus.READY.name },
            liveMatches = matches.count { it.status == MatchStatus.LIVE.name },
            completedMatches = matches.count { it.status == MatchStatus.COMPLETED.name },
            openDisputes = disputes.count { it.status !in listOf(DisputeStatus.RESOLVED.name, DisputeStatus.REJECTED.name) }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ManagerDashboardStats())

    val recentActivities: StateFlow<List<ManagerActivityItem>> = combine(
        allRegistrations,
        allMatches,
        allDisputes,
        allAnnouncements
    ) { regs, matches, disputes, announcements ->
        val items = mutableListOf<ManagerActivityItem>()
        regs.take(15).forEach { r ->
            val ts = r.updatedAt?.toDate()?.time ?: r.createdAt?.toDate()?.time ?: 0L
            val name = r.teamName ?: r.applicantName
            items += ManagerActivityItem(
                id = "reg_${r.tournamentId}_${r.id}",
                category = if (r.status == RegistrationStatus.APPROVED.name) "APPROVED" else "REGISTRATION",
                title = "$name • ${r.status}",
                subtitle = if (!r.teamId.isNullOrBlank()) "Team registration" else "Individual registration",
                timestampMs = ts,
                tournamentId = r.tournamentId
            )
        }
        matches.take(20).forEach { m ->
            val ts = m.updatedAt?.toDate()?.time ?: m.createdAt?.toDate()?.time ?: 0L
            items += ManagerActivityItem(
                id = "match_${m.tournamentId}_${m.id}",
                category = "MATCH",
                title = "${m.participantAName} ${m.scoreA}-${m.scoreB} ${m.participantBName}",
                subtitle = "${m.groupName} • ${m.status}",
                timestampMs = ts,
                tournamentId = m.tournamentId
            )
        }
        disputes.take(10).forEach { d ->
            val ts = d.updatedAt?.toDate()?.time ?: d.createdAt?.toDate()?.time ?: 0L
            items += ManagerActivityItem(
                id = "disp_${d.tournamentId}_${d.id}",
                category = "DISPUTE",
                title = "Dispute: ${d.matchTitle}",
                subtitle = "${d.reason} • ${d.status}",
                timestampMs = ts,
                tournamentId = d.tournamentId
            )
        }
        announcements.take(10).forEach { a ->
            val ts = a.createdAt?.toDate()?.time ?: 0L
            items += ManagerActivityItem(
                id = "ann_${a.tournamentId}_${a.id}",
                category = "ANNOUNCEMENT",
                title = a.title,
                subtitle = "Sent to ${a.recipientScope} (${a.recipientCount})",
                timestampMs = ts,
                tournamentId = a.tournamentId
            )
        }
        items.sortedByDescending { it.timestampMs }.take(25)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun isCurrentEmailVerified(): Boolean = managerRepo.isEmailVerified()

    fun selectTournament(tournamentId: String?) {
        _selectedTournamentId.value = tournamentId
    }

    fun setDetailTournament(tournament: Tournament?) {
        _detailTournament.value = tournament
    }

    fun submitSelfActivation(
        organizerBio: String,
        country: String,
        contactEmail: String,
        contactPhone: String,
        acceptedTerms: Boolean,
        acceptedRules: Boolean,
        onCompleted: (OrganizerStatus) -> Unit
    ) {
        val profile = userProfile.value ?: UserProfile(
            userId = currentUserId,
            username = "org_${currentUserId.take(6)}",
            displayName = "Tournament Manager"
        )
        viewModelScope.launch {
            managerRepo.submitSelfActivation(
                userProfile = profile,
                organizerBio = organizerBio,
                country = country,
                contactEmail = contactEmail,
                contactPhone = contactPhone,
                acceptedTerms = acceptedTerms,
                acceptedRules = acceptedRules
            ).onSuccess { status ->
                val msg = if (status == OrganizerStatus.ACTIVE) {
                    "Tournament Manager role activated!"
                } else {
                    "Activation request submitted for Super Admin review."
                }
                _events.tryEmit(msg)
                onCompleted(status)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Activation failed")
            }
        }
    }

    fun updateOrganizerProfile(updated: OrganizerProfile) {
        viewModelScope.launch {
            managerRepo.updateOrganizerProfileAndSettings(updated)
                .onSuccess { _events.tryEmit("Organizer profile & preferences saved") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save organizer profile") }
        }
    }

    fun updateOrganizerPolicy(mode: OrganizerActivationMode, requireVerifiedEmail: Boolean) {
        viewModelScope.launch {
            managerRepo.updateOrganizerPolicy(mode, requireVerifiedEmail)
                .onSuccess { _events.tryEmit("Activation policy updated: ${mode.name}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update policy") }
        }
    }

    fun adminAssignOrganizerRole(
        targetUser: UserProfile,
        status: OrganizerStatus,
        assignTournamentId: String? = null
    ) {
        viewModelScope.launch {
            managerRepo.adminAssignOrganizerRole(targetUser, status, assignTournamentId)
                .onSuccess { _events.tryEmit("${targetUser.displayName} updated to ${status.name}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Role assignment failed") }
        }
    }

    fun createExtendedTournament(
        title: String,
        game: Game,
        description: String,
        coverKey: String,
        posterKey: String,
        format: TournamentFormat,
        competitionType: CompetitionType,
        registrationMethod: RegistrationMethod,
        approvalMode: ApprovalMode,
        visibility: TournamentVisibility,
        initialStatus: TournamentStatus,
        maxParticipants: Long,
        minTeamSize: Long,
        maxTeamSize: Long,
        waitlistEnabled: Boolean,
        startDateMillis: Long,
        endDateMillis: Long,
        registrationOpenMillis: Long,
        registrationDeadlineMillis: Long,
        matchIntervalMinutes: Long,
        timezoneId: String,
        contactInfo: String,
        rulesText: String,
        prizeDetails: String,
        onCreated: (String, String?) -> Unit
    ) {
        viewModelScope.launch {
            val hostName = organizerProfile.value?.username?.ifBlank { userProfile.value?.username }
                ?: userProfile.value?.username?.ifBlank { userProfile.value?.displayName }
                ?: "Organizer"
            managerRepo.createExtendedTournament(
                hostUsername = hostName,
                title = title,
                game = game,
                description = description,
                coverKey = coverKey,
                posterKey = posterKey,
                format = format,
                competitionType = competitionType,
                registrationMethod = registrationMethod,
                approvalMode = approvalMode,
                visibility = visibility,
                initialStatus = initialStatus,
                maxParticipants = maxParticipants,
                minTeamSize = minTeamSize,
                maxTeamSize = maxTeamSize,
                waitlistEnabled = waitlistEnabled,
                startDateMillis = startDateMillis,
                endDateMillis = endDateMillis,
                registrationOpenMillis = registrationOpenMillis,
                registrationDeadlineMillis = registrationDeadlineMillis,
                matchIntervalMinutes = matchIntervalMinutes,
                timezoneId = timezoneId,
                contactInfo = contactInfo,
                rulesText = rulesText,
                prizeDetails = prizeDetails
            ).onSuccess { (id, code) ->
                _selectedTournamentId.value = id
                _events.tryEmit("Tournament '${title.trim()}' saved (${initialStatus.name})!")
                onCreated(id, code)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to create tournament")
            }
        }
    }

    fun updateTournamentConfiguration(
        tournament: Tournament,
        title: String,
        description: String,
        coverKey: String,
        posterKey: String,
        format: TournamentFormat,
        competitionType: CompetitionType,
        registrationMethod: RegistrationMethod,
        approvalMode: ApprovalMode,
        visibility: TournamentVisibility,
        status: TournamentStatus,
        maxParticipants: Long,
        minTeamSize: Long,
        maxTeamSize: Long,
        waitlistEnabled: Boolean,
        startDateMillis: Long,
        endDateMillis: Long,
        registrationOpenMillis: Long,
        registrationDeadlineMillis: Long,
        matchIntervalMinutes: Long,
        timezoneId: String,
        contactInfo: String,
        rulesText: String,
        prizeDetails: String
    ) {
        viewModelScope.launch {
            managerRepo.updateTournamentConfiguration(
                tournament = tournament,
                title = title,
                description = description,
                coverKey = coverKey,
                posterKey = posterKey,
                format = format,
                competitionType = competitionType,
                registrationMethod = registrationMethod,
                approvalMode = approvalMode,
                visibility = visibility,
                status = status,
                maxParticipants = maxParticipants,
                minTeamSize = minTeamSize,
                maxTeamSize = maxTeamSize,
                waitlistEnabled = waitlistEnabled,
                startDateMillis = startDateMillis,
                endDateMillis = endDateMillis,
                registrationOpenMillis = registrationOpenMillis,
                registrationDeadlineMillis = registrationDeadlineMillis,
                matchIntervalMinutes = matchIntervalMinutes,
                timezoneId = timezoneId,
                contactInfo = contactInfo,
                rulesText = rulesText,
                prizeDetails = prizeDetails
            ).onSuccess {
                _events.tryEmit("Tournament configuration updated!")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to update tournament")
            }
        }
    }

    fun updateTournamentStatus(tournamentId: String, status: TournamentStatus) {
        viewModelScope.launch {
            tourneyRepo.updateTournamentStatus(tournamentId, status)
                .onSuccess { _events.tryEmit("Tournament status: ${status.name}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Status update failed") }
        }
    }

    fun updateTournamentModeration(
        tournamentId: String,
        chatEnabled: Boolean,
        chatCompetitorsOnly: Boolean,
        mutedUids: List<String>
    ) {
        viewModelScope.launch {
            managerRepo.updateTournamentModeration(tournamentId, chatEnabled, chatCompetitorsOnly, mutedUids)
                .onSuccess { _events.tryEmit("Chat moderation settings updated") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Moderation update failed") }
        }
    }

    fun updateRegistrationDetails(
        tournamentId: String,
        registration: TournamentRegistration,
        newStatus: RegistrationStatus? = null,
        assignedNumber: String? = null,
        groupName: String? = null,
        eligibilityVerified: Boolean? = null,
        infoRequestNote: String? = null,
        rosterNames: List<String>? = null
    ) {
        viewModelScope.launch {
            managerRepo.updateRegistrationDetails(
                tournamentId = tournamentId,
                registration = registration,
                newStatus = newStatus,
                assignedNumber = assignedNumber,
                groupName = groupName,
                eligibilityVerified = eligibilityVerified,
                infoRequestNote = infoRequestNote,
                rosterNames = rosterNames
            ).onSuccess {
                _events.tryEmit(
                    newStatus?.let { "Registration marked ${it.name}" } ?: "Participant record updated"
                )
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Participant update failed")
            }
        }
    }

    fun checkInByScannedPass(
        tournamentId: String,
        rawPass: String,
        onResult: (Result<TournamentRegistration>) -> Unit
    ) {
        viewModelScope.launch {
            val result = managerRepo.checkInRegistration(tournamentId, rawPass, checkedIn = true)
            result.onSuccess { reg ->
                _events.tryEmit("Checked in: ${reg.teamName ?: reg.applicantName}")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Check-in verification failed")
            }
            onResult(result)
        }
    }

    fun toggleRegistrationCheckIn(
        tournamentId: String,
        registration: TournamentRegistration
    ) {
        val nextChecked = !registration.checkedIn
        viewModelScope.launch {
            managerRepo.checkInRegistration(tournamentId, registration.id, checkedIn = nextChecked)
                .onSuccess { reg ->
                    _events.tryEmit(
                        if (nextChecked) "${reg.teamName ?: reg.applicantName} checked in"
                        else "${reg.teamName ?: reg.applicantName} check-in cleared"
                    )
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to update check-in")
                }
        }
    }

    fun generateBracketOrSchedule(tournament: Tournament, approvedRegistrations: List<TournamentRegistration>) {
        viewModelScope.launch {
            tourneyRepo.generateScheduleAndBrackets(tournament, approvedRegistrations)
                .onSuccess { count -> _events.tryEmit("Generated $count matches & brackets!") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Schedule generation failed") }
        }
    }

    fun createManualMatch(
        tournament: Tournament,
        roundNumber: Long,
        groupName: String,
        participantAId: String,
        participantAName: String,
        participantBId: String,
        participantBName: String,
        scheduledTimeMillis: Long,
        matchNumber: Long
    ) {
        viewModelScope.launch {
            managerRepo.createManualMatch(
                tournament = tournament,
                roundNumber = roundNumber,
                groupName = groupName,
                participantAId = participantAId,
                participantAName = participantAName,
                participantBId = participantBId,
                participantBName = participantBName,
                scheduledTimeMillis = scheduledTimeMillis,
                matchNumber = matchNumber
            ).onSuccess {
                _events.tryEmit("Manual fixture created")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to create fixture")
            }
        }
    }

    fun updateMatchScheduleAndDetails(
        tournamentId: String,
        matchId: String,
        scheduledTimeMillis: Long,
        status: MatchStatus,
        announcement: String,
        roundNumber: Long,
        groupName: String,
        participantAId: String,
        participantAName: String,
        participantBId: String,
        participantBName: String
    ) {
        viewModelScope.launch {
            managerRepo.updateMatchScheduleAndDetails(
                tournamentId = tournamentId,
                matchId = matchId,
                scheduledTimeMillis = scheduledTimeMillis,
                status = status,
                announcement = announcement,
                roundNumber = roundNumber,
                groupName = groupName,
                participantAId = participantAId,
                participantAName = participantAName,
                participantBId = participantBId,
                participantBName = participantBName
            ).onSuccess {
                _events.tryEmit("Match updated")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Match update failed")
            }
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
                .onSuccess { _events.tryEmit("Match result saved (${status.name})") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save score") }
        }
    }

    fun configureMatchRoom(
        tournament: Tournament,
        match: TournamentMatch,
        accessType: String,
        customCode: String?,
        expiresAtMillis: Long,
        authorizedParticipantUids: List<String>,
        onConfigured: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            managerRepo.configureMatchRoom(
                tournament = tournament,
                match = match,
                accessType = accessType,
                customCode = customCode,
                expiresAtMillis = expiresAtMillis,
                authorizedParticipantUids = authorizedParticipantUids
            ).onSuccess { code ->
                _events.tryEmit(if (code.isNotBlank()) "Private room ready: $code" else "Match room opened")
                onConfigured(code)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Room setup failed")
            }
        }
    }

    fun revokeMatchRoom(tournamentId: String, match: TournamentMatch) {
        viewModelScope.launch {
            managerRepo.revokeMatchRoom(tournamentId, match)
                .onSuccess { _events.tryEmit("Match room access revoked") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to revoke room") }
        }
    }

    fun setMatchProgressionFreeze(
        tournamentId: String,
        matchId: String,
        frozen: Boolean,
        newStatus: MatchStatus? = null
    ) {
        viewModelScope.launch {
            managerRepo.setMatchProgressionFreeze(tournamentId, matchId, frozen, newStatus)
                .onSuccess {
                    _events.tryEmit(if (frozen) "Match progression frozen" else "Match progression resumed")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update freeze state") }
        }
    }

    fun linkBroadcastToMatch(tournamentId: String, matchId: String, broadcastId: String) {
        viewModelScope.launch {
            tourneyRepo.linkBroadcastToMatch(tournamentId, matchId, broadcastId)
                .onSuccess { _events.tryEmit("Live broadcast linked to match!") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to link stream") }
        }
    }

    fun endLiveBroadcast(broadcastId: String) {
        viewModelScope.launch {
            broadcastRepo.updateBroadcastStatus(broadcastId, com.example.data.model.BroadcastStatus.ENDED)
                .onSuccess { _events.tryEmit("Broadcast ended") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to end broadcast") }
        }
    }

    fun fileMatchDispute(
        tournament: Tournament,
        match: TournamentMatch,
        respondentName: String,
        reason: String,
        details: String,
        evidenceUrl: String?
    ) {
        val reporterName = userProfile.value?.displayName?.ifBlank { userProfile.value?.username } ?: "Competitor"
        viewModelScope.launch {
            managerRepo.fileMatchDispute(
                tournament = tournament,
                match = match,
                reporterName = reporterName,
                respondentName = respondentName,
                reason = reason,
                details = details,
                evidenceUrl = evidenceUrl
            ).onSuccess {
                _events.tryEmit("Dispute submitted for organizer review")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to submit dispute")
            }
        }
    }

    fun updateDisputeStatus(
        tournamentId: String,
        dispute: MatchDispute,
        newStatus: DisputeStatus,
        resolutionNotes: String
    ) {
        val resolverName = organizerProfile.value?.displayName?.ifBlank { userProfile.value?.displayName }
            ?: userProfile.value?.displayName ?: "Tournament Manager"
        viewModelScope.launch {
            managerRepo.updateDisputeStatus(tournamentId, dispute, newStatus, resolutionNotes, resolverName)
                .onSuccess { _events.tryEmit("Dispute updated: ${newStatus.name}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update dispute") }
        }
    }

    fun sendTournamentAnnouncement(
        tournament: Tournament,
        title: String,
        message: String,
        recipientScope: String,
        recipientUids: List<String>
    ) {
        val senderName = organizerProfile.value?.displayName?.ifBlank { userProfile.value?.displayName }
            ?: userProfile.value?.displayName ?: "Organizer"
        viewModelScope.launch {
            managerRepo.sendTournamentAnnouncement(tournament, senderName, title, message, recipientScope, recipientUids)
                .onSuccess { _events.tryEmit("Announcement sent ($recipientScope)") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Announcement failed") }
        }
    }

    fun sendTournamentChatMessage(tournament: Tournament, matchId: String, text: String) {
        val profile = userProfile.value
        val username = profile?.username?.ifBlank { profile.displayName } ?: "Player"
        val avatarKey = profile?.photoUrl?.takeIf { it.isNotBlank() } ?: profile?.avatarAssetId ?: "avatar_cyber_1"
        viewModelScope.launch {
            managerRepo.sendTournamentChatMessage(tournament, matchId, username, avatarKey, text)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to send chat") }
        }
    }

    fun moderateTournamentChatMessage(
        tournamentId: String,
        messageId: String,
        pinned: Boolean? = null,
        hidden: Boolean? = null
    ) {
        viewModelScope.launch {
            managerRepo.moderateTournamentChatMessage(tournamentId, messageId, pinned, hidden)
                .onSuccess { _events.tryEmit("Chat message moderated") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Moderation failed") }
        }
    }

    fun reportTournamentChatMessage(tournamentId: String, messageId: String) {
        viewModelScope.launch {
            managerRepo.reportTournamentChatMessage(tournamentId, messageId)
                .onSuccess { _events.tryEmit("Message reported to moderators") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Report failed") }
        }
    }

    fun muteUserInTournamentChat(tournament: Tournament, targetUid: String, mute: Boolean) {
        val updated = if (mute) {
            (tournament.mutedUids + targetUid).distinct()
        } else {
            tournament.mutedUids.filterNot { it == targetUid }
        }
        updateTournamentModeration(
            tournamentId = tournament.id,
            chatEnabled = tournament.chatEnabled,
            chatCompetitorsOnly = tournament.chatCompetitorsOnly,
            mutedUids = updated
        )
    }

    fun buildTournamentAnalyticsReport(tournament: Tournament?): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val stats = dashboardStats.value
        val regs = if (tournament != null) allRegistrations.value.filter { it.tournamentId == tournament.id } else allRegistrations.value
        val matches = if (tournament != null) allMatches.value.filter { it.tournamentId == tournament.id } else allMatches.value
        val disputes = if (tournament != null) allDisputes.value.filter { it.tournamentId == tournament.id } else allDisputes.value

        return buildString {
            appendLine("=== VISH ARENA TOURNAMENT REPORT ===")
            appendLine("Generated: ${dateFmt.format(Date())}")
            if (tournament != null) {
                appendLine("Tournament: ${tournament.title} (${tournament.status})")
                appendLine("Game: ${tournament.gameName} | Format: ${tournament.format} | Visibility: ${tournament.visibility}")
            } else {
                appendLine("Scope: All Managed Tournaments (${stats.totalTournaments})")
            }
            appendLine()
            appendLine("--- Participation ---")
            appendLine("Total Registrations: ${regs.size}")
            appendLine("Approved: ${regs.count { it.status == RegistrationStatus.APPROVED.name }}")
            appendLine("Pending / Waitlisted: ${regs.count { it.status == RegistrationStatus.PENDING.name || it.status == RegistrationStatus.WAITLISTED.name }}")
            appendLine("Disqualified: ${regs.count { it.status == RegistrationStatus.DISQUALIFIED.name }}")
            appendLine()
            appendLine("--- Matches & Disputes ---")
            appendLine("Total Matches: ${matches.size}")
            appendLine("Completed: ${matches.count { it.status == MatchStatus.COMPLETED.name }}")
            appendLine("Live: ${matches.count { it.status == MatchStatus.LIVE.name }}")
            appendLine("Postponed / Cancelled: ${matches.count { it.status == MatchStatus.POSTPONED.name || it.status == MatchStatus.CANCELLED.name }}")
            appendLine("Disputes Total: ${disputes.size} (Open: ${disputes.count { it.status !in listOf(DisputeStatus.RESOLVED.name, DisputeStatus.REJECTED.name) }})")
            appendLine()
            appendLine("--- Match Ledger ---")
            matches.take(30).forEach { m ->
                appendLine("[${m.groupName}] ${m.participantAName} ${m.scoreA}:${m.scoreB} ${m.participantBName} (${m.status})")
            }
        }
    }
}
