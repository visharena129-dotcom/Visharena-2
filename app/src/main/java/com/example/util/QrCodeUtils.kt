package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.camera.core.ImageProxy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.InvertedLuminanceSource
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

object QrCodeUtils {

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val VALID_CODE_REGEX = Regex("^[A-Z0-9_\\-]{4,32}$")

    private val decodeHints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8"
    )

    private val encodeHints: Map<EncodeHintType, Any> = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.MARGIN to 2,
        EncodeHintType.CHARACTER_SET to "UTF-8"
    )

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank() || sizePx <= 0) return null
        return try {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, encodeHints)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun generateQrImageBitmap(content: String, sizePx: Int = 512): ImageBitmap? =
        generateQrBitmap(content, sizePx)?.asImageBitmap()

    data class EventPassPayload(
        val tournamentId: String?,
        val registrationKey: String
    )

    fun generateQrPassBitmap(
        title: String,
        accessCode: String,
        qrPayloadOverride: String? = null,
        headerLabel: String = "VISH ARENA • PRIVATE ACCESS PASS",
        footerLabel: String = "SCAN QR OR ENTER ACCESS CODE"
    ): Bitmap? {
        val cleanCode = accessCode.trim().uppercase()
        val payload = qrPayloadOverride?.takeIf { it.isNotBlank() } ?: buildQrPayload(cleanCode)
        val qr = generateQrBitmap(payload, 560) ?: return null
        val width = 760
        val height = 980
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Dark esports card background
        canvas.drawColor(Color.parseColor("#0A0E17"))
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRoundRect(RectF(18f, 18f, width - 18f, height - 18f), 36f, 36f, borderPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(headerLabel.take(40), width / 2f, 84f, brandPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val clippedTitle = title.trim().ifBlank { "Private Room" }.take(30)
        canvas.drawText(clippedTitle, width / 2f, 138f, titlePaint)

        // White QR container
        val qrBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val qrLeft = (width - qr.width) / 2f
        val qrTop = 180f
        canvas.drawRoundRect(
            RectF(qrLeft - 24f, qrTop - 24f, qrLeft + qr.width + 24f, qrTop + qr.height + 24f),
            28f,
            28f,
            qrBgPaint
        )
        canvas.drawBitmap(qr, qrLeft, qrTop, null)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9BA7B8")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(footerLabel.take(40), width / 2f, 825f, labelPaint)

        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            textSize = if (cleanCode.length > 14) 32f else 54f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(cleanCode.take(26), width / 2f, 895f, codePaint)

        return out
    }

    fun shareQrPass(
        context: Context,
        title: String,
        accessCode: String,
        qrPayloadOverride: String? = null,
        headerLabel: String = "VISH ARENA • PRIVATE ACCESS PASS",
        footerLabel: String = "SCAN QR OR ENTER ACCESS CODE"
    ): Boolean {
        val cleanCode = accessCode.trim().uppercase()
        val inviteText = if (qrPayloadOverride != null) {
            "Vish Arena Event Pass for \"$title\"\nPass ID: $cleanCode"
        } else {
            "Join \"$title\" on Vish Arena!\nPrivate Access Code: $cleanCode"
        }
        val passBitmap = generateQrPassBitmap(
            title = title,
            accessCode = cleanCode,
            qrPayloadOverride = qrPayloadOverride,
            headerLabel = headerLabel,
            footerLabel = footerLabel
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_SUBJECT, "Vish Arena Pass: $cleanCode")
            putExtra(Intent.EXTRA_TEXT, inviteText)
            if (passBitmap != null) {
                val dir = File(context.cacheDir, "qr_passes").apply { mkdirs() }
                val safeSlug = cleanCode.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(32)
                val file = File(dir, "vish_arena_$safeSlug.png")
                FileOutputStream(file).use { out ->
                    passBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
        }
        return runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Share Vish Arena QR & Code"))
            true
        }.getOrDefault(false)
    }

    fun decodeFromImageProxy(image: ImageProxy): String? =
        decodeRawFromImageProxy(image)?.let { extractAccessCode(it) }

    /**
     * Decodes raw QR text from a CameraX YUV_420_888 ImageProxy.
     * Handles rowStride/pixelStride padding and normal + inverted luminance.
     */
    fun decodeRawFromImageProxy(image: ImageProxy): String? {
        val reader = QRCodeReader()
        return try {
            val yPlane = image.planes.firstOrNull() ?: return null
            val width = image.width
            val height = image.height
            if (width <= 0 || height <= 0) return null

            val buffer = yPlane.buffer
            buffer.rewind()
            val rowStride = yPlane.rowStride
            val pixelStride = yPlane.pixelStride
            val yData = ByteArray(width * height)

            if (pixelStride == 1 && rowStride == width) {
                buffer.get(yData, 0, minOf(buffer.remaining(), yData.size))
            } else {
                val rowBuffer = ByteArray(rowStride)
                for (row in 0 until height) {
                    val remaining = buffer.remaining()
                    if (remaining <= 0) break
                    val toRead = minOf(rowStride, remaining)
                    buffer.get(rowBuffer, 0, toRead)
                    val destOffset = row * width
                    if (pixelStride == 1) {
                        System.arraycopy(rowBuffer, 0, yData, destOffset, minOf(width, toRead))
                    } else {
                        for (col in 0 until width) {
                            val srcIdx = col * pixelStride
                            if (srcIdx < toRead) {
                                yData[destOffset + col] = rowBuffer[srcIdx]
                            }
                        }
                    }
                }
            }

            val source = PlanarYUVLuminanceSource(
                yData,
                width,
                height,
                0,
                0,
                width,
                height,
                false
            )
            decodeQrFromLuminance(reader, source)
        } catch (_: Exception) {
            null
        } finally {
            reader.reset()
            image.close()
        }
    }

    fun decodeFromUri(context: Context, uri: Uri): String? =
        decodeRawFromUri(context, uri)?.let { extractAccessCode(it) }

    fun decodeRawFromUri(context: Context, uri: Uri): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxSide / sampleSize > 1200) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return null
            decodeRawFromBitmap(bitmap)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeFromBitmap(bitmap: Bitmap): String? =
        decodeRawFromBitmap(bitmap)?.let { extractAccessCode(it) }

    fun decodeRawFromBitmap(bitmap: Bitmap): String? {
        val reader = QRCodeReader()
        return try {
            val scaled = if (maxOf(bitmap.width, bitmap.height) > 1080) {
                val ratio = 1080f / maxOf(bitmap.width, bitmap.height).toFloat()
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val width = scaled.width
            val height = scaled.height
            val pixels = IntArray(width * height)
            scaled.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            decodeQrFromLuminance(reader, source)
        } catch (_: Exception) {
            null
        } finally {
            reader.reset()
        }
    }

    private fun decodeQrFromLuminance(reader: QRCodeReader, source: LuminanceSource): String? {
        val attempts = listOf(
            BinaryBitmap(HybridBinarizer(source)),
            BinaryBitmap(GlobalHistogramBinarizer(source)),
            BinaryBitmap(HybridBinarizer(InvertedLuminanceSource(source)))
        )
        for (candidate in attempts) {
            try {
                reader.reset()
                return reader.decode(candidate, decodeHints).text
            } catch (_: Exception) {
                // Try next binarizer / polarity
            }
        }
        return null
    }

    fun buildQrPayload(accessCode: String): String = "VISHARENA:${accessCode.trim().uppercase()}"

    fun buildEventPassPayload(tournamentId: String, registrationId: String): String =
        "VISHARENA_PASS:${tournamentId.trim()}:${registrationId.trim()}"

    fun extractEventPass(raw: String): EventPassPayload? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("VISHARENA_PASS:", ignoreCase = true)) {
            val remainder = trimmed.substringAfter(":")
            val parts = remainder.split(":")
            val tid = parts.getOrNull(0)?.trim()?.takeIf { it.isNotBlank() }
            val regKey = parts.getOrNull(1)?.trim().orEmpty()
            return if (regKey.isNotBlank()) EventPassPayload(tid, regKey) else null
        }
        if (trimmed.startsWith("VISHARENA:", ignoreCase = true)) {
            val code = trimmed.substringAfter(":").trim()
            return if (code.isNotBlank()) EventPassPayload(null, code) else null
        }
        return if (trimmed.length <= 160) EventPassPayload(null, trimmed) else null
    }

    fun extractAccessCode(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val candidate = when {
            trimmed.startsWith("VISHARENA:", ignoreCase = true) ->
                trimmed.substringAfter(":").trim().uppercase()
            trimmed.contains("code=", ignoreCase = true) ->
                Uri.parse(trimmed).getQueryParameter("code")?.trim()?.uppercase().orEmpty()
            else -> trimmed.uppercase()
        }
        return candidate.takeIf { VALID_CODE_REGEX.matches(it) }
    }

    fun derivePrivateCode(prefix: String, targetId: String, hostUid: String): String {
        val cleanPrefix = prefix.trim().uppercase().ifBlank { "VA" }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("vish_arena:$cleanPrefix:$targetId:$hostUid".toByteArray(Charsets.UTF_8))
        val suffix = (0 until 5).joinToString("") { idx ->
            val byteVal = digest[idx].toInt() and 0xFF
            CODE_ALPHABET[byteVal % CODE_ALPHABET.length].toString()
        }
        return "$cleanPrefix$suffix"
    }

    fun generateRandomCode(prefix: String): String {
        val cleanPrefix = prefix.trim().uppercase().ifBlank { "VA" }
        val suffix = (1..5).joinToString("") { CODE_ALPHABET.random().toString() }
        return "$cleanPrefix$suffix"
    }
}
