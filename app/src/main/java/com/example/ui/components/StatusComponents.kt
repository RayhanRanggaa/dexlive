package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.WallpaperVerification
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberContainer
import com.example.ui.theme.StatusCoral
import com.example.ui.theme.StatusCoralContainer
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldContainer

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            content = content,
        )
    }
}

@Composable
fun SectionHeader(
    icon: ImageVector,
    title: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    dotColor: Color,
    containerColor: Color,
    textColor: Color = dotColor,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun KeyValueMonoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = valueColor,
            modifier = Modifier.weight(0.58f),
        )
    }
}

@Composable
fun VerificationResultCard(
    verification: WallpaperVerification,
    modifier: Modifier = Modifier,
) {
    val borderColor = when {
        verification.success && verification.phoneUnchanged && verification.dexMatched ->
            StatusEmerald.copy(alpha = 0.45f)
        !verification.phoneUnchanged || !verification.success ->
            StatusCoral.copy(alpha = 0.45f)
        else -> StatusAmber.copy(alpha = 0.45f)
    }

    SectionCard(
        modifier = modifier,
        borderColor = borderColor,
    ) {
        SectionHeader(
            icon = if (verification.success && verification.phoneUnchanged) {
                Icons.Rounded.CheckCircle
            } else {
                Icons.Rounded.ErrorOutline
            },
            title = stringResource(R.string.section_verify_title),
            accentColor = if (verification.success && verification.phoneUnchanged) StatusEmerald else StatusCoral,
            trailing = {
                Text(
                    text = verification.checkedAt,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Error or warning banner if present
        if (!verification.errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (verification.phoneUnchanged) StatusAmberContainer else StatusCoralContainer,
                border = BorderStroke(
                    1.dp,
                    (if (verification.phoneUnchanged) StatusAmber else StatusCoral).copy(alpha = 0.35f),
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = if (verification.phoneUnchanged) {
                            Icons.Rounded.WarningAmber
                        } else {
                            Icons.Rounded.ErrorOutline
                        },
                        contentDescription = null,
                        tint = if (verification.phoneUnchanged) StatusAmber else StatusCoral,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = verification.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (verification.phoneUnchanged) StatusAmber else StatusCoral,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // DeX display status tile
        DisplayVerificationTile(
            icon = Icons.Rounded.DesktopWindows,
            label = stringResource(R.string.label_dex_display),
            value = verification.dexAfter,
            statusLabel = when {
                verification.dexMatched -> stringResource(R.string.status_dex_matched)
                verification.hasSemGet -> stringResource(R.string.status_dex_not_matched)
                else -> stringResource(R.string.status_not_checked)
            },
            accentColor = when {
                verification.dexMatched -> StatusEmerald
                verification.hasSemGet -> StatusAmber
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            containerColor = when {
                verification.dexMatched -> StatusEmeraldContainer
                verification.hasSemGet -> StatusAmberContainer
                else -> MaterialTheme.colorScheme.surfaceContainer
            },
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Phone display protection tile
        DisplayVerificationTile(
            icon = Icons.Rounded.Smartphone,
            label = stringResource(R.string.label_phone_display),
            value = verification.phoneAfter,
            statusLabel = if (verification.phoneUnchanged) {
                stringResource(R.string.status_phone_protected)
            } else {
                stringResource(R.string.status_phone_changed)
            },
            accentColor = if (verification.phoneUnchanged) StatusEmerald else StatusCoral,
            containerColor = if (verification.phoneUnchanged) StatusEmeraldContainer else StatusCoralContainer,
            trailingIcon = Icons.Rounded.Shield,
        )

        if (verification.lockAfter != "-" && verification.lockAfter.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            DisplayVerificationTile(
                icon = Icons.Rounded.Lock,
                label = stringResource(R.string.label_phone_lock),
                value = verification.lockAfter,
                statusLabel = "Referensi",
                accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(modifier = Modifier.height(10.dp))

        KeyValueMonoRow(
            label = "UID Eksekusi",
            value = if (verification.uid >= 0) "${verification.uid}${if (verification.uid == 2000) " (shell)" else ""}" else "-",
        )
        KeyValueMonoRow(
            label = stringResource(R.string.label_flag_used),
            value = if (verification.flagDexValue > 0) {
                "${verification.flagSource} | SYSTEM = ${verification.flagCombined}"
            } else {
                verification.flagSource
            },
        )
        if (verification.setSignatureUsed != "-") {
            KeyValueMonoRow(
                label = stringResource(R.string.label_signature_used),
                value = verification.setSignatureUsed,
                valueColor = MaterialTheme.colorScheme.primary,
            )
        }
        if (verification.getSignatureUsed != "-") {
            KeyValueMonoRow(
                label = "Verifikasi via",
                value = verification.getSignatureUsed,
            )
        }
    }
}

@Composable
private fun DisplayVerificationTile(
    icon: ImageVector,
    label: String,
    value: String,
    statusLabel: String,
    accentColor: Color,
    containerColor: Color,
    trailingIcon: ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (trailingIcon != null) {
                        Icon(
                            imageVector = trailingIcon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accentColor,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
