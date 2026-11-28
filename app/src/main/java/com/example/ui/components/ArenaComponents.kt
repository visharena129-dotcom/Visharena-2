package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.data.remote.CloudinaryMediaType
import com.example.data.remote.CloudinaryUploader
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.CyberCrimson
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.TrophyGold
import com.example.util.ArenaGalleryAssets
import com.example.util.GalleryCategory
import com.example.util.QrCodeUtils

@Composable
fun VishArenaLogoCrest(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val hexPath = Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.9f, h * 0.28f)
            lineTo(w * 0.9f, h * 0.72f)
            lineTo(w * 0.5f, h * 0.94f)
            lineTo(w * 0.1f, h * 0.72f)
            lineTo(w * 0.1f, h * 0.28f)
            close()
        }
        drawPath(
            path = hexPath,
            brush = Brush.linearGradient(
                listOf(Color(0xFF0E1B33), Color(0xFF1A1438))
            )
        )
        drawPath(
            path = hexPath,
            color = ElectricCyan,
            style = Stroke(width = w * 0.065f)
        )
        val vPath = Path().apply {
            moveTo(w * 0.27f, h * 0.34f)
            lineTo(w * 0.39f, h * 0.34f)
            lineTo(w * 0.50f, h * 0.66f)
            lineTo(w * 0.61f, h * 0.34f)
            lineTo(w * 0.73f, h * 0.34f)
            lineTo(w * 0.54f, h * 0.78f)
            lineTo(w * 0.46f, h * 0.78f)
            close()
        }
        drawPath(path = vPath, color = Color.White)
        val diamond = Path().apply {
            moveTo(w * 0.5f, h * 0.22f)
            lineTo(w * 0.57f, h * 0.31f)
            lineTo(w * 0.5f, h * 0.40f)
            lineTo(w * 0.43f, h * 0.31f)
            close()
        }
        drawPath(path = diamond, color = CyberCrimson)
    }
}

fun normalizeMediaUrl(rawUrl: String?): String? {
    val clean = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return if (clean.startsWith("http://res.cloudinary.com/", ignoreCase = true) ||
        clean.startsWith("http://cloudinary.com/", ignoreCase = true)
    ) {
        "https://" + clean.removePrefix("http://")
    } else {
        clean
    }
}

@Composable
fun ArenaAvatar(
    assetKey: String?,
    photoUrl: String?,
    displayName: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val asset = remember(assetKey) { ArenaGalleryAssets.resolveAvatar(assetKey) }
    val cleanPhoto = remember(photoUrl) { normalizeMediaUrl(photoUrl) }
    val cleanAssetKey = remember(assetKey) { normalizeMediaUrl(assetKey) }
    val effectivePhoto = when {
        !cleanPhoto.isNullOrBlank() &&
            (cleanPhoto.startsWith("content://") || cleanPhoto.startsWith("http") || cleanPhoto.startsWith("file://")) -> cleanPhoto
        !cleanAssetKey.isNullOrBlank() &&
            (cleanAssetKey.startsWith("content://") || cleanAssetKey.startsWith("http") || cleanAssetKey.startsWith("file://")) -> cleanAssetKey
        else -> null
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(asset.primaryColor.copy(alpha = 0.35f), asset.secondaryColor)))
            .border(1.5.dp, asset.primaryColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (effectivePhoto != null) {
            AsyncImage(
                model = effectivePhoto,
                contentDescription = "$displayName avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val initials = displayName.trim()
                .split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercase() }
                .ifBlank { asset.symbolTag }
            Text(
                text = initials,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ArenaBannerArt(
    coverKey: String?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val asset = remember(coverKey) { ArenaGalleryAssets.resolve(coverKey) }
    val normalizedCover = remember(coverKey) { normalizeMediaUrl(coverKey) }
    val isCustomUri = !normalizedCover.isNullOrBlank() &&
        (normalizedCover.startsWith("content://") || normalizedCover.startsWith("http") || normalizedCover.startsWith("file://"))

    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(
                Brush.linearGradient(
                    listOf(asset.secondaryColor, asset.primaryColor.copy(alpha = 0.28f), Color(0xFF0A0E17))
                )
            )
    ) {
        if (isCustomUri) {
            AsyncImage(
                model = normalizedCover,
                contentDescription = "Competition cover artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC0A0E17))
                        )
                    )
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 36f
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = asset.primaryColor.copy(alpha = 0.08f),
                        start = Offset(x, 0f),
                        end = Offset(x - size.height * 0.3f, size.height),
                        strokeWidth = 1.5f
                    )
                    x += step
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(asset.primaryColor.copy(alpha = 0.35f), Color.Transparent)
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.85f, size.height * 0.2f)
                )
            }
        }
        content()
    }
}

