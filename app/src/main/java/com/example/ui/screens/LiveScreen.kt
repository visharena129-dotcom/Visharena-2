package com.example.ui.screens

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Broadcast
import com.example.data.model.BroadcastMode
import com.example.data.model.BroadcastStatus
import com.example.data.model.ContentVisibility
import com.example.data.model.Game
import com.example.data.model.UiState
import com.example.data.remote.CloudinaryMediaType
import com.example.data.remote.CloudinaryUploader
import com.example.data.remote.PrivateUnlockResult
import com.example.service.AgoraManager
import com.example.service.ScreenBroadcastService
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.ArenaBannerArt
import com.example.ui.components.ArenaEmptyState
import com.example.ui.components.ArenaErrorState
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.MediaSelectorSheet
import com.example.ui.components.QrCameraScannerBox
import com.example.ui.components.QrCodeDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.LiveViewModel
import com.example.util.GalleryCategory
import com.example.util.QrCodeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LiveScreen(
    viewModel: LiveViewModel,
    initialTab: Int = 0,
    prefillTournamentId: String = "",
    prefillMatchId: String = "",
    onOpenBroadcast: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onRegisterGameClick: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 5)) }
    val tabs = listOf("Discover", "Following", "Games", "Private", "Go Live", "My Streams")

    val publicState by viewModel.publicBroadcasts.collectAsStateWithLifecycle()
    val myState by viewModel.myBroadcasts.collectAsStateWithLifecycle()
    val privateBroadcasts by viewModel.privateAuthorizedBroadcasts.collectAsStateWithLifecycle()
    val followingUids by viewModel.followingUids.collectAsStateWithLifecycle()
    val games by viewModel.games.collectAsStateWithLifecycle()

    var createdPrivateCode by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    var isRegeneratingQr by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("LIVE ARENA", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Watch gameplay or start broadcasting",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { selectedTab = 4 },
                colors = ButtonDefaults.buttonColors(containerColor = CyberCrimson, contentColor = Color.White),
                modifier = Modifier.testTag("live_header_go_live")
            ) {
                Icon(Icons.Default.Sensors, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Go Live")
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, maxLines = 1) },
                    modifier = Modifier.testTag("live_subtab_$index")
                )
            }
        }

        when (selectedTab) {
            0 -> BroadcastFeedList(
                state = publicState,
                games = games,
                emptyTitle = "No public streams live",
                emptySubtitle = "Launch a public broadcast in Go Live or unlock a private room with a Stream Code.",
                onGoLive = { selectedTab = 4 },
                onOpenBroadcast = onOpenBroadcast
            )

            1 -> {
                val filteredState = when (val s = publicState) {
                    is UiState.Success -> UiState.Success(s.data.filter { it.hostUid in followingUids })
                    else -> s
                }
                BroadcastFeedList(
                    state = filteredState,
                    games = games,
                    emptyTitle = "No streams from players you follow",
                    emptySubtitle = "Follow streamers from Discover or Tournaments to see their live & recorded streams here.",
                    onGoLive = { selectedTab = 0 },
                    onOpenBroadcast = onOpenBroadcast
                )
            }

            2 -> BrowseGamesLiveTab(
                games = games,
                publicState = publicState,
                onOpenBroadcast = onOpenBroadcast,
                onRegisterGame = onRegisterGameClick
            )

            3 -> PrivateAccessTab(
                authorizedPrivate = privateBroadcasts,
                onUnlockCode = { code ->
                    viewModel.unlockPrivateCode(code) { result ->
                        when (result) {
                            is PrivateUnlockResult.BroadcastUnlocked -> {
                                Toast.makeText(context, "Unlocked: ${result.title}", Toast.LENGTH_SHORT).show()
                                onOpenBroadcast(result.broadcastId)
                            }
                            is PrivateUnlockResult.TournamentUnlocked -> {
                                Toast.makeText(context, "Unlocked tournament: ${result.title}", Toast.LENGTH_SHORT).show()
                                onOpenTournament(result.tournamentId)
                            }
                        }
                    }
                },
                onOpenBroadcast = onOpenBroadcast
            )

            4 -> GoLiveStudioTab(
                games = games,
                prefillTournamentId = prefillTournamentId,
                prefillMatchId = prefillMatchId,
                onRegisterGameClick = onRegisterGameClick,
                onStartBroadcast = { title, desc, game, vis, mode, mic, cam, cover, status, videoUrl, durationSec ->
                    viewModel.startOrScheduleBroadcast(
                        title = title,
                        description = desc,
                        game = game,
                        visibility = vis,
                        mode = mode,
                        micEnabled = mic,
                        facecamEnabled = cam,
                        coverKey = cover,
                        status = status,
                        tournamentId = prefillTournamentId,
                        matchId = prefillMatchId,
                        videoUrl = videoUrl,
                        recordingDurationSec = durationSec
                    ) { broadcastId, privateCode ->
                        if (privateCode != null) {
                            createdPrivateCode = Triple(broadcastId, privateCode, true)
                        } else if (status == BroadcastStatus.LIVE || status == BroadcastStatus.RECORDED) {
                            onOpenBroadcast(broadcastId)
                        } else {
                            selectedTab = 5
                        }
                    }
                }
            )

            5 -> MyBroadcastsTab(
                state = myState,
                onOpenBroadcast = onOpenBroadcast,
                onUpdateStatus = { b, newStatus ->
                    if (newStatus != BroadcastStatus.LIVE) {
                        ScreenBroadcastService.stop(context)
                    }
                    viewModel.updateBroadcastStatus(b.id, newStatus, if (newStatus == BroadcastStatus.RECORDED) 180L else 0L)
                    if (newStatus == BroadcastStatus.LIVE) onOpenBroadcast(b.id)
                },
                onAttachVodVideo = { broadcastId, url, durationSec ->
                    viewModel.attachRecordedVideo(broadcastId, url, durationSec)
                },
                onShowPrivateQr = { b ->
                    viewModel.loadPrivateCodeForBroadcast(b) { code ->
                        createdPrivateCode = Triple(b.id, code, false)
                    }
                }
            )
        }
    }

    createdPrivateCode?.let { (bId, code, openOnDismiss) ->
        val matchingBroadcast = (myState as? UiState.Success)?.data?.firstOrNull { it.id == bId }
        QrCodeDialog(
            title = matchingBroadcast?.title ?: "Private Stream Ready",
            accessCode = code,
            onDismiss = {
                createdPrivateCode = null
                if (openOnDismiss) onOpenBroadcast(bId)
            },
            onRegenerate = matchingBroadcast?.let { b ->
                {
                    isRegeneratingQr = true
                    viewModel.regeneratePrivateCodeForBroadcast(b) { newCode ->
                        createdPrivateCode = Triple(bId, newCode, openOnDismiss)
                        isRegeneratingQr = false
                    }
                }
            },
            isBusy = isRegeneratingQr
        )
    }
}

