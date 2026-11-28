package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.BroadcastStatus
import com.example.data.model.ContentVisibility
import com.example.data.model.Team
import com.example.data.model.UiState
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.ArenaEmptyState
import com.example.ui.components.MediaSelectorSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.ProfileCommunityViewModel
import com.example.util.GalleryCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamsScreen(
    currentUserId: String,
    viewModel: ProfileCommunityViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val myTeams by viewModel.myTeams.collectAsStateWithLifecycle()
    val invites by viewModel.teamInvites.collectAsStateWithLifecycle()
    val publicTeams by viewModel.publicTeams.collectAsStateWithLifecycle()
    val publicUsers by viewModel.publicUsers.collectAsStateWithLifecycle()

    var showCreateTeam by remember { mutableStateOf(false) }
    var inviteTargetTeam by remember { mutableStateOf<Team?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Teams & Squads") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateTeam = true },
                containerColor = ElectricCyan,
                contentColor = Color(0xFF001F26),
                modifier = Modifier.testTag("create_team_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create team")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (invites.isNotEmpty()) {
                item { Text("Pending Invitations", style = MaterialTheme.typography.titleLarge, color = TrophyGold) }
                items(invites, key = { "inv_${it.id}" }) { team ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("[${team.tag}] ${team.name}", style = MaterialTheme.typography.titleMedium)
                                Text("Captain: ${team.leaderName}", style = MaterialTheme.typography.bodyMedium)
                            }
                            Row {
                                IconButton(onClick = { viewModel.respondToTeamInvite(team, true) }) {
                                    Icon(Icons.Default.Check, contentDescription = "Accept invite", tint = LiveEmerald)
                                }
                                IconButton(onClick = { viewModel.respondToTeamInvite(team, false) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Decline invite", tint = CyberCrimson)
                                }
                            }
                        }
                    }
                }
            }

            item { Text("My Teams (${myTeams.size})", style = MaterialTheme.typography.titleLarge) }
            if (myTeams.isEmpty()) {
                item {
                    ArenaEmptyState(
                        title = "You're not on a team yet",
                        subtitle = "Create a competitive team to register for Team Tournaments.",
                        actionLabel = "Create Team",
                        onAction = { showCreateTeam = true }
                    )
                }
            } else {
                items(myTeams, key = { "my_${it.id}" }) { team ->
                    val isLeader = team.leaderUid == currentUserId
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ArenaAvatar(assetKey = team.logoKey, photoUrl = null, displayName = team.tag, size = 40.dp)
                                    Column {
                                        Text("[${team.tag}] ${team.name}", style = MaterialTheme.typography.titleMedium)
                                        Text("${team.memberNames.size} members • ${team.wins} wins", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                if (isLeader) {
                                    FilledTonalButton(onClick = { inviteTargetTeam = team }) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Invite")
                                    }
                                }
                            }
                            team.memberUids.forEachIndexed { idx, mUid ->
                                val mName = team.memberNames.getOrElse(idx) { mUid.take(8) }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (mUid == team.leaderUid) "$mName (Captain)" else mName,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (isLeader && mUid != currentUserId) {
                                        IconButton(onClick = { viewModel.removeTeamMember(team, mUid) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove member", tint = CyberCrimson)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Text("Public Teams Directory", style = MaterialTheme.typography.titleLarge) }
            items(publicTeams, key = { "pub_${it.id}" }) { team ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ArenaAvatar(assetKey = team.logoKey, photoUrl = null, displayName = team.tag, size = 40.dp)
                        Column(Modifier.weight(1f)) {
                            Text("[${team.tag}] ${team.name}", style = MaterialTheme.typography.titleMedium)
                            Text(team.description.ifBlank { "Leader: ${team.leaderName}" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill("${team.wins}W", TrophyGold)
                    }
                }
            }
        }
    }

    if (showCreateTeam) {
        CreateTeamDialog(
            onCreate = { name, tag, desc, logoKey ->
                viewModel.createTeam(name, tag, desc, logoKey)
                showCreateTeam = false
            },
            onDismiss = { showCreateTeam = false }
        )
    }

    inviteTargetTeam?.let { team ->
        AlertDialog(
            onDismissRequest = { inviteTargetTeam = null },
            title = { Text("Invite Player to ${team.name}") },
            text = {
                LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val candidates = publicUsers.filter { it.userId !in team.memberUids && it.userId !in team.invitedUids }
                    if (candidates.isEmpty()) {
                        item { Text("No eligible public players available right now.") }
                    } else {
                        items(candidates, key = { it.userId }) { user ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    viewModel.invitePlayerToTeam(team.id, team.name, user.userId)
                                    inviteTargetTeam = null
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${user.displayName} (@${user.username})")
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, tint = ElectricCyan)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { inviteTargetTeam = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun CreateTeamDialog(
    onCreate: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var logoKey by remember { mutableStateOf("team_emblem_1") }
    var showMediaSheet by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Competitive Team") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Team Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("team_name_input")
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it.uppercase().take(6) },
                    label = { Text("Team Tag (2-6 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("team_tag_input")
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ArenaAvatar(
                        assetKey = logoKey,
                        photoUrl = null,
                        displayName = tag.ifBlank { "TM" },
                        size = 44.dp
                    )
                    FilledTonalButton(onClick = { showMediaSheet = true }) {
                        Text("Choose / Upload Emblem")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, tag, desc, logoKey) },
                enabled = name.trim().length >= 2 && tag.trim().length >= 2,
                modifier = Modifier.testTag("confirm_create_team_button")
            ) {
                Text("Create Team")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showMediaSheet) {
        MediaSelectorSheet(
            title = "Team Emblem",
            category = GalleryCategory.TEAM_EMBLEM,
            selectedKey = logoKey,
            onSelectAssetKey = { logoKey = it },
            onSelectCustomUri = { logoKey = it.toString() },
            onDismiss = { showMediaSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    currentUserId: String,
    viewModel: ProfileCommunityViewModel,
    onBack: () -> Unit
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val publicUsers by viewModel.publicUsers.collectAsStateWithLifecycle()

    var selectedConvId by remember { mutableStateOf<String?>(null) }
    var showNewDmDialog by remember { mutableStateOf(false) }
    var messageText by remember { mutableStateOf("") }

    BackHandler(enabled = selectedConvId != null) {
        selectedConvId = null
        viewModel.selectConversation(null)
    }

    val activeConversation = conversations.firstOrNull { it.id == selectedConvId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (activeConversation != null) {
                        val otherName = activeConversation.participantNames.entries
                            .firstOrNull { it.key != currentUserId }?.value ?: "Direct Message"
                        Text(otherName)
                    } else {
                        Text("Direct Messages")
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectedConvId != null) {
                            selectedConvId = null
                            viewModel.selectConversation(null)
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    if (selectedConvId == null) {
                        IconButton(onClick = { showNewDmDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = "New message")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (activeConversation == null) {
            if (conversations.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
                    ArenaEmptyState(
                        title = "No messages yet",
                        subtitle = "Start a 1:1 conversation with teammates, organizers, or players.",
                        actionLabel = "Start Chat",
                        onAction = { showNewDmDialog = true }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(conversations, key = { it.id }) { conv ->
                        val otherName = conv.participantNames.entries.firstOrNull { it.key != currentUserId }?.value ?: "Player"
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedConvId = conv.id
                                viewModel.selectConversation(conv.id)
                            },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ArenaAvatar(assetKey = "avatar_cyber_1", photoUrl = null, displayName = otherName, size = 44.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(otherName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        conv.lastMessage.ifBlank { "Tap to chat" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            ) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(activeMessages, key = { it.id }) { msg ->
                        val isMine = msg.senderUid == currentUserId
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                color = if (isMine) ElectricCyan.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                    Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = { messageText = it },
                        placeholder = { Text("Message...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (messageText.isNotBlank()) {
                                viewModel.sendDirectMessage(activeConversation, messageText)
                                messageText = ""
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = ElectricCyan)
                    }
                }
            }
        }
    }

    if (showNewDmDialog) {
        AlertDialog(
            onDismissRequest = { showNewDmDialog = false },
            title = { Text("Message a Player") },
            text = {
                LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val others = publicUsers.filter { it.userId != currentUserId }
                    if (others.isEmpty()) {
                        item { Text("No public players found yet.") }
                    } else {
                        items(others, key = { it.userId }) { user ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    showNewDmDialog = false
                                    viewModel.startConversation(user) { convId ->
                                        selectedConvId = convId
                                    }
                                }
                            ) {
                                Text("${user.displayName} (@${user.username})", modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNewDmDialog = false }) { Text("Close") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowersScreen(
    viewModel: ProfileCommunityViewModel,
    onBack: () -> Unit
) {
    val followers by viewModel.followers.collectAsStateWithLifecycle()
    val following by viewModel.following.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Followers & Following") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Followers (${followers.size})") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Following (${following.size})") })
            }
            Spacer(Modifier.height(12.dp))
            val list = if (tab == 0) followers else following
            if (list.isEmpty()) {
                ArenaEmptyState("No connections yet", "Follow streamers and tournament organizers across Vish Arena.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(list, key = { it.id }) { f ->
                        val label = if (tab == 0) f.followerUsername else f.targetUsername
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("@$label", style = MaterialTheme.typography.titleMedium)
                                if (tab == 1) {
                                    OutlinedButton(onClick = { viewModel.unfollowUser(f.targetUid) }) {
                                        Text("Unfollow")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    homeViewModel: HomeViewModel,
    profileViewModel: ProfileCommunityViewModel,
    onBack: () -> Unit,
    onOpenBroadcast: (String) -> Unit,
    onOpenTournament: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val recentSearches by profileViewModel.recentSearches.collectAsStateWithLifecycle()
    val users by homeViewModel.publicUsers.collectAsStateWithLifecycle()
    val teams by homeViewModel.publicTeams.collectAsStateWithLifecycle()
    val gamesState by homeViewModel.games.collectAsStateWithLifecycle()
    val tourneyState by homeViewModel.tournaments.collectAsStateWithLifecycle()
    val liveState by homeViewModel.liveBroadcasts.collectAsStateWithLifecycle()

    val games = (gamesState as? UiState.Success)?.data.orEmpty()
    val tournaments = (tourneyState as? UiState.Success)?.data.orEmpty()
    val broadcasts = (liveState as? UiState.Success)?.data.orEmpty()
        .filter { it.visibility == ContentVisibility.PUBLIC.name && it.status == BroadcastStatus.LIVE.name }

    val q = query.trim()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Global Search") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search players, teams, games, tourneys, live...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (q.isNotBlank()) {
                            IconButton(onClick = { profileViewModel.addRecentSearch(q) }) {
                                Icon(Icons.Default.Check, contentDescription = "Save search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("global_search_input")
                )
            }

            if (q.isBlank() && recentSearches.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent Searches", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { profileViewModel.clearRecentSearches() }) { Text("Clear") }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recentSearches) { item ->
                            FilterChip(selected = false, onClick = { query = item }, label = { Text(item) })
                        }
                    }
                }
            }

            val matchLive = broadcasts.filter { q.isBlank() || it.title.contains(q, true) || it.gameName.contains(q, true) }
            val matchTourneys = tournaments.filter { q.isBlank() || it.title.contains(q, true) || it.gameName.contains(q, true) || it.hostUsername.contains(q, true) }
            val matchUsers = users.filter { q.isBlank() || it.username.contains(q, true) || it.displayName.contains(q, true) }
            val matchTeams = teams.filter { q.isBlank() || it.name.contains(q, true) || it.tag.contains(q, true) }
            val matchGames = games.filter { q.isBlank() || it.name.contains(q, true) || it.category.contains(q, true) }

            if (matchTourneys.isNotEmpty()) {
                item { Text("Tournaments", style = MaterialTheme.typography.titleMedium, color = ElectricCyan) }
                items(matchTourneys.take(5), key = { "st_${it.id}" }) { t ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenTournament(t.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(t.title, style = MaterialTheme.typography.titleMedium)
                                Text("${t.gameName} • @${t.hostUsername}", style = MaterialTheme.typography.bodyMedium)
                            }
                            StatusPill(t.format, TrophyGold)
                        }
                    }
                }
            }

            if (matchLive.isNotEmpty()) {
                item { Text("Public Live Streams", style = MaterialTheme.typography.titleMedium, color = CyberCrimson) }
                items(matchLive.take(5), key = { "sl_${it.id}" }) { b ->
                    BroadcastCard(broadcast = b, onClick = { onOpenBroadcast(b.id) })
                }
            }

            if (matchUsers.isNotEmpty()) {
                item { Text("Players & Organizers", style = MaterialTheme.typography.titleMedium, color = LiveEmerald) }
                items(matchUsers.take(6), key = { "su_${it.userId}" }) { u ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                                Text("@${u.username}", style = MaterialTheme.typography.bodyMedium, color = ElectricCyan)
                            }
                            FilledTonalButton(onClick = { profileViewModel.followUser(u.userId, u.username) }) {
                                Text("Follow")
                            }
                        }
                    }
                }
            }

            if (matchTeams.isNotEmpty()) {
                item { Text("Teams", style = MaterialTheme.typography.titleMedium, color = TrophyGold) }
                items(matchTeams.take(4), key = { "stm_${it.id}" }) { tm ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Text("[${tm.tag}] ${tm.name} • ${tm.wins} wins", modifier = Modifier.fillMaxWidth().padding(12.dp))
                    }
                }
            }

            if (matchGames.isNotEmpty()) {
                item { Text("Games", style = MaterialTheme.typography.titleMedium) }
                items(matchGames.take(4), key = { "sg_${it.id}" }) { g ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Text("${g.name} (${g.category})", modifier = Modifier.fillMaxWidth().padding(12.dp))
                    }
                }
            }
        }
    }
}
