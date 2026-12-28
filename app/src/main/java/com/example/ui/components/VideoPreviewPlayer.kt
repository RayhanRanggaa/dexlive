package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.R
import java.io.File

@Composable
fun VideoPreviewPlayer(
    videoPath: String,
    videoUpdatedAtMs: Long,
    isPlayingRequested: Boolean,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }
    var hasError by remember(videoPath, videoUpdatedAtMs) { mutableStateOf(false) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var prepared by remember(videoPath, videoUpdatedAtMs) { mutableStateOf(false) }
    var viewWidth by remember { mutableIntStateOf(0) }
    var viewHeight by remember { mutableIntStateOf(0) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var activeTextureView by remember { mutableStateOf<TextureView?>(null) }
    var activeSurface by remember { mutableStateOf<Surface?>(null) }

    fun applyCenterCrop(tv: TextureView?, vw: Int, vh: Int, vidW: Int, vidH: Int) {
        if (tv == null || vw <= 0 || vh <= 0 || vidW <= 0 || vidH <= 0) return
        val viewRatio = vw.toFloat() / vh.toFloat()
        val videoRatio = vidW.toFloat() / vidH.toFloat()
        val scaleX: Float
        val scaleY: Float
        if (videoRatio > viewRatio) {
            scaleX = videoRatio / viewRatio
            scaleY = 1f
        } else {
            scaleX = 1f
            scaleY = viewRatio / videoRatio
        }
        val matrix = Matrix()
        matrix.setScale(scaleX, scaleY, vw / 2f, vh / 2f)
        tv.setTransform(matrix)
    }

    fun releaseMedia() {
        val mp = mediaPlayerRef
        mediaPlayerRef = null
        prepared = false
        if (mp != null) {
            try {
                mp.setOnPreparedListener(null)
                mp.setOnErrorListener(null)
                mp.setOnVideoSizeChangedListener(null)
                if (mp.isPlaying) mp.stop()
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

    fun startIfAllowed() {
        val mp = mediaPlayerRef ?: return
        if (prepared && isPlayingRequested && isResumed) {
            try {
                if (!mp.isPlaying) {
                    mp.setVolume(0f, 0f)
                    mp.start()
                }
            } catch (_: Throwable) {
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    startIfAllowed()
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isResumed = false
                    try {
                        mediaPlayerRef?.let { if (it.isPlaying) it.pause() }
                    } catch (_: Throwable) {
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            releaseMedia()
            activeSurface?.release()
            activeSurface = null
        }
    }

    LaunchedEffect(isPlayingRequested, isResumed, prepared) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!prepared) return@LaunchedEffect
        try {
            if (isPlayingRequested && isResumed) {
                if (!mp.isPlaying) {
                    mp.setVolume(0f, 0f)
                    mp.start()
                }
            } else {
                if (mp.isPlaying) mp.pause()
            }
        } catch (_: Throwable) {
        }
    }

    LaunchedEffect(videoPath, videoUpdatedAtMs, activeSurface) {
        val surface = activeSurface ?: return@LaunchedEffect
        if (!surface.isValid) return@LaunchedEffect
        val file = File(videoPath)
        if (!file.exists() || file.length() <= 0L) {
            hasError = true
            return@LaunchedEffect
        }
        hasError = false
        releaseMedia()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                setSurface(surface)
                setDataSource(file.absolutePath)
                isLooping = true
                setVolume(0f, 0f)
                setOnVideoSizeChangedListener { _, w, h ->
                    videoWidth = w
                    videoHeight = h
                    applyCenterCrop(activeTextureView, viewWidth, viewHeight, w, h)
                }
                setOnPreparedListener { player ->
                    if (player !== mediaPlayerRef) return@setOnPreparedListener
                    prepared = true
                    videoWidth = player.videoWidth
                    videoHeight = player.videoHeight
                    applyCenterCrop(activeTextureView, viewWidth, viewHeight, videoWidth, videoHeight)
                    if (isPlayingRequested && isResumed) {
                        try {
                            player.start()
                        } catch (_: Throwable) {
                        }
                    } else {
                        try {
                            player.seekTo(0)
                        } catch (_: Throwable) {
                        }
                    }
                }
                setOnErrorListener { _, _, _ ->
                    hasError = true
                    releaseMedia()
                    true
                }
                prepareAsync()
            }
            mediaPlayerRef = mp
        } catch (_: Throwable) {
            hasError = true
            releaseMedia()
        }
    }

    Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                TextureView(context).apply {
                    activeTextureView = this
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            st: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            viewWidth = width
                            viewHeight = height
                            activeSurface?.release()
                            activeSurface = Surface(st)
                            applyCenterCrop(this@apply, width, height, videoWidth, videoHeight)
                        }

                        override fun onSurfaceTextureSizeChanged(
                            st: SurfaceTexture,
                            width: Int,
                            height: Int,
                        ) {
                            viewWidth = width
                            viewHeight = height
                            applyCenterCrop(this@apply, width, height, videoWidth, videoHeight)
                        }

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            releaseMedia()
                            activeSurface?.release()
                            activeSurface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }
                }
            },
        )

        if (hasError) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.preview_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
