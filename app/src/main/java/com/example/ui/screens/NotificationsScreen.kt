package com.example.ui.screens

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.data.model.NotificationType
import com.example.data.model.safeEnumValueOf
import com.example.service.ArenaNotificationHelper
import com.example.ui.components.ArenaEmptyState
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.ProfileCommunityViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: ProfileCommunityViewModel,
    onBack: () -> Unit,
    onNavigateRoute: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val announcements by viewModel.adminAnnouncements.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()

    var hasPushPermission by remember {
        mutableStateOf(ArenaNotificationHelper.hasNotificationPermission(context))
    }
    var showAdminComposer by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPushPermission = granted || ArenaNotificationHelper.hasNotificationPermission(context)
        Toast.makeText(
            context,
            if (hasPushPermission) "Push notifications enabled!" else "System push permission denied",
            Toast.LENGTH_SHORT
        ).show()
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications & Push") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.markAllNotificationsRead() },
                        modifier = Modifier.testTag("mark_all_read_button")
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = "Mark all read")
                    }
                }
            )
        },
        floatingActionButton = {
            if (isAdmin) {
                FloatingActionButton(
                    onClick = { showAdminComposer = true },
                    containerColor = TrophyGold,
                    contentColor = Color(0xFF1F1600),
                    modifier = Modifier.testTag("admin_push_fab")
                ) {
                    Icon(Icons.Default.Campaign, contentDescription = "Send admin push announcement")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Device Push Status Banner
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasPushPermission) {
                            LiveEmerald.copy(alpha = 0.12f)
                        } else {
                            CyberCrimson.copy(alpha = 0.12f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (hasPushPermission) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = if (hasPushPermission) LiveEmerald else CyberCrimson
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (hasPushPermission) "Push Notifications Active" else "Enable System Push Alerts",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (hasPushPermission) {
                                    "FCM push active for tournament starts, match schedule changes, live streams, teams, and admin broadcasts."
                                } else {
                                    "Allow Android notifications to receive real-time tournament start and match schedule change alerts."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!hasPushPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier.testTag("enable_push_notifications_button")
                            ) {
                                Text("Enable")
                            }
                        } else {
                            StatusPill("FCM READY", LiveEmerald)
                        }
                    }
                }
            }

            // Official Admin Broadcasts Section
            if (announcements.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null, tint = TrophyGold)
                        Text(
                            "Admin Broadcasts (${announcements.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = TrophyGold
                        )
                    }
                }
                items(announcements, key = { "admin_${it.id}" }) { ann ->
                    val pillColor = when (ann.priority.uppercase()) {
                        "URGENT", "HIGH" -> CyberCrimson
                        else -> TrophyGold
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !ann.refId.isNullOrBlank()) {
                                val target = ArenaNotificationHelper.routeFor(NotificationType.ADMIN, ann.refId)
                                if (target != "notifications") onNavigateRoute(target)
                            },
                        colors = CardDefaults.cardColors(containerColor = TrophyGold.copy(alpha = 0.10f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(ann.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(ann.category, pillColor)
                                    if (isAdmin) {
                                        IconButton(
                                            onClick = { viewModel.deactivateAdminAnnouncement(ann.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Archive announcement",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Text(ann.message, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "From ${ann.senderName} • ${ann.priority} PRIORITY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Automatic & Activity Notifications Section
            item {
                Text(
                    "Activity & Auto Alerts (${notifications.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            if (notifications.isEmpty()) {
                item {
                    ArenaEmptyState(
                        "All caught up!",
                        "Automatic tournament approvals, match schedules, live notices, DMs, and team invites appear here."
                    )
                }
            } else {
                items(notifications, key = { it.id }) { n ->
                    val notifType = safeEnumValueOf(n.type, NotificationType.SYSTEM)
                    val targetRoute = ArenaNotificationHelper.routeFor(notifType, n.refId)
                    val pillColor = when (notifType) {
                        NotificationType.LIVE -> CyberCrimson
                        NotificationType.TOURNAMENT -> TrophyGold
                        NotificationType.TEAM -> LiveEmerald
                        NotificationType.ADMIN -> TrophyGold
                        else -> ElectricCyan
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = targetRoute != "notifications") {
                                onNavigateRoute(targetRoute)
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = if (n.readStatus) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                ElectricCyan.copy(alpha = 0.08f)
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(n.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                StatusPill(n.type, pillColor)
                            }
                            Text(
                                n.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAdminComposer) {
        AdminAnnouncementDialog(
            onPublish = { title, message, category, priority ->
                viewModel.publishAdminAnnouncement(title, message, category, priority)
                showAdminComposer = false
            },
            onDismiss = { showAdminComposer = false }
        )
    }
}

@Composable
private fun AdminAnnouncementDialog(
    onPublish: (title: String, message: String, category: String, priority: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("GENERAL") }
    var priority by remember { mutableStateOf("HIGH") }

    val categories = listOf("GENERAL", "TOURNAMENT", "LIVE", "MAINTENANCE", "URGENT")
    val priorities = listOf("HIGH", "NORMAL")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish Admin Push Alert") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Headline") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_push_title_input")
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Broadcast Message") },
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_push_message_input")
                )
                Text("Category", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Text("Priority", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    priorities.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(title, message, category, priority) },
                enabled = title.trim().isNotEmpty() && message.trim().isNotEmpty(),
                modifier = Modifier.testTag("admin_push_publish_button")
            ) {
                Text("Send Push")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
