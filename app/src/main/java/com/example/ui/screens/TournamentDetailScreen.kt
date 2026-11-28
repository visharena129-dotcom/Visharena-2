package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CompetitionType
import com.example.data.model.ContentVisibility
import com.example.data.model.MatchDispute
import com.example.data.model.MatchStatus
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
import com.example.data.remote.CloudinaryMediaType
import com.example.data.remote.CloudinaryUploader
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.ArenaBannerArt
import com.example.ui.components.ArenaEmptyState
import com.example.ui.components.PlayerCheckInScannerDialog
import com.example.ui.components.QrCodeDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.normalizeMediaUrl
import com.example.ui.components.TournamentBracketView
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.TournamentManagerViewModel
import com.example.ui.viewmodel.TourneyViewModel
import com.example.util.CsvExportUtils
import com.example.util.QrCodeUtils
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentDetailScreen(
    tournamentId: String,
    currentUserId: String,
    viewModel: TourneyViewModel,
    managerViewModel: TournamentManagerViewModel,
    onBack: () -> Unit,
    onWatchBroadcast: (String) -> Unit,
    onGoLiveForMatch: (tournamentId: String, matchId: String) -> Unit,
    onOpenFullLeaderboard: () -> Unit,
    onOpenManagerDashboard: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val tournament by viewModel.selectedTournament.collectAsStateWithLifecycle()
    val approvedRegs by viewModel.approvedRegistrations.collectAsStateWithLifecycle()
    val hostRegs by viewModel.hostRegistrations.collectAsStateWithLifecycle()
    val myRegs by viewModel.myRegistrations.collectAsStateWithLifecycle()
    val matches by viewModel.matches.collectAsStateWithLifecycle()
    val standings by viewModel.standings.collectAsStateWithLifecycle()
    val myTeams by viewModel.myTeams.collectAsStateWithLifecycle()
    val followingUids by viewModel.followingUids.collectAsStateWithLifecycle()

    val detailDisputes by managerViewModel.detailDisputes.collectAsStateWithLifecycle()
    val detailAnnouncements by managerViewModel.detailAnnouncements.collectAsStateWithLifecycle()
    val detailChat by managerViewModel.detailChat.collectAsStateWithLifecycle()

    LaunchedEffect(tournamentId) {
        viewModel.selectTournament(tournamentId)
    }

    LaunchedEffect(tournament) {
        managerViewModel.setDetailTournament(tournament)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        managerViewModel.events.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(tournamentId) {
        onDispose {
            viewModel.selectTournament(null)
            managerViewModel.setDetailTournament(null)
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showTeamRegDialog by remember { mutableStateOf(false) }
    var editingMatch by remember { mutableStateOf<TournamentMatch?>(null) }
    var disputingMatch by remember { mutableStateOf<TournamentMatch?>(null) }
    var roomQrPreview by remember { mutableStateOf<Pair<String, String>?>(null) }
    var privateQrCode by remember { mutableStateOf<String?>(null) }
    var isRegeneratingQr by remember { mutableStateOf(false) }
    var digitalPassReg by remember { mutableStateOf<TournamentRegistration?>(null) }
    var showCheckInScanner by remember { mutableStateOf(false) }
    var pendingStandingsCsv by remember { mutableStateOf<String?>(null) }

    val csvStandingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val content = pendingStandingsCsv
        pendingStandingsCsv = null
        if (uri != null && content != null) {
            CsvExportUtils.writeCsvToUri(context, uri, content)
                .onSuccess {
                    Toast.makeText(context, "Standings CSV exported!", Toast.LENGTH_SHORT).show()
                }
                .onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "CSV export failed", Toast.LENGTH_SHORT).show()
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tournament?.title ?: "Tournament", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tourney_detail_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    tournament?.let { t ->
                        if (t.hostUid == currentUserId && t.visibility == ContentVisibility.PRIVATE.name) {
                            IconButton(
                                onClick = {
                                    viewModel.loadPrivateCodeForTournament(t) { code ->
                                        privateQrCode = code
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tourney_private_qr_button")
                            ) {
                                Icon(
                                    Icons.Default.QrCode2,
                                    contentDescription = "Private QR & Code",
                                    tint = ElectricCyan
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.likeTournament(t.id) }) {
                            Icon(Icons.Default.Favorite, contentDescription = "Like tournament", tint = CyberCrimson)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val current = tournament
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = ElectricCyan)
            }
        } else {
            val isHost = current.hostUid == currentUserId || currentUserId in current.assignedManagerUids
            val isFollowing = current.hostUid in followingUids
            val tabs = buildList {
                add("Overview")
                add("Matches (${matches.size})")
                if (current.format != TournamentFormat.KNOCKOUT.name || standings.isNotEmpty()) {
                    add("Standings")
                }
                add("Chat & Alerts")
                if (isHost) add("Organizer")
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                ScrollableTabRow(
                    selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                    edgePadding = 12.dp,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(label) },
                            modifier = Modifier.testTag("tourney_detail_tab_$idx")
                        )
                    }
                }

                val currentLabel = tabs.getOrNull(selectedTab) ?: "Overview"
                when {
                    currentLabel == "Overview" -> OverviewSection(
                        tournament = current,
                        isHost = isHost,
                        isFollowing = isFollowing,
                        myRegistrations = myRegs,
                        approvedRegistrations = approvedRegs,
                        onFollowToggle = { viewModel.toggleFollowOrganizer(current.hostUid, current.hostUsername) },
                        onJoinIndividual = { note -> viewModel.registerIndividual(current, note) },
                        onOpenTeamJoin = { showTeamRegDialog = true },
                        onShowDigitalPass = { reg -> digitalPassReg = reg }
                    )

                    currentLabel.startsWith("Matches") -> MatchesSection(
                        tournament = current,
                        matches = matches,
                        disputes = detailDisputes,
                        currentUserId = currentUserId,
                        isHost = isHost,
                        onWatchBroadcast = onWatchBroadcast,
                        onGoLiveForMatch = { match -> onGoLiveForMatch(current.id, match.id) },
                        onEditMatch = { match -> editingMatch = match },
                        onFileDispute = { match -> disputingMatch = match },
                        onShowRoomQr = { match ->
                            roomQrPreview = "${match.participantAName} vs ${match.participantBName}" to match.roomCode
                        }
                    )

                    currentLabel == "Standings" -> StandingsSection(
                        standings = standings,
                        onOpenFullLeaderboard = onOpenFullLeaderboard,
                        onExportCsv = {
                            pendingStandingsCsv = CsvExportUtils.buildStandingsCsv(current, standings)
                            val fileName = "${CsvExportUtils.sanitizeFilePart(current.title)}_standings.csv"
                            csvStandingsLauncher.launch(fileName)
                        }
                    )

                    currentLabel == "Chat & Alerts" -> TournamentCommsSection(
                        tournament = current,
                        currentUserId = currentUserId,
                        isManager = isHost,
                        announcements = detailAnnouncements,
                        chatMessages = detailChat,
                        onSendMessage = { text -> managerViewModel.sendTournamentChatMessage(current, "GENERAL", text) },
                        onReportMessage = { msgId -> managerViewModel.reportTournamentChatMessage(current.id, msgId) },
                        onPinMessage = { msgId, pin -> managerViewModel.moderateTournamentChatMessage(current.id, msgId, pinned = pin) },
                        onHideMessage = { msgId, hide -> managerViewModel.moderateTournamentChatMessage(current.id, msgId, hidden = hide) }
                    )

                    currentLabel == "Organizer" -> OrganizerSection(
                        tournament = current,
                        registrations = hostRegs,
                        matches = matches,
                        onApprove = { reg, approve -> viewModel.reviewRegistration(current.id, reg, approve) },
                        onGenerateSchedule = { viewModel.generateBracketOrSchedule(current) },
                        onUpdateStatus = { st -> viewModel.updateTournamentStatus(current.id, st) },
                        onEditMatch = { m -> editingMatch = m },
                        onShowPrivateQr = {
                            viewModel.loadPrivateCodeForTournament(current) { code ->
                                privateQrCode = code
                            }
                        },
                        onOpenCheckInScanner = { showCheckInScanner = true },
                        onOpenManagerDashboard = onOpenManagerDashboard
                    )
                }
            }
        }
    }

    if (showTeamRegDialog && tournament != null) {
        TeamRegistrationDialog(
            teams = myTeams,
            onRegisterTeam = { team, note ->
                viewModel.registerTeam(tournament!!, team, note)
                showTeamRegDialog = false
            },
            onDismiss = { showTeamRegDialog = false }
        )
    }

    if (editingMatch != null && tournament != null) {
        EditMatchResultDialog(
            match = editingMatch!!,
            onSave = { sA, sB, st, ann ->
                viewModel.updateMatchResult(tournament!!, editingMatch!!, sA, sB, st, ann)
                editingMatch = null
            },
            onDismiss = { editingMatch = null }
        )
    }

    if (disputingMatch != null && tournament != null) {
        val targetMatch = disputingMatch!!
        FileMatchDisputeDialog(
            match = targetMatch,
            onSubmit = { respondentName, reason, details, evidenceUrl ->
                managerViewModel.fileMatchDispute(
                    tournament = tournament!!,
                    match = targetMatch,
                    respondentName = respondentName,
                    reason = reason,
                    details = details,
                    evidenceUrl = evidenceUrl
                )
                disputingMatch = null
            },
            onDismiss = { disputingMatch = null }
        )
    }

    roomQrPreview?.let { (roomTitle, roomCode) ->
        QrCodeDialog(
            title = roomTitle,
            accessCode = roomCode,
            onDismiss = { roomQrPreview = null }
        )
    }

    if (privateQrCode != null && tournament != null) {
        val currentTournament = tournament!!
        QrCodeDialog(
            title = currentTournament.title,
            accessCode = privateQrCode!!,
            onDismiss = { privateQrCode = null },
            onRegenerate = {
                isRegeneratingQr = true
                viewModel.regeneratePrivateCodeForTournament(currentTournament) { newCode ->
                    privateQrCode = newCode
                    isRegeneratingQr = false
                }
            },
            isBusy = isRegeneratingQr
        )
    }

    if (digitalPassReg != null && tournament != null) {
        val reg = digitalPassReg!!
        val currentTournament = tournament!!
        val entrantName = reg.teamName?.takeIf { it.isNotBlank() } ?: reg.applicantName
        QrCodeDialog(
            title = "$entrantName • Event Pass",
            accessCode = reg.id,
            onDismiss = { digitalPassReg = null },
            qrPayloadOverride = QrCodeUtils.buildEventPassPayload(currentTournament.id, reg.id),
            descriptionText = "Present this QR pass to the tournament organizer at check-in.",
            statusLabel = if (reg.checkedIn) "CHECKED IN" else "STATUS: ${reg.status}",
            passHeaderLabel = "VISH ARENA • DIGITAL EVENT PASS"
        )
    }

    if (showCheckInScanner && tournament != null) {
        val currentTournament = tournament!!
        PlayerCheckInScannerDialog(
            tournamentTitle = currentTournament.title,
            checkedInCount = hostRegs.count { it.checkedIn },
            totalEntrants = hostRegs.count {
                it.status != RegistrationStatus.CANCELLED.name && it.status != RegistrationStatus.WITHDRAWN.name
            },
            onSubmitPassPayload = { rawPass, onResult ->
                managerViewModel.checkInByScannedPass(currentTournament.id, rawPass, onResult)
            },
            onDismiss = { showCheckInScanner = false }
        )
    }
}

@Composable
private fun OverviewSection(
    tournament: Tournament,
    isHost: Boolean,
    isFollowing: Boolean,
    myRegistrations: List<TournamentRegistration>,
    approvedRegistrations: List<TournamentRegistration>,
    onFollowToggle: () -> Unit,
    onJoinIndividual: (String) -> Unit,
    onOpenTeamJoin: () -> Unit,
    onShowDigitalPass: (TournamentRegistration) -> Unit
) {
    val dateFormat = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
    var note by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ArenaBannerArt(
                coverKey = tournament.coverKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusPill(tournament.format, ElectricCyan)
                    StatusPill(tournament.status, LiveEmerald)
                }
                Column(
                    modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
                ) {
                    Text(tournament.gameName.uppercase(), style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    Text(tournament.title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Organizer: @${tournament.hostUsername}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Mode: ${tournament.registrationMethod} • ${tournament.approvalMode} approval",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isHost) {
                            OutlinedButton(onClick = onFollowToggle) {
                                Text(if (isFollowing) "Following" else "Follow")
                            }
                        }
                    }
                    Text(
                        "Starts: ${dateFormat.format(Date(tournament.startDateMillis))}",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan
                    )
                    if (tournament.prizeDetails.isNotBlank()) {
                        StatusPill("Prize: ${tournament.prizeDetails}", TrophyGold)
                    }
                    if (tournament.description.isNotBlank()) {
                        Text(tournament.description, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (tournament.rulesText.isNotBlank()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("Rules", style = MaterialTheme.typography.titleMedium)
                        Text(
                            tournament.rulesText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Registration CTA
        item {
            val activeReg = myRegistrations.firstOrNull {
                it.status != RegistrationStatus.CANCELLED.name && it.status != RegistrationStatus.WITHDRAWN.name
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val slotsText = if (tournament.maxParticipants == 0L) {
                        "${tournament.participantCount} participants registered"
                    } else {
                        "${tournament.participantCount} / ${tournament.maxParticipants} slots filled"
                    }
                    Text("Registration ($slotsText)", style = MaterialTheme.typography.titleMedium)

                    if (activeReg != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                "Your Status: ${activeReg.status}",
                                if (activeReg.status == RegistrationStatus.APPROVED.name) LiveEmerald else TrophyGold
                            )
                            if (activeReg.checkedIn) {
                                StatusPill(stringResource(R.string.label_checked_in), LiveEmerald)
                            }
                        }
                        if (!activeReg.infoRequestNote.isNullOrBlank()) {
                            Text(
                                "Organizer Note: ${activeReg.infoRequestNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TrophyGold
                            )
                        }
                        FilledTonalButton(
                            onClick = { onShowDigitalPass(activeReg) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("detail_event_pass_qr_button")
                        ) {
                            Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_digital_pass), fontWeight = FontWeight.SemiBold)
                        }
                    } else if (tournament.status == TournamentStatus.UPCOMING.name || tournament.status == TournamentStatus.ONGOING.name) {
                        if (tournament.competitionType == CompetitionType.BOTH.name) {
                            OutlinedTextField(
                                value = note,
                                onValueChange = { note = it },
                                label = { Text("In-game ID / Note (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { onJoinIndividual(note) },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("join_individual_tourney_button")
                                ) { Text("Join Solo", fontWeight = FontWeight.Bold) }
                                FilledTonalButton(
                                    onClick = onOpenTeamJoin,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("join_team_tourney_button")
                                ) { Text("Join Team", fontWeight = FontWeight.Bold) }
                            }
                        } else if (tournament.registrationMethod == RegistrationMethod.INDIVIDUAL.name) {
                            OutlinedTextField(
                                value = note,
                                onValueChange = { note = it },
                                label = { Text("In-game ID / Note (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onJoinIndividual(note) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("join_individual_tourney_button")
                            ) {
                                Text("Register as Solo Player", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = onOpenTeamJoin,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("join_team_tourney_button")
                            ) {
                                Text("Register a Team", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Text(
                            "Registrations closed (${tournament.status}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Text("Approved Participants (${approvedRegistrations.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (approvedRegistrations.isEmpty()) {
            item {
                ArenaEmptyState(
                    title = "No approved participants yet",
                    subtitle = "Be the first to register and lock your slot."
                )
            }
        } else {
            items(approvedRegistrations, key = { it.id }) { reg ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(reg.teamName ?: reg.applicantName, style = MaterialTheme.typography.titleMedium)
                        StatusPill("APPROVED", LiveEmerald)
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchesSection(
    tournament: Tournament,
    matches: List<TournamentMatch>,
    disputes: List<MatchDispute>,
    currentUserId: String,
    isHost: Boolean,
    onWatchBroadcast: (String) -> Unit,
    onGoLiveForMatch: (TournamentMatch) -> Unit,
    onEditMatch: (TournamentMatch) -> Unit,
    onFileDispute: (TournamentMatch) -> Unit,
    onShowRoomQr: (TournamentMatch) -> Unit
) {
    if (matches.isEmpty()) {
        Box(Modifier.padding(16.dp)) {
            ArenaEmptyState(
                title = "No matches generated yet",
                subtitle = if (isHost) "Open the Organizer tab and tap Generate Bracket / Schedule." else "Organizer will publish match pairings shortly."
            )
        }
        return
    }

    var showBracketMode by remember(tournament.id) {
        mutableStateOf(tournament.format == TournamentFormat.KNOCKOUT.name)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !showBracketMode,
                onClick = { showBracketMode = false },
                label = { Text(stringResource(R.string.label_list_view)) },
                modifier = Modifier.testTag("detail_matches_list_chip")
            )
            FilterChip(
                selected = showBracketMode,
                onClick = { showBracketMode = true },
                label = { Text(stringResource(R.string.label_bracket_view)) },
                modifier = Modifier.testTag("detail_matches_bracket_chip")
            )
        }

        if (showBracketMode) {
            TournamentBracketView(
                tournament = tournament,
                matches = matches,
                onMatchClick = { match ->
                    when {
                        isHost && match.status != MatchStatus.COMPLETED.name &&
                            tournament.status != TournamentStatus.CANCELLED.name -> onEditMatch(match)
                        match.linkedBroadcastId.isNotBlank() -> onWatchBroadcast(match.linkedBroadcastId)
                        tournament.status != TournamentStatus.COMPLETED.name &&
                            tournament.status != TournamentStatus.CANCELLED.name -> onGoLiveForMatch(match)
                        else -> onFileDispute(match)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(matches, key = { it.id }) { match ->
            val matchDisputes = disputes.filter { it.matchId == match.id }
            val canViewRoomPass = match.roomCode.isNotBlank() && (
                isHost ||
                    currentUserId in match.roomAuthorizedUids ||
                    currentUserId == match.participantAId ||
                    currentUserId == match.participantBId
                )
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${match.groupName} • Round ${match.roundNumber}", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        StatusPill(
                            match.status,
                            when (match.status) {
                                MatchStatus.LIVE.name -> CyberCrimson
                                MatchStatus.COMPLETED.name -> LiveEmerald
                                else -> TrophyGold
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(match.participantAName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(
                            "${match.scoreA} : ${match.scoreB}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TrophyGold
                        )
                        Text(
                            match.participantBName,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.End
                        )
                    }
                    if (match.winnerName.isNotBlank()) {
                        Text("Winner: ${match.winnerName}", style = MaterialTheme.typography.labelLarge, color = LiveEmerald)
                    }
                    if (match.announcement.isNotBlank()) {
                        Text(match.announcement, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (canViewRoomPass) {
                        Surface(
                            color = ElectricCyan.copy(alpha = 0.12f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                    Text("Room Pass: ${match.roomCode}", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                                }
                                TextButton(onClick = { onShowRoomQr(match) }) {
                                    Icon(Icons.Default.QrCode2, contentDescription = "Show room QR", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("QR")
                                }
                            }
                        }
                    }
                    if (matchDisputes.isNotEmpty()) {
                        Text(
                            "${matchDisputes.size} dispute(s) • Latest: ${matchDisputes.first().status}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TrophyGold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (match.linkedBroadcastId.isNotBlank()) {
                            Button(
                                onClick = { onWatchBroadcast(match.linkedBroadcastId) },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCrimson, contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Watch Stream")
                            }
                        } else if (tournament.status != TournamentStatus.COMPLETED.name && tournament.status != TournamentStatus.CANCELLED.name) {
                            FilledTonalButton(onClick = { onGoLiveForMatch(match) }) {
                                Icon(Icons.Default.Sensors, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Go Live")
                            }
                        }
                        if (isHost && match.status != MatchStatus.COMPLETED.name) {
                            OutlinedButton(onClick = { onEditMatch(match) }) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Score")
                            }
                        }
                        if (match.status != MatchStatus.CANCELLED.name && tournament.status != TournamentStatus.CANCELLED.name) {
                            OutlinedButton(onClick = { onFileDispute(match) }) {
                                Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Dispute")
                            }
                        }
                    }
                }
            }
        }
            }
        }
    }
}

@Composable
private fun StandingsSection(
    standings: List<TournamentStanding>,
    onOpenFullLeaderboard: () -> Unit,
    onExportCsv: () -> Unit
) {
    if (standings.isEmpty()) {
        Box(Modifier.padding(16.dp)) {
            ArenaEmptyState(
                title = "No standings yet",
                subtitle = "Points tables appear once the organizer generates League or Group fixtures.",
                actionLabel = "Open Global Leaderboard",
                onAction = onOpenFullLeaderboard
            )
        }
        return
    }
    val grouped = standings.groupBy { it.groupName }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onOpenFullLeaderboard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("detail_open_leaderboard_button")
                ) {
                    Icon(Icons.Default.Leaderboard, contentDescription = null, tint = TrophyGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Full Live Leaderboard", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("detail_export_standings_csv_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_export_csv), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        grouped.forEach { (group, rows) ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(group, style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("#", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(24.dp))
                            Text("Participant", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                            Text("P", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp))
                            Text("W", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp))
                            Text("L", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp))
                            Text("PTS", style = MaterialTheme.typography.labelSmall, color = TrophyGold, modifier = Modifier.width(36.dp))
                        }
                        HorizontalDivider()
                        rows.forEachIndexed { idx, row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${idx + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(24.dp))
                                Text(row.participantName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(row.played.toString(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(28.dp))
                                Text(row.wins.toString(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(28.dp))
                                Text(row.losses.toString(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(28.dp))
                                Text(row.points.toString(), style = MaterialTheme.typography.titleMedium, color = TrophyGold, modifier = Modifier.width(36.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrganizerSection(
    tournament: Tournament,
    registrations: List<TournamentRegistration>,
    matches: List<TournamentMatch>,
    onApprove: (TournamentRegistration, Boolean) -> Unit,
    onGenerateSchedule: () -> Unit,
    onUpdateStatus: (TournamentStatus) -> Unit,
    onEditMatch: (TournamentMatch) -> Unit,
    onShowPrivateQr: () -> Unit,
    onOpenCheckInScanner: () -> Unit,
    onOpenManagerDashboard: (() -> Unit)? = null
) {
    val isTerminal = tournament.status == TournamentStatus.COMPLETED.name || tournament.status == TournamentStatus.CANCELLED.name
    val checkedInCount = registrations.count { it.checkedIn }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Organizer Controls", style = MaterialTheme.typography.titleLarge)
                    if (onOpenManagerDashboard != null) {
                        FilledTonalButton(
                            onClick = onOpenManagerDashboard,
                            modifier = Modifier.fillMaxWidth().testTag("detail_open_manager_workspace")
                        ) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Full Manager Workspace")
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenCheckInScanner,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("org_scan_checkin_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = LiveEmerald, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${stringResource(R.string.action_scan_checkin)} ($checkedInCount/${registrations.size})")
                    }
                    if (tournament.visibility == ContentVisibility.PRIVATE.name) {
                        OutlinedButton(
                            onClick = onShowPrivateQr,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("org_private_qr_button")
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Private QR & Access Code")
                        }
                    }
                    if (!isTerminal) {
                        Button(
                            onClick = onGenerateSchedule,
                            modifier = Modifier.fillMaxWidth().testTag("org_generate_bracket_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate Bracket / Schedule", fontWeight = FontWeight.Bold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (tournament.status == TournamentStatus.UPCOMING.name) {
                                FilledTonalButton(
                                    onClick = { onUpdateStatus(TournamentStatus.ONGOING) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Mark Ongoing") }
                            }
                            FilledTonalButton(
                                onClick = { onUpdateStatus(TournamentStatus.COMPLETED) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Complete") }
                            OutlinedButton(
                                onClick = { onUpdateStatus(TournamentStatus.CANCELLED) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Cancel") }
                        }
                    } else {
                        StatusPill("Tournament ${tournament.status} (Locked)", TrophyGold)
                    }
                }
            }
        }

        item {
            Text("Registrations (${registrations.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(registrations, key = { it.id }) { reg ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(reg.teamName ?: reg.applicantName, style = MaterialTheme.typography.titleMedium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Status: ${reg.status}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                            if (reg.checkedIn) {
                                StatusPill(stringResource(R.string.label_checked_in), LiveEmerald)
                            }
                        }
                        if (!reg.note.isNullOrBlank()) {
                            Text(reg.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (reg.status == RegistrationStatus.PENDING.name && !isTerminal) {
                        Row {
                            IconButton(onClick = { onApprove(reg, true) }) {
                                Icon(Icons.Default.Check, contentDescription = "Approve registration", tint = LiveEmerald)
                            }
                            IconButton(onClick = { onApprove(reg, false) }) {
                                Icon(Icons.Default.Close, contentDescription = "Reject registration", tint = CyberCrimson)
                            }
                        }
                    }
                }
            }
        }

        if (matches.isNotEmpty()) {
            item {
                Text("Update Match Scores", style = MaterialTheme.typography.titleMedium)
            }
            items(matches, key = { "org_${it.id}" }) { m ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${m.participantAName} vs ${m.participantBName}", style = MaterialTheme.typography.titleMedium)
                            Text("${m.groupName} • ${m.scoreA}-${m.scoreB} • ${m.status}", style = MaterialTheme.typography.labelSmall)
                        }
                        if (!isTerminal && m.status != MatchStatus.COMPLETED.name) {
                            FilledTonalButton(onClick = { onEditMatch(m) }) {
                                Text("Update")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamRegistrationDialog(
    teams: List<Team>,
    onRegisterTeam: (Team, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTeam by remember(teams) { mutableStateOf(teams.firstOrNull()) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Team to Register") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (teams.isEmpty()) {
                    Text("You are not a member of any team yet. Create or join a team from Profile -> Teams first.")
                } else {
                    teams.forEach { t ->
                        FilterChip(
                            selected = selectedTeam?.id == t.id,
                            onClick = { selectedTeam = t },
                            label = { Text("[${t.tag}] ${t.name} (${t.memberNames.size} players)") }
                        )
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Captain Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { selectedTeam?.let { onRegisterTeam(it, note) } },
                enabled = selectedTeam != null
            ) {
                Text("Submit Team")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditMatchResultDialog(
    match: TournamentMatch,
    onSave: (Long, Long, MatchStatus, String) -> Unit,
    onDismiss: () -> Unit
) {
    var scoreA by remember { mutableStateOf(match.scoreA.toString()) }
    var scoreB by remember { mutableStateOf(match.scoreB.toString()) }
    var status by remember { mutableStateOf(MatchStatus.COMPLETED) }
    var announcement by remember { mutableStateOf(match.announcement) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Match Score") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${match.participantAName} vs ${match.participantBName}", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = scoreA,
                        onValueChange = { scoreA = it.filter { ch -> ch.isDigit() } },
                        label = { Text(match.participantAName.take(12)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = scoreB,
                        onValueChange = { scoreB = it.filter { ch -> ch.isDigit() } },
                        label = { Text(match.participantBName.take(12)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(MatchStatus.LIVE, MatchStatus.COMPLETED).forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = announcement,
                    onValueChange = { announcement = it },
                    label = { Text("Match Announcement") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        scoreA.toLongOrNull() ?: 0L,
                        scoreB.toLongOrNull() ?: 0L,
                        status,
                        announcement
                    )
                }
            ) {
                Text("Save Result")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TournamentCommsSection(
    tournament: Tournament,
    currentUserId: String,
    isManager: Boolean,
    announcements: List<TournamentAnnouncement>,
    chatMessages: List<TournamentChatMessage>,
    onSendMessage: (String) -> Unit,
    onReportMessage: (String) -> Unit,
    onPinMessage: (String, Boolean) -> Unit,
    onHideMessage: (String, Boolean) -> Unit
) {
    var messageInput by remember { mutableStateOf("") }
    val isMuted = currentUserId in tournament.mutedUids
    val visibleChat = chatMessages
        .filter { !it.hidden || isManager }
        .sortedWith(compareByDescending<TournamentChatMessage> { it.pinned })

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Organizer Announcements (${announcements.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (announcements.isEmpty()) {
            item {
                ArenaEmptyState("No announcements yet", "Schedule changes and official notices appear here.")
            }
        } else {
            items(announcements, key = { "ann_${it.id}" }) { ann ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Campaign, contentDescription = null, tint = TrophyGold, modifier = Modifier.size(18.dp))
                                Text(ann.title, style = MaterialTheme.typography.titleMedium)
                            }
                            StatusPill(ann.recipientScope, ElectricCyan)
                        }
                        Text(ann.message, style = MaterialTheme.typography.bodyMedium)
                        Text("By ${ann.senderName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text("Tournament Chat (${visibleChat.size})", style = MaterialTheme.typography.titleMedium)
        }

        if (!tournament.chatEnabled) {
            item {
                ArenaEmptyState("Chat disabled", "The tournament manager has paused chat for this competition.")
            }
        } else {
            item {
                if (isMuted) {
                    Text(
                        "You are currently muted in this tournament chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyberCrimson
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = messageInput,
                            onValueChange = { messageInput = it },
                            placeholder = {
                                Text(
                                    if (tournament.chatCompetitorsOnly) "Competitors-only chat..."
                                    else "Write to tournament chat..."
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("tourney_chat_input")
                        )
                        IconButton(
                            onClick = {
                                onSendMessage(messageInput)
                                messageInput = ""
                            },
                            enabled = messageInput.isNotBlank(),
                            modifier = Modifier.testTag("tourney_chat_send")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send tournament chat", tint = ElectricCyan)
                        }
                    }
                }
            }

            items(visibleChat, key = { "tchat_${it.id}" }) { msg ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ArenaAvatar(assetKey = msg.senderAvatarKey, photoUrl = null, displayName = msg.senderUsername, size = 28.dp)
                                Text("@${msg.senderUsername}", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                                if (msg.pinned) StatusPill("PINNED", TrophyGold)
                                if (msg.hidden) StatusPill("HIDDEN", CyberCrimson)
                            }
                            Row {
                                if (isManager) {
                                    IconButton(onClick = { onPinMessage(msg.id, !msg.pinned) }) {
                                        Icon(Icons.Default.PushPin, contentDescription = "Pin message", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { onHideMessage(msg.id, !msg.hidden) }) {
                                        Icon(Icons.Default.VisibilityOff, contentDescription = "Hide message", modifier = Modifier.size(16.dp))
                                    }
                                } else if (msg.senderUid != currentUserId) {
                                    IconButton(onClick = { onReportMessage(msg.id) }) {
                                        Icon(Icons.Default.Flag, contentDescription = "Report message", tint = TrophyGold, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                        Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun FileMatchDisputeDialog(
    match: TournamentMatch,
    onSubmit: (respondentName: String, reason: String, details: String, evidenceUrl: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reasons = listOf("Score discrepancy", "Opponent no-show", "Rule / roster violation", "Lag / disconnect issue")
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var respondent by remember { mutableStateOf("${match.participantAName} / ${match.participantBName}") }
    var details by remember { mutableStateOf("") }
    var evidenceUrl by remember { mutableStateOf<String?>(null) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }

    val evidencePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            if (!CloudinaryUploader.isConfigured()) {
                Toast.makeText(context, "Cloudinary not configured; attaching local preview URI.", Toast.LENGTH_SHORT).show()
                evidenceUrl = uri.toString()
            } else {
                isUploading = true
                scope.launch {
                    CloudinaryUploader.uploadMedia(
                        context = context,
                        uri = uri,
                        mediaType = CloudinaryMediaType.IMAGE,
                        folder = "vish_arena/disputes",
                        onProgress = { uploadProgress = it }
                    ).onSuccess { res ->
                        isUploading = false
                        evidenceUrl = res.secureUrl
                        Toast.makeText(context, "Evidence uploaded!", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        isUploading = false
                        Toast.makeText(context, err.localizedMessage ?: "Upload failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        title = { Text("File Match Dispute") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${match.participantAName} vs ${match.participantBName}", style = MaterialTheme.typography.titleSmall)
                reasons.forEach { reason ->
                    FilterChip(
                        selected = selectedReason == reason,
                        onClick = { selectedReason = reason },
                        label = { Text(reason) }
                    )
                }
                OutlinedTextField(
                    value = respondent,
                    onValueChange = { respondent = it },
                    label = { Text("Opposing Team / Player") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Describe what happened *") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        evidencePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (evidenceUrl != null) "Screenshot Attached (Replace)" else "Upload Evidence Screenshot")
                }
                if (isUploading) {
                    LinearProgressIndicator(progress = { uploadProgress }, modifier = Modifier.fillMaxWidth(), color = ElectricCyan)
                }
                if (!evidenceUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = normalizeMediaUrl(evidenceUrl),
                        contentDescription = "Dispute evidence preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(90.dp).clip(MaterialTheme.shapes.small)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(respondent.trim(), selectedReason, details.trim(), evidenceUrl) },
                enabled = !isUploading && details.trim().length >= 5
            ) {
                Text("Submit Dispute")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isUploading) { Text("Cancel") }
        }
    )
}
