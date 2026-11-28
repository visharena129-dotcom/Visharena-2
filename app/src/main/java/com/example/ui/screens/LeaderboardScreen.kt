package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Tournament
import com.example.data.model.UiState
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.ArenaEmptyState
import com.example.ui.components.ArenaErrorState
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.LeaderboardEntry
import com.example.ui.viewmodel.LeaderboardUiData
import com.example.ui.viewmodel.LeaderboardViewModel

private val SilverMedal = Color(0xFFD0D9E8)
private val BronzeMedal = Color(0xFFE08D55)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardScreen(
    viewModel: LeaderboardViewModel,
    initialTournamentId: String = "",
    onBack: () -> Unit,
    onOpenTournament: (String) -> Unit,
    onExploreTournaments: () -> Unit
) {
    LaunchedEffect(initialTournamentId) {
        if (initialTournamentId.isNotBlank()) {
            viewModel.selectTournament(initialTournamentId)
        }
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Leaderboard,
                            contentDescription = null,
                            tint = TrophyGold
                        )
                        Text(
                            text = stringResource(R.string.title_leaderboard),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("leaderboard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    LiveSyncIndicatorBadge(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("leaderboard_live_badge")
                    )
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 800.dp)
            ) {
                when (val current = state) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = ElectricCyan)
                                Text(
                                    text = "Syncing tournament standings...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is UiState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ArenaErrorState(message = current.message)
                            Button(
                                onClick = { viewModel.retry() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricCyan,
                                    contentColor = Color(0xFF001F26)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("leaderboard_retry_button")
                            ) {
                                Text("Retry Sync", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is UiState.Success -> {
                        LeaderboardContent(
                            data = current.data,
                            onSelectTournament = viewModel::selectTournament,
                            onSelectGroup = viewModel::selectGroup,
                            onSearchChange = viewModel::updateSearchQuery,
                            onOpenTournament = onOpenTournament,
                            onExploreTournaments = onExploreTournaments
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardContent(
    data: LeaderboardUiData,
    onSelectTournament: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onExploreTournaments: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Search Bar
        item {
            OutlinedTextField(
                value = data.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search player, team, game, or tournament...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = ElectricCyan)
                },
                trailingIcon = {
                    if (data.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("leaderboard_clear_search_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp)
                    .testTag("leaderboard_search_input")
            )
        }

        // Tournament Selector Strip
        item {
            TournamentFilterRow(
                tournaments = data.tournaments,
                selectedTournamentId = data.selectedTournamentId,
                onSelectTournament = onSelectTournament
            )
        }

        // Optional Group Filter Strip (League / Group A / Group B)
        if (data.availableGroups.size > 1) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = data.selectedGroup == LeaderboardViewModel.ALL_GROUPS,
                            onClick = { onSelectGroup(LeaderboardViewModel.ALL_GROUPS) },
                            label = { Text("All Groups") },
                            modifier = Modifier.testTag("leaderboard_group_chip_all")
                        )
                    }
                    items(data.availableGroups, key = { it }) { group ->
                        FilterChip(
                            selected = data.selectedGroup == group,
                            onClick = { onSelectGroup(group) },
                            label = { Text(group) },
                            modifier = Modifier.testTag("leaderboard_group_chip_$group")
                        )
                    }
                }
            }
        }

        // Summary Stats Strip
        if (data.totalRankedCount > 0) {
            item {
                LeaderboardSummaryRow(
                    totalCompetitors = data.totalRankedCount,
                    topPoints = data.podiumEntries.firstOrNull()?.points ?: 0L,
                    matchesSum = data.entries.sumOf { it.played },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Top 3 Champions Podium
        if (data.podiumEntries.isNotEmpty() && data.searchQuery.isBlank()) {
            item {
                ChampionsPodiumCard(
                    podium = data.podiumEntries,
                    onOpenEntry = { entry ->
                        if (entry.tournamentId.isNotBlank()) {
                            onOpenTournament(entry.tournamentId)
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Standings Header or Empty State
        if (data.entries.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    if (data.searchQuery.isNotBlank()) {
                        ArenaEmptyState(
                            title = "No matching players or teams",
                            subtitle = "Try a different search keyword or switch tournament filter.",
                            actionLabel = "Clear Search",
                            onAction = { onSearchChange("") }
                        )
                    } else {
                        ArenaEmptyState(
                            title = stringResource(R.string.leaderboard_empty_title),
                            subtitle = stringResource(R.string.leaderboard_empty_subtitle),
                            actionLabel = "Browse Tournaments",
                            onAction = onExploreTournaments
                        )
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (data.selectedTournamentId == LeaderboardViewModel.ALL_TOURNAMENTS) {
                            "Global Standings"
                        } else {
                            "Tournament Standings"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    StatusPill(
                        label = "${data.entries.size} RANKED",
                        color = ElectricCyan
                    )
                }
            }

            items(
                items = data.entries,
                key = { "${it.tournamentId}_${it.groupName}_${it.participantId}_${it.rank}" }
            ) { entry ->
                LeaderboardStandingRow(
                    entry = entry,
                    onClick = if (entry.tournamentId.isNotBlank()) {
                        { onOpenTournament(entry.tournamentId) }
                    } else null,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveSyncIndicatorBadge(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "leaderboardSyncPulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "syncAlpha"
    )
    Surface(
        modifier = modifier,
        color = LiveEmerald.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, LiveEmerald.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(LiveEmerald)
            )
            Text(
                text = stringResource(R.string.leaderboard_live_badge),
                style = MaterialTheme.typography.labelSmall,
                color = LiveEmerald,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun TournamentFilterRow(
    tournaments: List<Tournament>,
    selectedTournamentId: String,
    onSelectTournament: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = selectedTournamentId == LeaderboardViewModel.ALL_TOURNAMENTS,
                onClick = { onSelectTournament(LeaderboardViewModel.ALL_TOURNAMENTS) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("All Tournaments") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                    selectedLabelColor = ElectricCyan,
                    selectedLeadingIconColor = TrophyGold
                ),
                modifier = Modifier.testTag("leaderboard_tournament_chip_all")
            )
        }
        items(tournaments, key = { it.id }) { tournament ->
            FilterChip(
                selected = selectedTournamentId == tournament.id,
                onClick = { onSelectTournament(tournament.id) },
                label = {
                    Text(
                        text = tournament.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                    selectedLabelColor = ElectricCyan
                ),
                modifier = Modifier.testTag("leaderboard_tournament_chip_${tournament.id}")
            )
        }
    }
}

@Composable
private fun LeaderboardSummaryRow(
    totalCompetitors: Int,
    topPoints: Long,
    matchesSum: Long,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SummaryMetricTile(
            label = "COMPETITORS",
            value = totalCompetitors.toString(),
            accent = ElectricCyan,
            modifier = Modifier.weight(1f)
        )
        SummaryMetricTile(
            label = "TOP SCORE",
            value = "$topPoints PTS",
            accent = TrophyGold,
            modifier = Modifier.weight(1f)
        )
        SummaryMetricTile(
            label = "MATCH PLAYS",
            value = matchesSum.toString(),
            accent = LiveEmerald,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChampionsPodiumCard(
    podium: List<LeaderboardEntry>,
    onOpenEntry: (LeaderboardEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val first = podium.getOrNull(0)
    val second = podium.getOrNull(1)
    val third = podium.getOrNull(2)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, TrophyGold.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                TrophyGold.copy(alpha = 0.16f),
                                ElectricCyan.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.18f),
                            radius = size.maxDimension * 0.65f
                        )
                    )
                }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        tint = TrophyGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "TOP STANDINGS PODIUM",
                        style = MaterialTheme.typography.labelLarge,
                        color = TrophyGold,
                        fontWeight = FontWeight.Bold
                    )
                }
                StatusPill(label = "LIVE", color = LiveEmerald)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                if (second != null) {
                    PodiumSlot(
                        entry = second,
                        medalColor = SilverMedal,
                        pedestalHeight = 56.dp,
                        avatarSize = 46.dp,
                        onClick = { onOpenEntry(second) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }

                if (first != null) {
                    PodiumSlot(
                        entry = first,
                        medalColor = TrophyGold,
                        pedestalHeight = 76.dp,
                        avatarSize = 56.dp,
                        onClick = { onOpenEntry(first) },
                        modifier = Modifier.weight(1.12f)
                    )
                }

                if (third != null) {
                    PodiumSlot(
                        entry = third,
                        medalColor = BronzeMedal,
                        pedestalHeight = 44.dp,
                        avatarSize = 44.dp,
                        onClick = { onOpenEntry(third) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PodiumSlot(
    entry: LeaderboardEntry,
    medalColor: Color,
    pedestalHeight: androidx.compose.ui.unit.Dp,
    avatarSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = entry.tournamentId.isNotBlank(), onClick = onClick)
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ArenaAvatar(
            assetKey = null,
            photoUrl = null,
            displayName = entry.participantName,
            size = avatarSize
        )
        Text(
            text = entry.participantName,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = "${entry.wins}W-${entry.draws}D-${entry.losses}L",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(pedestalHeight),
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
            color = medalColor.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, medalColor.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "#${entry.rank}",
                    style = MaterialTheme.typography.titleMedium,
                    color = medalColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${entry.points} PTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LeaderboardStandingRow(
    entry: LeaderboardEntry,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val rankAccent = when (entry.rank) {
        1 -> TrophyGold
        2 -> SilverMedal
        3 -> BronzeMedal
        else -> ElectricCyan
    }
    val borderColor = if (entry.isCurrentUser) {
        LiveEmerald.copy(alpha = 0.65f)
    } else if (entry.rank <= 3) {
        rankAccent.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }

    val winRate = if (entry.played > 0L) {
        (entry.wins.toFloat() / entry.played.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .testTag("leaderboard_entry_${entry.tournamentId.ifBlank { "global" }}_${entry.participantId}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (entry.isCurrentUser) {
                LiveEmerald.copy(alpha = 0.08f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Rank Badge
            Surface(
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                color = rankAccent.copy(alpha = if (entry.rank <= 3) 0.2f else 0.1f),
                border = BorderStroke(1.dp, rankAccent.copy(alpha = 0.55f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#${entry.rank}",
                        style = MaterialTheme.typography.labelLarge,
                        color = rankAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            ArenaAvatar(
                assetKey = null,
                photoUrl = null,
                displayName = entry.participantName,
                size = 40.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.participantName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (entry.isCurrentUser) {
                        StatusPill(label = "YOU", color = LiveEmerald)
                    }
                }

                Text(
                    text = "${entry.tournamentTitle} • ${entry.gameName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${entry.played}P  ${entry.wins}W  ${entry.draws}D  ${entry.losses}L",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    if (entry.groupName.isNotBlank()) {
                        Text(
                            text = "• ${entry.groupName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (entry.played > 0L) {
                    LinearProgressIndicator(
                        progress = { winRate },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = rankAccent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }

            // Points Pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TrophyGold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, TrophyGold.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = entry.points.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = TrophyGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "PTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = TrophyGold.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
