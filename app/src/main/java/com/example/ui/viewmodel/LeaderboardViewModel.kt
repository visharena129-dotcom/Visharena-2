package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Tournament
import com.example.data.model.TournamentFormat
import com.example.data.model.TournamentStanding
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.data.remote.TournamentRepository
import com.example.data.remote.UserCommunityRepository
import com.example.data.remote.unwrapFirestoreMessage
import com.google.firebase.Timestamp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class LeaderboardEntry(
    val rank: Int,
    val participantId: String,
    val participantName: String,
    val tournamentId: String,
    val tournamentTitle: String,
    val gameName: String,
    val groupName: String,
    val played: Long,
    val wins: Long,
    val draws: Long,
    val losses: Long,
    val points: Long,
    val isCurrentUser: Boolean
)

data class LeaderboardUiData(
    val tournaments: List<Tournament> = emptyList(),
    val selectedTournamentId: String = LeaderboardViewModel.ALL_TOURNAMENTS,
    val selectedGroup: String = LeaderboardViewModel.ALL_GROUPS,
    val availableGroups: List<String> = emptyList(),
    val podiumEntries: List<LeaderboardEntry> = emptyList(),
    val entries: List<LeaderboardEntry> = emptyList(),
    val totalRankedCount: Int = 0,
    val searchQuery: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class LeaderboardViewModel(
    private val tourneyRepo: TournamentRepository,
    private val userRepo: UserCommunityRepository,
    private val currentUserId: String
) : ViewModel() {

    companion object {
        const val ALL_TOURNAMENTS = "ALL"
        const val ALL_GROUPS = "ALL"
    }

    private val _selectedTournamentId = MutableStateFlow(ALL_TOURNAMENTS)
    private val _selectedGroup = MutableStateFlow(ALL_GROUPS)
    private val _searchQuery = MutableStateFlow("")
    private val _retryTrigger = MutableStateFlow(0)

    private val myTeamIds: StateFlow<Set<String>> = userRepo.observeMyTeams(currentUserId)
        .map { teams -> teams.map { it.id }.toSet() }
        .catch { emit(emptySet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    private val accessibleTournamentsFlow: Flow<List<Tournament>> = _retryTrigger
        .flatMapLatest {
            combine(
                tourneyRepo.observePublicTournaments(),
                tourneyRepo.observeAuthorizedTournaments(currentUserId)
                    .catch { emit(emptyList()) }
            ) { publicList, authorizedList ->
                (publicList + authorizedList)
                    .distinctBy { it.id }
                    .sortedWith(
                        compareBy<Tournament> {
                            when (it.format) {
                                TournamentFormat.LEAGUE.name,
                                TournamentFormat.GROUPS.name -> 0
                                else -> 1
                            }
                        }.thenBy {
                            when (it.status) {
                                TournamentStatus.ONGOING.name -> 0
                                TournamentStatus.COMPLETED.name -> 1
                                TournamentStatus.UPCOMING.name -> 2
                                else -> 3
                            }
                        }.thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
            }
        }

    private data class FilterSelection(
        val tournamentId: String,
        val group: String,
        val searchQuery: String
    )

    private val filterSelectionFlow = combine(
        _selectedTournamentId,
        _selectedGroup,
        _searchQuery
    ) { tournamentId, group, query ->
        FilterSelection(tournamentId, group, query)
    }

    val uiState: StateFlow<UiState<LeaderboardUiData>> = accessibleTournamentsFlow
        .flatMapLatest { tournaments ->
            combine(filterSelectionFlow, myTeamIds) { selection, teamIds ->
                Triple(tournaments, selection, teamIds)
            }.flatMapLatest { (tourneyList, selection, teamIds) ->
                val selectedId = selection.tournamentId
                val tournamentById = tourneyList.associateBy { it.id }

                val standingsFlow: Flow<Pair<List<Tournament>, List<TournamentStanding>>> =
                    if (selectedId == ALL_TOURNAMENTS) {
                        tourneyRepo.observeAccessibleStandings(tourneyList, currentUserId)
                            .map { standings -> tourneyList to standings }
                    } else {
                        val matchedTournament = tournamentById[selectedId]
                        if (matchedTournament != null) {
                            tourneyRepo.observeStandings(matchedTournament, currentUserId)
                                .map { standings -> tourneyList to standings }
                        } else {
                            tourneyRepo.observeTournament(selectedId).flatMapLatest { fetched ->
                                if (fetched == null) {
                                    flowOf(tourneyList to emptyList())
                                } else {
                                    tourneyRepo.observeStandings(fetched, currentUserId)
                                        .map { standings ->
                                            (listOf(fetched) + tourneyList).distinctBy { it.id } to standings
                                        }
                                }
                            }
                        }
                    }

                standingsFlow.map<Pair<List<Tournament>, List<TournamentStanding>>, UiState<LeaderboardUiData>> { (resolvedTournaments, rawStandings) ->
                    val lookup = resolvedTournaments.associateBy { it.id }
                    val selfIds = teamIds + currentUserId

                    val availableGroups = if (selectedId == ALL_TOURNAMENTS) {
                        emptyList()
                    } else {
                        rawStandings.mapNotNull { it.groupName.takeIf { g -> g.isNotBlank() } }
                            .distinct()
                            .sorted()
                    }

                    val activeGroup = if (
                        selectedId != ALL_TOURNAMENTS &&
                        selection.group != ALL_GROUPS &&
                        selection.group in availableGroups
                    ) {
                        selection.group
                    } else {
                        ALL_GROUPS
                    }

                    val rankedEntries: List<LeaderboardEntry> = if (selectedId == ALL_TOURNAMENTS) {
                        buildAggregatedGlobalEntries(
                            standings = rawStandings,
                            tournamentLookup = lookup,
                            selfIds = selfIds
                        )
                    } else {
                        val groupFiltered = if (activeGroup == ALL_GROUPS) {
                            rawStandings
                        } else {
                            rawStandings.filter { it.groupName == activeGroup }
                        }
                        buildSingleTournamentEntries(
                            standings = groupFiltered,
                            tournamentLookup = lookup,
                            selfIds = selfIds
                        )
                    }

                    val query = selection.searchQuery.trim()
                    val filteredEntries = if (query.isBlank()) {
                        rankedEntries
                    } else {
                        rankedEntries.filter { entry ->
                            entry.participantName.contains(query, ignoreCase = true) ||
                                entry.tournamentTitle.contains(query, ignoreCase = true) ||
                                entry.gameName.contains(query, ignoreCase = true) ||
                                entry.groupName.contains(query, ignoreCase = true)
                        }
                    }

                    UiState.Success(
                        LeaderboardUiData(
                            tournaments = resolvedTournaments,
                            selectedTournamentId = selectedId,
                            selectedGroup = activeGroup,
                            availableGroups = availableGroups,
                            podiumEntries = rankedEntries.take(3),
                            entries = filteredEntries,
                            totalRankedCount = rankedEntries.size,
                            searchQuery = selection.searchQuery
                        )
                    )
                }
            }
        }
        .catch { error ->
            emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load real-time leaderboard")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun selectTournament(tournamentId: String) {
        val normalized = tournamentId.ifBlank { ALL_TOURNAMENTS }
        if (_selectedTournamentId.value != normalized) {
            _selectedTournamentId.value = normalized
            _selectedGroup.value = ALL_GROUPS
        }
    }

    fun selectGroup(groupName: String) {
        _selectedGroup.value = groupName.ifBlank { ALL_GROUPS }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun retry() {
        _retryTrigger.value += 1
    }

    private fun buildAggregatedGlobalEntries(
        standings: List<TournamentStanding>,
        tournamentLookup: Map<String, Tournament>,
        selfIds: Set<String>
    ): List<LeaderboardEntry> {
        if (standings.isEmpty()) return emptyList()

        val groupedByParticipant = standings.groupBy { standing ->
            standing.participantId.ifBlank { standing.participantName.lowercase() }
        }

        val sortedUnsortedRank = groupedByParticipant.entries.map { (pKey, rows) ->
            val primaryRow = rows.maxByOrNull { it.points } ?: rows.first()
            val distinctTournamentIds = rows.map { it.tournamentId }.distinct()
            val firstTournament = tournamentLookup[primaryRow.tournamentId]
            val tournamentTitle = when {
                distinctTournamentIds.size > 1 -> "${distinctTournamentIds.size} Tournaments"
                firstTournament != null -> firstTournament.title
                else -> "Tournament"
            }
            val distinctGames = rows.mapNotNull { tournamentLookup[it.tournamentId]?.gameName }.distinct()
            val gameName = when {
                distinctGames.size > 1 -> "${distinctGames.size} Games"
                distinctGames.size == 1 -> distinctGames.first()
                else -> "Esports"
            }
            val groupLabel = if (distinctTournamentIds.size > 1) "Global" else primaryRow.groupName

            LeaderboardEntry(
                rank = 0,
                participantId = primaryRow.participantId.ifBlank { pKey },
                participantName = primaryRow.participantName.ifBlank { "Player" },
                tournamentId = if (distinctTournamentIds.size == 1) primaryRow.tournamentId else "",
                tournamentTitle = tournamentTitle,
                gameName = gameName,
                groupName = groupLabel,
                played = rows.sumOf { it.played },
                wins = rows.sumOf { it.wins },
                draws = rows.sumOf { it.draws },
                losses = rows.sumOf { it.losses },
                points = rows.sumOf { it.points },
                isCurrentUser = primaryRow.participantId in selfIds
            )
        }.sortedWith(leaderboardComparator())

        return sortedUnsortedRank.mapIndexed { index, entry ->
            entry.copy(rank = index + 1)
        }
    }

    private fun buildSingleTournamentEntries(
        standings: List<TournamentStanding>,
        tournamentLookup: Map<String, Tournament>,
        selfIds: Set<String>
    ): List<LeaderboardEntry> {
        if (standings.isEmpty()) return emptyList()

        return standings
            .map { row ->
                val tournament = tournamentLookup[row.tournamentId]
                LeaderboardEntry(
                    rank = 0,
                    participantId = row.participantId,
                    participantName = row.participantName.ifBlank { "Player" },
                    tournamentId = row.tournamentId,
                    tournamentTitle = tournament?.title ?: "Tournament",
                    gameName = tournament?.gameName ?: "Esports",
                    groupName = row.groupName.ifBlank { "League Table" },
                    played = row.played,
                    wins = row.wins,
                    draws = row.draws,
                    losses = row.losses,
                    points = row.points,
                    isCurrentUser = row.participantId in selfIds
                )
            }
            .sortedWith(leaderboardComparator())
            .mapIndexed { index, entry ->
                entry.copy(rank = index + 1)
            }
    }

    private fun leaderboardComparator(): Comparator<LeaderboardEntry> =
        compareByDescending<LeaderboardEntry> { it.points }
            .thenByDescending { it.wins }
            .thenByDescending { it.draws }
            .thenBy { it.losses }
            .thenBy { it.participantName.lowercase() }
}
