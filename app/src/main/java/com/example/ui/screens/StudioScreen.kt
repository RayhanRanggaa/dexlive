package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.MainUiState
import com.example.model.ShizukuState
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VerificationResultCard
import com.example.ui.components.VideoPreviewPlayer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldContainer

@Composable
fun StudioScreen(
    uiState: MainUiState,
    onPickVideo: () -> Unit,
    onClearVideo: () -> Unit,
    onTogglePreview: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onBindUserService: () -> Unit,
    onUnbindUserService: () -> Unit,
    onApplyToDex: () -> Unit,
    onVerifyWallpapers: () -> Unit,
    onOpenLivePreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isServiceConnected = uiState.shizukuState is ShizukuState.Connected
    val canApply = uiState.video != null && isServiceConnected && !uiState.isApplying && !uiState.isCopyingVideo

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Studio Header
            item {
                StudioHeader(shizukuState = uiState.shizukuState)
            }

            // Video Preview & Source Card
            item {
                SectionCard {
                    SectionHeader(
                        icon = Icons.Rounded.VideoLibrary,
                        title = stringResource(R.string.section_video_title),
                        trailing = {
                            if (uiState.video != null) {
                                StatusPill(
                                    label = stringResource(R.string.badge_muted_loop),
                                    dotColor = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                )
                            }
                        },
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // 16:9 Preview Container
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ObsidianCanvas),
                    ) {
                        val video = uiState.video
                        if (video != null) {
                            VideoPreviewPlayer(
                                videoPath = video.internalPath,
                                videoUpdatedAtMs = video.updatedAtMs,
                                isPlayingRequested = uiState.previewPlaying,
                                modifier = Modifier.fillMaxSize(),
                            )

                            // Bottom gradient scrim for readability of overlay controls
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                        )
                                    ),
                            )

                            // Top-left metadata pill
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp),
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.58f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "${video.resolutionLabel} · ${video.formattedDuration}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                        ),
                                        color = Color.White,
                                    )
                                }
                            }

                            // Bottom-right play/pause button (48dp touch target)
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp),
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.62f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            ) {
                                IconButton(
                                    onClick = onTogglePreview,
                                    modifier = Modifier.testTag("toggle_preview_button"),
                                ) {
                                    Icon(
                                        imageVector = if (uiState.previewPlaying) {
                                            Icons.Rounded.Pause
                                        } else {
                                            Icons.Rounded.PlayArrow
                                        },
                                        contentDescription = stringResource(R.string.action_toggle_preview),
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }

                            // Bottom-left filename & internal badge
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 12.dp, bottom = 12.dp, end = 68.dp),
                            ) {
                                Text(
                                    text = video.originalName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${video.formattedSize} · ${stringResource(R.string.badge_internal_copy)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusEmerald,
                                )
                            }
                        } else {
                            // Empty state with generated studio ultrawide display illustration
                            val previewPainter = if (LocalInspectionMode.current) {
                                painterResource(R.drawable.img_dex_preview_empty_1798460428512)
                            } else {
                                null
                            }
                            AsyncImage(
                                model = R.drawable.img_dex_preview_empty_1798460428512,
                                contentDescription = stringResource(R.string.empty_video_title),
                                placeholder = previewPainter,
                                error = previewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.15f),
                                                Color.Black.copy(alpha = 0.78f),
                                            )
                                        )
                                    )
                                    .padding(14.dp),
                                contentAlignment = Alignment.BottomStart,
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.empty_video_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(R.string.empty_video_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // Copy progress overlay
                        if (uiState.isCopyingVideo) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.72f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(32.dp),
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.video_copying),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }

                    // Video error message
                    if (!uiState.videoError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusCoralContainer,
                            border = BorderStroke(1.dp, StatusCoral.copy(alpha = 0.35f)),
                        ) {
                            Text(
                                text = uiState.videoError,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusCoral,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Pick / Clear action buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = onPickVideo,
                            enabled = !uiState.isCopyingVideo,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pick_video_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (uiState.video == null) R.string.action_pick_video
                                    else R.string.action_change_video
                                ),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        if (uiState.video != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            ) {
                                IconButton(
                                    onClick = onClearVideo,
                                    enabled = !uiState.isCopyingVideo,
                                    modifier = Modifier.testTag("clear_video_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.action_clear_video),
                                        tint = StatusCoral,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Shizuku & UserService Card
            item {
                ShizukuStatusCard(
                    state = uiState.shizukuState,
                    onRefresh = onRefreshShizuku,
                    onRequestPermission = onRequestShizukuPermission,
                    onBindService = onBindUserService,
                    onUnbindService = onUnbindUserService,
                )
            }

            // Apply to DeX Card
            item {
                SectionCard(
                    borderColor = if (canApply) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                ) {
                    SectionHeader(
                        icon = Icons.Rounded.DesktopWindows,
                        title = stringResource(R.string.section_apply_title),
                        accentColor = MaterialTheme.colorScheme.primary,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Safety notice
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusEmeraldContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.25f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = StatusEmerald,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.apply_safety_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Blocker hint if not ready
                    val blocker = when {
                        uiState.video == null -> stringResource(R.string.apply_blocker_no_video)
                        !isServiceConnected -> stringResource(R.string.apply_blocker_no_service)
                        else -> null
                    }
                    if (blocker != null) {
                        Text(
                            text = blocker,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAmber,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Button(
                        onClick = onApplyToDex,
                        enabled = canApply,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("apply_dex_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        if (uiState.isApplying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.action_applying_dex),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.RocketLaunch,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_apply_dex),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onVerifyWallpapers,
                            enabled = isServiceConnected && !uiState.isVerifying && !uiState.isApplying,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("verify_status_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            if (uiState.isVerifying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_verify_status),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenLivePreview,
                            enabled = uiState.video != null,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_live_preview_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_open_preview),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Verification Result Card
            item {
                AnimatedVisibility(
                    visible = uiState.verification != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    uiState.verification?.let { verification ->
                        VerificationResultCard(verification = verification)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun StudioHeader(shizukuState: ShizukuState) {
    val (pillLabel, pillDot, pillBg) = when (shizukuState) {
        is ShizukuState.Connected -> Triple(
            stringResource(R.string.status_uid_format, shizukuState.uid),
            if (shizukuState.uid == 2000 || shizukuState.uid == 0) StatusEmerald else StatusAmber,
            if (shizukuState.uid == 2000 || shizukuState.uid == 0) StatusEmeraldContainer else StatusAmberContainer,
        )
        is ShizukuState.ReadyToBind, is ShizukuState.Binding -> Triple(
            "Shizuku Siap",
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer,
        )
        is ShizukuState.PermissionRequired -> Triple(
            "Perlu Izin",
            StatusAmber,
            StatusAmberContainer,
        )
        is ShizukuState.Checking -> Triple(
            "Memeriksa…",
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceContainer,
        )
        else -> Triple(
            stringResource(R.string.status_disconnected),
            StatusCoral,
            StatusCoralContainer,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.app_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        StatusPill(
            label = pillLabel,
            dotColor = pillDot,
            containerColor = pillBg,
        )
    }
}

@Composable
private fun ShizukuStatusCard(
    state: ShizukuState,
    onRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    onBindService: () -> Unit,
    onUnbindService: () -> Unit,
) {
    val accentColor = when (state) {
        is ShizukuState.Connected -> StatusEmerald
        is ShizukuState.ReadyToBind, is ShizukuState.Binding -> MaterialTheme.colorScheme.primary
        is ShizukuState.PermissionRequired -> StatusAmber
        is ShizukuState.Checking -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> StatusCoral
    }

    SectionCard(
        borderColor = if (state is ShizukuState.Connected) {
            StatusEmerald.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.outline
        },
    ) {
        SectionHeader(
            icon = Icons.Rounded.Security,
            title = stringResource(R.string.section_shizuku_title),
            accentColor = accentColor,
            trailing = {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_shizuku_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_retry_check),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        )

        Spacer(modifier = Modifier.height(10.dp))

        val (headline, description) = when (state) {
            is ShizukuState.Checking -> stringResource(R.string.shizuku_checking) to
                "Memeriksa binder Shizuku dan status izin…"
            is ShizukuState.NotInstalled -> stringResource(R.string.shizuku_not_installed) to
                stringResource(R.string.shizuku_not_installed_hint)
            is ShizukuState.NotRunning -> stringResource(R.string.shizuku_not_running) to
                stringResource(R.string.shizuku_not_running_hint)
            is ShizukuState.PermissionRequired -> stringResource(R.string.shizuku_permission_required) to
                stringResource(R.string.shizuku_permission_hint)
            is ShizukuState.ReadyToBind -> stringResource(R.string.shizuku_ready) to
                "Klik tombol di bawah untuk menjalankan DexWallpaperUserService dengan UID shell (2000)."
            is ShizukuState.Binding -> stringResource(R.string.shizuku_binding) to
                "Memulai proses UserService terisolasi melalui Shizuku…"
            is ShizukuState.Connected -> {
                val title = if (state.uid == 2000) {
                    stringResource(R.string.shizuku_connected_shell, state.uid)
                } else {
                    stringResource(R.string.shizuku_connected_other, state.uid)
                }
                title to "PID proses: ${state.pid} · Siap memanggil IWallpaperManager via reflection."
            }
            is ShizukuState.Error -> "Koneksi Shizuku bermasalah" to state.message
        }

        Text(
            text = headline,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accentColor,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(12.dp))

        when (state) {
            is ShizukuState.PermissionRequired -> {
                FilledTonalButton(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("request_shizuku_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_request_shizuku))
                }
            }

            is ShizukuState.ReadyToBind -> {
                FilledTonalButton(
                    onClick = onBindService,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("bind_service_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_bind_service))
                }
            }

            is ShizukuState.Binding -> {
                OutlinedButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.shizuku_binding))
                }
            }

            is ShizukuState.Connected -> {
                OutlinedButton(
                    onClick = onUnbindService,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("unbind_service_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LinkOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_unbind_service))
                }
            }

            else -> {
                OutlinedButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("retry_shizuku_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_retry_check))
                }
            }
        }
    }
}
