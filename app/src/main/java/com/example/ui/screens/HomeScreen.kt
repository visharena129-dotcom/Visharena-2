package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Broadcast
import com.example.data.model.Game
import com.example.data.model.Tournament
import com.example.data.model.UiState
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.ArenaBannerArt
import com.example.ui.components.ArenaEmptyState
import com.example.ui.components.ArenaErrorState
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.VishArenaLogoCrest
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.HomeViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenGoLive: () -> Unit,
    onOpenTourneys: () -> Unit,
    onOpenTeams: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenBroadcast: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onCreateTournament: () -> Unit,
    onRegisterGameClick: () -> Unit
) {
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val liveState by viewModel.liveBroadcasts.collectAsStateWithLifecycle()
    val tourneysState by viewModel.tournaments.collectAsStateWithLifecycle()
    val gamesState by viewModel.games.collectAsStateWithLifecycle()
    val publicTeams by viewModel.publicTeams.collectAsStateWithLifecycle()
    val publicUsers by viewModel.publicUsers.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // A. Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VishArenaLogoCrest(size = 38.dp)
                    Column {
                        Text(
                            text = "VISH ARENA",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Welcome back, ${profile?.displayName ?: "Challenger"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("home_search_button")
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = stringResource(R.string.cd_search)
                        )
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge(containerColor = CyberCrimson) {
                                        Text(unreadCount.coerceAtMost(99).toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Notifications,
                                contentDescription = stringResource(R.string.cd_notifications)
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    ArenaAvatar(
                        assetKey = profile?.avatarAssetId,
                        photoUrl = profile?.photoUrl,
                        displayName = profile?.displayName ?: "V",
                        size = 36.dp,
                        modifier = Modifier
                            .clickable(onClick = onOpenProfile)
                            .testTag("home_profile_shortcut")
                    )
                }
            }
        }

        // B. Featured Competition
        item {
            val featured = (tourneysState as? UiState.Success)?.data?.firstOrNull()
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                if (featured != null) {
                    FeaturedTournamentBanner(
                        tournament = featured,
                        onExplore = { onOpenTournament(featured.id) }
                    )
                } else {
                    ArenaBannerArt(
                        coverKey = "banner_esports_1",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatusPill("ARENA SPOTLIGHT", ElectricCyan)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Launch Your First Championship",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    "Organize Knockout, League, or Group tournaments and stream matches live.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            Button(
                                onClick = onCreateTournament,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF001F26)),
                                modifier = Modifier.testTag("featured_create_tourney_button")
                            ) {
                                Text("Create Tournament", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // C. Quick Actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Default.Sensors,
                    label = "Go Live",
                    tint = CyberCrimson,
                    modifier = Modifier.weight(1f).testTag("quick_go_live"),
                    onClick = onOpenGoLive
                )
                QuickActionTile(
                    icon = Icons.Default.EmojiEvents,
                    label = "Tourneys",
                    tint = TrophyGold,
                    modifier = Modifier.weight(1f).testTag("quick_tourneys"),
                    onClick = onOpenTourneys
                )
                QuickActionTile(
                    icon = Icons.Default.Groups,
                    label = "Teams",
                    tint = ElectricCyan,
                    modifier = Modifier.weight(1f).testTag("quick_teams"),
                    onClick = onOpenTeams
                )
                QuickActionTile(
                    icon = Icons.Default.Leaderboard,
                    label = "Leaderboard",
                    tint = LiveEmerald,
                    modifier = Modifier.weight(1f).testTag("quick_leaderboard"),
                    onClick = onOpenLeaderboard
                )
            }
        }

        // D. Live Now
        item {
            SectionHeader(
                title = "Live Now",
                actionLabel = "Go Live",
                onAction = onOpenGoLive
            )
            Spacer(Modifier.height(8.dp))
            when (val state = liveState) {
                is UiState.Loading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(color = ElectricCyan) }
                is UiState.Error -> Box(Modifier.padding(horizontal = 16.dp)) {
                    ArenaErrorState(state.message)
                }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            ArenaEmptyState(
                                title = "No active public broadcasts right now",
                                subtitle = "Start broadcasting your gameplay or enter a private Stream Code in Live.",
                                actionLabel = "Start Broadcast",
                                onAction = onOpenGoLive
                            )
                        }
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.data, key = { it.id }) { broadcast ->
                                LiveNowCard(
                                    broadcast = broadcast,
                                    onJoin = { onOpenBroadcast(broadcast.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // E. Upcoming & Active Tournaments
        item {
            SectionHeader(
                title = "Upcoming Tournaments",
                actionLabel = "Create",
                onAction = onCreateTournament
            )
            Spacer(Modifier.height(8.dp))
            when (val state = tourneysState) {
                is UiState.Loading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(color = ElectricCyan) }
                is UiState.Error -> Box(Modifier.padding(horizontal = 16.dp)) {
                    ArenaErrorState(state.message)
                }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            ArenaEmptyState(
                                title = "No public tournaments yet",
                                subtitle = "Create the first Vish Arena competition in Knockout, League, or Groups format.",
                                actionLabel = "Create Tournament",
                                onAction = onCreateTournament
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            state.data.take(5).forEach { tournament ->
                                UpcomingTournamentCard(
                                    tournament = tournament,
                                    onViewDetails = { onOpenTournament(tournament.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // F. Gaming Discovery (Games + Community)
        item {
            SectionHeader(
                title = "Game Directory",
                actionLabel = "+ Register Game",
                onAction = onRegisterGameClick
            )
            Spacer(Modifier.height(8.dp))
            when (val state = gamesState) {
                is UiState.Success -> {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.data, key = { it.id }) { game ->
                            GameDirectoryCard(game = game, onClick = onOpenTourneys)
                        }
                    }
                }
                else -> {}
            }
        }

        if (publicTeams.isNotEmpty() || publicUsers.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Active Communities & Players",
                    actionLabel = "Teams",
                    onAction = onOpenTeams
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(publicUsers.take(8), key = { it.userId }) { gamer ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .width(140.dp)
                                .clickable { onOpenSearch() }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ArenaAvatar(
                                    assetKey = gamer.avatarAssetId,
                                    photoUrl = gamer.photoUrl,
                                    displayName = gamer.displayName,
                                    size = 44.dp
                                )
                                Text(
                                    gamer.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "@${gamer.username}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedTournamentBanner(
    tournament: Tournament,
    onExplore: () -> Unit
) {
    ArenaBannerArt(
        coverKey = tournament.coverKey,
        modifier = Modifier
            .fillMaxWidth()
            .height(204.dp)
            .clickable(onClick = onExplore)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill("FEATURED • ${tournament.format}", TrophyGold)
                StatusPill(tournament.status, LiveEmerald)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tournament.gameName.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Text(
                    text = tournament.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tournament.description.ifBlank { "Compete for glory on Vish Arena." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val capLabel = if (tournament.maxParticipants == 0L) {
                    "${tournament.participantCount} joined • Open"
                } else {
                    "${tournament.participantCount}/${tournament.maxParticipants} slots"
                }
                Text(
                    text = capLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
                Button(
                    onClick = onExplore,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = Color(0xFF001F26)
                    ),
                    modifier = Modifier.testTag("explore_featured_tournament")
                ) {
                    Text("Explore Tournament", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(78.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, tint.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiveNowCard(
    broadcast: Broadcast,
    onJoin: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(250.dp)
            .clickable(onClick = onJoin)
            .testTag("live_now_card_${broadcast.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column {
            ArenaBannerArt(
                coverKey = broadcast.coverKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                LivePulseBadge(
                    viewerCount = broadcast.viewerCount,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
                Surface(
                    color = Color(0xAA0A0E17),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = broadcast.gameName,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = broadcast.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        ArenaAvatar(
                            assetKey = broadcast.hostAvatarKey,
                            photoUrl = null,
                            displayName = broadcast.hostUsername,
                            size = 24.dp
                        )
                        Text(
                            text = broadcast.hostUsername,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = onJoin,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Join Live", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingTournamentCard(
    tournament: Tournament,
    onViewDetails: () -> Unit
) {
    val dateFormat = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onViewDetails),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArenaBannerArt(
                coverKey = tournament.coverKey,
                modifier = Modifier.size(72.dp)
            ) {
                Icon(
                    Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = TrophyGold,
                    modifier = Modifier.align(Alignment.Center).size(28.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    tournament.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${tournament.gameName} • by @${tournament.hostUsername}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(tournament.format, ElectricCyan)
                    Text(
                        dateFormat.format(Date(tournament.startDateMillis)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
            FilledTonalButton(onClick = onViewDetails) {
                Text("View")
            }
        }
    }
}

@Composable
private fun GameDirectoryCard(
    game: Game,
    onClick: () -> Unit
) {
    ArenaBannerArt(
        coverKey = game.coverKey,
        modifier = Modifier
            .width(156.dp)
            .height(104.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            StatusPill(game.category, ElectricCyan)
            Column {
                Text(
                    game.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    game.supportedPlatform,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = onAction) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(actionLabel, color = ElectricCyan)
        }
    }
}
