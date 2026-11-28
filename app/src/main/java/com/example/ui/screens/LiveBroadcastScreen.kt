package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Broadcast
import com.example.data.model.BroadcastMode
import com.example.data.model.BroadcastStatus
import com.example.data.model.ContentVisibility
import com.example.data.model.LiveChatMessage
import com.example.data.remote.CloudinaryMediaType
import com.example.data.remote.CloudinaryUploader
import com.example.service.AgoraManager
import com.example.service.AgoraStreamState
import com.example.service.ConnectionStatus
import com.example.service.NetworkQuality
import com.example.service.ScreenBroadcastService
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.ArenaBannerArt
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.QrCodeDialog
import com.example.ui.components.ReportDialog
import com.example.ui.components.RtcVideoView
import com.example.ui.components.StatusPill
import com.example.ui.components.normalizeMediaUrl
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.ui.viewmodel.LiveViewModel
import io.agora.rtc2.video.VideoCanvas
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveBroadcastScreen(
    broadcastId: String,
    currentUserId: String,
    viewModel: LiveViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val broadcast by viewModel.selectedBroadcast.collectAsStateWithLifecycle()
    val chatMessages by viewModel.liveChatMessages.collectAsStateWithLifecycle()
    val followingUids by viewModel.followingUids.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()

    val agoraManager = remember { AgoraManager() }
    val agoraState by agoraManager.streamState.collectAsStateWithLifecycle()

    var isLandscape by remember { mutableStateOf(false) }
    var chatInput by remember { mutableStateOf("") }
    var showReportDialog by remember { mutableStateOf(false) }
    var privateQrCode by remember { mutableStateOf<String?>(null) }
    var isRegeneratingQr by remember { mutableStateOf(false) }
    var isUploadingVod by remember { mutableStateOf(false) }
    var vodUploadProgress by remember { mutableFloatStateOf(0f) }

    var hasCamPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionsRequested by remember(broadcastId) { mutableStateOf(false) }

    val mediaPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCamPermission = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        hasMicPermission = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        broadcast?.let { current ->
            if (current.hostUid == currentUserId && current.status == BroadcastStatus.LIVE.name) {
                agoraManager.setMicEnabled(current.micEnabled && hasMicPermission)
                agoraManager.setCameraEnabled(current.facecamEnabled && hasCamPermission)
            }
        }
    }

    val vodVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val currentId = broadcast?.id
        if (uri != null && !currentId.isNullOrBlank()) {
            isUploadingVod = true
            vodUploadProgress = 0.05f
            scope.launch {
                CloudinaryUploader.uploadMedia(
                    context = context,
                    uri = uri,
                    mediaType = CloudinaryMediaType.VIDEO,
                    folder = "vish_arena/videos",
                    onProgress = { vodUploadProgress = it }
                ).onSuccess { result ->
                    isUploadingVod = false
                    viewModel.attachRecordedVideo(currentId, result.secureUrl, result.durationSec.coerceAtLeast(1L))
                }.onFailure { err ->
                    isUploadingVod = false
                    Toast.makeText(
                        context,
                        err.localizedMessage ?: "Failed to upload VOD video",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    LaunchedEffect(broadcastId) {
        viewModel.selectBroadcast(broadcastId)
        viewModel.joinViewer(broadcastId)
    }

    LaunchedEffect(
        broadcast?.id,
        broadcast?.status,
        broadcast?.hostUid,
        broadcast?.broadcastMode,
        broadcast?.videoUrl
    ) {
        val current = broadcast ?: return@LaunchedEffect
        val isLiveStream = current.status == BroadcastStatus.LIVE.name && current.videoUrl.isNullOrBlank()
        val isHost = current.hostUid == currentUserId
        if (isLiveStream) {
            if (isHost && !permissionsRequested) {
                val missing = buildList {
                    if (!hasMicPermission) add(Manifest.permission.RECORD_AUDIO)
                    if (current.broadcastMode != BroadcastMode.SCREEN.name && !hasCamPermission) {
                        add(Manifest.permission.CAMERA)
                    }
                }
                if (missing.isNotEmpty()) {
                    permissionsRequested = true
                    mediaPermissionsLauncher.launch(missing.toTypedArray())
                }
            }
            val mode = runCatching { BroadcastMode.valueOf(current.broadcastMode) }
                .getOrDefault(BroadcastMode.SCREEN)
            agoraManager.joinChannel(
                context = context,
                channelName = current.agoraChannel,
                isBroadcaster = isHost,
                mode = mode,
                micEnabled = current.micEnabled && hasMicPermission,
                cameraEnabled = current.facecamEnabled && hasCamPermission
            )
        } else {
            agoraManager.leaveChannel()
        }
    }

    LaunchedEffect(broadcast?.micEnabled, hasMicPermission) {
        broadcast?.let { agoraManager.setMicEnabled(it.micEnabled && hasMicPermission) }
    }

    LaunchedEffect(broadcast?.facecamEnabled, hasCamPermission) {
        broadcast?.let { agoraManager.setCameraEnabled(it.facecamEnabled && hasCamPermission) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(broadcastId) {
        onDispose {
            agoraManager.destroy()
            viewModel.leaveViewer(broadcastId)
            viewModel.selectBroadcast(null)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    fun toggleOrientation() {
        isLandscape = !isLandscape
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            if (!isLandscape) {
                TopAppBar(
                    title = { Text(broadcast?.title ?: "Live Arena", maxLines = 1) },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("player_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                        }
                    },
                    actions = {
                        val activeBroadcast = broadcast
                        if (activeBroadcast != null &&
                            (activeBroadcast.hostUid == currentUserId || isAdmin) &&
                            activeBroadcast.visibility == ContentVisibility.PRIVATE.name
                        ) {
                            IconButton(
                                onClick = {
                                    viewModel.loadPrivateCodeForBroadcast(activeBroadcast) { code ->
                                        privateQrCode = code
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_private_qr_button")
                            ) {
                                Icon(
                                    Icons.Default.QrCode2,
                                    contentDescription = "Private QR & Code",
                                    tint = ElectricCyan
                                )
                            }
                        }
                        IconButton(
                            onClick = { showReportDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("player_report_button")
                        ) {
                            Icon(Icons.Default.Flag, contentDescription = "Report broadcast")
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        val current = broadcast
        var timedOutWaiting by remember(broadcastId) { mutableStateOf(false) }
        LaunchedEffect(broadcastId, current == null) {
            if (current == null) {
                timedOutWaiting = false
                delay(5000L)
                timedOutWaiting = true
            } else {
                timedOutWaiting = false
            }
        }
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                if (timedOutWaiting) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Broadcast is unavailable or was ended.",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = onBack,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Go Back")
                        }
                    }
                } else {
                    CircularProgressIndicator(color = ElectricCyan)
                }
            }
        } else {
            val isHost = current.hostUid == currentUserId
            val isFollowing = current.hostUid in followingUids
            val onRequestHostPermissions = {
                val needed = buildList {
                    if (!hasMicPermission) add(Manifest.permission.RECORD_AUDIO)
                    if (current.broadcastMode != BroadcastMode.SCREEN.name && !hasCamPermission) {
                        add(Manifest.permission.CAMERA)
                    }
                }
                if (needed.isNotEmpty()) {
                    mediaPermissionsLauncher.launch(needed.toTypedArray())
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val useSplitLayout = !isLandscape && maxWidth >= 840.dp

                if (useSplitLayout) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .weight(1.35f)
                                .fillMaxHeight()
                        ) {
                            LiveBroadcastStage(
                                broadcast = current,
                                isHost = isHost,
                                hasCamPermission = hasCamPermission,
                                hasMicPermission = hasMicPermission,
                                isLandscape = false,
                                isSplitMode = true,
                                agoraManager = agoraManager,
                                agoraState = agoraState,
                                onRequestPermissions = onRequestHostPermissions,
                                onToggleLandscape = ::toggleOrientation,
                                onBack = onBack
                            )
                            BroadcastControlsBar(
                                current = current,
                                isHost = isHost,
                                isAdmin = isAdmin,
                                isFollowing = isFollowing,
                                agoraManager = agoraManager,
                                agoraState = agoraState,
                                isUploadingVod = isUploadingVod,
                                vodUploadProgress = vodUploadProgress,
                                onToggleLike = { viewModel.likeBroadcast(current.id) },
                                onToggleFollow = { viewModel.toggleFollow(current.hostUid, current.hostUsername) },
                                onToggleMic = { viewModel.updateControls(current.id, micEnabled = !current.micEnabled) },
                                onToggleCam = { viewModel.updateControls(current.id, facecamEnabled = !current.facecamEnabled) },
                                onSaveRecording = {
                                    agoraManager.destroy()
                                    ScreenBroadcastService.stop(context)
                                    viewModel.updateBroadcastStatus(current.id, BroadcastStatus.RECORDED, 240L)
                                },
                                onEndBroadcast = {
                                    agoraManager.destroy()
                                    ScreenBroadcastService.stop(context)
                                    viewModel.updateBroadcastStatus(current.id, BroadcastStatus.ENDED)
                                },
                                onPickVod = {
                                    vodVideoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            )
                        }
                        BroadcastChatPane(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            chatMessages = chatMessages,
                            chatInput = chatInput,
                            onChatInputChange = { chatInput = it },
                            onSendChat = {
                                if (chatInput.isNotBlank()) {
                                    viewModel.sendChat(current, chatInput)
                                    chatInput = ""
                                }
                            }
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        LiveBroadcastStage(
                            broadcast = current,
                            isHost = isHost,
                            hasCamPermission = hasCamPermission,
                            hasMicPermission = hasMicPermission,
                            isLandscape = isLandscape,
                            isSplitMode = false,
                            agoraManager = agoraManager,
                            agoraState = agoraState,
                            onRequestPermissions = onRequestHostPermissions,
                            onToggleLandscape = ::toggleOrientation,
                            onBack = onBack
                        )

                        if (!isLandscape) {
                            BroadcastControlsBar(
                                current = current,
                                isHost = isHost,
                                isAdmin = isAdmin,
                                isFollowing = isFollowing,
                                agoraManager = agoraManager,
                                agoraState = agoraState,
                                isUploadingVod = isUploadingVod,
                                vodUploadProgress = vodUploadProgress,
                                onToggleLike = { viewModel.likeBroadcast(current.id) },
                                onToggleFollow = { viewModel.toggleFollow(current.hostUid, current.hostUsername) },
                                onToggleMic = { viewModel.updateControls(current.id, micEnabled = !current.micEnabled) },
                                onToggleCam = { viewModel.updateControls(current.id, facecamEnabled = !current.facecamEnabled) },
                                onSaveRecording = {
                                    agoraManager.destroy()
                                    ScreenBroadcastService.stop(context)
                                    viewModel.updateBroadcastStatus(current.id, BroadcastStatus.RECORDED, 240L)
                                },
                                onEndBroadcast = {
                                    agoraManager.destroy()
                                    ScreenBroadcastService.stop(context)
                                    viewModel.updateBroadcastStatus(current.id, BroadcastStatus.ENDED)
                                },
                                onPickVod = {
                                    vodVideoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            )

                            BroadcastChatPane(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                chatMessages = chatMessages,
                                chatInput = chatInput,
                                onChatInputChange = { chatInput = it },
                                onSendChat = {
                                    if (chatInput.isNotBlank()) {
                                        viewModel.sendChat(current, chatInput)
                                        chatInput = ""
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showReportDialog && broadcast != null) {
        ReportDialog(
            targetLabel = "Broadcast",
            onSubmit = { reason, details ->
                viewModel.reportBroadcast(broadcast!!.id, reason, details)
            },
            onDismiss = { showReportDialog = false }
        )
    }

    if (privateQrCode != null && broadcast != null) {
        val currentBroadcast = broadcast!!
        QrCodeDialog(
            title = currentBroadcast.title,
            accessCode = privateQrCode!!,
            onDismiss = { privateQrCode = null },
            onRegenerate = {
                isRegeneratingQr = true
                viewModel.regeneratePrivateCodeForBroadcast(currentBroadcast) { newCode ->
                    privateQrCode = newCode
                    isRegeneratingQr = false
                }
            },
            isBusy = isRegeneratingQr
        )
    }
}

@Composable
private fun LiveBroadcastStage(
    broadcast: Broadcast,
    isHost: Boolean,
    hasCamPermission: Boolean,
    hasMicPermission: Boolean,
    isLandscape: Boolean,
    isSplitMode: Boolean,
    agoraManager: AgoraManager,
    agoraState: AgoraStreamState,
    onRequestPermissions: () -> Unit,
    onToggleLandscape: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isLive = broadcast.status == BroadcastStatus.LIVE.name
    val isCameraBroadcast = broadcast.broadcastMode == BroadcastMode.CAMERA.name ||
        broadcast.broadcastMode == BroadcastMode.CAMERA_ONLY.name
    val isScreenBroadcast = broadcast.broadcastMode == BroadcastMode.SCREEN.name ||
        broadcast.broadcastMode == BroadcastMode.SCREEN_FACECAM.name
    val agoraReady = AgoraManager.isConfigured()
    val showHostCamera = isHost &&
        isLive &&
        broadcast.facecamEnabled &&
        broadcast.broadcastMode != BroadcastMode.SCREEN.name &&
        hasCamPermission
    val remoteUid = agoraState.activeRemoteUid
    val showRemoteAgoraVideo = !isHost &&
        isLive &&
        agoraReady &&
        remoteUid != null &&
        agoraState.remoteVideoAvailable

    val stageModifier = when {
        isLandscape -> Modifier.fillMaxSize()
        isSplitMode -> Modifier
            .fillMaxWidth()
            .height(340.dp)
        else -> Modifier
            .fillMaxWidth()
            .height(240.dp)
    }

    Box(
        modifier = stageModifier.background(Color(0xFF070A12))
    ) {
        val normalizedVideoUrl = remember(broadcast.videoUrl) { normalizeMediaUrl(broadcast.videoUrl) }
        val hasRemoteVideo = !normalizedVideoUrl.isNullOrBlank()
        var videoBuffering by remember(normalizedVideoUrl) { mutableStateOf(hasRemoteVideo) }
        var videoError by remember(normalizedVideoUrl) { mutableStateOf<String?>(null) }

        ArenaBannerArt(
            coverKey = broadcast.coverKey,
            modifier = Modifier.fillMaxSize()
        ) {
            if (hasRemoteVideo) {
                val videoUrl = normalizedVideoUrl!!
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            tag = videoUrl
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setOnPreparedListener { mp ->
                                videoBuffering = false
                                videoError = null
                                mp.isLooping = false
                                start()
                            }
                            setOnErrorListener { _, what, extra ->
                                videoBuffering = false
                                videoError = "Unable to play replay video (code $what/$extra)."
                                true
                            }
                            setVideoURI(Uri.parse(videoUrl))
                        }
                    },
                    update = { view ->
                        if (view.tag != videoUrl) {
                            view.tag = videoUrl
                            videoBuffering = true
                            videoError = null
                            view.setVideoURI(Uri.parse(videoUrl))
                        }
                    }
                )
                if (videoBuffering) {
                    CircularProgressIndicator(
                        color = ElectricCyan,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                if (!videoError.isNullOrBlank()) {
                    Surface(
                        color = Color(0xCC0A0E17),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                    ) {
                        Text(
                            videoError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = CyberCrimson,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            } else if (showRemoteAgoraVideo && remoteUid != null) {
                RtcVideoView(
                    agoraManager = agoraManager,
                    uid = remoteUid,
                    isLocal = false,
                    renderMode = VideoCanvas.RENDER_MODE_FIT,
                    contentDesc = "Live stream video from ${broadcast.hostUsername}",
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("agora_remote_video_view")
                )
            } else if (showHostCamera && isCameraBroadcast) {
                if (agoraReady && agoraState.isInitialized && agoraState.connectionStatus != ConnectionStatus.ERROR) {
                    RtcVideoView(
                        agoraManager = agoraManager,
                        uid = 0,
                        isLocal = true,
                        renderMode = VideoCanvas.RENDER_MODE_HIDDEN,
                        contentDesc = "Local live camera broadcast feed",
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("agora_local_video_view")
                    )
                } else {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            }
                            val providerFuture = ProcessCameraProvider.getInstance(ctx)
                            providerFuture.addListener({
                                val provider = providerFuture.get()
                                val preview = Preview.Builder().build().apply {
                                    surfaceProvider = previewView.surfaceProvider
                                }
                                runCatching {
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_FRONT_CAMERA,
                                        preview
                                    )
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        }
                    )
                }
            } else if (showHostCamera && broadcast.broadcastMode == BroadcastMode.SCREEN_FACECAM.name) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                        .size(width = 96.dp, height = 128.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            }
                            val providerFuture = ProcessCameraProvider.getInstance(ctx)
                            providerFuture.addListener({
                                val provider = providerFuture.get()
                                val preview = Preview.Builder().build().apply {
                                    surfaceProvider = previewView.surfaceProvider
                                }
                                runCatching {
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_FRONT_CAMERA,
                                        preview
                                    )
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        }
                    )
                }
            }

            // Subtle top scrim for legible live badges
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xAA070A12), Color.Transparent)
                        )
                    )
            )

            // Top overlay badges & actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isLandscape) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Exit fullscreen",
                                tint = Color.White
                            )
                        }
                    }
                    if (isLive) {
                        LivePulseBadge(viewerCount = broadcast.viewerCount)
                    } else {
                        StatusPill(broadcast.status, LiveEmerald)
                    }
                    StatusPill(
                        label = when {
                            hasRemoteVideo -> "VOD • ${broadcast.recordingDurationSec}s"
                            agoraState.isScreenSharing -> "SCREEN LIVE • AGORA"
                            agoraState.connectionStatus == ConnectionStatus.CONNECTED -> "AGORA LIVE"
                            agoraState.connectionStatus == ConnectionStatus.RECONNECTING -> "RECONNECTING"
                            else -> "CH: ${broadcast.agoraChannel}"
                        },
                        color = if (agoraState.isScreenSharing || agoraState.connectionStatus == ConnectionStatus.CONNECTED) {
                            LiveEmerald
                        } else {
                            ElectricCyan
                        }
                    )
                    if (isLive && agoraState.networkQuality != NetworkQuality.UNKNOWN) {
                        StatusPill(
                            label = agoraState.networkQuality.name,
                            color = when (agoraState.networkQuality) {
                                NetworkQuality.GOOD -> LiveEmerald
                                NetworkQuality.FAIR -> TrophyGold
                                NetworkQuality.POOR -> CyberCrimson
                                NetworkQuality.UNKNOWN -> ElectricCyan
                            }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isHost && isLive && isCameraBroadcast && agoraReady) {
                        IconButton(
                            onClick = { agoraManager.switchCamera() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("player_switch_camera_button")
                        ) {
                            Icon(
                                Icons.Default.Cameraswitch,
                                contentDescription = "Switch camera",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleLandscape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_fullscreen_toggle")
                    ) {
                        Icon(
                            if (isLandscape) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            contentDescription = "Toggle landscape mode",
                            tint = Color.White
                        )
                    }
                }
            }

            val needsCamPerm = isHost && isLive && broadcast.broadcastMode != BroadcastMode.SCREEN.name && !hasCamPermission
            val needsMicPerm = isHost && isLive && broadcast.micEnabled && !hasMicPermission
            val showCenterStatusCard = !hasRemoteVideo &&
                !showRemoteAgoraVideo &&
                !(showHostCamera && isCameraBroadcast)

            if (showCenterStatusCard) {
                Surface(
                    color = Color(0xCC0A0E17),
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val headline = when {
                            !isLive && broadcast.status == BroadcastStatus.RECORDED.name ->
                                "RECORDED REPLAY (${broadcast.recordingDurationSec}s)"
                            !isLive -> "STREAM ${broadcast.status}"
                            agoraState.connectionStatus == ConnectionStatus.NOT_CONFIGURED ->
                                "AGORA SETUP REQUIRED"
                            agoraState.connectionStatus == ConnectionStatus.ERROR ->
                                "AGORA CONNECTION ISSUE"
                            needsCamPerm || needsMicPerm ->
                                "MEDIA PERMISSIONS REQUIRED"
                            isHost && isScreenBroadcast && agoraState.isScreenSharing ->
                                "SCREEN BROADCASTING LIVE"
                            isHost && isScreenBroadcast ->
                                "SCREEN SHARE PAUSED"
                            !isHost && remoteUid != null && !agoraState.remoteVideoAvailable ->
                                "HOST PAUSED VIDEO"
                            !isHost && (agoraState.connectionStatus == ConnectionStatus.JOINING || agoraState.connectionStatus == ConnectionStatus.INITIALIZING) ->
                                "JOINING LIVE STREAM..."
                            !isHost && agoraState.connectionStatus == ConnectionStatus.CONNECTED ->
                                "WAITING FOR HOST VIDEO..."
                            else -> "LIVE STREAM FEED"
                        }
                        val headlineColor = when {
                            agoraState.connectionStatus == ConnectionStatus.NOT_CONFIGURED -> TrophyGold
                            agoraState.connectionStatus == ConnectionStatus.ERROR || needsCamPerm || needsMicPerm -> CyberCrimson
                            agoraState.connectionStatus == ConnectionStatus.CONNECTED && agoraState.isScreenSharing -> LiveEmerald
                            else -> ElectricCyan
                        }
                        Text(
                            headline,
                            style = MaterialTheme.typography.labelLarge,
                            color = headlineColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            agoraState.errorMessage ?: broadcast.gameName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                        if (needsCamPerm || needsMicPerm) {
                            FilledTonalButton(
                                onClick = onRequestPermissions,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_grant_permissions_button")
                            ) {
                                Text("Grant Permissions")
                            }
                        } else if (isHost && isLive && isScreenBroadcast && agoraReady && !agoraState.isScreenSharing) {
                            FilledTonalButton(
                                onClick = { agoraManager.startScreenShare(context) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_retry_screen_share_button")
                            ) {
                                Icon(Icons.Default.ScreenShare, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start Screen Share")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BroadcastControlsBar(
    current: Broadcast,
    isHost: Boolean,
    isAdmin: Boolean,
    isFollowing: Boolean,
    agoraManager: AgoraManager,
    agoraState: AgoraStreamState,
    isUploadingVod: Boolean,
    vodUploadProgress: Float,
    onToggleLike: () -> Unit,
    onToggleFollow: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleCam: () -> Unit,
    onSaveRecording: () -> Unit,
    onEndBroadcast: () -> Unit,
    onPickVod: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ArenaAvatar(
                        assetKey = current.hostAvatarKey,
                        photoUrl = null,
                        displayName = current.hostUsername,
                        size = 40.dp
                    )
                    Column {
                        Text(current.hostUsername, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${current.gameName} • ${current.broadcastMode}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onToggleLike,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_like_button")
                    ) {
                        Icon(
                            Icons.Default.Favorite,
                            contentDescription = "Like broadcast",
                            tint = CyberCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(current.likesCount.toString())
                    }
                    if (!isHost) {
                        Button(
                            onClick = onToggleFollow,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("player_follow_button")
                        ) {
                            Text(if (isFollowing) "Following" else "Follow")
                        }
                    }
                }
            }

            if (isHost && current.status == BroadcastStatus.LIVE.name) {
                val hasScreenCap = current.broadcastMode == BroadcastMode.SCREEN.name ||
                    current.broadcastMode == BroadcastMode.SCREEN_FACECAM.name
                val hasCamControl = current.broadcastMode != BroadcastMode.SCREEN.name
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onToggleMic,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("player_mic_toggle")
                        ) {
                            Icon(
                                if (current.micEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (current.micEnabled) "Mic On" else "Mic Off", maxLines = 1)
                        }
                        if (hasCamControl) {
                            OutlinedButton(
                                onClick = onToggleCam,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_cam_toggle")
                            ) {
                                Icon(
                                    if (current.facecamEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (current.facecamEnabled) "Cam On" else "Cam Off", maxLines = 1)
                            }
                        }
                        if (hasScreenCap) {
                            OutlinedButton(
                                onClick = {
                                    if (agoraState.isScreenSharing) {
                                        agoraManager.stopScreenShare()
                                    } else {
                                        agoraManager.startScreenShare(context)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_screen_share_toggle")
                            ) {
                                Icon(
                                    if (agoraState.isScreenSharing) Icons.Default.StopScreenShare else Icons.Default.ScreenShare,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (agoraState.isScreenSharing) "Pause" else "Screen", maxLines = 1)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSaveRecording,
                            colors = ButtonDefaults.buttonColors(containerColor = LiveEmerald, contentColor = Color(0xFF002111)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("player_save_recording_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Replay", maxLines = 1)
                        }
                        Button(
                            onClick = onEndBroadcast,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberCrimson, contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("player_end_broadcast_button")
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("End Live", maxLines = 1)
                        }
                    }
                }
            } else if (isHost) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onPickVod,
                        enabled = !isUploadingVod,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("player_upload_vod_button")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                isUploadingVod -> "Uploading VOD ${(vodUploadProgress * 100).toInt()}%..."
                                !current.videoUrl.isNullOrBlank() -> "Replace VOD Video on Cloudinary"
                                else -> "Upload Replay Video via Cloudinary"
                            }
                        )
                    }
                    if (isUploadingVod) {
                        LinearProgressIndicator(
                            progress = { vodUploadProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = ElectricCyan
                        )
                    }
                }
            } else if (isAdmin && current.status == BroadcastStatus.LIVE.name) {
                Button(
                    onClick = onEndBroadcast,
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCrimson, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("admin_end_broadcast_button")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("End Stream (Super Admin)", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun BroadcastChatPane(
    modifier: Modifier,
    chatMessages: List<LiveChatMessage>,
    chatInput: String,
    onChatInputChange: (String) -> Unit,
    onSendChat: () -> Unit
) {
    Column(modifier = modifier) {
        Text(
            "Live Chat",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            items(chatMessages, key = { it.id }) { msg ->
                LiveChatBubble(msg)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = chatInput,
                onValueChange = onChatInputChange,
                placeholder = { Text("Send a chat message...") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("live_chat_input")
            )
            IconButton(
                onClick = onSendChat,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("live_chat_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send chat", tint = ElectricCyan)
            }
        }
    }
}

@Composable
private fun LiveChatBubble(msg: LiveChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        ArenaAvatar(
            assetKey = msg.senderAvatarKey,
            photoUrl = null,
            displayName = msg.senderUsername,
            size = 28.dp
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(
                    "@${msg.senderUsername}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    fontWeight = FontWeight.Bold
                )
                Text(msg.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
