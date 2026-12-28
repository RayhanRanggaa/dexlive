package com.example.data

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.VideoMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class VideoRepository(private val context: Context) {

    val internalVideoFile: File
        get() = File(context.filesDir, INTERNAL_VIDEO_FILENAME)

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun loadSavedVideo(): VideoMetadata? {
        val file = internalVideoFile
        if (!file.exists() || file.length() <= 0L) return null
        val name = prefs.getString(KEY_NAME, file.name) ?: file.name
        val mime = prefs.getString(KEY_MIME, "video/mp4") ?: "video/mp4"
        val duration = prefs.getLong(KEY_DURATION, 0L)
        val width = prefs.getInt(KEY_WIDTH, 0)
        val height = prefs.getInt(KEY_HEIGHT, 0)
        val updatedAt = prefs.getLong(KEY_UPDATED_AT, file.lastModified())
        return VideoMetadata(
            originalName = name,
            internalPath = file.absolutePath,
            sizeBytes = file.length(),
            durationMs = duration,
            width = width,
            height = height,
            mimeType = mime,
            updatedAtMs = updatedAt,
        )
    }

    suspend fun importVideoFromUri(uri: Uri): Result<VideoMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val originalName = queryDisplayName(uri) ?: "dex_video.mp4"
            val mimeType = resolver.getType(uri) ?: "video/mp4"

            val tempFile = File(context.filesDir, "$INTERNAL_VIDEO_FILENAME.tmp")
            val destFile = internalVideoFile

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(DEFAULT_COPY_BUFFER)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                    }
                    output.fd.sync()
                }
            } ?: throw IllegalStateException("Tidak dapat membuka file video dari pemilih dokumen.")

            if (tempFile.length() <= 0L) {
                tempFile.delete()
                throw IllegalStateException("File video kosong (0 byte).")
            }

            if (destFile.exists()) {
                destFile.delete()
            }
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            // Extract real video metadata from internal copy
            val retriever = MediaMetadataRetriever()
            var durationMs = 0L
            var width = 0
            var height = 0
            try {
                retriever.setDataSource(destFile.absolutePath)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
                if (rotation == 90 || rotation == 270) {
                    width = rawHeight
                    height = rawWidth
                } else {
                    width = rawWidth
                    height = rawHeight
                }
            } catch (_: Throwable) {
                // Keep defaults if retriever cannot read metadata on exotic container
            } finally {
                try {
                    retriever.release()
                } catch (_: Throwable) {
                }
            }

            val updatedAt = System.currentTimeMillis()
            prefs.edit()
                .putString(KEY_NAME, originalName)
                .putString(KEY_MIME, mimeType)
                .putLong(KEY_DURATION, durationMs)
                .putInt(KEY_WIDTH, width)
                .putInt(KEY_HEIGHT, height)
                .putLong(KEY_UPDATED_AT, updatedAt)
                .apply()

            notifyWallpaperServiceVideoChanged()

            VideoMetadata(
                originalName = originalName,
                internalPath = destFile.absolutePath,
                sizeBytes = destFile.length(),
                durationMs = durationMs,
                width = width,
                height = height,
                mimeType = mimeType,
                updatedAtMs = updatedAt,
            )
        }
    }

    suspend fun clearVideo(): Unit = withContext(Dispatchers.IO) {
        val file = internalVideoFile
        if (file.exists()) {
            file.delete()
        }
        prefs.edit().clear().apply()
        notifyWallpaperServiceVideoChanged()
    }

    private fun notifyWallpaperServiceVideoChanged() {
        val intent = Intent(ACTION_VIDEO_UPDATED).apply {
            setPackage(context.packageName)
        }
        context.sendBroadcast(intent)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    companion object {
        const val INTERNAL_VIDEO_FILENAME = "dex_wallpaper_video.mp4"
        const val ACTION_VIDEO_UPDATED = "com.example.ACTION_DEX_VIDEO_UPDATED"

        private const val PREFS_NAME = "dex_video_prefs"
        private const val KEY_NAME = "original_name"
        private const val KEY_MIME = "mime_type"
        private const val KEY_DURATION = "duration_ms"
        private const val KEY_WIDTH = "width"
        private const val KEY_HEIGHT = "height"
        private const val KEY_UPDATED_AT = "updated_at_ms"
        private const val DEFAULT_COPY_BUFFER = 64 * 1024
    }
}
