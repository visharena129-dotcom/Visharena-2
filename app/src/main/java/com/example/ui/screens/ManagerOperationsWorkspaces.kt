package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ApprovalMode
import com.example.data.model.Broadcast
import com.example.data.model.BroadcastStatus
import com.example.data.model.CompetitionType
import com.example.data.model.DisputeStatus
import com.example.data.model.MatchDispute
import com.example.data.model.MatchStatus
import com.example.data.model.OrganizerActivationMode
import com.example.data.model.OrganizerProfile
import com.example.data.model.OrganizerStatus
import com.example.data.model.PlatformSettings
import com.example.data.model.RegistrationMethod
import com.example.data.model.RegistrationStatus
import com.example.data.model.Tournament
import com.example.data.model.TournamentAnnouncement
import com.example.data.model.TournamentChatMessage
import com.example.data.model.TournamentFormat
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentRegistration
import com.example.data.model.TournamentStanding
import com.example.data.model.TournamentStatus
import com.example.data.model.TournamentVisibility
import com.example.data.model.UserProfile
import com.example.data.model.safeEnumValueOf
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.ArenaEmptyState
import com.example.ui.components.MediaSelectorSheet
import com.example.ui.components.QrCodeDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.normalizeMediaUrl
import com.example.ui.components.TournamentBracketView
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.ManagerDashboardStats
import com.example.ui.viewmodel.TournamentManagerViewModel
import com.example.util.CsvExportUtils
import com.example.util.GalleryCategory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FixturesMatchesWorkspace(
    tournament: Tournament?,
    registrations: List<TournamentRegistration>,
    matches: List<TournamentMatch>,
    viewModel: TournamentManagerViewModel
) {
    if (tournament == null) {
        ArenaEmptyState("No tournament selected", "Create or select a tournament first to manage fixtures & matches.")
        return
    }
    val dateFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }
    val approved = registrations.filter { it.status == RegistrationStatus.APPROVED.name }
    val isLocked = tournament.status == TournamentStatus.COMPLETED.name || tournament.status == TournamentStatus.CANCELLED.name

    var showCreateManual by remember { mutableStateOf(false) }
    var editingMatch by remember { mutableStateOf<TournamentMatch?>(null) }
    var scoringMatch by remember { mutableStateOf<TournamentMatch?>(null) }
    var statusFilter by remember { mutableStateOf("ALL") }
    var showBracketMode by remember { mutableStateOf(false) }

    val filtered = matches.filter { statusFilter == "ALL" || it.status == statusFilter }

    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Fixtures & Match Control", style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !showBracketMode,
                            onClick = { showBracketMode = false },
                            label = { Text("List") },
                            modifier = Modifier.testTag("mgr_fixtures_list_chip")
                        )
                        FilterChip(
                            selected = showBracketMode,
                            onClick = { showBracketMode = true },
                            label = { Text("Bracket") },
                            modifier = Modifier.testTag("mgr_fixtures_bracket_chip")
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.generateBracketOrSchedule(tournament, approved) },
                        enabled = !isLocked && approved.size >= 2,
                        modifier = Modifier.weight(1f).testTag("mgr_generate_fixtures_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Auto Generate")
                    }
                    FilledTonalButton(
                        onClick = { showCreateManual = true },
                        enabled = !isLocked,
                        modifier = Modifier.weight(1f).testTag("mgr_add_manual_match_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Manual Match")
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = statusFilter == "ALL", onClick = { statusFilter = "ALL" }, label = { Text("ALL") })
                    }
                    items(MatchStatus.entries) { st ->
                        FilterChip(
                            selected = statusFilter == st.name,
                            onClick = { statusFilter = st.name },
                            label = { Text(st.name) }
                        )
                    }
                }
            }
        }

        if (showBracketMode) {
            TournamentBracketView(
                tournament = tournament,
                matches = filtered,
                onMatchClick = { match ->
                    if (!isLocked && match.status != MatchStatus.COMPLETED.name && match.status != MatchStatus.CANCELLED.name) {
                        scoringMatch = match
                    }
                },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        ArenaEmptyState(
                            title = "No matches in view",
                            subtitle = "Auto-generate brackets from approved entrants (${approved.size} ready) or add a manual fixture."
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { m ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${m.groupName} • Round ${m.roundNumber}" + if (m.matchNumber > 0) " • #${m.matchNumber}" else "",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ElectricCyan
                                    )
                                    StatusPill(
                                        m.status,
                                        when (m.status) {
                                            MatchStatus.LIVE.name -> CyberCrimson
                                            MatchStatus.COMPLETED.name -> LiveEmerald
                                            MatchStatus.UNDER_DISPUTE.name, MatchStatus.POSTPONED.name -> TrophyGold
                                            else -> ElectricCyan
                                        }
                                    )
                                }
                                Text("${m.participantAName}  ${m.scoreA} : ${m.scoreB}  ${m.participantBName}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Scheduled: ${if (m.scheduledTimeMillis > 0) dateFmt.format(Date(m.scheduledTimeMillis)) else "TBD"}" +
                                        if (m.progressionFrozen) " • PROGRESSION FROZEN" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (m.progressionFrozen) CyberCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (m.status != MatchStatus.COMPLETED.name && m.status != MatchStatus.CANCELLED.name) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { editingMatch = m }, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Schedule/Status")
                                        }
                                        Button(onClick = { scoringMatch = m }, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Score / Verify")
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

    if (showCreateManual) {
        ManualMatchDialog(
            registrations = registrations,
            nextMatchNumber = (matches.size + 1).toLong(),
            defaultStartMs = maxOf(tournament.startDateMillis, System.currentTimeMillis() + 3_600_000L),
            onSave = { round, group, pAId, pAName, pBId, pBName, schedMs, num ->
                viewModel.createManualMatch(tournament, round, group, pAId, pAName, pBId, pBName, schedMs, num)
                showCreateManual = false
            },
            onDismiss = { showCreateManual = false }
        )
    }

    editingMatch?.let { m ->
        MatchScheduleDialog(
            match = m,
            onSave = { schedMs, st, ann, round, group, aId, aName, bId, bName ->
                viewModel.updateMatchScheduleAndDetails(tournament.id, m.id, schedMs, st, ann, round, group, aId, aName, bId, bName)
                editingMatch = null
            },
            onDismiss = { editingMatch = null }
        )
    }

    scoringMatch?.let { m ->
        VerifyMatchScoreDialog(
            match = m,
            onSave = { sA, sB, st, ann ->
                viewModel.updateMatchResult(tournament, m, sA, sB, st, ann)
                scoringMatch = null
            },
            onDismiss = { scoringMatch = null }
        )
    }
}

@Composable
fun PrivateRoomsWorkspace(
    tournament: Tournament?,
    registrations: List<TournamentRegistration>,
    matches: List<TournamentMatch>,
    viewModel: TournamentManagerViewModel
) {
    if (tournament == null) {
        ArenaEmptyState("No tournament selected", "Select a tournament to create and control private match rooms.")
        return
    }
    var configuringMatch by remember { mutableStateOf<TournamentMatch?>(null) }
    var qrPreviewRoom by remember { mutableStateOf<Pair<String, String>?>(null) }
    val dateFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (matches.isEmpty()) {
            item {
                ArenaEmptyState(
                    title = "No matches available for rooms",
                    subtitle = "Create fixtures first in Fixtures & Matches before issuing private room passes."
                )
            }
        } else {
            items(matches, key = { it.id }) { m ->
                val isExpired = m.roomExpiresAtMillis > 0L && System.currentTimeMillis() > m.roomExpiresAtMillis
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${m.participantAName} vs ${m.participantBName}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusPill(m.roomAccessType, if (m.roomCode.isNotBlank() && !isExpired) ElectricCyan else TrophyGold)
                        }
                        if (m.roomCode.isNotBlank()) {
                            Text(
                                "Room Code: ${m.roomCode}" + if (m.roomExpiresAtMillis > 0L) " • Expires ${dateFmt.format(Date(m.roomExpiresAtMillis))}" else " • No Expiry",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isExpired) CyberCrimson else LiveEmerald
                            )
                            Text("Authorized UIDs: ${m.roomAuthorizedUids.size}", style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("No active private room pass configured.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { configuringMatch = m }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (m.roomCode.isNotBlank()) "Edit / Rotate" else "Create Room")
                            }
                            if (m.roomCode.isNotBlank()) {
                                FilledTonalButton(onClick = {
                                    qrPreviewRoom = "${m.participantAName} vs ${m.participantBName}" to m.roomCode
                                }) {
                                    Icon(Icons.Default.QrCode2, contentDescription = "Show room QR", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("QR")
                                }
                                OutlinedButton(onClick = { viewModel.revokeMatchRoom(tournament.id, m) }) {
                                    Text("Revoke")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    configuringMatch?.let { m ->
        ConfigureRoomDialog(
            match = m,
            registrations = registrations,
            onSave = { accessType, customCode, expMs, authUids ->
                viewModel.configureMatchRoom(tournament, m, accessType, customCode, expMs, authUids) { code ->
                    if (code.isNotBlank()) {
                        qrPreviewRoom = "${m.participantAName} vs ${m.participantBName}" to code
                    }
                }
                configuringMatch = null
            },
            onDismiss = { configuringMatch = null }
        )
    }

    qrPreviewRoom?.let { (title, code) ->
        QrCodeDialog(
            title = title,
            accessCode = code,
            onDismiss = { qrPreviewRoom = null }
        )
    }
}

@Composable
fun LiveCenterWorkspace(
    tournament: Tournament?,
    matches: List<TournamentMatch>,
    myBroadcasts: List<Broadcast>,
    publicBroadcasts: List<Broadcast>,
    viewModel: TournamentManagerViewModel,
    onWatchBroadcast: (String) -> Unit,
    onGoLiveForMatch: (tournamentId: String, matchId: String) -> Unit
) {
    val activeLive = (myBroadcasts + publicBroadcasts)
        .distinctBy { it.id }
        .filter { it.status == BroadcastStatus.LIVE.name }
    var linkingMatch by remember { mutableStateOf<TournamentMatch?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Live Match & Broadcast Center", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Manage official match streams, link broadcasts to fixtures, or watch other public streams simultaneously while keeping dashboard state.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (tournament != null) {
                        Button(
                            onClick = { onGoLiveForMatch(tournament.id, "") },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCrimson, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().testTag("live_center_start_stream")
                        ) {
                            Icon(Icons.Default.Sensors, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Start Tournament Broadcast", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (tournament != null && matches.isNotEmpty()) {
            item { Text("Tournament Match Streams", style = MaterialTheme.typography.titleMedium) }
            items(matches, key = { "live_m_${it.id}" }) { m ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${m.participantAName} vs ${m.participantBName}", style = MaterialTheme.typography.titleMedium)
                        Text("${m.groupName} • ${m.status}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (m.linkedBroadcastId.isNotBlank()) {
                                Button(
                                    onClick = { onWatchBroadcast(m.linkedBroadcastId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberCrimson, contentColor = Color.White),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Watch Live")
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = { onGoLiveForMatch(tournament.id, m.id) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Sensors, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Go Live")
                                }
                            }
                            OutlinedButton(onClick = { linkingMatch = m }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Link Stream")
                            }
                        }
                    }
                }
            }
        }

        item { Text("Active Arena Broadcasts (${activeLive.size})", style = MaterialTheme.typography.titleMedium) }
        if (activeLive.isEmpty()) {
            item { ArenaEmptyState("No live streams right now", "Start a broadcast above or wait for competitors to go live.") }
        } else {
            items(activeLive, key = { "live_b_${it.id}" }) { b ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.title, style = MaterialTheme.typography.titleMedium)
                            Text("@${b.hostUsername} • ${b.gameName} • ${b.viewerCount} viewers", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { onWatchBroadcast(b.id) }) {
                                Text("Watch")
                            }
                            if (b.hostUid == viewModel.currentUserId) {
                                IconButton(onClick = { viewModel.endLiveBroadcast(b.id) }) {
                                    Icon(Icons.Default.StopCircle, contentDescription = "End broadcast", tint = CyberCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    linkingMatch?.let { m ->
        AlertDialog(
            onDismissRequest = { linkingMatch = null },
            title = { Text("Link Live Stream to Match") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (activeLive.isEmpty()) {
                        Text("No active live broadcasts available to link.")
                    } else {
                        activeLive.forEach { b ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    viewModel.linkBroadcastToMatch(tournament!!.id, m.id, b.id)
                                    linkingMatch = null
                                }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(b.title, style = MaterialTheme.typography.titleSmall)
                                    Text("@${b.hostUsername} • ${b.gameName}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { linkingMatch = null }) { Text("Close") } }
        )
    }
}

@Composable
fun ChatModerationWorkspace(
    tournament: Tournament?,
    matches: List<TournamentMatch>,
    chatMessages: List<TournamentChatMessage>,
    viewModel: TournamentManagerViewModel
) {
    if (tournament == null) {
        ArenaEmptyState("No tournament selected", "Select a tournament to moderate tournament and match chat.")
        return
    }
    var selectedMatchFilter by remember { mutableStateOf("GENERAL") }
    var messageInput by remember { mutableStateOf("") }

    val filtered = chatMessages.filter { selectedMatchFilter == "ALL" || it.matchId == selectedMatchFilter }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Chat Moderation Settings", style = MaterialTheme.typography.titleLarge)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable Tournament Chat")
                        Switch(
                            checked = tournament.chatEnabled,
                            onCheckedChange = {
                                viewModel.updateTournamentModeration(tournament.id, it, tournament.chatCompetitorsOnly, tournament.mutedUids)
                            }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Approved Competitors Only")
                        Switch(
                            checked = tournament.chatCompetitorsOnly,
                            onCheckedChange = {
                                viewModel.updateTournamentModeration(tournament.id, tournament.chatEnabled, it, tournament.mutedUids)
                            }
                        )
                    }
                    Text("Muted Users: ${tournament.mutedUids.size}", style = MaterialTheme.typography.labelMedium, color = TrophyGold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(selected = selectedMatchFilter == "ALL", onClick = { selectedMatchFilter = "ALL" }, label = { Text("All Rooms") }) }
                        item { FilterChip(selected = selectedMatchFilter == "GENERAL", onClick = { selectedMatchFilter = "GENERAL" }, label = { Text("General") }) }
                        items(matches, key = { "chat_f_${it.id}" }) { m ->
                            FilterChip(
                                selected = selectedMatchFilter == m.id,
                                onClick = { selectedMatchFilter = m.id },
                                label = { Text("${m.participantAName.take(8)} v ${m.participantBName.take(8)}") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = messageInput,
                            onValueChange = { messageInput = it },
                            placeholder = { Text("Post manager message...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val targetRoom = if (selectedMatchFilter == "ALL") "GENERAL" else selectedMatchFilter
                                viewModel.sendTournamentChatMessage(tournament, targetRoom, messageInput)
                                messageInput = ""
                            },
                            enabled = messageInput.isNotBlank()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = ElectricCyan)
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item { ArenaEmptyState("No chat messages", "Tournament and match room messages appear here for moderation.") }
        } else {
            items(filtered, key = { it.id }) { msg ->
                val isMuted = msg.senderUid in tournament.mutedUids
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("@${msg.senderUsername}", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                                if (msg.pinned) StatusPill("PINNED", TrophyGold)
                                if (msg.hidden) StatusPill("HIDDEN", CyberCrimson)
                                if (msg.reportedByUids.isNotEmpty()) StatusPill("REPORTED (${msg.reportedByUids.size})", CyberCrimson)
                            }
                            Text(if (msg.matchId == "GENERAL") "General" else "Match", style = MaterialTheme.typography.labelSmall)
                        }
                        Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { viewModel.moderateTournamentChatMessage(tournament.id, msg.id, pinned = !msg.pinned) }) {
                                Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (msg.pinned) "Unpin" else "Pin")
                            }
                            OutlinedButton(onClick = { viewModel.moderateTournamentChatMessage(tournament.id, msg.id, hidden = !msg.hidden) }) {
                                Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (msg.hidden) "Restore" else "Hide")
                            }
                            if (msg.senderUid != tournament.hostUid) {
                                OutlinedButton(onClick = { viewModel.muteUserInTournamentChat(tournament, msg.senderUid, !isMuted) }) {
                                    Icon(Icons.Default.VolumeOff, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isMuted) "Unmute" else "Mute")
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
fun AnnouncementsWorkspace(
    tournament: Tournament?,
    registrations: List<TournamentRegistration>,
    matches: List<TournamentMatch>,
    announcements: List<TournamentAnnouncement>,
    viewModel: TournamentManagerViewModel
) {
    if (tournament == null) {
        ArenaEmptyState("No tournament selected", "Select a tournament to send targeted announcements.")
        return
    }
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("ALL") }
    var selectedMatchId by remember { mutableStateOf(matches.firstOrNull()?.id.orEmpty()) }

    val approved = registrations.filter { it.status == RegistrationStatus.APPROVED.name }
    val targetUids = remember(scope, selectedMatchId, approved, matches) {
        when (scope) {
            "TEAMS" -> approved.filter { !it.teamId.isNullOrBlank() }.map { it.applicantUid }
            "PLAYERS" -> approved.filter { it.teamId.isNullOrBlank() }.map { it.applicantUid }
            "CAPTAINS" -> approved.filter { !it.teamId.isNullOrBlank() }.map { it.applicantUid }
            "MATCH" -> {
                val m = matches.firstOrNull { it.id == selectedMatchId }
                if (m == null) emptyList()
                else approved.filter { it.applicantUid == m.participantAId || it.teamId == m.participantAId || it.applicantUid == m.participantBId || it.teamId == m.participantBId }
                    .map { it.applicantUid }
            }
            else -> approved.map { it.applicantUid }
        }.distinct()
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Send Tournament Announcement", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Announcement Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("mgr_announcement_title")
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message to competitors") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("mgr_announcement_body")
                    )
                    Text("Target Audience (${targetUids.size} recipients)", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL", "TEAMS", "PLAYERS", "CAPTAINS", "MATCH").forEach { sc ->
                            item {
                                FilterChip(selected = scope == sc, onClick = { scope = sc }, label = { Text(sc) })
                            }
                        }
                    }
                    if (scope == "MATCH" && matches.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(matches, key = { "ann_m_${it.id}" }) { m ->
                                FilterChip(
                                    selected = selectedMatchId == m.id,
                                    onClick = { selectedMatchId = m.id },
                                    label = { Text("${m.participantAName.take(8)} v ${m.participantBName.take(8)}") }
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.sendTournamentAnnouncement(tournament, title, message, scope, targetUids)
                            title = ""
                            message = ""
                        },
                        enabled = title.isNotBlank() && message.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("mgr_send_announcement_button")
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Broadcast Announcement", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item { Text("Announcement History (${announcements.size})", style = MaterialTheme.typography.titleMedium) }
        if (announcements.isEmpty()) {
            item { ArenaEmptyState("No announcements sent yet", "Your published updates will appear here.") }
        } else {
            items(announcements, key = { it.id }) { a ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(a.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusPill(a.recipientScope, ElectricCyan)
                        }
                        Text(a.message, style = MaterialTheme.typography.bodyMedium)
                        Text("By ${a.senderName} • ${a.recipientCount} notified", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun DisputesWorkspace(
    tournament: Tournament?,
    disputes: List<MatchDispute>,
    matches: List<TournamentMatch>,
    viewModel: TournamentManagerViewModel
) {
    var statusFilter by remember { mutableStateOf("OPEN") }
    var reviewingDispute by remember { mutableStateOf<MatchDispute?>(null) }

    val filtered = disputes.filter { d ->
        when (statusFilter) {
            "OPEN" -> d.status !in listOf(DisputeStatus.RESOLVED.name, DisputeStatus.REJECTED.name)
            "RESOLVED" -> d.status in listOf(DisputeStatus.RESOLVED.name, DisputeStatus.REJECTED.name)
            else -> true
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("OPEN", "RESOLVED", "ALL").forEach { f ->
                    FilterChip(selected = statusFilter == f, onClick = { statusFilter = f }, label = { Text(f) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item { ArenaEmptyState("No disputes in queue", "Match complaints and evidence submissions will appear here for review.") }
        } else {
            items(filtered, key = { it.id }) { d ->
                val match = matches.firstOrNull { it.id == d.matchId }
                val tId = d.tournamentId.ifBlank { tournament?.id.orEmpty() }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(d.matchTitle, style = MaterialTheme.typography.titleMedium)
                                Text("Filed by ${d.reporterName} • ${d.reason}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                            }
                            StatusPill(
                                d.status,
                                when (d.status) {
                                    DisputeStatus.RESOLVED.name -> LiveEmerald
                                    DisputeStatus.ESCALATED.name, DisputeStatus.REJECTED.name -> CyberCrimson
                                    else -> TrophyGold
                                }
                            )
                        }
                        Text(d.details, style = MaterialTheme.typography.bodyMedium)
                        if (!d.evidenceUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = normalizeMediaUrl(d.evidenceUrl),
                                contentDescription = "Dispute evidence screenshot",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                        }
                        if (d.resolutionNotes.isNotBlank()) {
                            Text("Decision: ${d.resolutionNotes}", style = MaterialTheme.typography.bodySmall, color = LiveEmerald)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { reviewingDispute = d }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Review / Resolve")
                            }
                            if (match != null) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.setMatchProgressionFreeze(
                                            tournamentId = tId,
                                            matchId = match.id,
                                            frozen = !match.progressionFrozen,
                                            newStatus = if (!match.progressionFrozen) MatchStatus.UNDER_DISPUTE else MatchStatus.AWAITING_RESULTS
                                        )
                                    }
                                ) {
                                    Text(if (match.progressionFrozen) "Unfreeze" else "Freeze Match")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reviewingDispute?.let { d ->
        var notes by remember { mutableStateOf(d.resolutionNotes) }
        var targetStatus by remember { mutableStateOf(DisputeStatus.RESOLVED) }
        AlertDialog(
            onDismissRequest = { reviewingDispute = null },
            title = { Text("Resolve Dispute") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${d.matchTitle} (${d.reason})", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            DisputeStatus.UNDER_REVIEW,
                            DisputeStatus.AWAITING_EVIDENCE,
                            DisputeStatus.RESOLVED,
                            DisputeStatus.REJECTED,
                            DisputeStatus.ESCALATED
                        ).forEach { st ->
                            item {
                                FilterChip(selected = targetStatus == st, onClick = { targetStatus = st }, label = { Text(st.name) })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Resolution notes / Penalty / Escalation reason") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val tId = d.tournamentId.ifBlank { tournament?.id.orEmpty() }
                    viewModel.updateDisputeStatus(tId, d, targetStatus, notes)
                    reviewingDispute = null
                }) { Text("Save Decision") }
            },
            dismissButton = { TextButton(onClick = { reviewingDispute = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AnalyticsWorkspace(
    tournament: Tournament?,
    stats: ManagerDashboardStats,
    registrations: List<TournamentRegistration>,
    matches: List<TournamentMatch>,
    disputes: List<MatchDispute>,
    standings: List<TournamentStanding>,
    viewModel: TournamentManagerViewModel
) {
    val context = LocalContext.current
    val scopeRegs = if (tournament != null) registrations.filter { it.tournamentId == tournament.id } else registrations
    val scopeMatches = if (tournament != null) matches.filter { it.tournamentId == tournament.id } else matches
    val scopeDisputes = if (tournament != null) disputes.filter { it.tournamentId == tournament.id } else disputes

    var pendingCsvContent by remember { mutableStateOf<String?>(null) }
    val csvCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val content = pendingCsvContent
        pendingCsvContent = null
        if (uri != null && content != null) {
            CsvExportUtils.writeCsvToUri(context, uri, content)
                .onSuccess { Toast.makeText(context, "CSV saved to device storage", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, it.localizedMessage ?: "CSV save failed", Toast.LENGTH_SHORT).show() }
        }
    }

    val completedCount = scopeMatches.count { it.status == MatchStatus.COMPLETED.name }
    val completionPct = if (scopeMatches.isEmpty()) 0 else (completedCount * 100 / scopeMatches.size)
    val fillPct = if (tournament != null && tournament.maxParticipants > 0) {
        ((tournament.participantCount * 100) / tournament.maxParticipants).coerceAtMost(100)
    } else 100
    val slug = CsvExportUtils.sanitizeFilePart(tournament?.title ?: "portfolio")

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tournament?.let { "Analytics: ${it.title}" } ?: "Portfolio Analytics",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text("Match Completion Rate: $completionPct% ($completedCount/${scopeMatches.size})", style = MaterialTheme.typography.bodyMedium, color = ElectricCyan)
                    if (tournament != null) {
                        Text("Registration Fill: $fillPct% (${tournament.participantCount}/${if (tournament.maxParticipants == 0L) "Open" else tournament.maxParticipants})", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("Teams Registered: ${scopeRegs.count { !it.teamId.isNullOrBlank() }} • Individual Players: ${scopeRegs.count { it.teamId.isNullOrBlank() }}", style = MaterialTheme.typography.bodyMedium)
                    Text("Checked In: ${scopeRegs.count { it.checkedIn }} • Disqualified: ${scopeRegs.count { it.status == RegistrationStatus.DISQUALIFIED.name }} • Open Disputes: ${scopeDisputes.count { it.status !in listOf(DisputeStatus.RESOLVED.name, DisputeStatus.REJECTED.name) }}", style = MaterialTheme.typography.bodyMedium)
                    Text("Portfolio Totals — Active: ${stats.activeTournaments} • Completed: ${stats.completedTournaments} • Total Matches: ${matches.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Device File Export (CSV)", style = MaterialTheme.typography.titleMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = {
                                pendingCsvContent = CsvExportUtils.buildStandingsCsv(tournament, standings)
                                csvCreateLauncher.launch("vish_arena_${slug}_standings.csv")
                            },
                            modifier = Modifier.weight(1f).testTag("mgr_export_standings_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Standings CSV", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = {
                                pendingCsvContent = CsvExportUtils.buildRegistrationsCsv(tournament, scopeRegs)
                                csvCreateLauncher.launch("vish_arena_${slug}_registrations.csv")
                            },
                            modifier = Modifier.weight(1f).testTag("mgr_export_registrations_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Registrations CSV", maxLines = 1)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                pendingCsvContent = CsvExportUtils.buildCombinedTournamentCsv(tournament, standings, scopeRegs)
                                csvCreateLauncher.launch("vish_arena_${slug}_full.csv")
                            },
                            modifier = Modifier.weight(1f).testTag("mgr_save_full_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Full CSV", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val csv = CsvExportUtils.buildCombinedTournamentCsv(tournament, standings, scopeRegs)
                                CsvExportUtils.shareCsvFile(context, "vish_arena_${slug}_full.csv", csv)
                            },
                            modifier = Modifier.weight(1f).testTag("mgr_share_csv_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share CSV", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val report = viewModel.buildTournamentAnalyticsReport(tournament)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Vish Arena Tournament Report")
                                putExtra(Intent.EXTRA_TEXT, report)
                            }
                            context.startActivity(Intent.createChooser(intent, "Export Tournament Report"))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("mgr_export_report_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Text Summary", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun OrganizerProfileSettingsWorkspace(
    organizerProfile: OrganizerProfile?,
    userProfile: UserProfile?,
    policy: PlatformSettings,
    isAdmin: Boolean,
    allOrganizers: List<OrganizerProfile>,
    publicUsers: List<UserProfile>,
    tournaments: List<Tournament>,
    viewModel: TournamentManagerViewModel
) {
    val org = organizerProfile ?: OrganizerProfile(
        userId = viewModel.currentUserId,
        username = userProfile?.username.orEmpty(),
        displayName = userProfile?.displayName.orEmpty(),
        avatarAssetId = userProfile?.avatarAssetId ?: "avatar_cyber_1",
        photoUrl = userProfile?.photoUrl
    )
    var displayName by remember(org) { mutableStateOf(org.displayName) }
    var bio by remember(org) { mutableStateOf(org.organizerBio) }
    var country by remember(org) { mutableStateOf(org.country) }
    var contactEmail by remember(org) { mutableStateOf(org.contactEmail) }
    var contactPhone by remember(org) { mutableStateOf(org.contactPhone) }
    var photoUrl by remember(org) { mutableStateOf(org.photoUrl) }
    var avatarAssetId by remember(org) { mutableStateOf(org.avatarAssetId) }
    var defaultFormat by remember(org) { mutableStateOf(safeEnumValueOf(org.defaultFormat, TournamentFormat.KNOCKOUT)) }
    var defaultCompType by remember(org) { mutableStateOf(safeEnumValueOf(org.defaultCompetitionType, CompetitionType.INDIVIDUAL)) }
    var defaultApproval by remember(org) { mutableStateOf(safeEnumValueOf(org.defaultApprovalMode, ApprovalMode.AUTOMATIC)) }
    var defaultVisibility by remember(org) { mutableStateOf(safeEnumValueOf(org.defaultVisibility, TournamentVisibility.PUBLIC)) }
    var notifyAlerts by remember(org) { mutableStateOf(org.notifyOrganizerAlerts) }
    var showAvatarSheet by remember { mutableStateOf(false) }

    var adminSearchQuery by remember { mutableStateOf("") }
    var policyMode by remember(policy) { mutableStateOf(safeEnumValueOf(policy.activationMode, OrganizerActivationMode.AUTOMATIC)) }
    var requireVerifiedEmail by remember(policy) { mutableStateOf(policy.requireVerifiedEmail) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (organizerProfile != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ArenaAvatar(assetKey = avatarAssetId, photoUrl = photoUrl, displayName = displayName, size = 60.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Organizer Profile", style = MaterialTheme.typography.titleLarge)
                                StatusPill("STATUS: ${org.status}", if (org.status == OrganizerStatus.ACTIVE.name) LiveEmerald else TrophyGold)
                                Text(
                                    "Created: ${org.tournamentsCreatedCount} • Completed: ${org.completedTournamentsCount} • Active: ${tournaments.count { it.status == TournamentStatus.ONGOING.name }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }
                            FilledTonalButton(onClick = { showAvatarSheet = true }) { Text("Photo") }
                        }
                        OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Organizer Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Organizer Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = contactPhone, onValueChange = { contactPhone = it }, label = { Text("Phone/Discord") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = contactEmail, onValueChange = { contactEmail = it }, label = { Text("Contact Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                        HorizontalDivider()
                        Text("Default Tournament Preferences", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(TournamentFormat.entries) { f ->
                                FilterChip(selected = defaultFormat == f, onClick = { defaultFormat = f }, label = { Text(f.name) })
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(CompetitionType.entries) { c ->
                                FilterChip(selected = defaultCompType == c, onClick = { defaultCompType = c }, label = { Text(c.name) })
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ApprovalMode.entries) { a ->
                                FilterChip(selected = defaultApproval == a, onClick = { defaultApproval = a }, label = { Text("${a.name} Reg") })
                            }
                            items(TournamentVisibility.entries) { v ->
                                FilterChip(selected = defaultVisibility == v, onClick = { defaultVisibility = v }, label = { Text(v.name) })
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Organizer Activity Alerts")
                            Switch(checked = notifyAlerts, onCheckedChange = { notifyAlerts = it })
                        }
                        Button(
                            onClick = {
                                viewModel.updateOrganizerProfile(
                                    org.copy(
                                        displayName = displayName,
                                        organizerBio = bio,
                                        country = country,
                                        contactEmail = contactEmail,
                                        contactPhone = contactPhone,
                                        photoUrl = photoUrl,
                                        avatarAssetId = avatarAssetId,
                                        defaultFormat = defaultFormat.name,
                                        defaultCompetitionType = defaultCompType.name,
                                        defaultRegMethod = if (defaultCompType == CompetitionType.TEAM) RegistrationMethod.TEAM.name else RegistrationMethod.INDIVIDUAL.name,
                                        defaultApprovalMode = defaultApproval.name,
                                        defaultVisibility = defaultVisibility.name,
                                        notifyOrganizerAlerts = notifyAlerts
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("mgr_save_org_profile_button")
                        ) {
                            Text("Save Organizer Profile & Preferences", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = TrophyGold)
                            Text("Super Admin: Manager Governance", style = MaterialTheme.typography.titleLarge)
                        }
                        Text("Activation Mode Policy", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OrganizerActivationMode.entries.forEach { m ->
                                FilterChip(selected = policyMode == m, onClick = { policyMode = m }, label = { Text(m.name) })
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Require Verified Email")
                            Switch(checked = requireVerifiedEmail, onCheckedChange = { requireVerifiedEmail = it })
                        }
                        Button(
                            onClick = { viewModel.updateOrganizerPolicy(policyMode, requireVerifiedEmail) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Update Platform Policy") }

                        HorizontalDivider()
                        Text("Organizer Directory (${allOrganizers.size})", style = MaterialTheme.typography.titleMedium)
                        allOrganizers.forEach { itemOrg ->
                            val matchingUser = publicUsers.firstOrNull { it.userId == itemOrg.userId }
                                ?: UserProfile(userId = itemOrg.userId, username = itemOrg.username, displayName = itemOrg.displayName)
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${itemOrg.displayName} (@${itemOrg.username})", style = MaterialTheme.typography.titleSmall)
                                        StatusPill(itemOrg.status, ElectricCyan)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(onClick = { viewModel.adminAssignOrganizerRole(matchingUser, OrganizerStatus.ACTIVE) }) { Text("Activate") }
                                        OutlinedButton(onClick = { viewModel.adminAssignOrganizerRole(matchingUser, OrganizerStatus.RESTRICTED) }) { Text("Restrict") }
                                        OutlinedButton(onClick = { viewModel.adminAssignOrganizerRole(matchingUser, OrganizerStatus.SUSPENDED) }) { Text("Suspend") }
                                        OutlinedButton(onClick = { viewModel.adminAssignOrganizerRole(matchingUser, OrganizerStatus.REVOKED) }) { Text("Revoke") }
                                    }
                                }
                            }
                        }

                        HorizontalDivider()
                        Text("Appoint User as Tournament Manager", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = adminSearchQuery,
                            onValueChange = { adminSearchQuery = it },
                            label = { Text("Search users by username or name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val matchingUsers = publicUsers.filter {
                            adminSearchQuery.isBlank() ||
                                it.username.contains(adminSearchQuery, ignoreCase = true) ||
                                it.displayName.contains(adminSearchQuery, ignoreCase = true)
                        }.take(8)
                        matchingUsers.forEach { u ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text("@${u.username}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                }
                                FilledTonalButton(onClick = {
                                    viewModel.adminAssignOrganizerRole(u, OrganizerStatus.ACTIVE, tournaments.firstOrNull()?.id)
                                }) {
                                    Text("Appoint")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAvatarSheet) {
        MediaSelectorSheet(
            title = "Organizer Avatar",
            category = GalleryCategory.AVATAR,
            selectedKey = avatarAssetId,
            onSelectAssetKey = { avatarAssetId = it; photoUrl = null },
            onSelectCustomUri = { photoUrl = it.toString() },
            onDismiss = { showAvatarSheet = false }
        )
    }
}

@Composable
private fun ManualMatchDialog(
    registrations: List<TournamentRegistration>,
    nextMatchNumber: Long,
    defaultStartMs: Long,
    onSave: (Long, String, String, String, String, String, Long, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val approved = registrations.filter { it.status == RegistrationStatus.APPROVED.name }
    var roundStr by remember { mutableStateOf("1") }
    var groupName by remember { mutableStateOf("Round 1") }
    var slotAIdx by remember { mutableIntStateOf(0) }
    var slotBIdx by remember { mutableIntStateOf(if (approved.size > 1) 1 else 0) }
    var customA by remember { mutableStateOf(approved.getOrNull(0)?.let { it.teamName ?: it.applicantName } ?: "Team Alpha") }
    var customB by remember { mutableStateOf(approved.getOrNull(1)?.let { it.teamName ?: it.applicantName } ?: "Team Bravo") }
    var delayHours by remember { mutableLongStateOf(1L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Manual Fixture") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = roundStr, onValueChange = { roundStr = it.filter(Char::isDigit) }, label = { Text("Round") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = groupName, onValueChange = { groupName = it }, label = { Text("Group / Stage") }, singleLine = true, modifier = Modifier.weight(2f))
                }
                if (approved.size >= 2) {
                    Text("Pick Side A", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(approved.indices.toList()) { i ->
                            val r = approved[i]
                            FilterChip(
                                selected = slotAIdx == i,
                                onClick = { slotAIdx = i; customA = r.teamName ?: r.applicantName },
                                label = { Text(r.teamName ?: r.applicantName) }
                            )
                        }
                    }
                    Text("Pick Side B", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(approved.indices.toList()) { i ->
                            val r = approved[i]
                            FilterChip(
                                selected = slotBIdx == i,
                                onClick = { slotBIdx = i; customB = r.teamName ?: r.applicantName },
                                label = { Text(r.teamName ?: r.applicantName) }
                            )
                        }
                    }
                } else {
                    OutlinedTextField(value = customA, onValueChange = { customA = it }, label = { Text("Competitor A Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = customB, onValueChange = { customB = it }, label = { Text("Competitor B Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1L to "+1h", 3L to "+3h", 24L to "+1d").forEach { (hrs, lbl) ->
                        FilterChip(selected = delayHours == hrs, onClick = { delayHours = hrs }, label = { Text(lbl) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val rA = approved.getOrNull(slotAIdx)
                val rB = approved.getOrNull(slotBIdx)
                val idA = rA?.teamId?.takeIf { it.isNotBlank() } ?: rA?.applicantUid ?: "slot_a_$nextMatchNumber"
                val idB = rB?.teamId?.takeIf { it.isNotBlank() } ?: rB?.applicantUid ?: "slot_b_$nextMatchNumber"
                onSave(
                    roundStr.toLongOrNull() ?: 1L,
                    groupName,
                    idA,
                    customA,
                    idB,
                    customB,
                    defaultStartMs + delayHours * 3_600_000L,
                    nextMatchNumber
                )
            }) { Text("Create Fixture") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MatchScheduleDialog(
    match: TournamentMatch,
    onSave: (Long, MatchStatus, String, Long, String, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var status by remember { mutableStateOf(safeEnumValueOf(match.status, MatchStatus.SCHEDULED)) }
    var announcement by remember { mutableStateOf(match.announcement) }
    var groupName by remember { mutableStateOf(match.groupName) }
    var shiftHours by remember { mutableLongStateOf(0L) }
    var pAName by remember { mutableStateOf(match.participantAName) }
    var pBName by remember { mutableStateOf(match.participantBName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Match Schedule & Status") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MatchStatus.entries.filter { it != MatchStatus.COMPLETED }) { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.name) })
                    }
                }
                Text("Reschedule Shift", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0L to "Keep", 1L to "+1h", 4L to "+4h", 24L to "+24h").forEach { (h, lbl) ->
                        FilterChip(selected = shiftHours == h, onClick = { shiftHours = h }, label = { Text(lbl) })
                    }
                }
                OutlinedTextField(value = groupName, onValueChange = { groupName = it }, label = { Text("Group / Stage") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pAName, onValueChange = { pAName = it }, label = { Text("Side A") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pBName, onValueChange = { pBName = it }, label = { Text("Side B") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = announcement, onValueChange = { announcement = it }, label = { Text("Match Notice") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                val base = if (match.scheduledTimeMillis > 0) match.scheduledTimeMillis else System.currentTimeMillis()
                onSave(
                    base + shiftHours * 3_600_000L,
                    status,
                    announcement,
                    match.roundNumber,
                    groupName,
                    match.participantAId,
                    pAName,
                    match.participantBId,
                    pBName
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun VerifyMatchScoreDialog(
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
        title = { Text("Record & Verify Result") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${match.participantAName} vs ${match.participantBName}", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = scoreA,
                        onValueChange = { scoreA = it.filter(Char::isDigit) },
                        label = { Text(match.participantAName.take(12)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = scoreB,
                        onValueChange = { scoreB = it.filter(Char::isDigit) },
                        label = { Text(match.participantBName.take(12)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(MatchStatus.LIVE, MatchStatus.AWAITING_RESULTS, MatchStatus.COMPLETED, MatchStatus.UNDER_DISPUTE).forEach { st ->
                        item {
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.name) })
                        }
                    }
                }
                OutlinedTextField(
                    value = announcement,
                    onValueChange = { announcement = it },
                    label = { Text("Result Notes / Official Statement") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(scoreA.toLongOrNull() ?: 0L, scoreB.toLongOrNull() ?: 0L, status, announcement)
            }) { Text("Save Result") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ConfigureRoomDialog(
    match: TournamentMatch,
    registrations: List<TournamentRegistration>,
    onSave: (accessType: String, customCode: String?, expiresAtMillis: Long, authorizedUids: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var accessType by remember { mutableStateOf(if (match.roomAccessType == "PUBLIC") "PRIVATE_CODE" else match.roomAccessType) }
    var customCode by remember { mutableStateOf(match.roomCode) }
    var expiryHours by remember { mutableLongStateOf(6L) }

    val participantChoices = remember(registrations, match) {
        registrations.filter { it.status == RegistrationStatus.APPROVED.name }
            .distinctBy { it.applicantUid }
    }
    val initialSelected = remember(match, participantChoices) {
        if (match.roomAuthorizedUids.isNotEmpty()) {
            match.roomAuthorizedUids.toSet()
        } else {
            participantChoices.filter { reg ->
                reg.applicantUid == match.participantAId || reg.teamId == match.participantAId ||
                    reg.applicantUid == match.participantBId || reg.teamId == match.participantBId
            }.map { it.applicantUid }.toSet()
        }
    }
    var selectedUids by remember { mutableStateOf(initialSelected) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Private Match Room") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${match.participantAName} vs ${match.participantBName}", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("PRIVATE_CODE", "QR", "INVITE_ONLY", "PUBLIC").forEach { type ->
                        item { FilterChip(selected = accessType == type, onClick = { accessType = type }, label = { Text(type) }) }
                    }
                }
                if (accessType != "PUBLIC") {
                    OutlinedTextField(
                        value = customCode,
                        onValueChange = { customCode = it.uppercase() },
                        label = { Text("Room Code (blank to auto-generate)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Access Expiration", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2L to "2h", 6L to "6h", 24L to "24h", 0L to "Never").forEach { (h, lbl) ->
                            FilterChip(selected = expiryHours == h, onClick = { expiryHours = h }, label = { Text(lbl) })
                        }
                    }
                }
                if (participantChoices.isNotEmpty()) {
                    Text("Authorized Players", style = MaterialTheme.typography.labelMedium)
                    participantChoices.take(6).forEach { reg ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = reg.applicantUid in selectedUids,
                                onCheckedChange = { checked ->
                                    selectedUids = if (checked) selectedUids + reg.applicantUid else selectedUids - reg.applicantUid
                                }
                            )
                            Text(reg.teamName ?: reg.applicantName, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val exp = if (expiryHours > 0L) System.currentTimeMillis() + expiryHours * 3_600_000L else 0L
                onSave(accessType, customCode.takeIf { it.isNotBlank() }, exp, selectedUids.toList())
            }) { Text("Save Room") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
