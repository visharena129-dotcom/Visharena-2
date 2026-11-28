package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.example.data.model.CompetitionType
import com.example.data.model.Game
import com.example.data.model.OrganizerStatus
import com.example.data.model.RegistrationMethod
import com.example.data.model.RegistrationStatus
import com.example.data.model.Tournament
import com.example.data.model.TournamentFormat
import com.example.data.model.TournamentRegistration
import com.example.data.model.TournamentStatus
import com.example.data.model.TournamentVisibility
import com.example.data.model.safeEnumValueOf
import com.example.ui.components.ArenaBannerArt
import com.example.ui.components.ArenaEmptyState
import com.example.ui.components.MediaSelectorSheet
import com.example.ui.components.PlayerCheckInScannerDialog
import com.example.ui.components.QrCodeDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.TournamentManagerDashboard
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.TournamentManagerViewModel
import com.example.util.CsvExportUtils
import com.example.util.GalleryCategory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ManagerSection(val label: String) {
    DASHBOARD("Dashboard"),
    MY_TOURNAMENTS("Tournaments"),
    TEAMS_PLAYERS("Teams & Players"),
    REGISTRATIONS("Registrations"),
    FIXTURES_MATCHES("Fixtures & Matches"),
    PRIVATE_ROOMS("Private Rooms"),
    LIVE_CENTER("Live Center"),
    CHAT_MODERATION("Chat Mod"),
    ANNOUNCEMENTS("Announcements"),
    DISPUTES("Disputes"),
    ANALYTICS("Analytics"),
    PROFILE_SETTINGS("Profile & Admin")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentManagerScreen(
    initialSection: Int = 0,
    viewModel: TournamentManagerViewModel,
    onBack: () -> Unit,
    onOpenTournament: (String) -> Unit,
    onWatchBroadcast: (String) -> Unit,
    onGoLiveForMatch: (tournamentId: String, matchId: String) -> Unit,
    onRegisterGameClick: () -> Unit,
    onOpenLeaderboard: () -> Unit
) {
    val context = LocalContext.current
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val organizerProfile by viewModel.organizerProfile.collectAsStateWithLifecycle()
    val organizerPolicy by viewModel.organizerPolicy.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val allOrganizers by viewModel.allOrganizerProfiles.collectAsStateWithLifecycle()
    val publicUsers by viewModel.publicUsers.collectAsStateWithLifecycle()
    val games by viewModel.games.collectAsStateWithLifecycle()
    val publicBroadcasts by viewModel.publicBroadcasts.collectAsStateWithLifecycle()
    val myBroadcasts by viewModel.myBroadcasts.collectAsStateWithLifecycle()
    val managedTournaments by viewModel.myManagedTournaments.collectAsStateWithLifecycle()
    val selectedTournament by viewModel.selectedTournament.collectAsStateWithLifecycle()
    val allRegs by viewModel.allRegistrations.collectAsStateWithLifecycle()
    val allMatches by viewModel.allMatches.collectAsStateWithLifecycle()
    val allDisputes by viewModel.allDisputes.collectAsStateWithLifecycle()
    val allAnnouncements by viewModel.allAnnouncements.collectAsStateWithLifecycle()
    val selectedChat by viewModel.selectedTournamentChat.collectAsStateWithLifecycle()
    val selectedStandings by viewModel.selectedTournamentStandings.collectAsStateWithLifecycle()
    val stats by viewModel.dashboardStats.collectAsStateWithLifecycle()
    val activities by viewModel.recentActivities.collectAsStateWithLifecycle()

    var sectionIndex by remember(initialSection) {
        mutableIntStateOf(initialSection.coerceIn(0, ManagerSection.entries.lastIndex))
    }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showCheckInScanner by remember { mutableStateOf(false) }
    var editingTournament by remember { mutableStateOf<Tournament?>(null) }
    var qrPassPreview by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingCsvContent by remember { mutableStateOf<String?>(null) }

    val csvCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val content = pendingCsvContent
        pendingCsvContent = null
        if (uri != null && content != null) {
            CsvExportUtils.writeCsvToUri(context, uri, content)
                .onSuccess { Toast.makeText(context, "CSV saved to device storage", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, it.localizedMessage ?: "Failed to save CSV", Toast.LENGTH_SHORT).show() }
        }
    }

    val orgStatus = organizerProfile?.let { safeEnumValueOf(it.status, OrganizerStatus.PENDING) }
    val isBlockedOrganizer = !isAdmin && (orgStatus == OrganizerStatus.SUSPENDED || orgStatus == OrganizerStatus.REVOKED)

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val scopedRegs = remember(selectedTournament, allRegs) {
        val sel = selectedTournament
        if (sel != null) allRegs.filter { it.tournamentId == sel.id } else allRegs
    }
    val scopedMatches = remember(selectedTournament, allMatches) {
        val sel = selectedTournament
        if (sel != null) allMatches.filter { it.tournamentId == sel.id } else allMatches
    }
    val scopedDisputes = remember(selectedTournament, allDisputes) {
        val sel = selectedTournament
        if (sel != null) allDisputes.filter { it.tournamentId == sel.id } else allDisputes
    }
    val scopedAnnouncements = remember(selectedTournament, allAnnouncements) {
        val sel = selectedTournament
        if (sel != null) allAnnouncements.filter { it.tournamentId == sel.id } else allAnnouncements
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_manager_dashboard), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("manager_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenLeaderboard,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("manager_leaderboard_button")
                    ) {
                        Icon(Icons.Default.Leaderboard, contentDescription = stringResource(R.string.cd_leaderboard), tint = TrophyGold)
                    }
                    if (!isBlockedOrganizer) {
                        IconButton(
                            onClick = { showCreateSheet = true },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("manager_create_tourney_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Create tournament", tint = ElectricCyan)
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (!isBlockedOrganizer && sectionIndex in listOf(0, 1)) {
                FloatingActionButton(
                    onClick = { showCreateSheet = true },
                    containerColor = ElectricCyan,
                    contentColor = Color(0xFF001F26),
                    modifier = Modifier.testTag("manager_create_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create tournament")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (orgStatus != null && orgStatus != OrganizerStatus.ACTIVE) {
                Surface(
                    color = if (isBlockedOrganizer) CyberCrimson.copy(alpha = 0.16f) else TrophyGold.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = if (isBlockedOrganizer) CyberCrimson else TrophyGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when (orgStatus) {
                                OrganizerStatus.PENDING -> "Organizer status: PENDING approval (read-only preview)"
                                OrganizerStatus.RESTRICTED -> "Organizer status: RESTRICTED — certain edits may require admin review"
                                OrganizerStatus.SUSPENDED -> "Organizer status: SUSPENDED — read-only archive mode"
                                OrganizerStatus.REVOKED -> "Organizer status: REVOKED — management actions disabled"
                                OrganizerStatus.ACTIVE -> ""
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (managedTournaments.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(managedTournaments, key = { "scope_${it.id}" }) { t ->
                        FilterChip(
                            selected = selectedTournament?.id == t.id,
                            onClick = { viewModel.selectTournament(t.id) },
                            label = { Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = sectionIndex,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                ManagerSection.entries.forEachIndexed { idx, section ->
                    Tab(
                        selected = sectionIndex == idx,
                        onClick = { sectionIndex = idx },
                        text = { Text(section.label) },
                        modifier = Modifier.testTag("manager_section_tab_$idx")
                    )
                }
            }

            val currentSection = ManagerSection.entries[sectionIndex]
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (currentSection) {
                    ManagerSection.DASHBOARD -> TournamentManagerDashboard(
                        stats = stats,
                        activities = activities,
                        canCreate = !isBlockedOrganizer,
                        canScanCheckIn = selectedTournament != null,
                        onCreateTournament = { showCreateSheet = true },
                        onOpenCheckInScanner = { showCheckInScanner = true },
                        onExportCsv = {
                            val csv = CsvExportUtils.buildCombinedTournamentCsv(
                                tournament = selectedTournament,
                                standings = selectedStandings,
                                registrations = scopedRegs
                            )
                            val slug = CsvExportUtils.sanitizeFilePart(selectedTournament?.title ?: "portfolio")
                            pendingCsvContent = csv
                            csvCreateLauncher.launch("vish_arena_${slug}_report.csv")
                        },
                        onNavigateSection = { sectionIndex = it.ordinal },
                        onOpenTournament = onOpenTournament
                    )

                    ManagerSection.MY_TOURNAMENTS -> MyTournamentsWorkspace(
                        tournaments = managedTournaments,
                        canMutate = !isBlockedOrganizer,
                        onSelectTournament = { viewModel.selectTournament(it.id) },
                        onEditTournament = { editingTournament = it },
                        onUpdateStatus = { id, status -> viewModel.updateTournamentStatus(id, status) },
                        onOpenTournament = onOpenTournament,
                        onCreateTournament = { showCreateSheet = true }
                    )

                    ManagerSection.TEAMS_PLAYERS -> TeamsPlayersWorkspace(
                        tournament = selectedTournament,
                        registrations = scopedRegs,
                        viewModel = viewModel
                    )

                    ManagerSection.REGISTRATIONS -> RegistrationsWorkspace(
                        tournament = selectedTournament,
                        registrations = scopedRegs,
                        viewModel = viewModel,
                        onOpenCheckInScanner = { showCheckInScanner = true },
                        onExportRegistrationsCsv = {
                            val csv = CsvExportUtils.buildRegistrationsCsv(selectedTournament, scopedRegs)
                            val slug = CsvExportUtils.sanitizeFilePart(selectedTournament?.title ?: "registrations")
                            pendingCsvContent = csv
                            csvCreateLauncher.launch("vish_arena_${slug}_registrations.csv")
                        }
                    )

                    ManagerSection.FIXTURES_MATCHES -> FixturesMatchesWorkspace(
                        tournament = selectedTournament,
                        registrations = scopedRegs,
                        matches = scopedMatches,
                        viewModel = viewModel
                    )

                    ManagerSection.PRIVATE_ROOMS -> PrivateRoomsWorkspace(
                        tournament = selectedTournament,
                        registrations = scopedRegs,
                        matches = scopedMatches,
                        viewModel = viewModel
                    )

                    ManagerSection.LIVE_CENTER -> LiveCenterWorkspace(
                        tournament = selectedTournament,
                        matches = scopedMatches,
                        myBroadcasts = myBroadcasts,
                        publicBroadcasts = publicBroadcasts,
                        viewModel = viewModel,
                        onWatchBroadcast = onWatchBroadcast,
                        onGoLiveForMatch = onGoLiveForMatch
                    )

                    ManagerSection.CHAT_MODERATION -> ChatModerationWorkspace(
                        tournament = selectedTournament,
                        matches = scopedMatches,
                        chatMessages = selectedChat,
                        viewModel = viewModel
                    )

                    ManagerSection.ANNOUNCEMENTS -> AnnouncementsWorkspace(
                        tournament = selectedTournament,
                        registrations = scopedRegs,
                        matches = scopedMatches,
                        announcements = scopedAnnouncements,
                        viewModel = viewModel
                    )

                    ManagerSection.DISPUTES -> DisputesWorkspace(
                        tournament = selectedTournament,
                        disputes = scopedDisputes,
                        matches = scopedMatches,
                        viewModel = viewModel
                    )

                    ManagerSection.ANALYTICS -> AnalyticsWorkspace(
                        tournament = selectedTournament,
                        stats = stats,
                        registrations = allRegs,
                        matches = allMatches,
                        disputes = allDisputes,
                        standings = selectedStandings,
                        viewModel = viewModel
                    )

                    ManagerSection.PROFILE_SETTINGS -> OrganizerProfileSettingsWorkspace(
                        organizerProfile = organizerProfile,
                        userProfile = userProfile,
                        policy = organizerPolicy,
                        isAdmin = isAdmin,
                        allOrganizers = allOrganizers,
                        publicUsers = publicUsers,
                        tournaments = managedTournaments,
                        viewModel = viewModel
                    )
                }
            }
        }
    }

    if (showCreateSheet || editingTournament != null) {
        ExtendedTournamentFormSheet(
            editing = editingTournament,
            games = games,
            organizerDefaults = organizerProfile,
            defaultContact = organizerProfile?.contactEmail?.ifBlank { organizerProfile?.contactPhone }.orEmpty(),
            onRegisterGameClick = onRegisterGameClick,
            onDismiss = {
                showCreateSheet = false
                editingTournament = null
            },
            onSubmit = { params ->
                val existing = editingTournament
                if (existing == null) {
                    val game = params.game ?: return@ExtendedTournamentFormSheet
                    viewModel.createExtendedTournament(
                        title = params.title,
                        game = game,
                        description = params.description,
                        coverKey = params.coverKey,
                        posterKey = params.posterKey,
                        format = params.format,
                        competitionType = params.competitionType,
                        registrationMethod = params.regMethod,
                        approvalMode = params.approvalMode,
                        visibility = params.visibility,
                        initialStatus = params.status,
                        maxParticipants = params.maxParticipants,
                        minTeamSize = params.minTeamSize,
                        maxTeamSize = params.maxTeamSize,
                        waitlistEnabled = params.waitlistEnabled,
                        startDateMillis = params.startDateMillis,
                        endDateMillis = params.endDateMillis,
                        registrationOpenMillis = params.regOpenMillis,
                        registrationDeadlineMillis = params.regDeadlineMillis,
                        matchIntervalMinutes = params.matchIntervalMinutes,
                        timezoneId = params.timezoneId,
                        contactInfo = params.contactInfo,
                        rulesText = params.rulesText,
                        prizeDetails = params.prizeDetails
                    ) { tId, privateCode ->
                        showCreateSheet = false
                        if (!privateCode.isNullOrBlank()) {
                            qrPassPreview = params.title to privateCode
                        } else {
                            viewModel.selectTournament(tId)
                            sectionIndex = ManagerSection.MY_TOURNAMENTS.ordinal
                        }
                    }
                } else {
                    viewModel.updateTournamentConfiguration(
                        tournament = existing,
                        title = params.title,
                        description = params.description,
                        coverKey = params.coverKey,
                        posterKey = params.posterKey,
                        format = params.format,
                        competitionType = params.competitionType,
                        registrationMethod = params.regMethod,
                        approvalMode = params.approvalMode,
                        visibility = params.visibility,
                        status = params.status,
                        maxParticipants = params.maxParticipants,
                        minTeamSize = params.minTeamSize,
                        maxTeamSize = params.maxTeamSize,
                        waitlistEnabled = params.waitlistEnabled,
                        startDateMillis = params.startDateMillis,
                        endDateMillis = params.endDateMillis,
                        registrationOpenMillis = params.regOpenMillis,
                        registrationDeadlineMillis = params.regDeadlineMillis,
                        matchIntervalMinutes = params.matchIntervalMinutes,
                        timezoneId = params.timezoneId,
                        contactInfo = params.contactInfo,
                        rulesText = params.rulesText,
                        prizeDetails = params.prizeDetails
                    )
                    editingTournament = null
                }
            }
        )
    }

    qrPassPreview?.let { (title, code) ->
        QrCodeDialog(
            title = "$title Private Pass",
            accessCode = code,
            onDismiss = { qrPassPreview = null }
        )
    }

    if (showCheckInScanner && selectedTournament != null) {
        val targetTournament = selectedTournament!!
        PlayerCheckInScannerDialog(
            tournamentTitle = targetTournament.title,
            checkedInCount = scopedRegs.count { it.checkedIn },
            totalEntrants = scopedRegs.count { it.status == RegistrationStatus.APPROVED.name },
            onSubmitPassPayload = { rawPass, onResult ->
                viewModel.checkInByScannedPass(targetTournament.id, rawPass, onResult)
            },
            onDismiss = { showCheckInScanner = false }
        )
    }
}

@Composable
private fun MyTournamentsWorkspace(
    tournaments: List<Tournament>,
    canMutate: Boolean,
    onSelectTournament: (Tournament) -> Unit,
    onEditTournament: (Tournament) -> Unit,
    onUpdateStatus: (String, TournamentStatus) -> Unit,
    onOpenTournament: (String) -> Unit,
    onCreateTournament: () -> Unit
) {
    var statusFilter by remember { mutableStateOf("ALL") }
    val dateFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }
    val filtered = tournaments.filter { statusFilter == "ALL" || it.status == statusFilter }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(selected = statusFilter == "ALL", onClick = { statusFilter = "ALL" }, label = { Text("ALL") })
                }
                items(TournamentStatus.entries) { st ->
                    FilterChip(
                        selected = statusFilter == st.name,
                        onClick = { statusFilter = st.name },
                        label = { Text(st.name) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                ArenaEmptyState(
                    title = "No tournaments found",
                    subtitle = "Create a draft, private, unlisted, or public competition.",
                    actionLabel = if (canMutate) "Create Tournament" else null,
                    onAction = if (canMutate) onCreateTournament else null
                )
            }
        } else {
            items(filtered, key = { it.id }) { t ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArenaBannerArt(
                            coverKey = t.coverKey,
                            modifier = Modifier.fillMaxWidth().height(110.dp).clickable { onSelectTournament(t) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(t.format, ElectricCyan)
                                    StatusPill(t.visibility, TrophyGold)
                                }
                                StatusPill(
                                    t.status,
                                    when (t.status) {
                                        TournamentStatus.ONGOING.name -> CyberCrimson
                                        TournamentStatus.COMPLETED.name -> LiveEmerald
                                        TournamentStatus.CANCELLED.name -> CyberCrimson
                                        else -> TrophyGold
                                    }
                                )
                            }
                            Text(
                                text = t.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                            )
                        }
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "${t.gameName} • ${t.competitionType} • ${t.participantCount}/${if (t.maxParticipants == 0L) "Unlimited" else t.maxParticipants} slots" +
                                    if (t.waitlistEnabled) " • Waitlist ON" else "",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Start: ${dateFmt.format(Date(t.startDateMillis))} (${t.timezoneId}) • Interval: ${t.matchIntervalMinutes}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onSelectTournament(t); onEditTournament(t) },
                                    enabled = canMutate,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit Config")
                                }
                                Button(
                                    onClick = { onOpenTournament(t.id) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open Page")
                                }
                            }
                            if (canMutate && t.status != TournamentStatus.COMPLETED.name && t.status != TournamentStatus.CANCELLED.name) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                                    if (t.status == TournamentStatus.DRAFT.name || t.status == TournamentStatus.PAUSED.name) {
                                        item {
                                            FilledTonalButton(onClick = { onUpdateStatus(t.id, TournamentStatus.UPCOMING) }) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Publish")
                                            }
                                        }
                                    }
                                    if (t.status == TournamentStatus.UPCOMING.name) {
                                        item {
                                            FilledTonalButton(onClick = { onUpdateStatus(t.id, TournamentStatus.ONGOING) }) {
                                                Text("Start Ongoing")
                                            }
                                        }
                                    }
                                    if (t.status == TournamentStatus.UPCOMING.name || t.status == TournamentStatus.ONGOING.name) {
                                        item {
                                            OutlinedButton(onClick = { onUpdateStatus(t.id, TournamentStatus.PAUSED) }) {
                                                Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Pause Reg")
                                            }
                                        }
                                    }
                                    item {
                                        OutlinedButton(onClick = { onUpdateStatus(t.id, TournamentStatus.COMPLETED) }) {
                                            Text("Complete")
                                        }
                                    }
                                    item {
                                        OutlinedButton(onClick = { onUpdateStatus(t.id, TournamentStatus.CANCELLED) }) {
                                            Text("Cancel")
                                        }
                                    }
                                }
                            } else {
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamsPlayersWorkspace(
    tournament: Tournament?,
    registrations: List<TournamentRegistration>,
    viewModel: TournamentManagerViewModel
) {
    if (tournament == null) {
        ArenaEmptyState("No tournament selected", "Select a tournament to organize teams, groups, seeds, rosters, and eligibility.")
        return
    }
    var typeFilter by remember { mutableStateOf("ALL") }
    var editingEntrant by remember { mutableStateOf<TournamentRegistration?>(null) }

    val active = registrations.filter {
        it.status in listOf(RegistrationStatus.APPROVED.name, RegistrationStatus.PENDING.name, RegistrationStatus.WAITLISTED.name)
    }.filter {
        when (typeFilter) {
            "TEAMS" -> !it.teamId.isNullOrBlank()
            "PLAYERS" -> it.teamId.isNullOrBlank()
            else -> true
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "TEAMS", "PLAYERS").forEach { f ->
                    FilterChip(selected = typeFilter == f, onClick = { typeFilter = f }, label = { Text(f) })
                }
            }
        }
        if (active.isEmpty()) {
            item {
                ArenaEmptyState("No participants to organize", "Approved or pending participants will appear here for group assignment and seeding.")
            }
        } else {
            items(active, key = { "org_tp_${it.id}" }) { reg ->
                val display = reg.teamName ?: reg.applicantName
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(display, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    (if (!reg.teamId.isNullOrBlank()) "Team Captain: ${reg.applicantName}" else "Solo Player") +
                                        (reg.assignedNumber?.let { " • Seed #$it" } ?: "") +
                                        (reg.groupName?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricCyan
                                )
                            }
                            StatusPill(
                                if (reg.eligibilityVerified) "ELIGIBLE" else reg.status,
                                if (reg.eligibilityVerified) LiveEmerald else TrophyGold
                            )
                        }
                        if (reg.rosterNames.isNotEmpty()) {
                            Text(
                                "Roster (${reg.rosterNames.size}): ${reg.rosterNames.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { editingEntrant = reg }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Group / Seed / Roster")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.updateRegistrationDetails(
                                        tournamentId = tournament.id,
                                        registration = reg,
                                        eligibilityVerified = !reg.eligibilityVerified
                                    )
                                }
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (reg.eligibilityVerified) "Verified" else "Verify")
                            }
                            IconButton(onClick = {
                                viewModel.updateRegistrationDetails(
                                    tournamentId = tournament.id,
                                    registration = reg,
                                    newStatus = RegistrationStatus.DISQUALIFIED
                                )
                            }) {
                                Icon(Icons.Default.Block, contentDescription = "Disqualify", tint = CyberCrimson)
                            }
                        }
                    }
                }
            }
        }
    }

    editingEntrant?.let { reg ->
        var groupName by remember(reg) { mutableStateOf(reg.groupName.orEmpty()) }
        var seedStr by remember(reg) { mutableStateOf(reg.assignedNumber.orEmpty()) }
        var rosterText by remember(reg) { mutableStateOf(reg.rosterNames.joinToString(", ")) }

        AlertDialog(
            onDismissRequest = { editingEntrant = null },
            title = { Text("Organize ${reg.teamName ?: reg.applicantName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Group A", "Group B", "Group C", "Group D").forEach { g ->
                            FilterChip(selected = groupName == g, onClick = { groupName = g }, label = { Text(g.removePrefix("Group ")) })
                        }
                    }
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text("Group Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = seedStr,
                        onValueChange = { seedStr = it },
                        label = { Text("Assigned Team / Seed Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = rosterText,
                        onValueChange = { rosterText = it },
                        label = { Text("Roster / Substitutions (comma separated)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val roster = rosterText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    viewModel.updateRegistrationDetails(
                        tournamentId = tournament.id,
                        registration = reg,
                        assignedNumber = seedStr.trim(),
                        groupName = groupName.trim(),
                        rosterNames = roster
                    )
                    editingEntrant = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingEntrant = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun RegistrationsWorkspace(
    tournament: Tournament?,
    registrations: List<TournamentRegistration>,
    viewModel: TournamentManagerViewModel,
    onOpenCheckInScanner: () -> Unit,
    onExportRegistrationsCsv: () -> Unit
) {
    if (tournament == null) {
        ArenaEmptyState("No tournament selected", "Select a tournament to review, approve, waitlist, or reject registrations.")
        return
    }
    var statusFilter by remember { mutableStateOf("ALL") }
    var requestInfoReg by remember { mutableStateOf<TournamentRegistration?>(null) }

    val filtered = registrations.filter { statusFilter == "ALL" || it.status == statusFilter }
    val checkedInCount = registrations.count { it.checkedIn }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenCheckInScanner,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("mgr_scan_checkin_button")
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan Check-In ($checkedInCount)", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onExportRegistrationsCsv,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("mgr_export_regs_csv_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export CSV", maxLines = 1)
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(selected = statusFilter == "ALL", onClick = { statusFilter = "ALL" }, label = { Text("ALL (${registrations.size})") })
                }
                items(RegistrationStatus.entries) { st ->
                    FilterChip(
                        selected = statusFilter == st.name,
                        onClick = { statusFilter = st.name },
                        label = { Text(st.name) }
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            item { ArenaEmptyState("No registrations match filter", "Incoming player and team entries appear here in real time.") }
        } else {
            items(filtered, key = { "reg_${it.id}" }) { reg ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(reg.teamName ?: reg.applicantName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    (if (!reg.teamId.isNullOrBlank()) "Team • Captain: ${reg.applicantName}" else "Individual Player") +
                                        (reg.assignedNumber?.let { " • Seed #$it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (reg.checkedIn) {
                                    StatusPill("CHECKED IN", LiveEmerald)
                                }
                                StatusPill(
                                    reg.status,
                                    when (reg.status) {
                                        RegistrationStatus.APPROVED.name -> LiveEmerald
                                        RegistrationStatus.REJECTED.name, RegistrationStatus.DISQUALIFIED.name -> CyberCrimson
                                        else -> TrophyGold
                                    }
                                )
                            }
                        }
                        if (!reg.note.isNullOrBlank()) {
                            Text("Applicant Note: ${reg.note}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (!reg.infoRequestNote.isNullOrBlank()) {
                            Text("Info Requested: ${reg.infoRequestNote}", style = MaterialTheme.typography.bodySmall, color = TrophyGold)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilledTonalButton(
                                    onClick = { viewModel.toggleRegistrationCheckIn(tournament.id, reg) },
                                    modifier = Modifier.testTag("mgr_toggle_checkin_${reg.id}")
                                ) {
                                    Icon(Icons.Default.HowToReg, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (reg.checkedIn) "Undo Check-In" else "Check In")
                                }
                            }
                            if (reg.status != RegistrationStatus.APPROVED.name) {
                                item {
                                    FilledTonalButton(onClick = {
                                        viewModel.updateRegistrationDetails(tournament.id, reg, newStatus = RegistrationStatus.APPROVED)
                                    }) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Approve")
                                    }
                                }
                            }
                            if (reg.status != RegistrationStatus.WAITLISTED.name) {
                                item {
                                    OutlinedButton(onClick = {
                                        viewModel.updateRegistrationDetails(tournament.id, reg, newStatus = RegistrationStatus.WAITLISTED)
                                    }) { Text("Waitlist") }
                                }
                            }
                            if (reg.status != RegistrationStatus.REJECTED.name) {
                                item {
                                    OutlinedButton(onClick = {
                                        viewModel.updateRegistrationDetails(tournament.id, reg, newStatus = RegistrationStatus.REJECTED)
                                    }) {
                                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Reject")
                                    }
                                }
                            }
                            item {
                                OutlinedButton(onClick = { requestInfoReg = reg }) {
                                    Icon(Icons.Default.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Request Info")
                                }
                            }
                            if (reg.status != RegistrationStatus.DISQUALIFIED.name) {
                                item {
                                    OutlinedButton(onClick = {
                                        viewModel.updateRegistrationDetails(tournament.id, reg, newStatus = RegistrationStatus.DISQUALIFIED)
                                    }) { Text("Disqualify") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    requestInfoReg?.let { reg ->
        var prompt by remember(reg) { mutableStateOf(reg.infoRequestNote.orEmpty()) }
        AlertDialog(
            onDismissRequest = { requestInfoReg = null },
            title = { Text("Request Additional Info") },
            text = {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Message to ${reg.teamName ?: reg.applicantName}") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateRegistrationDetails(tournament.id, reg, infoRequestNote = prompt.trim())
                    requestInfoReg = null
                }) { Text("Send Request") }
            },
            dismissButton = { TextButton(onClick = { requestInfoReg = null }) { Text("Cancel") } }
        )
    }
}

private data class ExtendedTournamentFormParams(
    val title: String,
    val game: Game?,
    val description: String,
    val coverKey: String,
    val posterKey: String,
    val format: TournamentFormat,
    val competitionType: CompetitionType,
    val regMethod: RegistrationMethod,
    val approvalMode: ApprovalMode,
    val visibility: TournamentVisibility,
    val status: TournamentStatus,
    val maxParticipants: Long,
    val minTeamSize: Long,
    val maxTeamSize: Long,
    val waitlistEnabled: Boolean,
    val startDateMillis: Long,
    val endDateMillis: Long,
    val regOpenMillis: Long,
    val regDeadlineMillis: Long,
    val matchIntervalMinutes: Long,
    val timezoneId: String,
    val contactInfo: String,
    val rulesText: String,
    val prizeDetails: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExtendedTournamentFormSheet(
    editing: Tournament?,
    games: List<Game>,
    organizerDefaults: com.example.data.model.OrganizerProfile?,
    defaultContact: String,
    onRegisterGameClick: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (ExtendedTournamentFormParams) -> Unit
) {
    val isEdit = editing != null
    var title by remember(editing) { mutableStateOf(editing?.title.orEmpty()) }
    var selectedGame by remember(editing, games) {
        mutableStateOf(
            games.firstOrNull { it.id == editing?.gameId } ?: games.firstOrNull()
        )
    }
    var description by remember(editing) { mutableStateOf(editing?.description.orEmpty()) }
    var coverKey by remember(editing) { mutableStateOf(editing?.coverKey ?: "banner_esports_1") }
    var posterKey by remember(editing) { mutableStateOf(editing?.posterKey ?: "banner_esports_2") }
    var format by remember(editing) {
        mutableStateOf(
            safeEnumValueOf(
                editing?.format ?: organizerDefaults?.defaultFormat,
                TournamentFormat.KNOCKOUT
            )
        )
    }
    var compType by remember(editing) {
        mutableStateOf(
            safeEnumValueOf(
                editing?.competitionType ?: organizerDefaults?.defaultCompetitionType,
                CompetitionType.INDIVIDUAL
            )
        )
    }
    var regMethod by remember(editing) {
        mutableStateOf(
            safeEnumValueOf(
                editing?.registrationMethod ?: organizerDefaults?.defaultRegMethod,
                RegistrationMethod.INDIVIDUAL
            )
        )
    }
    var approvalMode by remember(editing) {
        mutableStateOf(
            safeEnumValueOf(
                editing?.approvalMode ?: organizerDefaults?.defaultApprovalMode,
                ApprovalMode.AUTOMATIC
            )
        )
    }
    var visibility by remember(editing) {
        mutableStateOf(
            safeEnumValueOf(
                editing?.visibility ?: organizerDefaults?.defaultVisibility,
                TournamentVisibility.PUBLIC
            )
        )
    }
    var status by remember(editing) {
        mutableStateOf(safeEnumValueOf(editing?.status, TournamentStatus.UPCOMING))
    }
    var maxParticipants by remember(editing) {
        mutableLongStateOf(editing?.maxParticipants ?: organizerDefaults?.defaultMaxParticipants ?: 16L)
    }
    var minTeamSize by remember(editing) { mutableLongStateOf(editing?.minTeamSize ?: 2L) }
    var maxTeamSize by remember(editing) { mutableLongStateOf(editing?.maxTeamSize ?: 5L) }
    var waitlistEnabled by remember(editing) { mutableStateOf(editing?.waitlistEnabled ?: true) }
    var startDaysOffset by remember { mutableLongStateOf(3L) }
    var durationDays by remember { mutableLongStateOf(2L) }
    var matchIntervalMin by remember(editing) {
        mutableLongStateOf(editing?.matchIntervalMinutes ?: organizerDefaults?.defaultMatchIntervalMinutes ?: 60L)
    }
    var timezoneId by remember(editing) { mutableStateOf(editing?.timezoneId ?: "UTC") }
    var contactInfo by remember(editing) { mutableStateOf(editing?.contactInfo?.ifBlank { defaultContact } ?: defaultContact) }
    var prizeDetails by remember(editing) { mutableStateOf(editing?.prizeDetails ?: "Champion Trophy + MVP Spotlight") }
    var rulesText by remember(editing) {
        mutableStateOf(editing?.rulesText ?: "Standard competitive fair-play rules apply. Check-in 15 mins before match start.")
    }
    var mediaTarget by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (isEdit) "Edit Tournament Configuration" else "Create Competition",
                style = MaterialTheme.typography.headlineMedium
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Tournament Title *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("mgr_form_title_input")
            )
            if (!isEdit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Game", style = MaterialTheme.typography.titleMedium)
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
            }
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(onClick = { mediaTarget = "COVER" }, modifier = Modifier.weight(1f)) {
                    Text("Cover Banner")
                }
                FilledTonalButton(onClick = { mediaTarget = "POSTER" }, modifier = Modifier.weight(1f)) {
                    Text("Poster Art")
                }
            }

            Text("Format & Competition Type", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TournamentFormat.entries) { f ->
                    FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f.name) })
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CompetitionType.entries) { c ->
                    FilterChip(
                        selected = compType == c,
                        onClick = {
                            compType = c
                            if (c == CompetitionType.INDIVIDUAL) regMethod = RegistrationMethod.INDIVIDUAL
                            else if (c == CompetitionType.TEAM) regMethod = RegistrationMethod.TEAM
                        },
                        label = { Text(c.name) }
                    )
                }
            }
            if (compType == CompetitionType.BOTH) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RegistrationMethod.entries.forEach { rm ->
                        FilterChip(selected = regMethod == rm, onClick = { regMethod = rm }, label = { Text("Default: ${rm.name}") })
                    }
                }
            }

            Text("Visibility, Approval & Status", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TournamentVisibility.entries) { v ->
                    FilterChip(selected = visibility == v, onClick = { visibility = v }, label = { Text(v.name) })
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ApprovalMode.entries) { a ->
                    FilterChip(selected = approvalMode == a, onClick = { approvalMode = a }, label = { Text("${a.name} Reg") })
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val allowedStatuses = if (isEdit) {
                    TournamentStatus.entries
                } else {
                    listOf(TournamentStatus.DRAFT, TournamentStatus.PENDING_APPROVAL, TournamentStatus.UPCOMING)
                }
                items(allowedStatuses) { st ->
                    FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.name) })
                }
            }

            Text("Capacity & Team Bounds", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(8L, 16L, 32L, 64L, 128L, 0L).forEach { cap ->
                    item {
                        FilterChip(
                            selected = maxParticipants == cap,
                            onClick = { maxParticipants = cap },
                            label = { Text(if (cap == 0L) "Unlimited" else "$cap Slots") }
                        )
                    }
                }
            }
            if (compType != CompetitionType.INDIVIDUAL) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minTeamSize.toString(),
                        onValueChange = { minTeamSize = (it.toLongOrNull() ?: 1L).coerceIn(1L, 25L) },
                        label = { Text("Min Team Size") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxTeamSize.toString(),
                        onValueChange = { maxTeamSize = (it.toLongOrNull() ?: 5L).coerceIn(1L, 25L) },
                        label = { Text("Max Team Size") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Enable Waiting List when full")
                Switch(checked = waitlistEnabled, onCheckedChange = { waitlistEnabled = it })
            }

            Text("Schedule, Match Intervals & Timezone", style = MaterialTheme.typography.labelLarge)
            if (!isEdit) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1L to "Starts +1d", 3L to "Starts +3d", 7L to "Starts +7d").forEach { (d, lbl) ->
                        FilterChip(selected = startDaysOffset == d, onClick = { startDaysOffset = d }, label = { Text(lbl) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1L to "1d Cup", 3L to "3d Cup", 7L to "7d Cup").forEach { (d, lbl) ->
                        FilterChip(selected = durationDays == d, onClick = { durationDays = d }, label = { Text(lbl) })
                    }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(15L, 30L, 60L, 90L, 120L).forEach { mins ->
                    item {
                        FilterChip(
                            selected = matchIntervalMin == mins,
                            onClick = { matchIntervalMin = mins },
                            label = { Text("${mins}m Interval") }
                        )
                    }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("UTC", "Africa/Kampala", "Europe/London", "America/New_York", "Asia/Tokyo").forEach { tz ->
                    item {
                        FilterChip(selected = timezoneId == tz, onClick = { timezoneId = tz }, label = { Text(tz) })
                    }
                }
            }

            OutlinedTextField(
                value = contactInfo,
                onValueChange = { contactInfo = it },
                label = { Text("Organizer Contact Info") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = prizeDetails,
                onValueChange = { prizeDetails = it },
                label = { Text("Prize / Award Details") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rulesText,
                onValueChange = { rulesText = it },
                label = { Text("Competition Rules") },
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    val startMs = editing?.startDateMillis ?: (now + startDaysOffset * 86_400_000L)
                    val endMs = editing?.endDateMillis?.takeIf { it > 0L } ?: (startMs + durationDays * 86_400_000L)
                    val regOpenMs = editing?.registrationOpenMillis?.takeIf { it > 0L } ?: now
                    val regDeadlineMs = editing?.registrationDeadlineMillis?.takeIf { it > 0L }
                        ?: (startMs - 3_600_000L).coerceAtLeast(now + 1_800_000L)
                    onSubmit(
                        ExtendedTournamentFormParams(
                            title = title,
                            game = selectedGame,
                            description = description,
                            coverKey = coverKey,
                            posterKey = posterKey,
                            format = format,
                            competitionType = compType,
                            regMethod = regMethod,
                            approvalMode = approvalMode,
                            visibility = visibility,
                            status = status,
                            maxParticipants = maxParticipants,
                            minTeamSize = minTeamSize.coerceAtMost(maxTeamSize),
                            maxTeamSize = maxTeamSize.coerceAtLeast(minTeamSize),
                            waitlistEnabled = waitlistEnabled,
                            startDateMillis = startMs,
                            endDateMillis = endMs,
                            regOpenMillis = regOpenMs,
                            regDeadlineMillis = regDeadlineMs,
                            matchIntervalMinutes = matchIntervalMin,
                            timezoneId = timezoneId,
                            contactInfo = contactInfo,
                            rulesText = rulesText,
                            prizeDetails = prizeDetails
                        )
                    )
                },
                enabled = title.trim().length >= 3 && (isEdit || selectedGame != null),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF001F26)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("mgr_form_submit_button")
            ) {
                Text(if (isEdit) "Save Configuration" else "Create Competition", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (mediaTarget != null) {
        MediaSelectorSheet(
            title = if (mediaTarget == "POSTER") "Select Tournament Poster" else "Select Cover Banner",
            category = GalleryCategory.BANNER,
            selectedKey = if (mediaTarget == "POSTER") posterKey else coverKey,
            onSelectAssetKey = { key ->
                if (mediaTarget == "POSTER") posterKey = key else coverKey = key
            },
            onSelectCustomUri = { uri ->
                if (mediaTarget == "POSTER") posterKey = uri.toString() else coverKey = uri.toString()
            },
            onDismiss = { mediaTarget = null }
        )
    }
}
