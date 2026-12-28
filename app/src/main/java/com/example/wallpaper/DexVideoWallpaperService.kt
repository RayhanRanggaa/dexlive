package com.example.wallpaper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.Display
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import com.example.data.VideoRepository
import java.io.File

/**
 * Live WallpaperService for Samsung DeX.
 * Plays the imported internal video in a muted loop via MediaPlayer
 * ONLY on external displays (displayId != Display.DEFAULT_DISPLAY) or in preview mode.
 * Pauses automatically whenever the surface becomes invisible.
 */
class DexVideoWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = DexVideoEngine()

    inner class DexVideoEngine : Engine() {
        private var mediaPlayer: MediaPlayer? = null
        private var isSurfaceReady = false
        private var isVisibleEngine = false
        private var isPrepared = false
        private var currentVideoSignature: String = ""
        private var receiverRegistered = false

        private val videoUpdateReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == VideoRepository.ACTION_VIDEO_UPDATED) {
                    Log.i(TAG, "Received VIDEO_UPDATED broadcast (preview=$isPreview, displayId=${resolveDisplayId()})")
                    currentVideoSignature = ""
                    if (shouldPlayOnThisEngine() && isSurfaceReady) {
                        prepareAndSyncPlayback(forceReload = true)
                    } else if (!hasVideoFile()) {
                        releasePlayer()
                        drawIdleFrame()
                    }
                }
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            val displayId = resolveDisplayId()
            Log.i(TAG, "Engine created: isPreview=$isPreview displayId=$displayId allowed=${shouldPlayOnThisEngine()}")

            val filter = IntentFilter(VideoRepository.ACTION_VIDEO_UPDATED)
            try {
                ContextCompat.registerReceiver(
                    this@DexVideoWallpaperService,
                    videoUpdateReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                receiverRegistered = true
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to register videoUpdateReceiver: ${t.message}")
            }
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            isSurfaceReady = true
            if (shouldPlayOnThisEngine()) {
                prepareAndSyncPlayback(forceReload = true)
            } else {
                Log.i(TAG, "Skipping video playback on primary display (displayId=0, isPreview=false)")
                drawIdleFrame()
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            if (shouldPlayOnThisEngine()) {
                mediaPlayer?.let { player ->
                    try {
                        player.setDisplay(holder)
                        player.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                    } catch (t: Throwable) {
                        Log.w(TAG, "onSurfaceChanged update failed: ${t.message}")
                    }
                } ?: prepareAndSyncPlayback(forceReload = false)
            } else {
                drawIdleFrame()
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            isVisibleEngine = visible
            if (!shouldPlayOnThisEngine()) {
                pausePlayer()
                return
            }

            if (visible) {
                if (isSurfaceReady) {
                    val file = internalVideoFile()
                    val signature = if (file.exists()) "${file.length()}_${file.lastModified()}" else ""
                    if (mediaPlayer == null || signature != currentVideoSignature) {
                        prepareAndSyncPlayback(forceReload = true)
                    } else if (isPrepared) {
                        startPlayer()
                    }
                }
            } else {
                pausePlayer()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            isSurfaceReady = false
            pausePlayer()
            releasePlayer()
        }

        override fun onDestroy() {
            super.onDestroy()
            if (receiverRegistered) {
                try {
                    unregisterReceiver(videoUpdateReceiver)
                } catch (_: Throwable) {
                }
                receiverRegistered = false
            }
            releasePlayer()
        }

        private fun shouldPlayOnThisEngine(): Boolean {
            if (isPreview) return true
            val displayId = resolveDisplayId()
            return displayId != Display.DEFAULT_DISPLAY
        }

        private fun resolveDisplayId(): Int {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    displayContext?.display?.displayId ?: Display.DEFAULT_DISPLAY
                } catch (t: Throwable) {
                    Log.w(TAG, "displayContext lookup failed: ${t.message}")
                    Display.DEFAULT_DISPLAY
                }
            } else {
                // API 29 fallback via reflection if OEM exposes getDisplayContext()
                try {
                    val method = Engine::class.java.getMethod("getDisplayContext")
                    val ctx = method.invoke(this) as? Context
                    @Suppress("DEPRECATION")
                    ctx?.display?.displayId ?: Display.DEFAULT_DISPLAY
                } catch (_: Throwable) {
                    Display.DEFAULT_DISPLAY
                }
            }
        }

        private fun internalVideoFile(): File {
            return File(this@DexVideoWallpaperService.filesDir, VideoRepository.INTERNAL_VIDEO_FILENAME)
        }

        private fun hasVideoFile(): Boolean {
            val f = internalVideoFile()
            return f.exists() && f.length() > 0L
        }

        private fun prepareAndSyncPlayback(forceReload: Boolean) {
            val file = internalVideoFile()
            if (!file.exists() || file.length() <= 0L) {
                releasePlayer()
                drawIdleFrame()
                return
            }

            val signature = "${file.length()}_${file.lastModified()}"
            if (!forceReload && mediaPlayer != null && signature == currentVideoSignature) {
                if (isVisibleEngine && isPrepared) startPlayer() else pausePlayer()
                return
            }

            releasePlayer()
            currentVideoSignature = signature
            isPrepared = false

            val holder = surfaceHolder
            if (holder == null || !holder.surface.isValid) {
                return
            }

            try {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                            .build()
                    )
                    setSurface(holder.surface)
                    setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                    setDataSource(file.absolutePath)
                    isLooping = true
                    setVolume(0f, 0f)
                    setOnPreparedListener { mp ->
                        if (mp !== mediaPlayer) return@setOnPreparedListener
                        isPrepared = true
                        mp.setVolume(0f, 0f)
                        mp.isLooping = true
                        if (shouldPlayOnThisEngine() && isVisibleEngine && isSurfaceReady) {
                            startPlayer()
                        }
                    }
                    setOnErrorListener { _, what, extra ->
                        Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                        isPrepared = false
                        releasePlayer()
                        drawIdleFrame()
                        true
                    }
                    prepareAsync()
                }
                mediaPlayer = player
            } catch (t: Throwable) {
                Log.e(TAG, "Failed preparing MediaPlayer: ${t.message}")
                releasePlayer()
                drawIdleFrame()
            }
        }

        private fun startPlayer() {
            try {
                mediaPlayer?.let { mp ->
                    if (isPrepared && !mp.isPlaying) {
                        mp.setVolume(0f, 0f)
                        mp.start()
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "startPlayer failed: ${t.message}")
            }
        }

        private fun pausePlayer() {
            try {
                mediaPlayer?.let { mp ->
                    if (isPrepared && mp.isPlaying) {
                        mp.pause()
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "pausePlayer failed: ${t.message}")
            }
        }

        private fun releasePlayer() {
            val mp = mediaPlayer
            mediaPlayer = null
            isPrepared = false
            if (mp != null) {
                try {
                    mp.setOnPreparedListener(null)
                    mp.setOnErrorListener(null)
                    if (mp.isPlaying) {
                        mp.stop()
                    }
                } catch (_: Throwable) {
                }
                try {
                    mp.reset()
                } catch (_: Throwable) {
                }
                try {
                    mp.release()
                } catch (_: Throwable) {
                }
            }
        }

        private fun drawIdleFrame() {
            val holder = surfaceHolder ?: return
            if (!holder.surface.isValid) return
            val canvas = try {
                holder.lockCanvas()
            } catch (_: Throwable) {
                null
            } ?: return
            try {
                canvas.drawColor(Color.parseColor("#0A0D12"))
            } finally {
                try {
                    holder.unlockCanvasAndPost(canvas)
                } catch (_: Throwable) {
                }
            }
        }
    }

    companion object {
        private const val TAG = "DexVideoWallpaperSvc"
    }
}
