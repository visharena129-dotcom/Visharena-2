package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ApprovalMode
import com.example.data.model.ContentVisibility
import com.example.data.model.Game
import com.example.data.model.OrganizerProfile
import com.example.data.model.OrganizerStatus
import com.example.data.model.RegistrationMethod
import com.example.data.model.Tournament
import com.example.data.model.TournamentFormat
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.data.remote.PrivateUnlockResult
import com.example.ui.components.ArenaBannerArt
import com.example.ui.components.ArenaEmptyState
import com.example.ui.components.ArenaErrorState
import com.example.ui.components.MediaSelectorSheet
import com.example.ui.components.PrivateAccessUnlockDialog
import com.example.ui.components.QrCodeDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.LiveViewModel
import com.example.ui.viewmodel.TourneyViewModel
import com.example.util.GalleryCategory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TourneyScreen(
    viewModel: TourneyViewModel,
    liveViewModel: LiveViewModel,
    organizerProfile: OrganizerProfile? = null,
    isAdmin: Boolean = false,
    openCreateInitially: Boolean = false,
    onOpenTournament: (String) -> Unit,
    onOpenLeaderboard: () -> Unit,
    onRegisterGameClick: () -> Unit,
    onOpenManagerHub: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Discover", "My Tourneys", "Organizer")

    val publicState by viewModel.publicTournaments.collectAsStateWithLifecycle()
    val organizedState by viewModel.organizedTournaments.collectAsStateWithLifecycle()
    val authorizedList by viewModel.authorizedTournaments.collectAsStateWithLifecycle()
    val games by viewModel.games.collectAsStateWithLifecycle()
    val followingUids by viewModel.followingUids.collectAsStateWithLifecycle()

    var showCreateSheet by remember(openCreateInitially) { mutableStateOf(openCreateInitially) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var createdPrivateCode by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    var isRegeneratingQr by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var formatFilter by remember { mutableStateOf("ALL") }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = ElectricCyan,
                contentColor = Color(0xFF001F26),
                modifier = Modifier.testTag("tourney_create_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create tournament")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("TOURNAMENTS", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "League, Group Stage & Knockout",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = onOpenLeaderboard,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tourney_leaderboard_button")
                    ) {
                        Icon(
                            Icons.Default.Leaderboard,
                            contentDescription = "Open tournament leaderboard",
                            tint = TrophyGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Ranks", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showUnlockDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tourney_private_code_button")
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Code", maxLines = 1)
                    }
                }
            }

            val isActiveManager = isAdmin ||
                organizerProfile?.status == OrganizerStatus.ACTIVE.name ||
                organizerProfile?.status == OrganizerStatus.RESTRICTED.name
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clickable(onClick = onOpenManagerHub)
                    .testTag("tourney_manager_cta")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.AdminPanelSettings,
                            contentDescription = stringResource(R.string.cd_manager_hub),
                            tint = if (isActiveManager) LiveEmerald else ElectricCyan,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = when {
                                    isActiveManager -> "Tournament Manager Dashboard"
                                    organizerProfile != null -> "Manager Role • ${organizerProfile.status}"
                                    else -> stringResource(R.string.title_become_manager)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.manager_cta_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onOpenManagerHub,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = when {
                                isActiveManager -> "Open"
                                organizerProfile != null -> "Status"
                                else -> "Activate"
                            },
                            maxLines = 1
                        )
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title) },
                        modifier = Modifier.testTag("tourney_tab_$idx")
                    )
                }
            }

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search tournaments, games, or organizers...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("tourney_search_input")
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("ALL", "UPCOMING", "ONGOING", "COMPLETED").forEach { st ->
                        item {
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text(st) }
                            )
                        }
                    }
                    listOf("KNOCKOUT", "LEAGUE", "GROUPS").forEach { fmt ->
                        item {
                            FilterChip(
                                selected = formatFilter == fmt,
                                onClick = { formatFilter = if (formatFilter == fmt) "ALL" else fmt },
                                label = { Text(fmt) }
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    when (val state = publicState) {
                        is UiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                            CircularProgressIndicator(color = ElectricCyan)
                        }
                        is UiState.Error -> Box(Modifier.padding(16.dp)) { ArenaErrorState(state.message) }
                        is UiState.Success -> {
                            val filtered = state.data.filter { t ->
                                val q = searchQuery.trim()
                                val matchQuery = q.isBlank() ||
                                    t.title.contains(q, ignoreCase = true) ||
                                    t.gameName.contains(q, ignoreCase = true) ||
                                    t.hostUsername.contains(q, ignoreCase = true)
                                val matchStatus = statusFilter == "ALL" || t.status == statusFilter
                                val matchFormat = formatFilter == "ALL" || t.format == formatFilter
                                matchQuery && matchStatus && matchFormat
                            }
                            if (filtered.isEmpty()) {
                                Box(Modifier.padding(16.dp)) {
                                    ArenaEmptyState(
                                        title = "No matching tournaments",
                                        subtitle = "Host a Knockout, League, or Group competition in seconds.",
                                        actionLabel = "Create Tournament",
                                        onAction = { showCreateSheet = true }
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(filtered, key = { it.id }) { t ->
                                        TournamentFeedCard(
                                            tournament = t,
                                            isFollowing = t.hostUid in followingUids,
                                            onFollowToggle = {
                                                viewModel.toggleFollowOrganizer(t.hostUid, t.hostUsername)
                                            },
                                            onLike = { viewModel.likeTournament(t.id) },
                                            onOpen = { onOpenTournament(t.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (authorizedList.isEmpty()) {
                        Box(Modifier.padding(16.dp)) {
                            ArenaEmptyState(
                                title = "No joined or unlocked tournaments",
                                subtitle = "Enter a private tournament code or create your own competition.",
                                actionLabel = "Unlock Private Code",
                                onAction = { showUnlockDialog = true }
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(authorizedList, key = { it.id }) { t ->
                                TournamentFeedCard(
                                    tournament = t,
                                    isFollowing = t.hostUid in followingUids,
                                    onFollowToggle = { viewModel.toggleFollowOrganizer(t.hostUid, t.hostUsername) },
                                    onLike = { viewModel.likeTournament(t.id) },
                                    onOpen = { onOpenTournament(t.id) }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    when (val state = organizedState) {
                        is UiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                            CircularProgressIndicator(color = ElectricCyan)
                        }
                        is UiState.Error -> Box(Modifier.padding(16.dp)) { ArenaErrorState(state.message) }
                        is UiState.Success -> {
                            if (state.data.isEmpty()) {
                                Box(Modifier.padding(16.dp)) {
                                    ArenaEmptyState(
                                        title = "You haven't organized a tournament yet",
                                        subtitle = "Tap + to launch your first competition with automated brackets and standings.",
                                        actionLabel = "Create Tournament",
                                        onAction = { showCreateSheet = true }
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(state.data, key = { it.id }) { t ->
                                        TournamentFeedCard(
                                            tournament = t,
                                            isFollowing = false,
                                            showFollow = false,
                                            onFollowToggle = {},
                                            onLike = { viewModel.likeTournament(t.id) },
                                            onOpen = { onOpenTournament(t.id) },
                                            onShowQr = if (t.visibility == ContentVisibility.PRIVATE.name) {
                                                {
                                                    viewModel.loadPrivateCodeForTournament(t) { code ->
                                                        createdPrivateCode = Triple(t.id, code, false)
                                                    }
                                                }
                                            } else null
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateTournamentSheet(
            games = games,
            onRegisterGameClick = onRegisterGameClick,
            onDismiss = { showCreateSheet = false },
            onCreate = { title, game, desc, cover, fmt, regMethod, approval, vis, maxPart, startMs, deadlineMs, rules, prize ->
                viewModel.createTournament(
                    title = title,
                    game = game,
                    description = desc,
                    coverKey = cover,
                    format = fmt,
                    registrationMethod = regMethod,
                    approvalMode = approval,
                    visibility = vis,
                    maxParticipants = maxPart,
                    startDateMillis = startMs,
                    registrationDeadlineMillis = deadlineMs,
                    rulesText = rules,
                    prizeDetails = prize
                ) { tId, privateCode ->
                    showCreateSheet = false
                    if (privateCode != null) {
                        createdPrivateCode = Triple(tId, privateCode, true)
                    } else {
                        onOpenTournament(tId)
                    }
                }
            }
        )
    }

    if (showUnlockDialog) {
        PrivateAccessUnlockDialog(
            title = "Join Private Arena",
            onUnlockCode = { code ->
                liveViewModel.unlockPrivateCode(code) { res ->
                    showUnlockDialog = false
                    when (res) {
                        is PrivateUnlockResult.TournamentUnlocked -> onOpenTournament(res.tournamentId)
                        is PrivateUnlockResult.BroadcastUnlocked -> {
                            Toast.makeText(
                                context,
                                "Stream '${res.title}' unlocked in Live Arena -> Private!",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            },
            onDismiss = { showUnlockDialog = false }
        )
    }

    createdPrivateCode?.let { (tId, code, openOnDismiss) ->
        val matchingTournament = (organizedState as? UiState.Success)?.data?.firstOrNull { it.id == tId }
        QrCodeDialog(
            title = matchingTournament?.title ?: "Private Tournament Code",
            accessCode = code,
            onDismiss = {
                createdPrivateCode = null
                if (openOnDismiss) onOpenTournament(tId)
            },
            onRegenerate = matchingTournament?.let { tournament ->
                {
                    isRegeneratingQr = true
                    viewModel.regeneratePrivateCodeForTournament(tournament) { newCode ->
                        createdPrivateCode = Triple(tId, newCode, openOnDismiss)
                        isRegeneratingQr = false
                    }
                }
            },
            isBusy = isRegeneratingQr
        )
    }
}

@Composable
private fun TournamentFeedCard(
    tournament: Tournament,
    isFollowing: Boolean,
    showFollow: Boolean = true,
    onFollowToggle: () -> Unit,
    onLike: () -> Unit,
    onOpen: () -> Unit,
    onShowQr: (() -> Unit)? = null
) {
    val dateFormat = SimpleDateFormat("MMM d • HH:mm", Locale.getDefault())
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("tournament_card_${tournament.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            ArenaBannerArt(
                coverKey = tournament.coverKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(tournament.format, ElectricCyan)
                        StatusPill(
                            tournament.status,
                            when (tournament.status) {
                                TournamentStatus.ONGOING.name -> CyberCrimson
                                TournamentStatus.COMPLETED.name -> TrophyGold
                                else -> LiveEmerald
                            }
                        )
                    }
                    if (tournament.visibility == ContentVisibility.PRIVATE.name) {
                        StatusPill("PRIVATE", TrophyGold)
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Text(tournament.gameName.uppercase(), style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Text(
                        tournament.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (tournament.description.isNotBlank()) {
                    Text(
                        tournament.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Org: @${tournament.hostUsername}", style = MaterialTheme.typography.labelLarge)
                        val slots = if (tournament.maxParticipants == 0L) {
                            "${tournament.participantCount} joined • Open"
                        } else {
                            "${tournament.participantCount}/${tournament.maxParticipants} • ${tournament.registrationMethod}"
                        }
                        Text(
                            "$slots • ${dateFormat.format(Date(tournament.startDateMillis))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (tournament.prizeDetails.isNotBlank()) {
                        StatusPill(tournament.prizeDetails, TrophyGold)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = onLike) {
                            Icon(Icons.Default.Favorite, contentDescription = null, tint = CyberCrimson, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tournament.likesCount.toString())
                        }
                        if (showFollow) {
                            OutlinedButton(onClick = onFollowToggle) {
                                Text(if (isFollowing) "Following" else "Follow")
                            }
                        }
                    }
                    Button(
                        onClick = onOpen,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF001F26))
                    ) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Join / View", fontWeight = FontWeight.Bold)
                    }
                }
                if (onShowQr != null) {
                    OutlinedButton(
                        onClick = onShowQr,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tourney_card_qr_${tournament.id}")
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Private QR Pass & Access Code")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateTournamentSheet(
    games: List<Game>,
    onRegisterGameClick: () -> Unit,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        game: Game,
        desc: String,
        coverKey: String,
        format: TournamentFormat,
        regMethod: RegistrationMethod,
        approvalMode: ApprovalMode,
        visibility: ContentVisibility,
        maxParticipants: Long,
        startDateMillis: Long,
        deadlineMillis: Long,
        rulesText: String,
        prizeDetails: String
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedGame by remember(games) { mutableStateOf(games.firstOrNull()) }
    var description by remember { mutableStateOf("") }
    var coverKey by remember { mutableStateOf("banner_esports_1") }
    var format by remember { mutableStateOf(TournamentFormat.KNOCKOUT) }
    var regMethod by remember { mutableStateOf(RegistrationMethod.INDIVIDUAL) }
    var approvalMode by remember { mutableStateOf(ApprovalMode.AUTOMATIC) }
    var visibility by remember { mutableStateOf(ContentVisibility.PUBLIC) }
    var maxParticipants by remember { mutableLongStateOf(16L) }
    var startDaysOffset by remember { mutableLongStateOf(3L) }
    var rulesText by remember { mutableStateOf("Standard competitive fair-play rules apply. Check-in 15 mins before match start.") }
    var prizeDetails by remember { mutableStateOf("Champion Trophy + MVP Spotlight") }
    var showMediaSheet by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Create Tournament", style = MaterialTheme.typography.headlineMedium)

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Tournament Title") },
                placeholder = { Text("e.g. Vish Cyber Cup Season 1") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_tourney_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Select Game", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onRegisterGameClick) { Text("+ Register Game", color = ElectricCyan) }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(games, key = { it.id }) { g ->
                    FilterChip(
                        selected = selectedGame?.id == g.id,
                        onClick = { selectedGame = g },
                        label = { Text(g.name) }
                    )
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            ArenaBannerArt(
                coverKey = coverKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clickable { showMediaSheet = true }
            ) {
                FilledTonalButton(
                    onClick = { showMediaSheet = true },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                ) {
                    Text("Select Cover Banner")
                }
            }

            Text("Format", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TournamentFormat.entries.forEach { f ->
                    FilterChip(
                        selected = format == f,
                        onClick = { format = f },
                        label = { Text(f.name) }
                    )
                }
            }

            Text("Registration & Approval", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RegistrationMethod.entries.forEach { m ->
                    FilterChip(
                        selected = regMethod == m,
                        onClick = { regMethod = m },
                        label = { Text(m.name) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ApprovalMode.entries.forEach { a ->
                    FilterChip(
                        selected = approvalMode == a,
                        onClick = { approvalMode = a },
                        label = { Text("${a.name} Approval") }
                    )
                }
            }

            Text("Max Participants", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(8L, 16L, 32L, 64L, 0L).forEach { cap ->
                    item {
                        FilterChip(
                            selected = maxParticipants == cap,
                            onClick = { maxParticipants = cap },
                            label = { Text(if (cap == 0L) "Unlimited" else "$cap Slots") }
                        )
                    }
                }
            }

            Text("Start Schedule", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1L to "Tomorrow", 3L to "In 3 Days", 7L to "In 7 Days").forEach { (days, label) ->
                    FilterChip(
                        selected = startDaysOffset == days,
                        onClick = { startDaysOffset = days },
                        label = { Text(label) }
                    )
                }
            }

            Text("Visibility", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = visibility == ContentVisibility.PUBLIC,
                    onClick = { visibility = ContentVisibility.PUBLIC },
                    leadingIcon = { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Public") }
                )
                FilterChip(
                    selected = visibility == ContentVisibility.PRIVATE,
                    onClick = { visibility = ContentVisibility.PRIVATE },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Private (Code + QR)") }
                )
            }

            OutlinedTextField(
                value = prizeDetails,
                onValueChange = { prizeDetails = it },
                label = { Text("Prize / Reward Details") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rulesText,
                onValueChange = { rulesText = it },
                label = { Text("Competition Rules") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val game = selectedGame ?: return@Button
                    val now = System.currentTimeMillis()
                    val startMs = now + startDaysOffset * 86_400_000L
                    val deadlineMs = now + (startDaysOffset - 1L).coerceAtLeast(0L) * 86_400_000L + 43_200_000L
                    onCreate(
                        title,
                        game,
                        description,
                        coverKey,
                        format,
                        regMethod,
                        approvalMode,
                        visibility,
                        maxParticipants,
                        startMs,
                        deadlineMs,
                        rulesText,
                        prizeDetails
                    )
                },
                enabled = title.trim().length >= 3 && selectedGame != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_create_tournament_button")
            ) {
                Text("Publish Tournament", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showMediaSheet) {
        MediaSelectorSheet(
            title = "Tournament Cover Art",
            category = GalleryCategory.BANNER,
            selectedKey = coverKey,
            onSelectAssetKey = { coverKey = it },
            onSelectCustomUri = { coverKey = it.toString() },
            onDismiss = { showMediaSheet = false }
        )
    }
}
