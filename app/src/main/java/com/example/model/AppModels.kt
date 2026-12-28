package com.example.model

enum class LogLevel { INFO, SUCCESS, WARN, ERROR }

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String,
)

data class VideoMetadata(
    val originalName: String,
    val internalPath: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val updatedAtMs: Long,
) {
    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}×${height}" else "Resolusi tidak diketahui"

    val formattedSize: String
        get() {
            val kb = sizeBytes / 1024.0
            val mb = kb / 1024.0
            return if (mb >= 1.0) String.format(java.util.Locale.US, "%.1f MB", mb)
            else String.format(java.util.Locale.US, "%.0f KB", kb)
        }

    val formattedDuration: String
        get() {
            if (durationMs <= 0L) return "0:00"
            val totalSeconds = durationMs / 1000
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            return String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
        }
}

sealed interface ShizukuState {
    data object Checking : ShizukuState
    data object NotInstalled : ShizukuState
    data object NotRunning : ShizukuState
    data object PermissionRequired : ShizukuState
    data object ReadyToBind : ShizukuState
    data object Binding : ShizukuState
    data class Connected(val uid: Int, val pid: Int) : ShizukuState
    data class Error(val message: String) : ShizukuState
}

data class WallpaperVerification(
    val success: Boolean,
    val uid: Int,
    val flagDexValue: Int,
    val flagCombined: Int,
    val flagSource: String,
    val setSignatureUsed: String,
    val getSignatureUsed: String,
    val hasSemGet: Boolean,
    val dexBefore: String,
    val dexAfter: String,
    val phoneBefore: String,
    val phoneAfter: String,
    val lockAfter: String,
    val phoneUnchanged: Boolean,
    val dexMatched: Boolean,
    val errorMessage: String?,
    val availableSetSignatures: String,
    val availableGetSignatures: String,
    val checkedAt: String,
    val isFromApply: Boolean,
)

data class DisplayInfoItem(
    val displayId: Int,
    val name: String,
    val width: Int,
    val height: Int,
    val refreshRate: Float,
    val isExternal: Boolean,
)

data class MainUiState(
    val video: VideoMetadata? = null,
    val isCopyingVideo: Boolean = false,
    val videoError: String? = null,
    val shizukuState: ShizukuState = ShizukuState.Checking,
    val isApplying: Boolean = false,
    val isVerifying: Boolean = false,
    val verification: WallpaperVerification? = null,
    val displays: List<DisplayInfoItem> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    val previewPlaying: Boolean = true,
)
