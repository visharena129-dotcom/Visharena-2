package com.example.ui.components

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.TournamentRegistration
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.util.QrCodeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

@Composable
fun QrCameraScannerBox(
    onDetected: (String) -> Unit,
    modifier: Modifier = Modifier,
    decodeRawPayload: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    var lastDetectedMs by remember { mutableLongStateOf(0L) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }

    val transition = rememberInfiniteTransition(label = "qrScanLine")
    val scanLineFraction by transition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanLineFraction"
    )

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            runCatching { cameraProviderRef?.unbindAll() }
            executor.shutdown()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val provider = cameraProviderFuture.get()
                    cameraProviderRef = provider

                    val preview = Preview.Builder().build().apply {
                        surfaceProvider = previewView.surfaceProvider
                    }
                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                android.util.Size(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()

                    val analysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .apply {
                            setAnalyzer(executor) { imageProxy ->
                                val decoded = if (decodeRawPayload) {
                                    QrCodeUtils.decodeRawFromImageProxy(imageProxy)
                                } else {
                                    QrCodeUtils.decodeFromImageProxy(imageProxy)
                                }
                                val now = System.currentTimeMillis()
                                if (!decoded.isNullOrBlank() && now - lastDetectedMs > 2200L) {
                                    lastDetectedMs = now
                                    ContextCompat.getMainExecutor(ctx).execute {
                                        onDetected(decoded)
                                    }
                                }
                            }
                        }

                    runCatching {
                        provider.unbindAll()
                        val camera = provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis
                        )
                        boundCamera = camera
                        previewView.setOnTouchListener { _, event ->
                            if (event.action == MotionEvent.ACTION_UP) {
                                val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                                val action = FocusMeteringAction.Builder(point).build()
                                camera.cameraControl.startFocusAndMetering(action)
                            }
                            true
                        }
                    }
                }, ContextCompat.getMainExecutor(context))
                previewView
            }
        )

        // Viewfinder corner brackets & animated scan laser
        Canvas(modifier = Modifier.fillMaxSize()) {
            val boxSize = size.minDimension * 0.68f
            val left = (size.width - boxSize) / 2f
            val top = (size.height - boxSize) / 2f
            val right = left + boxSize
            val bottom = top + boxSize
            val cornerLen = boxSize * 0.18f
            val stroke = 4.dp.toPx()

            // Top-left
            drawLine(ElectricCyan, Offset(left, top), Offset(left + cornerLen, top), stroke, StrokeCap.Round)
            drawLine(ElectricCyan, Offset(left, top), Offset(left, top + cornerLen), stroke, StrokeCap.Round)
            // Top-right
            drawLine(ElectricCyan, Offset(right, top), Offset(right - cornerLen, top), stroke, StrokeCap.Round)
            drawLine(ElectricCyan, Offset(right, top), Offset(right, top + cornerLen), stroke, StrokeCap.Round)
            // Bottom-left
            drawLine(ElectricCyan, Offset(left, bottom), Offset(left + cornerLen, bottom), stroke, StrokeCap.Round)
            drawLine(ElectricCyan, Offset(left, bottom), Offset(left, bottom - cornerLen), stroke, StrokeCap.Round)
            // Bottom-right
            drawLine(ElectricCyan, Offset(right, bottom), Offset(right - cornerLen, bottom), stroke, StrokeCap.Round)
            drawLine(ElectricCyan, Offset(right, bottom), Offset(right, bottom - cornerLen), stroke, StrokeCap.Round)

            // Animated laser line inside box
            val y = top + boxSize * scanLineFraction
            drawLine(
                color = ElectricCyan.copy(alpha = 0.8f),
                start = Offset(left + 12f, y),
                end = Offset(right - 12f, y),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
            Surface(
                color = Color(0xAA0A0E17),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                IconButton(
                    onClick = {
                        torchEnabled = !torchEnabled
                        boundCamera?.cameraControl?.enableTorch(torchEnabled)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("qr_scanner_torch_button")
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = if (torchEnabled) "Turn off flash" else "Turn on flash",
                        tint = if (torchEnabled) TrophyGold else Color.White
                    )
                }
            }
        }

        Surface(
            color = Color(0xBB0A0E17),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(8.dp)
        ) {
            Text(
                "Align Vish Arena QR inside frame • Tap to focus",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun PrivateAccessUnlockDialog(
    title: String = "Join Private Arena",
    onUnlockCode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var accessCode by remember { mutableStateOf("") }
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
                    accessCode = decoded
                    onUnlockCode(decoded)
                } else {
                    Toast.makeText(context, "No valid Vish Arena QR found in image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = TrophyGold) },
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Enter the invite code, scan a live QR code, or decode a QR screenshot.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = accessCode,
                    onValueChange = { accessCode = it.uppercase() },
                    label = { Text("Access / Stream Code") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clipText = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                val extracted = QrCodeUtils.extractAccessCode(clipText)
                                if (!extracted.isNullOrBlank()) {
                                    accessCode = extracted
                                } else {
                                    Toast.makeText(context, "Clipboard has no valid code", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.testTag("dialog_paste_code_button")
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "Paste access code")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tourney_unlock_code_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            .testTag("dialog_scan_qr_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (scannerOpen) "Hide" else "Scan QR", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            qrImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_qr_photo_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Photo", maxLines = 1)
                    }
                }
                if (scannerOpen) {
                    QrCameraScannerBox(
                        onDetected = { code ->
                            scannerOpen = false
                            accessCode = code
                            onUnlockCode(code)
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onUnlockCode(accessCode) },
                enabled = accessCode.trim().length >= 4,
                modifier = Modifier.testTag("dialog_unlock_confirm_button")
            ) {
                Text("Unlock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PlayerCheckInScannerDialog(
    tournamentTitle: String,
    checkedInCount: Int,
    totalEntrants: Int,
    onSubmitPassPayload: (rawPassOrQuery: String, onResult: (Result<TournamentRegistration>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cameraActive by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var manualPassInput by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var lastCheckedInReg by remember { mutableStateOf<TournamentRegistration?>(null) }
    var lastError by remember { mutableStateOf<String?>(null) }

    fun handlePass(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty() || isProcessing) return
        isProcessing = true
        lastError = null
        onSubmitPassPayload(clean) { result ->
            isProcessing = false
            result.onSuccess { reg ->
                lastCheckedInReg = reg
                manualPassInput = ""
            }.onFailure { err ->
                lastError = err.localizedMessage ?: "Pass could not be verified"
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraActive = granted
        if (!granted) {
            Toast.makeText(context, "Camera permission denied — use Photo QR or manual Pass ID.", Toast.LENGTH_SHORT).show()
        }
    }

    val qrPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    QrCodeUtils.decodeRawFromUri(context, uri)
                }
                if (!raw.isNullOrBlank()) {
                    handlePass(raw)
                } else {
                    lastError = "No QR code detected in selected photo."
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = ElectricCyan) },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Player QR Check-In", style = MaterialTheme.typography.titleLarge)
                Text(
                    "$tournamentTitle • Checked In: $checkedInCount / $totalEntrants",
                    style = MaterialTheme.typography.labelMedium,
                    color = LiveEmerald
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (cameraActive) {
                    QrCameraScannerBox(
                        decodeRawPayload = true,
                        onDetected = { raw -> handlePass(raw) },
                        modifier = Modifier.testTag("checkin_qr_camera_box")
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Enable camera to scan Digital Event Passes with ZXing, or decode a QR screenshot.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                modifier = Modifier.testTag("checkin_enable_camera_button")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Enable Camera Scanner")
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (cameraActive) {
                                cameraActive = false
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) cameraActive = true
                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("checkin_toggle_camera_button")
                    ) {
                        Text(if (cameraActive) "Pause Camera" else "Camera Scan", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            qrPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).testTag("checkin_pick_qr_photo_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("QR Photo", maxLines = 1)
                    }
                }

                OutlinedTextField(
                    value = manualPassInput,
                    onValueChange = { manualPassInput = it },
                    label = { Text("Pass ID, Seed # or Player Name") },
                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("checkin_manual_pass_input")
                )

                lastCheckedInReg?.let { reg ->
                    Surface(
                        color = LiveEmerald.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = LiveEmerald)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Checked In: ${reg.teamName ?: reg.applicantName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LiveEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Status: ${reg.status}" + (reg.assignedNumber?.let { " • Seed #$it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                lastError?.let { err ->
                    Surface(
                        color = CyberCrimson.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CyberCrimson)
                            Text(err, style = MaterialTheme.typography.bodySmall, color = CyberCrimson)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { handlePass(manualPassInput) },
                enabled = !isProcessing && manualPassInput.isNotBlank(),
                modifier = Modifier.testTag("checkin_manual_verify_button")
            ) {
                Text(if (isProcessing) "Verifying..." else "Verify & Check In")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("checkin_scanner_done_button")) {
                Text("Done")
            }
        }
    )
}
