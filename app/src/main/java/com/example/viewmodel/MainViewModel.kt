package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Display
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.VideoRepository
import com.example.model.DisplayInfoItem
import com.example.model.LogEntry
import com.example.model.LogLevel
import com.example.model.MainUiState
import com.example.shizuku.ShizukuController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val videoRepository = VideoRepository(application)
    private val displayManager = application.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val logIdCounter = AtomicLong(1L)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val shizukuController = ShizukuController(
        context = application,
        onLog = { level, message -> appendLog(level, message) },
    )

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            refreshDisplays()
            appendLog(LogLevel.INFO, "Display terhubung: displayId=$displayId")
        }

        override fun onDisplayRemoved(displayId: Int) {
            refreshDisplays()
            appendLog(LogLevel.WARN, "Display dilepas: displayId=$displayId")
        }

        override fun onDisplayChanged(displayId: Int) {
            refreshDisplays()
        }
    }

    init {
        val savedVideo = videoRepository.loadSavedVideo()
        _uiState.update { it.copy(video = savedVideo) }
        appendLog(
            LogLevel.INFO,
            "Aplikasi siap (${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT})."
        )
        if (savedVideo != null) {
            appendLog(
                LogLevel.INFO,
                "Video internal ditemukan: ${savedVideo.originalName} (${savedVideo.resolutionLabel}, ${savedVideo.formattedSize})."
            )
        }

        refreshDisplays()
        displayManager.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))

        viewModelScope.launch {
            shizukuController.state.collect { sState ->
                _uiState.update { it.copy(shizukuState = sState) }
            }
        }
        shizukuController.startListening()
    }

    fun onVideoSelected(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCopyingVideo = true, videoError = null) }
            appendLog(LogLevel.INFO, "Menyalin video dari document picker ke penyimpanan internal…")
            val result = videoRepository.importVideoFromUri(uri)
            result.fold(
                onSuccess = { meta ->
                    _uiState.update {
                        it.copy(
                            video = meta,
                            isCopyingVideo = false,
                            videoError = null,
                            previewPlaying = true,
                        )
                    }
                    appendLog(
                        LogLevel.SUCCESS,
                        "Video tersalin: ${meta.originalName} (${meta.resolutionLabel}, ${meta.formattedDuration}, ${meta.formattedSize})."
                    )
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal menyalin video ke penyimpanan internal."
                    _uiState.update { it.copy(isCopyingVideo = false, videoError = msg) }
                    appendLog(LogLevel.ERROR, msg)
                }
            )
        }
    }

    fun clearVideo() {
        viewModelScope.launch {
            videoRepository.clearVideo()
            _uiState.update { it.copy(video = null, videoError = null) }
            appendLog(LogLevel.INFO, "Video internal dihapus.")
        }
    }

    fun togglePreviewPlayback() {
        _uiState.update { it.copy(previewPlaying = !it.previewPlaying) }
    }

    fun refreshShizukuStatus() {
        shizukuController.refreshStatus()
        refreshDisplays()
        appendLog(LogLevel.INFO, "Status Shizuku & display diperbarui.")
    }

    fun requestShizukuPermission() {
        shizukuController.requestPermission()
    }

    fun bindShizukuUserService() {
        shizukuController.bindUserService()
    }

    fun unbindShizukuUserService() {
        shizukuController.unbindUserService()
    }

    fun applyToDex() {
        if (_uiState.value.isApplying) return
        if (_uiState.value.video == null) {
            appendLog(LogLevel.WARN, "Pilih video terlebih dahulu sebelum menerapkan ke DeX.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true) }
            val result = shizukuController.applyDexWallpaper()
            _uiState.update { it.copy(isApplying = false, verification = result) }
        }
    }

    fun verifyWallpapers() {
        if (_uiState.value.isVerifying) return
        viewModelScope.launch {
            _uiState.update { it.copy(isVerifying = true) }
            val result = shizukuController.inspectWallpapers()
            _uiState.update { it.copy(isVerifying = false, verification = result) }
        }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList()) }
    }

    fun formatLogsForCopy(): String {
        return _uiState.value.logs.joinToString("\n") { entry ->
            "[${entry.timestamp}] [${entry.level.name}] ${entry.message}"
        }
    }

    private fun refreshDisplays() {
        val list = try {
            displayManager.displays.map { display ->
                val metrics = DisplayMetrics()
                @Suppress("DEPRECATION")
                display.getRealMetrics(metrics)
                DisplayInfoItem(
                    displayId = display.displayId,
                    name = display.name ?: "Display ${display.displayId}",
                    width = metrics.widthPixels,
                    height = metrics.heightPixels,
                    refreshRate = display.refreshRate,
                    isExternal = display.displayId != Display.DEFAULT_DISPLAY,
                )
            }.sortedBy { it.displayId }
        } catch (_: Throwable) {
            emptyList()
        }
        _uiState.update { it.copy(displays = list) }
    }

    private fun appendLog(level: LogLevel, message: String) {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = LogEntry(
            id = logIdCounter.getAndIncrement(),
            timestamp = timestamp,
            level = level,
            message = message,
        )
        _uiState.update { state ->
            val updated = (listOf(entry) + state.logs).take(MAX_LOG_ENTRIES)
            state.copy(logs = updated)
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            displayManager.unregisterDisplayListener(displayListener)
        } catch (_: Throwable) {
        }
        shizukuController.stopListening()
    }

    companion object {
        private const val MAX_LOG_ENTRIES = 120
    }
}
