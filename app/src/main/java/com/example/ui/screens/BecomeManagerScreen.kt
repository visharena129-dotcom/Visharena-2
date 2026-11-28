package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.data.model.OrganizerActivationMode
import com.example.data.model.OrganizerStatus
import com.example.data.model.safeEnumValueOf
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.TournamentManagerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BecomeManagerScreen(
    viewModel: TournamentManagerViewModel,
    onBack: () -> Unit,
    onActivated: () -> Unit
) {
    val context = LocalContext.current
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val organizerProfile by viewModel.organizerProfile.collectAsStateWithLifecycle()
    val policy by viewModel.organizerPolicy.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()

    var bio by remember(userProfile) { mutableStateOf(userProfile?.bio.orEmpty()) }
    var country by remember { mutableStateOf("Uganda") }
    var contactEmail by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var acceptedTerms by remember { mutableStateOf(false) }
    var acceptedRules by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }

    val emailVerified = remember { viewModel.isCurrentEmailVerified() }
    val profileComplete = (userProfile?.username?.length ?: 0) >= 3 && (userProfile?.displayName?.isNotBlank() == true)
    val activationMode = safeEnumValueOf(policy.activationMode, OrganizerActivationMode.AUTOMATIC)

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_become_manager)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("become_manager_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (organizerProfile != null) {
                val org = organizerProfile!!
                val status = safeEnumValueOf(org.status, OrganizerStatus.PENDING)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = when (status) {
                                        OrganizerStatus.ACTIVE -> Icons.Default.VerifiedUser
                                        OrganizerStatus.PENDING -> Icons.Default.HourglassTop
                                        OrganizerStatus.RESTRICTED -> Icons.Default.WarningAmber
                                        OrganizerStatus.SUSPENDED, OrganizerStatus.REVOKED -> Icons.Default.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = when (status) {
                                        OrganizerStatus.ACTIVE -> LiveEmerald
                                        OrganizerStatus.PENDING, OrganizerStatus.RESTRICTED -> TrophyGold
                                        OrganizerStatus.SUSPENDED, OrganizerStatus.REVOKED -> CyberCrimson
                                    },
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Organizer Status: ${status.name}", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        when (status) {
                                            OrganizerStatus.ACTIVE -> "Your Vish Arena Tournament Manager role is active on your account."
                                            OrganizerStatus.PENDING -> "Your activation request is awaiting Super Admin approval."
                                            OrganizerStatus.RESTRICTED -> "Some organizer privileges are limited; contact Super Admin."
                                            OrganizerStatus.SUSPENDED -> "Organizer privileges are suspended. Read-only archive remains accessible."
                                            OrganizerStatus.REVOKED -> "Organizer privileges have been revoked on this account."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (status == OrganizerStatus.ACTIVE || status == OrganizerStatus.RESTRICTED) {
                                Button(
                                    onClick = onActivated,
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF001F26)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("open_manager_dashboard_from_status")
                                ) {
                                    Text("Open Tournament Manager Dashboard", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ArenaAvatar(
                                assetKey = userProfile?.avatarAssetId,
                                photoUrl = userProfile?.photoUrl,
                                displayName = userProfile?.displayName ?: "Player",
                                size = 54.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(userProfile?.displayName ?: "Vish Arena Player", style = MaterialTheme.typography.titleLarge)
                                Text("@${userProfile?.username ?: "player"} • Linked Account", style = MaterialTheme.typography.bodyMedium, color = ElectricCyan)
                            }
                            StatusPill(
                                label = "MODE: ${activationMode.name}",
                                color = if (activationMode == OrganizerActivationMode.AUTOMATIC) LiveEmerald else TrophyGold
                            )
                        }
                        Text(
                            "One unified role attached to your existing Vish Arena account — no separate login needed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Tournament Manager Responsibilities", style = MaterialTheme.typography.titleLarge)
                        val roles = listOf(
                            "Organizer & Registration" to "Create public/private/unlisted cups, configure waitlists & verify entrants",
                            "Teams, Fixtures & Matches" to "Organize groups, build knockout/league brackets, manage 8 match statuses",
                            "Private Rooms & Live Center" to "Issue timed QR room passes and run simultaneous live match broadcasts",
                            "Results, Moderation & Disputes" to "Verify scores, moderate chat, send targeted alerts & resolve complaints"
                        )
                        roles.forEach { (title, desc) ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(title, style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                                    Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Activation Requirements", style = MaterialTheme.typography.titleMedium)
                        RequirementCheckRow("Complete Vish Arena profile", profileComplete)
                        RequirementCheckRow(
                            if (policy.requireVerifiedEmail) "Verified email (Required)" else "Verified email (Recommended)",
                            emailVerified || !policy.requireVerifiedEmail
                        )
                        RequirementCheckRow("No active suspension", organizerProfile?.status != OrganizerStatus.SUSPENDED.name && organizerProfile?.status != OrganizerStatus.REVOKED.name)
                    }
                }
            }

            if (organizerProfile == null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Organizer Profile & Terms", style = MaterialTheme.typography.titleLarge)
                            if (activationMode == OrganizerActivationMode.INVITE_ONLY && !isAdmin) {
                                Text(
                                    "Self-activation is currently set to Invite-Only. Ask a Vish Arena Super Admin to appoint your account.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TrophyGold
                                )
                            } else {
                                OutlinedTextField(
                                    value = bio,
                                    onValueChange = { bio = it },
                                    label = { Text("Organizer Bio / Organization") },
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth().testTag("org_activation_bio")
                                )
                                OutlinedTextField(
                                    value = country,
                                    onValueChange = { country = it },
                                    label = { Text("Country / Region") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("org_activation_country")
                                )
                                OutlinedTextField(
                                    value = contactEmail,
                                    onValueChange = { contactEmail = it },
                                    label = { Text("Organizer Contact Email *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("org_activation_email")
                                )
                                OutlinedTextField(
                                    value = contactPhone,
                                    onValueChange = { contactPhone = it },
                                    label = { Text("Contact Phone / Discord Handle") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("org_activation_phone")
                                )
                                HorizontalDivider()
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = acceptedTerms,
                                        onCheckedChange = { acceptedTerms = it },
                                        modifier = Modifier.testTag("org_accept_terms_checkbox")
                                    )
                                    Text(
                                        "I accept the Vish Arena Organizer Terms & Code of Fair Play",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = acceptedRules,
                                        onCheckedChange = { acceptedRules = it },
                                        modifier = Modifier.testTag("org_accept_rules_checkbox")
                                    )
                                    Text(
                                        "I agree to verify match results honestly and enforce dispute rules",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                Button(
                                    onClick = {
                                        isSubmitting = true
                                        viewModel.submitSelfActivation(
                                            organizerBio = bio,
                                            country = country,
                                            contactEmail = contactEmail,
                                            contactPhone = contactPhone,
                                            acceptedTerms = acceptedTerms,
                                            acceptedRules = acceptedRules
                                        ) { status ->
                                            isSubmitting = false
                                            if (status == OrganizerStatus.ACTIVE) {
                                                onActivated()
                                            }
                                        }
                                    },
                                    enabled = !isSubmitting && acceptedTerms && acceptedRules && contactEmail.contains("@"),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF001F26)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("submit_become_manager_button")
                                ) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            isSubmitting -> "Activating..."
                                            activationMode == OrganizerActivationMode.AUTOMATIC -> "Activate Tournament Manager"
                                            else -> "Submit Organizer Application"
                                        },
                                        fontWeight = FontWeight.Bold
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

@Composable
private fun RequirementCheckRow(label: String, satisfied: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (satisfied) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = if (satisfied) LiveEmerald else TrophyGold,
            modifier = Modifier.size(18.dp)
        )
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
