package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DisplayInfoItem
import com.example.model.LogEntry
import com.example.model.LogLevel
import com.example.model.MainUiState
import com.example.ui.components.KeyValueMonoRow
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldContainer
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    uiState: MainUiState,
    onRefresh: () -> Unit,
    onClearLogs: () -> Unit,
    onFormatLogsForCopy: () -> String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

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
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.nav_diagnostics),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Detail display, signature & log IPC",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("diag_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_retry_check),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // Connected displays card
            item {
                SectionCard {
                    SectionHeader(
                        icon = Icons.Rounded.DesktopWindows,
                        title = stringResource(R.string.diag_displays_title),
                        trailing = {
                            StatusPill(
                                label = "${uiState.displays.size} layar",
                                dotColor = if (uiState.displays.any { it.isExternal }) {
                                    StatusEmerald
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                containerColor = if (uiState.displays.any { it.isExternal }) {
                                    StatusEmeraldContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                            )
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (uiState.displays.isEmpty()) {
                        Text(
                            text = "Tidak ada display terdeteksi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        uiState.displays.forEachIndexed { index, display ->
                            DisplayRowItem(display)
                            if (index < uiState.displays.lastIndex) {
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }

            // Device Environment & Reflections
            item {
                SectionCard {
                    SectionHeader(
                        icon = Icons.Rounded.Memory,
                        title = stringResource(R.string.diag_env_title),
                        accentColor = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    KeyValueMonoRow(
                        label = "Perangkat",
                        value = "${Build.MANUFACTURER} ${Build.MODEL}",
                    )
                    KeyValueMonoRow(
                        label = "Android / SDK",
                        value = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    )
                    KeyValueMonoRow(
                        label = "Package",
                        value = context.packageName,
                    )
                    KeyValueMonoRow(
                        label = "Calling Pkg",
                        value = "com.android.shell",
                    )

                    val ver = uiState.verification
                    if (ver != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Spacer(modifier = Modifier.height(8.dp))
                        KeyValueMonoRow(
                            label = "setWallpaperComponentChecked",
                            value = ver.availableSetSignatures,
                            valueColor = MaterialTheme.colorScheme.primary,
                        )
                        KeyValueMonoRow(
                            label = "semGetWallpaperComponent",
                            value = ver.availableGetSignatures,
                            valueColor = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            // WallpaperService behavior summary
            item {
                SectionCard {
                    SectionHeader(
                        icon = Icons.Rounded.Tune,
                        title = stringResource(R.string.diag_architecture_title),
                        accentColor = StatusEmerald,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.diag_architecture_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Activity Logs header
            item {
                SectionCard {
                    SectionHeader(
                        icon = Icons.Rounded.Terminal,
                        title = stringResource(R.string.diag_logs_title),
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(
                                            ClipData.newPlainText("DeX Logs", onFormatLogsForCopy())
                                        )
                                        Toast.makeText(context, "Log disalin ke clipboard", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.testTag("diag_copy_logs_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.diag_copy_logs),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = onClearLogs,
                                    modifier = Modifier.testTag("diag_clear_logs_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.diag_clear_logs),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                    )
                    if (uiState.logs.isEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.diag_empty_logs),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (uiState.logs.isNotEmpty()) {
                items(items = uiState.logs, key = { it.id }) { entry ->
                    LogEntryRow(entry)
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun DisplayRowItem(display: DisplayInfoItem) {
    val accent = if (display.isExternal) StatusEmerald else MaterialTheme.colorScheme.primary
    val bg = if (display.isExternal) {
        StatusEmeraldContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = if (display.isExternal) Icons.Rounded.DesktopWindows else Icons.Rounded.Smartphone,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = display.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${display.width}×${display.height} · ${
                            String.format(Locale.US, "%.0f Hz", display.refreshRate)
                        }",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusPill(
                label = if (display.isExternal) "id=${display.displayId} · PUTAR" else "id=${display.displayId} · SKIP",
                dotColor = accent,
                containerColor = accent.copy(alpha = 0.14f),
            )
        }
    }
}

@Composable
private fun LogEntryRow(entry: LogEntry) {
    val (color, container) = when (entry.level) {
        LogLevel.INFO -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.surface
        LogLevel.SUCCESS -> StatusEmerald to StatusEmeraldContainer.copy(alpha = 0.35f)
        LogLevel.WARN -> StatusAmber to StatusAmberContainer.copy(alpha = 0.35f)
        LogLevel.ERROR -> StatusCoral to StatusCoralContainer.copy(alpha = 0.35f)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = container,
        border = BorderStroke(1.dp, color.copy(alpha = 0.22f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(color.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = entry.level.name.take(4),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = color,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.timestamp,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = entry.message,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                )
            }
        }
    }
}