@Composable
fun LivePulseBadge(
    viewerCount: Long,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "livePulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    Surface(
        modifier = modifier,
        color = CyberCrimson.copy(alpha = 0.92f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(Color.White)
            )
            Text(
                text = "LIVE • $viewerCount",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun QrCodeDialog(
    title: String,
    accessCode: String,
    onDismiss: () -> Unit,
    onRegenerate: (() -> Unit)? = null,
    isBusy: Boolean = false,
    qrPayloadOverride: String? = null,
    descriptionText: String? = null,
    statusLabel: String? = null,
    passHeaderLabel: String = "VISH ARENA • PRIVATE ACCESS PASS"
) {
    val context = LocalContext.current
    val payloadToEncode = qrPayloadOverride?.takeIf { it.isNotBlank() } ?: QrCodeUtils.buildQrPayload(accessCode)
    val qrBitmap by produceState<ImageBitmap?>(initialValue = null, payloadToEncode) {
        value = withContext(Dispatchers.Default) {
            QrCodeUtils.generateQrImageBitmap(payloadToEncode, 512)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.QrCode2, contentDescription = null, tint = ElectricCyan) },
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    descriptionText ?: "Share this private code or QR pass with authorized players and viewers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (!statusLabel.isNullOrBlank()) {
                    StatusPill(
                        label = statusLabel,
                        color = if (statusLabel.contains("CHECKED IN", ignoreCase = true)) LiveEmerald else ElectricCyan
                    )
                }
                qrBitmap?.let { bmp ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Image(
                            bitmap = bmp,
                            contentDescription = stringResource(R.string.cd_qr_code),
                            modifier = Modifier
                                .size(200.dp)
                                .padding(10.dp)
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = accessCode,
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Vish Arena Code", accessCode))
                                Toast.makeText(context, "Code $accessCode copied", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("qr_dialog_copy_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy access code")
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            if (!QrCodeUtils.shareQrPass(
                                    context = context,
                                    title = title,
                                    accessCode = accessCode,
                                    qrPayloadOverride = qrPayloadOverride,
                                    headerLabel = passHeaderLabel,
                                    footerLabel = if (qrPayloadOverride != null) "ORGANIZER CHECK-IN PASS" else "SCAN QR OR ENTER ACCESS CODE"
                                )
                            ) {
                                Toast.makeText(context, "No share target available", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("qr_dialog_share_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share QR")
                    }
                    if (onRegenerate != null) {
                        OutlinedButton(
                            onClick = onRegenerate,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qr_dialog_regenerate_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBusy) "Updating..." else "New Code")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.testTag("qr_dialog_done_button")) {
                Text("Done")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaSelectorSheet(
    title: String,
    category: GalleryCategory,
    selectedKey: String,
    onSelectAssetKey: (String) -> Unit,
    onSelectCustomUri: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var uploadError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                if (!CloudinaryUploader.isConfigured()) {
                    Toast.makeText(
                        context,
                        "Cloudinary secrets not configured yet — previewing local photo on this device only.",
                        Toast.LENGTH_LONG
                    ).show()
                    onSelectCustomUri(uri)
                    onDismiss()
                } else {
                    isUploading = true
                    uploadProgress = 0.05f
                    uploadError = null
                    scope.launch {
                        val folder = "vish_arena/${category.name.lowercase()}"
                        CloudinaryUploader.uploadMedia(
                            context = context,
                            uri = uri,
                            mediaType = CloudinaryMediaType.IMAGE,
                            folder = folder,
                            onProgress = { uploadProgress = it }
                        ).onSuccess { result ->
                            isUploading = false
                            Toast.makeText(context, "Image uploaded to Cloudinary!", Toast.LENGTH_SHORT).show()
                            onSelectCustomUri(Uri.parse(result.secureUrl))
                            onDismiss()
                        }.onFailure { err ->
                            isUploading = false
                            uploadError = err.localizedMessage ?: "Cloudinary image upload failed"
                        }
                    }
                }
            }
        }
    )
    val officialItems = remember(category) {
        when (category) {
            GalleryCategory.AVATAR -> ArenaGalleryAssets.officialAvatars
            GalleryCategory.BANNER -> ArenaGalleryAssets.officialBanners
            GalleryCategory.TEAM_EMBLEM -> ArenaGalleryAssets.officialTeamEmblems
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!isUploading) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Text(
                "Pick an official Vish Arena gallery asset or upload a photo via Cloudinary.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !isUploading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("photo_picker_button")
            ) {
                Icon(
                    if (CloudinaryUploader.isConfigured()) Icons.Default.CloudUpload else Icons.Default.PhotoLibrary,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isUploading) "Uploading ${(uploadProgress * 100).toInt()}%..."
                    else "Upload Photo via Cloudinary"
                )
            }
            if (isUploading) {
                LinearProgressIndicator(
                    progress = { uploadProgress },
                    modifier = Modifier.fillMaxWidth(),
                    color = ElectricCyan
                )
            }
            if (!uploadError.isNullOrBlank()) {
                Text(
                    uploadError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                "Official Vish Arena Gallery",
                style = MaterialTheme.typography.titleMedium,
                color = ElectricCyan
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.height(220.dp)
            ) {
                items(officialItems) { item ->
                    val isSelected = selectedKey == item.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                onSelectAssetKey(item.id)
                                onDismiss()
                            }
                            .padding(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(item.primaryColor, item.secondaryColor)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                item.symbolTag,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            if (isSelected) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(16.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReportDialog(
    targetLabel: String,
    onSubmit: (reason: String, details: String) -> Unit,
    onDismiss: () -> Unit
) {
    val reasons = listOf("Unsportsmanlike conduct", "Harassment / Hate speech", "Cheating / Match fixing", "Spam / Misleading")
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report $targetLabel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Help keep Vish Arena fair and respectful. Select a reason:",
                    style = MaterialTheme.typography.bodyMedium
                )
                reasons.forEach { reason ->
                    FilterChip(
                        selected = selectedReason == reason,
                        onClick = { selectedReason = reason },
                        label = { Text(reason) }
                    )
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Additional details (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(selectedReason, details)
                    onDismiss()
                },
                modifier = Modifier.testTag("submit_report_button")
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RegisterGameDialog(
    onRegister: (name: String, category: String, description: String, platform: String, coverKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    val categories = listOf("Battle Royale", "FPS", "MOBA", "Sports", "Strategy", "Fighting", "Racing")
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(categories.first()) }
    var platform by remember { mutableStateOf("Android & iOS") }
    var description by remember { mutableStateOf("") }
    var coverKey by remember { mutableStateOf(ArenaGalleryAssets.officialBanners.first().id) }
    var showMediaSheet by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.SportsEsports, contentDescription = null, tint = ElectricCyan) },
        title = { Text("Register New Game") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Game Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("register_game_name_input")
                )
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    categories.take(3).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    categories.drop(3).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = platform,
                    onValueChange = { platform = it },
                    label = { Text("Supported Platform") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Game Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                ArenaBannerArt(
                    coverKey = coverKey,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clickable { showMediaSheet = true }
                ) {
                    FilledTonalButton(
                        onClick = { showMediaSheet = true },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                    ) {
                        Text("Game Cover Art")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onRegister(name, category, description, platform, coverKey)
                    onDismiss()
                },
                enabled = name.trim().length >= 2,
                modifier = Modifier.testTag("confirm_register_game_button")
            ) {
                Text("Register Game")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showMediaSheet) {
        MediaSelectorSheet(
            title = "Select Game Cover",
            category = GalleryCategory.BANNER,
            selectedKey = coverKey,
            onSelectAssetKey = { coverKey = it },
            onSelectCustomUri = { coverKey = it.toString() },
            onDismiss = { showMediaSheet = false }
        )
    }
}

@Composable
fun ArenaEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.SportsEsports,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(36.dp)
            )
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
fun ArenaErrorState(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }
}
