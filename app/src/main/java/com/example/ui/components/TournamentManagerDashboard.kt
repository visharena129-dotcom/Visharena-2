package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.screens.ManagerSection
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.ManagerActivityItem
import com.example.ui.viewmodel.ManagerDashboardStats
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ManagerQuickAction(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean,
    val onClick: () -> Unit
)

/**
 * Dedicated Tournament Manager Dashboard displaying real-time Firestore statistics
 * (total tournaments, active matches, pending registrations, and portfolio metrics)
 * alongside quick-action controls for core organizer workflows.
 */
@Composable
fun TournamentManagerDashboard(
    stats: ManagerDashboardStats,
    activities: List<ManagerActivityItem>,
    canCreate: Boolean,
    canScanCheckIn: Boolean,
    onCreateTournament: () -> Unit,
    onOpenCheckInScanner: () -> Unit,
    onExportCsv: () -> Unit,
    onNavigateSection: (ManagerSection) -> Unit,
    onOpenTournament: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFmt = remember { SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()) }
    val activeMatchesCount = stats.liveMatches + stats.scheduledMatches

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tournament_manager_dashboard"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Real-Time Overview", style = MaterialTheme.typography.titleLarge)
                StatusPill("LIVE FIRESTORE", LiveEmerald)
            }
        }

        // Primary spotlight metrics requested by organizers
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpotlightStatCard(
                    title = "Total Tournaments",
                    value = stats.totalTournaments,
                    subtitle = "${stats.activeTournaments} active • ${stats.upcomingTournaments} upcoming",
                    accent = ElectricCyan,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mgr_stat_total_tournaments")
                )
                SpotlightStatCard(
                    title = "Active Matches",
                    value = activeMatchesCount,
                    subtitle = "${stats.liveMatches} live • ${stats.scheduledMatches} queued",
                    accent = CyberCrimson,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mgr_stat_active_matches")
                )
                SpotlightStatCard(
                    title = "Pending Regs",
                    value = stats.pendingApplications,
                    subtitle = "${stats.registeredTeams + stats.registeredPlayers} total entries",
                    accent = TrophyGold,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mgr_stat_pending_registrations")
                )
            }
        }

        // Detailed real-time breakdown grid
        item {
            val kpis = listOf(
                Triple("Drafts", stats.draftTournaments, TrophyGold),
                Triple("Approvals", stats.pendingApprovals, TrophyGold),
                Triple("Completed", stats.completedTournaments, LiveEmerald),
                Triple("Teams", stats.registeredTeams, ElectricCyan),
                Triple("Players", stats.registeredPlayers, ElectricCyan),
                Triple("Finished", stats.completedMatches, LiveEmerald),
                Triple("Live Now", stats.liveMatches, CyberCrimson),
                Triple("Scheduled", stats.scheduledMatches, ElectricCyan),
                Triple("Open Disputes", stats.openDisputes, CyberCrimson)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                kpis.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { (label, count, accent) ->
                            Card(
                                modifier = Modifier.weight(1f),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        count.toString(),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        item {
            Text("Quick Actions", style = MaterialTheme.typography.titleLarge)
        }
        item {
            val actions = listOf(
                ManagerQuickAction("Create Tournament", Icons.Default.AddCircleOutline, canCreate, onCreateTournament),
                ManagerQuickAction("Scan Check-In", Icons.Default.QrCodeScanner, canScanCheckIn, onOpenCheckInScanner),
                ManagerQuickAction("Export CSV", Icons.Default.Download, true, onExportCsv),
                ManagerQuickAction("Manage Tournaments", Icons.Default.EmojiEvents, true) {
                    onNavigateSection(ManagerSection.MY_TOURNAMENTS)
                },
                ManagerQuickAction("Manage Registrations", Icons.Default.HowToReg, true) {
                    onNavigateSection(ManagerSection.REGISTRATIONS)
                },
                ManagerQuickAction("Manage Teams", Icons.Default.Groups, true) {
                    onNavigateSection(ManagerSection.TEAMS_PLAYERS)
                },
                ManagerQuickAction("Create Fixtures", Icons.Default.AutoAwesome, true) {
                    onNavigateSection(ManagerSection.FIXTURES_MATCHES)
                },
                ManagerQuickAction("Open Live Center", Icons.Default.Sensors, true) {
                    onNavigateSection(ManagerSection.LIVE_CENTER)
                },
                ManagerQuickAction("Send Announcement", Icons.Default.Campaign, true) {
                    onNavigateSection(ManagerSection.ANNOUNCEMENTS)
                }
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actions.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { qa ->
                            FilledTonalButton(
                                onClick = qa.onClick,
                                enabled = qa.enabled,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("mgr_qa_${qa.label.lowercase().replace(" ", "_").replace("-", "_")}")
                            ) {
                                Icon(qa.icon, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    qa.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Recent Activities (${activities.size})", style = MaterialTheme.typography.titleLarge)
        }
        if (activities.isEmpty()) {
            item {
                ArenaEmptyState(
                    title = "No organizer activity yet",
                    subtitle = "Create a tournament to start receiving registrations, fixtures, announcements, and disputes.",
                    actionLabel = if (canCreate) "Create Tournament" else null,
                    onAction = if (canCreate) onCreateTournament else null
                )
            }
        } else {
            items(activities, key = { it.id }) { act ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTournament(act.tournamentId) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(act.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                act.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (act.timestampMs > 0L) {
                                Text(
                                    dateFmt.format(Date(act.timestampMs)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }
                        }
                        StatusPill(
                            act.category,
                            when (act.category) {
                                "DISPUTE" -> CyberCrimson
                                "APPROVED" -> LiveEmerald
                                "ANNOUNCEMENT" -> TrophyGold
                                else -> ElectricCyan
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightStatCard(
    title: String,
    value: Int,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