@Composable
private fun BroadcastFeedList(
    state: UiState<List<Broadcast>>,
    games: List<Game>,
    emptyTitle: String,
    emptySubtitle: String,
    onGoLive: () -> Unit,
    onOpenBroadcast: (String) -> Unit
) {
    var selectedGameFilter by remember { mutableStateOf("ALL") }
    var statusFilter by remember { mutableStateOf("ALL") }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = statusFilter == "ALL",
                    onClick = { statusFilter = "ALL" },
                    label = { Text("All") }
                )
            }
            item {
                FilterChip(
                    selected = statusFilter == "LIVE",
                    onClick = { statusFilter = "LIVE" },
                    label = { Text("Live Now") }
                )
            }
            item {
                FilterChip(
                    selected = statusFilter == "RECORDED",
                    onClick = { statusFilter = "RECORDED" },
                    label = { Text("Recorded") }
                )
            }
            items(games, key = { it.id }) { g ->
                FilterChip(
                    selected = selectedGameFilter == g.id,
                    onClick = { selectedGameFilter = if (selectedGameFilter == g.id) "ALL" else g.id },
                    label = { Text(g.name) }
                )
            }
        }

        when (state) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = ElectricCyan)
            }
            is UiState.Error -> Box(Modifier.padding(16.dp)) {
                ArenaErrorState(state.message)
            }
            is UiState.Success -> {
                val filtered = state.data.filter { b ->
                    val matchesGame = selectedGameFilter == "ALL" || b.gameId == selectedGameFilter
                    val matchesStatus = when (statusFilter) {
                        "LIVE" -> b.status == BroadcastStatus.LIVE.name
                        "RECORDED" -> b.status == BroadcastStatus.RECORDED.name
                        else -> b.status == BroadcastStatus.LIVE.name || b.status == BroadcastStatus.RECORDED.name
                    }
                    matchesGame && matchesStatus
                }
                if (filtered.isEmpty()) {
                    Box(Modifier.padding(16.dp)) {
                        ArenaEmptyState(
                            title = emptyTitle,
                            subtitle = emptySubtitle,
                            actionLabel = "Go Live",
                            onAction = onGoLive
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { broadcast ->
                            BroadcastCard(broadcast = broadcast, onClick = { onOpenBroadcast(broadcast.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseGamesLiveTab(
    games: List<Game>,
    publicState: UiState<List<Broadcast>>,
    onOpenBroadcast: (String) -> Unit,
    onRegisterGame: () -> Unit
) {
    var activeGameId by remember { mutableStateOf<String?>(null) }
    val broadcasts = (publicState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Games Directory", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onRegisterGame, modifier = Modifier.testTag("live_register_game_button")) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Register Game")
                }
            }
        }
        items(games, key = { it.id }) { game ->
            val gameLiveCount = broadcasts.count { it.gameId == game.id && it.status == BroadcastStatus.LIVE.name }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { activeGameId = if (activeGameId == game.id) null else game.id },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ArenaBannerArt(coverKey = game.coverKey, modifier = Modifier.size(64.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(game.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${game.category} • ${game.supportedPlatform}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = if (gameLiveCount > 0) "$gameLiveCount LIVE" else "Browse",
                        color = if (gameLiveCount > 0) CyberCrimson else ElectricCyan
                    )
                }
            }
            if (activeGameId == game.id) {
                val matching = broadcasts.filter { it.gameId == game.id }
                Column(
                    modifier = Modifier.padding(start = 12.dp, top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (matching.isEmpty()) {
                        Text(
                            "No active streams for ${game.name} yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        matching.forEach { b ->
                            BroadcastCard(broadcast = b, onClick = { onOpenBroadcast(b.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivateAccessTab(
    authorizedPrivate: List<Broadcast>,
    onUnlockCode: (String) -> Unit,
    onOpenBroadcast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var streamCode by remember { mutableStateOf("") }
    var scannerOpen by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scannerOpen = true
        } else {
            Toast.makeText(context, "Camera permission needed to scan QR code", Toast.LENGTH_SHORT).show()
        }
    }

    val qrImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    QrCodeUtils.decodeFromUri(context, uri)
                }
                if (!decoded.isNullOrBlank()) {
                    streamCode = decoded
                    onUnlockCode(decoded)
                } else {
                    Toast.makeText(context, "No valid Vish Arena QR found in image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = TrophyGold)
                        Text("Join Private Game or Tourney", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        "Private broadcasts and tournaments are hidden from public feeds. Enter the Stream Code, paste from clipboard, or scan a QR pass to unlock.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = streamCode,
                        onValueChange = { streamCode = it.uppercase() },
                        label = { Text("Stream / Access Code (e.g. LIVE4K9M)") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clipText = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                    val extracted = QrCodeUtils.extractAccessCode(clipText)
                                    if (!extracted.isNullOrBlank()) {
                                        streamCode = extracted
                                    } else {
                                        Toast.makeText(context, "Clipboard has no valid access code", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.testTag("paste_private_code_button")
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "Paste access code")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("private_code_input")
                    )
                    Button(
                        onClick = { onUnlockCode(streamCode) },
                        enabled = streamCode.trim().length >= 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("unlock_private_code_button")
                    ) {
                        Text("Join Private Room", fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) scannerOpen = !scannerOpen
                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scan_qr_camera_button")
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (scannerOpen) "Close Scanner" else "Scan QR")
                        }
                        OutlinedButton(
                            onClick = {
                                qrImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("decode_qr_photo_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("QR from Photo")
                        }
                    }

                    if (scannerOpen) {
                        QrCameraScannerBox(
                            onDetected = { code ->
                                scannerOpen = false
                                streamCode = code
                                onUnlockCode(code)
                            }
                        )
                    }
                }
            }
        }

        if (authorizedPrivate.isNotEmpty()) {
            item {
                Text("Unlocked Private Broadcasts", style = MaterialTheme.typography.titleMedium)
            }
            items(authorizedPrivate, key = { it.id }) { b ->
                BroadcastCard(broadcast = b, onClick = { onOpenBroadcast(b.id) })
            }
        }
    }
}

@Composable
private fun GoLiveStudioTab(
    games: List<Game>,
    prefillTournamentId: String,
    prefillMatchId: String,
    onRegisterGameClick: () -> Unit,
    onStartBroadcast: (
        title: String,
        description: String,
        game: Game,
        visibility: ContentVisibility,
        mode: BroadcastMode,
        micEnabled: Boolean,
        facecamEnabled: Boolean,
        coverKey: String,
        status: BroadcastStatus,
        videoUrl: String?,
        recordingDurationSec: Long
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedGame by remember(games) { mutableStateOf(games.firstOrNull()) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf(ContentVisibility.PUBLIC) }
    var mode by remember { mutableStateOf(BroadcastMode.SCREEN_FACECAM) }
    var micEnabled by remember { mutableStateOf(true) }
    var facecamEnabled by remember { mutableStateOf(true) }
    var coverKey by remember { mutableStateOf("banner_esports_2") }
    var publishStatus by remember { mutableStateOf(BroadcastStatus.LIVE) }
    var uploadedVideoUrl by remember { mutableStateOf<String?>(null) }
    var uploadedDurationSec by remember { mutableLongStateOf(0L) }
    var isVideoUploading by remember { mutableStateOf(false) }
    var videoUploadProgress by remember { mutableFloatStateOf(0f) }
    var videoUploadError by remember { mutableStateOf<String?>(null) }
    var showMediaSheet by remember { mutableStateOf(false) }

    val pendingLaunch = remember { mutableStateOf<(() -> Unit)?>(null) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isVideoUploading = true
            videoUploadProgress = 0.05f
            videoUploadError = null
            scope.launch {
                CloudinaryUploader.uploadMedia(
                    context = context,
                    uri = uri,
                    mediaType = CloudinaryMediaType.VIDEO,
                    folder = "vish_arena/videos",
                    onProgress = { videoUploadProgress = it }
                ).onSuccess { result ->
                    isVideoUploading = false
                    uploadedVideoUrl = result.secureUrl
                    uploadedDurationSec = result.durationSec.coerceAtLeast(1L)
                    Toast.makeText(context, "Video uploaded to Cloudinary!", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    isVideoUploading = false
                    videoUploadError = err.localizedMessage ?: "Video upload failed"
                }
            }
        }
    }

    val mediaPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val needsCam = mode != BroadcastMode.SCREEN && facecamEnabled
        val camOk = !needsCam || grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val micOk = !micEnabled || grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!camOk || !micOk) {
            Toast.makeText(context, "Camera/Mic permissions denied; continuing with available inputs.", Toast.LENGTH_SHORT).show()
        }
        pendingLaunch.value?.invoke()
        pendingLaunch.value = null
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            val agoraReady = AgoraManager.isConfigured()
            Surface(
                color = if (agoraReady) LiveEmerald.copy(alpha = 0.14f) else TrophyGold.copy(alpha = 0.14f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (agoraReady) Icons.Default.CheckCircle else Icons.Default.Sensors,
                        contentDescription = null,
                        tint = if (agoraReady) LiveEmerald else TrophyGold
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (agoraReady) "Agora Live Engine Ready" else "Agora Live Setup Required",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (agoraReady) LiveEmerald else TrophyGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (agoraReady) {
                                "Real-time screen share & camera broadcasting active via Agora RTC."
                            } else {
                                "Add AGORA_APP_ID in AI Studio Secrets to broadcast live video & screen share."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        if (prefillTournamentId.isNotBlank()) {
            item {
                Surface(
                    color = TrophyGold.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Linking stream directly to Tournament Match ($prefillMatchId)",
                        style = MaterialTheme.typography.labelLarge,
                        color = TrophyGold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("1. Select Game", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onRegisterGameClick) {
                    Text("+ Register Game", color = ElectricCyan)
                }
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

        item {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Broadcast Title") },
                placeholder = { Text("e.g. Ranked Scrims & Finals Push") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("go_live_title_input")
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Stream Description (optional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Text("2. Stream Cover Thumbnail", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            ArenaBannerArt(
                coverKey = coverKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clickable { showMediaSheet = true }
            ) {
                FilledTonalButton(
                    onClick = { showMediaSheet = true },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .testTag("go_live_pick_cover_button")
                ) {
                    Text("Change Thumbnail")
                }
            }
        }

        item {
            Text("3. Broadcast Mode & Hardware", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModeChip("Screen", Icons.Default.ScreenShare, mode == BroadcastMode.SCREEN, Modifier.weight(1f)) {
                    mode = BroadcastMode.SCREEN
                }
                ModeChip("Screen+Cam", Icons.Default.Sensors, mode == BroadcastMode.SCREEN_FACECAM, Modifier.weight(1f)) {
                    mode = BroadcastMode.SCREEN_FACECAM
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModeChip("Camera", Icons.Default.Videocam, mode == BroadcastMode.CAMERA, Modifier.weight(1f)) {
                    mode = BroadcastMode.CAMERA
                }
                ModeChip("Cam Only", Icons.Default.CameraAlt, mode == BroadcastMode.CAMERA_ONLY, Modifier.weight(1f)) {
                    mode = BroadcastMode.CAMERA_ONLY
                }
            }
            Spacer(Modifier.height(8.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Mic, contentDescription = null, tint = ElectricCyan)
                            Text("Enable Microphone Audio")
                        }
                        Switch(checked = micEnabled, onCheckedChange = { micEnabled = it })
                    }
                    if (mode != BroadcastMode.SCREEN) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Videocam, contentDescription = null, tint = ElectricCyan)
                                Text("Enable Facecam Overlay")
                            }
                            Switch(checked = facecamEnabled, onCheckedChange = { facecamEnabled = it })
                        }
                    }
                }
            }
        }

        item {
            Text("4. Visibility & Publish Mode", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = visibility == ContentVisibility.PUBLIC,
                    onClick = { visibility = ContentVisibility.PUBLIC },
                    leadingIcon = { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Public Feed") }
                )
                FilterChip(
                    selected = visibility == ContentVisibility.PRIVATE,
                    onClick = { visibility = ContentVisibility.PRIVATE },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Private (Code + QR)") }
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = publishStatus == BroadcastStatus.LIVE,
                    onClick = { publishStatus = BroadcastStatus.LIVE },
                    label = { Text("Go Live") }
                )
                FilterChip(
                    selected = publishStatus == BroadcastStatus.SCHEDULED,
                    onClick = { publishStatus = BroadcastStatus.SCHEDULED },
                    label = { Text("Schedule") }
                )
                FilterChip(
                    selected = publishStatus == BroadcastStatus.RECORDED,
                    onClick = { publishStatus = BroadcastStatus.RECORDED },
                    label = { Text("Upload Video") }
                )
            }

            if (publishStatus == BroadcastStatus.RECORDED) {
                Spacer(Modifier.height(10.dp))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Gameplay Highlight / VOD Video", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Upload an MP4/MOV gameplay replay via Cloudinary (up to 100 MB).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                videoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            enabled = !isVideoUploading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_vod_video_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when {
                                    isVideoUploading -> "Uploading Video ${(videoUploadProgress * 100).toInt()}%..."
                                    !uploadedVideoUrl.isNullOrBlank() -> "Replace Video (${uploadedDurationSec}s)"
                                    else -> "Select & Upload Video"
                                }
                            )
                        }
                        if (isVideoUploading) {
                            LinearProgressIndicator(
                                progress = { videoUploadProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = ElectricCyan
                            )
                        }
                        if (!uploadedVideoUrl.isNullOrBlank()) {
                            StatusPill("Video Ready on Cloudinary (${uploadedDurationSec}s)", LiveEmerald)
                        }
                        if (!videoUploadError.isNullOrBlank()) {
                            Text(
                                videoUploadError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        item {
            val isVodMode = publishStatus == BroadcastStatus.RECORDED
            val canPublish = title.trim().length >= 3 &&
                selectedGame != null &&
                !isVideoUploading &&
                (!isVodMode || !uploadedVideoUrl.isNullOrBlank())
            Button(
                onClick = {
                    val game = selectedGame ?: return@Button
                    val launchAction = {
                        onStartBroadcast(
                            title,
                            description,
                            game,
                            visibility,
                            mode,
                            micEnabled,
                            facecamEnabled,
                            coverKey,
                            publishStatus,
                            if (isVodMode) uploadedVideoUrl else null,
                            if (isVodMode) uploadedDurationSec else 0L
                        )
                    }
                    if (publishStatus != BroadcastStatus.LIVE) {
                        launchAction()
                    } else {
                        pendingLaunch.value = launchAction
                        val perms = buildList {
                            if (micEnabled) add(Manifest.permission.RECORD_AUDIO)
                            if (mode != BroadcastMode.SCREEN && facecamEnabled) add(Manifest.permission.CAMERA)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        if (perms.isNotEmpty()) {
                            mediaPermissionsLauncher.launch(perms.toTypedArray())
                        } else {
                            pendingLaunch.value = null
                            launchAction()
                        }
                    }
                },
                enabled = canPublish,
                colors = ButtonDefaults.buttonColors(
                    containerColor = when (publishStatus) {
                        BroadcastStatus.LIVE -> CyberCrimson
                        BroadcastStatus.RECORDED -> LiveEmerald
                        else -> ElectricCyan
                    },
                    contentColor = if (publishStatus == BroadcastStatus.LIVE) Color.White else Color(0xFF001F26)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("start_broadcast_button")
            ) {
                Text(
                    when (publishStatus) {
                        BroadcastStatus.SCHEDULED -> "Schedule Broadcast"
                        BroadcastStatus.RECORDED -> "Publish Video Replay"
                        else -> "Go Live Now"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showMediaSheet) {
        MediaSelectorSheet(
            title = "Broadcast Cover Image",
            category = GalleryCategory.BANNER,
            selectedKey = coverKey,
            onSelectAssetKey = { coverKey = it },
            onSelectCustomUri = { coverKey = it.toString() },
            onDismiss = { showMediaSheet = false }
        )
    }
}

@Composable
private fun ModeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = modifier
    )
}

@Composable
private fun MyBroadcastsTab(
    state: UiState<List<Broadcast>>,
    onOpenBroadcast: (String) -> Unit,
    onUpdateStatus: (Broadcast, BroadcastStatus) -> Unit,
    onAttachVodVideo: (broadcastId: String, videoUrl: String, durationSec: Long) -> Unit,
    onShowPrivateQr: (Broadcast) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var statusFilter by remember { mutableStateOf("ALL") }
    var uploadingTargetId by remember { mutableStateOf<String?>(null) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }

    val vodPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetId = uploadingTargetId
        if (uri != null && targetId != null) {
            uploadProgress = 0.05f
            scope.launch {
                CloudinaryUploader.uploadMedia(
                    context = context,
                    uri = uri,
                    mediaType = CloudinaryMediaType.VIDEO,
                    folder = "vish_arena/videos",
                    onProgress = { uploadProgress = it }
                ).onSuccess { result ->
                    uploadingTargetId = null
                    onAttachVodVideo(targetId, result.secureUrl, result.durationSec.coerceAtLeast(1L))
                }.onFailure { err ->
                    uploadingTargetId = null
                    Toast.makeText(
                        context,
                        err.localizedMessage ?: "Failed to upload VOD video",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            uploadingTargetId = null
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("ALL", "LIVE", "SCHEDULED", "ENDED", "RECORDED").forEach { st ->
                item {
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st) }
                    )
                }
            }
        }
        when (state) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = ElectricCyan)
            }
            is UiState.Error -> Box(Modifier.padding(16.dp)) { ArenaErrorState(state.message) }
            is UiState.Success -> {
                val filtered = state.data.filter { statusFilter == "ALL" || it.status == statusFilter }
                if (filtered.isEmpty()) {
                    Box(Modifier.padding(16.dp)) {
                        ArenaEmptyState(
                            title = "No broadcasts here",
                            subtitle = "Your active, scheduled, ended, and recorded streams will appear here."
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { b ->
                            val isThisUploading = uploadingTargetId == b.id
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenBroadcast(b.id) }
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(b.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                        StatusPill(
                                            b.status,
                                            when (b.status) {
                                                BroadcastStatus.LIVE.name -> CyberCrimson
                                                BroadcastStatus.RECORDED.name -> LiveEmerald
                                                BroadcastStatus.SCHEDULED.name -> TrophyGold
                                                else -> ElectricCyan
                                            }
                                        )
                                    }
                                    Text(
                                        "${b.gameName} • ${b.visibility} • ${b.broadcastMode}" +
                                            if (!b.videoUrl.isNullOrBlank()) " • Video VOD" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isThisUploading) {
                                        LinearProgressIndicator(
                                            progress = { uploadProgress },
                                            modifier = Modifier.fillMaxWidth(),
                                            color = ElectricCyan
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (b.status == BroadcastStatus.SCHEDULED.name) {
                                            Button(onClick = { onUpdateStatus(b, BroadcastStatus.LIVE) }) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Go Live")
                                            }
                                        }
                                        if (b.status == BroadcastStatus.LIVE.name) {
                                            FilledTonalButton(onClick = { onUpdateStatus(b, BroadcastStatus.RECORDED) }) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("End & Save VOD")
                                            }
                                            OutlinedButton(onClick = { onUpdateStatus(b, BroadcastStatus.ENDED) }) {
                                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("End")
                                            }
                                        } else {
                                            FilledTonalButton(
                                                onClick = {
                                                    uploadingTargetId = b.id
                                                    vodPickerLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                                    )
                                                },
                                                enabled = uploadingTargetId == null
                                            ) {
                                                Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (isThisUploading) "${(uploadProgress * 100).toInt()}%" else "Upload VOD")
                                            }
                                        }
                                        TextButton(onClick = { onOpenBroadcast(b.id) }) {
                                            Text("Open Room")
                                        }
                                    }
                                    if (b.visibility == ContentVisibility.PRIVATE.name) {
                                        OutlinedButton(
                                            onClick = { onShowPrivateQr(b) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("my_stream_qr_${b.id}")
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
                }
            }
        }
    }
}

@Composable
fun BroadcastCard(
    broadcast: Broadcast,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("broadcast_card_${broadcast.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            ArenaBannerArt(
                coverKey = broadcast.coverKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (broadcast.status == BroadcastStatus.LIVE.name) {
                        LivePulseBadge(viewerCount = broadcast.viewerCount)
                    } else {
                        StatusPill(broadcast.status, LiveEmerald)
                    }
                    if (broadcast.visibility == ContentVisibility.PRIVATE.name) {
                        StatusPill("PRIVATE", TrophyGold)
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ArenaAvatar(
                    assetKey = broadcast.hostAvatarKey,
                    photoUrl = null,
                    displayName = broadcast.hostUsername,
                    size = 40.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        broadcast.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "@${broadcast.hostUsername} • ${broadcast.gameName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(onClick = onClick) {
                    Text(if (broadcast.status == BroadcastStatus.LIVE.name) "Watch" else "Replay")
                }
            }
        }
    }
}
