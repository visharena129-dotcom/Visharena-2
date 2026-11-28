package com.example.ui.screens

import android.Manifest
import android.os.Build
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.OrganizerProfile
import com.example.data.model.OrganizerStatus
import com.example.data.model.ProfileVisibility
import com.example.data.model.UserProfile
import com.example.data.model.safeEnumValueOf
import com.example.data.remote.signOut
import com.example.service.ArenaNotificationHelper
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.ArenaEmptyState
import com.example.ui.components.MediaSelectorSheet
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.ProfileCommunityViewModel
import com.example.util.GalleryCategory

@Composable
fun ProfileScreen(
    viewModel: ProfileCommunityViewModel,
    organizerProfile: OrganizerProfile? = null,
    isAdmin: Boolean = false,
    onOpenTeams: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenFollowers: () -> Unit,
    onOpenBroadcast: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onOpenManagerHub: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val privateAccount by viewModel.privateAccount.collectAsStateWithLifecycle()
    val followers by viewModel.followers.collectAsStateWithLifecycle()
    val following by viewModel.following.collectAsStateWithLifecycle()
    val myBroadcasts by viewModel.myBroadcasts.collectAsStateWithLifecycle()
    val myTournaments by viewModel.myOrganizedTournaments.collectAsStateWithLifecycle()
    val myTeams by viewModel.myTeams.collectAsStateWithLifecycle()
    val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val publicUsers by viewModel.publicUsers.collectAsStateWithLifecycle()

    var activityTab by remember { mutableIntStateOf(0) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var hasPushPermission by remember {
        mutableStateOf(ArenaNotificationHelper.hasNotificationPermission(context))
    }
    val pushPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPushPermission = granted || ArenaNotificationHelper.hasNotificationPermission(context)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Identity Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ArenaAvatar(
                            assetKey = profile?.avatarAssetId,
                            photoUrl = profile?.photoUrl,
                            displayName = profile?.displayName ?: "Player",
                            size = 68.dp
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                profile?.displayName ?: "Vish Challenger",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                "@${profile?.username ?: "player"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ElectricCyan
                            )
                            val vis = profile?.visibility ?: ProfileVisibility.PUBLIC.name
                            StatusPill(
                                "$vis PROFILE",
                                if (vis == ProfileVisibility.PUBLIC.name) LiveEmerald else TrophyGold
                            )
                        }
                        FilledTonalButton(
                            onClick = { showEditProfile = true },
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                    }

                    if (!profile?.bio.isNullOrBlank()) {
                        Text(profile!!.bio, style = MaterialTheme.typography.bodyMedium)
                    }

                    val interests = profile?.gamingInterests.orEmpty()
                    if (interests.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(interests) { tag ->
                                StatusPill(tag, ElectricCyan)
                            }
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        ProfileStat(followers.size.toString(), "Followers", onOpenFollowers)
                        ProfileStat(following.size.toString(), "Following", onOpenFollowers)
                        ProfileStat(myBroadcasts.size.toString(), "Streams") { activityTab = 0 }
                        ProfileStat((profile?.tournamentsWon ?: 0L).toString(), "Wins") { activityTab = 3 }
                    }
                }
            }
        }

        // Community Quick Hub
        item {
            val unreadCount = notifications.count { !it.readStatus }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CommunityShortcut(
                    icon = Icons.Default.Groups,
                    label = "Teams (${myTeams.size})",
                    modifier = Modifier.weight(1f).testTag("profile_teams_button"),
                    onClick = onOpenTeams
                )
                CommunityShortcut(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    label = "Messages",
                    modifier = Modifier.weight(1f).testTag("profile_messages_button"),
                    onClick = onOpenMessages
                )
                CommunityShortcut(
                    icon = Icons.Default.Notifications,
                    label = if (unreadCount > 0) "Alerts ($unreadCount)" else "Alerts",
                    modifier = Modifier.weight(1f).testTag("profile_notifications_button"),
                    onClick = onOpenNotifications
                )
                CommunityShortcut(
                    icon = Icons.Default.People,
                    label = "Social",
                    modifier = Modifier.weight(1f).testTag("profile_social_button"),
                    onClick = onOpenFollowers
                )
            }
        }

        // Tournament Manager Role Card
        item {
            val isActiveMgr = isAdmin ||
                organizerProfile?.status == OrganizerStatus.ACTIVE.name ||
                organizerProfile?.status == OrganizerStatus.RESTRICTED.name
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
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
                            tint = if (isActiveMgr) LiveEmerald else ElectricCyan,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Tournament Manager", style = MaterialTheme.typography.titleMedium)
                                if (isAdmin) {
                                    StatusPill("ADMIN", TrophyGold)
                                } else if (organizerProfile != null) {
                                    StatusPill(
                                        organizerProfile.status,
                                        if (organizerProfile.status == OrganizerStatus.ACTIVE.name) LiveEmerald else TrophyGold
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    organizerProfile != null ->
                                        "${organizerProfile.tournamentsCreatedCount} created • ${organizerProfile.completedTournamentsCount} completed"
                                    isAdmin -> "Platform governance & tournament operations"
                                    else -> stringResource(R.string.manager_cta_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onOpenManagerHub,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_manager_hub_button")
                    ) {
                        Text(
                            when {
                                isActiveMgr -> "Dashboard"
                                organizerProfile != null -> "Status"
                                else -> "Activate"
                            }
                        )
                    }
                }
            }
        }

        // Activity Tabs
        item {
            val tabs = listOf("Broadcasts", "Tournaments", "Teams", "Achievements")
            ScrollableTabRow(
                selectedTabIndex = activityTab,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = activityTab == idx,
                        onClick = { activityTab = idx },
                        text = { Text(title) },
                        modifier = Modifier.testTag("profile_activity_tab_$idx")
                    )
                }
            }
        }

        when (activityTab) {
            0 -> {
                if (myBroadcasts.isEmpty()) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            ArenaEmptyState("No broadcasts yet", "Go live from the Live tab to build your stream archive.")
                        }
                    }
                } else {
                    items(myBroadcasts, key = { it.id }) { b ->
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            BroadcastCard(broadcast = b, onClick = { onOpenBroadcast(b.id) })
                        }
                    }
                }
            }

            1 -> {
                if (myTournaments.isEmpty()) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            ArenaEmptyState("No organized tournaments yet", "Create a competition in the Tourney tab.")
                        }
                    }
                } else {
                    items(myTournaments, key = { it.id }) { t ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clickable { onOpenTournament(t.id) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(t.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${t.gameName} • ${t.format}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(t.status, ElectricCyan)
                            }
                        }
                    }
                }
            }

            2 -> {
                if (myTeams.isEmpty()) {
                    item {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            ArenaEmptyState(
                                title = "No teams joined",
                                subtitle = "Create a squad or accept a team invite.",
                                actionLabel = "Open Teams Hub",
                                onAction = onOpenTeams
                            )
                        }
                    }
                } else {
                    items(myTeams, key = { it.id }) { team ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clickable(onClick = onOpenTeams),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("[${team.tag}] ${team.name}", style = MaterialTheme.typography.titleMedium)
                                    Text("${team.memberUids.size} members • ${team.wins} wins", style = MaterialTheme.typography.bodyMedium)
                                }
                                StatusPill("ROSTER", ElectricCyan)
                            }
                        }
                    }
                }
            }

            3 -> {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = TrophyGold)
                                Text("Arena Milestones", style = MaterialTheme.typography.titleLarge)
                            }
                            Text("Broadcasts Hosted: ${myBroadcasts.size}", style = MaterialTheme.typography.bodyMedium)
                            Text("Tournaments Organized: ${myTournaments.size}", style = MaterialTheme.typography.bodyMedium)
                            Text("Tournaments Won: ${profile?.tournamentsWon ?: 0L}", style = MaterialTheme.typography.bodyMedium)
                            Text("Teams Active: ${myTeams.size}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Account & Privacy Settings
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Account & App Settings", style = MaterialTheme.typography.titleLarge)
                    if (!privateAccount?.email.isNullOrBlank()) {
                        Text(
                            "Signed in as ${privateAccount?.email}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = ElectricCyan)
                            Text("Arena Obsidian Dark Theme")
                        }
                        Switch(
                            checked = darkTheme,
                            onCheckedChange = { viewModel.setDarkTheme(it) },
                            modifier = Modifier.testTag("theme_switch")
                        )
                    }

                    val currentVis = safeEnumValueOf(profile?.visibility, ProfileVisibility.PUBLIC)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = LiveEmerald)
                            Text("Public Profile Visibility")
                        }
                        Switch(
                            checked = currentVis == ProfileVisibility.PUBLIC,
                            onCheckedChange = { isPub ->
                                profile?.let { p ->
                                    viewModel.updateProfile(
                                        p.username,
                                        p.displayName,
                                        p.bio,
                                        p.avatarAssetId,
                                        p.photoUrl,
                                        p.gamingInterests,
                                        if (isPub) ProfileVisibility.PUBLIC else ProfileVisibility.PRIVATE
                                    )
                                }
                            },
                            modifier = Modifier.testTag("profile_visibility_switch")
                        )
                    }

                    privateAccount?.let { priv ->
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Push & Auto Alerts", style = MaterialTheme.typography.titleMedium)
                            if (hasPushPermission) {
                                StatusPill("PUSH ON", LiveEmerald)
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                TextButton(
                                    onClick = { pushPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    modifier = Modifier.testTag("profile_enable_push_button")
                                ) {
                                    Text("Enable Push")
                                }
                            }
                        }
                        NotificationToggleRow("Tournament Updates", priv.notifyTournaments) {
                            viewModel.updateNotificationPrefs(it, priv.notifyLive, priv.notifyTeams, priv.notifyFollows)
                        }
                        NotificationToggleRow("Live Stream Alerts", priv.notifyLive) {
                            viewModel.updateNotificationPrefs(priv.notifyTournaments, it, priv.notifyTeams, priv.notifyFollows)
                        }
                        NotificationToggleRow("Team Invitations", priv.notifyTeams) {
                            viewModel.updateNotificationPrefs(priv.notifyTournaments, priv.notifyLive, it, priv.notifyFollows)
                        }
                        NotificationToggleRow("New Followers", priv.notifyFollows) {
                            viewModel.updateNotificationPrefs(priv.notifyTournaments, priv.notifyLive, priv.notifyTeams, it)
                        }
                    }

                    OutlinedButton(
                        onClick = { showBlockedDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Manage Blocked Users (${privateAccount?.blockedUids?.size ?: 0})")
                    }

                    Button(
                        onClick = { signOut(credentialManager, scope) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCrimson, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showEditProfile && profile != null) {
        EditProfileSheet(
            profile = profile!!,
            onSave = { username, displayName, bio, avatarKey, photoUrl, interests, vis ->
                viewModel.updateProfile(username, displayName, bio, avatarKey, photoUrl, interests, vis)
                showEditProfile = false
            },
            onDismiss = { showEditProfile = false }
        )
    }

    if (showBlockedDialog) {
        val blockedUids = privateAccount?.blockedUids.orEmpty()
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            title = { Text("Blocked Users") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (blockedUids.isEmpty()) {
                        Text("You have not blocked any users.")
                    } else {
                        blockedUids.forEach { bUid ->
                            val label = publicUsers.firstOrNull { it.userId == bUid }?.username ?: bUid.take(10)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("@$label")
                                TextButton(onClick = { viewModel.toggleBlockUser(bUid, false) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showBlockedDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ProfileStat(value: String, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CommunityShortcut(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(68.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = ElectricCyan, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun NotificationToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileSheet(
    profile: UserProfile,
    onSave: (String, String, String, String, String?, List<String>, ProfileVisibility) -> Unit,
    onDismiss: () -> Unit
) {
    var username by remember { mutableStateOf(profile.username) }
    var displayName by remember { mutableStateOf(profile.displayName) }
    var bio by remember { mutableStateOf(profile.bio) }
    var avatarKey by remember { mutableStateOf(profile.avatarAssetId) }
    var photoUrl by remember { mutableStateOf(profile.photoUrl) }
    var interests by remember { mutableStateOf(profile.gamingInterests) }
    var visibility by remember { mutableStateOf(safeEnumValueOf(profile.visibility, ProfileVisibility.PUBLIC)) }
    var showMediaSheet by remember { mutableStateOf(false) }

    val allInterests = listOf("Battle Royale", "FPS", "MOBA", "Sports", "Strategy", "Racing", "Fighting")

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Edit Gaming Identity", style = MaterialTheme.typography.headlineMedium)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ArenaAvatar(
                    assetKey = avatarKey,
                    photoUrl = photoUrl,
                    displayName = displayName,
                    size = 64.dp
                )
                FilledTonalButton(
                    onClick = { showMediaSheet = true },
                    modifier = Modifier.testTag("edit_profile_avatar_button")
                ) {
                    Text("Change Avatar / Photo")
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_display_name_input")
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' } },
                label = { Text("Username") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_username_input")
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Bio") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Gaming Interests", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(allInterests) { tag ->
                    val selected = tag in interests
                    FilterChip(
                        selected = selected,
                        onClick = {
                            interests = if (selected) interests - tag else interests + tag
                        },
                        label = { Text(tag) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Public Profile")
                Switch(
                    checked = visibility == ProfileVisibility.PUBLIC,
                    onCheckedChange = { visibility = if (it) ProfileVisibility.PUBLIC else ProfileVisibility.PRIVATE }
                )
            }

            Button(
                onClick = { onSave(username, displayName, bio, avatarKey, photoUrl, interests, visibility) },
                enabled = username.trim().length >= 3 && displayName.trim().isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_profile_button")
            ) {
                Text("Save Profile", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showMediaSheet) {
        MediaSelectorSheet(
            title = "Select Profile Avatar",
            category = GalleryCategory.AVATAR,
            selectedKey = avatarKey,
            onSelectAssetKey = {
                avatarKey = it
                photoUrl = null
            },
            onSelectCustomUri = { uri ->
                photoUrl = uri.toString()
            },
            onDismiss = { showMediaSheet = false }
        )
    }
}
