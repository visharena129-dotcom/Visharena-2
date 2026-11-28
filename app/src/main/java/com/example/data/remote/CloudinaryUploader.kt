package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

enum class CloudinaryMediaType(val resourceSegment: String, val maxBytes: Long) {
    IMAGE("image", 15L * 1024L * 1024L),
    VIDEO("video", 100L * 1024L * 1024L)
}

data class CloudinaryUploadResult(
    val secureUrl: String,
    val publicId: String,
    val durationSec: Long,
    val resourceType: String
)

object CloudinaryUploader {

    private const val PLACEHOLDER_CLOUD_NAME = "MY_CLOUDINARY_CLOUD_NAME"
    private const val PLACEHOLDER_UPLOAD_PRESET = "MY_CLOUDINARY_UPLOAD_PRESET"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    fun isConfigured(): Boolean {
        val cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
        val preset = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
        return cloudName.isNotEmpty() &&
            cloudName != PLACEHOLDER_CLOUD_NAME &&
            preset.isNotEmpty() &&
            preset != PLACEHOLDER_UPLOAD_PRESET
    }

    suspend fun uploadMedia(
        context: Context,
        uri: Uri,
        mediaType: CloudinaryMediaType,
        folder: String,
        onProgress: (Float) -> Unit = {}
    ): Result<CloudinaryUploadResult> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Cloudinary is not configured. Add CLOUDINARY_CLOUD_NAME and CLOUDINARY_UPLOAD_PRESET in AI Studio Secrets."
                )
            )
        }

        val cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
        val uploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()
        val appContext = context.applicationContext

        try {
            val (fileName, fileSize, mimeType) = queryFileMetadata(appContext, uri, mediaType)
            if (fileSize > 0L && fileSize > mediaType.maxBytes) {
                val maxMb = mediaType.maxBytes / (1024L * 1024L)
                return@withContext Result.failure(
                    IllegalArgumentException("File is too large (${fileSize / (1024L * 1024L)} MB). Max allowed is $maxMb MB.")
                )
            }

            onProgress(0.05f)

            val filePartBody: RequestBody = if (mediaType == CloudinaryMediaType.IMAGE) {
                val compressed = compressImageIfNeeded(appContext, uri)
                if (compressed != null) {
                    onProgress(0.35f)
                    compressed.toRequestBody("image/jpeg".toMediaTypeOrNull())
                } else {
                    StreamingUriRequestBody(appContext, uri, mimeType, fileSize) { progress ->
                        onProgress(0.05f + progress * 0.85f)
                    }
                }
            } else {
                StreamingUriRequestBody(appContext, uri, mimeType, fileSize) { progress ->
                    onProgress(0.05f + progress * 0.85f)
                }
            }

            val multipartBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", uploadPreset)
                .addFormDataPart("folder", folder.trim('/'))
                .addFormDataPart("file", fileName, filePartBody)
                .build()

            val endpoint = "https://api.cloudinary.com/v1_1/$cloudName/${mediaType.resourceSegment}/upload"
            val request = Request.Builder()
                .url(endpoint)
                .post(multipartBody)
                .build()

            client.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val apiMsg = runCatching {
                        JSONObject(bodyText).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    return@withContext Result.failure(
                        IllegalStateException(
                            apiMsg?.takeIf { it.isNotBlank() }
                                ?: "Cloudinary upload failed (HTTP ${response.code})"
                        )
                    )
                }

                val json = JSONObject(bodyText)
                val secureUrl = json.optString("secure_url")
                if (secureUrl.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Cloudinary response missing secure_url"))
                }
                val publicId = json.optString("public_id")
                val durationSec = json.optDouble("duration", 0.0).toLong().coerceAtLeast(0L)
                val resourceType = json.optString("resource_type", mediaType.resourceSegment)

                onProgress(1f)
                Result.success(
                    CloudinaryUploadResult(
                        secureUrl = secureUrl,
                        publicId = publicId,
                        durationSec = durationSec,
                        resourceType = resourceType
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun queryFileMetadata(
        context: Context,
        uri: Uri,
        mediaType: CloudinaryMediaType
    ): Triple<String, Long, String> {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri)
        val fallbackMime = if (mediaType == CloudinaryMediaType.IMAGE) "image/jpeg" else "video/mp4"
        val mime = rawMime ?: fallbackMime
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?: if (mediaType == CloudinaryMediaType.IMAGE) "jpg" else "mp4"

        var name = "vish_arena_${System.currentTimeMillis()}.$ext"
        var size = -1L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        val cursorName = cursor.getString(nameIdx)
                        if (!cursorName.isNullOrBlank()) name = cursorName
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        return Triple(name, size, mime)
    }

    private fun compressImageIfNeeded(context: Context, uri: Uri): ByteArray? {
        return runCatching {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }

            val maxDim = 1600
            var sampleSize = 1
            val width = boundsOpts.outWidth
            val height = boundsOpts.outHeight
            if (width > maxDim || height > maxDim) {
                while ((width / sampleSize) > maxDim || (height / sampleSize) > maxDim) {
                    sampleSize *= 2
                }
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@runCatching null

            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
            bitmap.recycle()
            out.toByteArray()
        }.getOrNull()
    }

    private class StreamingUriRequestBody(
        private val context: Context,
        private val uri: Uri,
        private val mimeType: String,
        private val knownLength: Long,
        private val onProgress: (Float) -> Unit
    ) : RequestBody() {
        override fun contentType(): MediaType? = mimeType.toMediaTypeOrNull()

        override fun contentLength(): Long = if (knownLength > 0L) knownLength else -1L

        override fun writeTo(sink: BufferedSink) {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to read selected file from device.")
            stream.use { input ->
                val buffer = ByteArray(16 * 1024)
                var uploaded = 0L
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    sink.write(buffer, 0, read)
                    uploaded += read
                    if (knownLength > 0L) {
                        onProgress((uploaded.toFloat() / knownLength.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
        }
    }
}
