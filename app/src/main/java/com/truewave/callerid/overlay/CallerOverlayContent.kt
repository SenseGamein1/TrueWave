package com.truewave.callerid.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.ui.components.SpamRiskBar
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import com.truewave.callerid.ui.theme.TrueWaveTheme
import com.truewave.callerid.util.PhoneNormalizer
import kotlin.math.abs

@Immutable
data class OverlayUiState(
    val visible: Boolean = false,
    val rawNumber: String = "",
    val isOutgoing: Boolean = false,
    val isLoading: Boolean = true,
    val minimized: Boolean = false,
    val profile: CallerProfile? = null
)

@Composable
fun CallerOverlayContent(
    state: OverlayUiState,
    settings: TrueWaveSettings,
    onDragDeltaY: (Float) -> Unit,
    onDragFinished: () -> Unit,
    onDismiss: () -> Unit,
    onToggleMinimize: () -> Unit,
    onCopyNumber: (String) -> Unit,
    onSilenceRinger: () -> Unit
) {
    TrueWaveTheme(settings = settings) {
        val profile = state.profile
        val isSpam = (profile?.spamScore ?: 0) >= settings.spamScoreThreshold ||
            profile?.verdict == SpamVerdict.HIGH_RISK_SPAM ||
            profile?.verdict == SpamVerdict.BLOCKED
        val isSuspected = !isSpam && ((profile?.spamScore ?: 0) >= 4 || profile?.verdict == SpamVerdict.SUSPECTED_SPAM)
        val isBusiness = profile?.isVerified == true || profile?.isBusiness == true

        val style = LocalTrueWaveThemeStyle.current
        val containerTarget = when {
            isSpam -> style.semantic.spamContainer
            isSuspected -> style.semantic.suspectContainer
            isBusiness -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
        val onContainerColor = when {
            isSpam -> style.semantic.onSpamContainer
            isSuspected -> style.semantic.onSuspectContainer
            isBusiness -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        }
        val accentTint = when {
            isSpam -> style.semantic.spamAccent
            isSuspected -> style.semantic.suspectAccent
            else -> MaterialTheme.colorScheme.primary
        }
        val containerColor = if (style.ultraLite) {
            containerTarget
        } else {
            animateColorAsState(containerTarget, label = "overlayColor").value
        }

        var horizontalDrag by remember { mutableFloatStateOf(0f) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            if (abs(horizontalDrag) > 180f) {
                                onDismiss()
                            } else {
                                onDragFinished()
                            }
                            horizontalDrag = 0f
                        },
                        onDragCancel = {
                            horizontalDrag = 0f
                            onDragFinished()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (abs(dragAmount.x) > abs(dragAmount.y) * 1.4f) {
                                horizontalDrag += dragAmount.x
                            } else {
                                onDragDeltaY(dragAmount.y)
                            }
                        }
                    )
                }
        ) {
            if (state.minimized) {
                Surface(
                    onClick = onToggleMinimize,
                    shape = RoundedCornerShape(24.dp),
                    color = containerColor,
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp,
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isSpam) Icons.Rounded.Warning else Icons.Rounded.Waves,
                            contentDescription = null,
                            tint = onContainerColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = profile?.displayName ?: PhoneNormalizer.formatDisplay(state.rawNumber),
                            color = onContainerColor,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                return@Box
            }

            Surface(
                onClick = { if (settings.overlayTapToDismiss) onDismiss() },
                shape = style.cardShape,
                color = containerColor,
                border = BorderStroke(1.dp, accentTint.copy(alpha = 0.42f)),
                tonalElevation = if (style.ultraLite) 0.dp else 6.dp,
                shadowElevation = if (style.ultraLite) 0.dp else 10.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header row: Brand badge + Call State + Source + Dismiss/Minimize
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = onContainerColor.copy(alpha = 0.14f)
                            ) {
                                Icon(
                                    imageVector = when {
                                        isSpam -> Icons.Rounded.GppBad
                                        isBusiness -> Icons.Rounded.Verified
                                        else -> Icons.Rounded.Waves
                                    },
                                    contentDescription = null,
                                    tint = onContainerColor,
                                    modifier = Modifier
                                        .padding(5.dp)
                                        .size(15.dp)
                                )
                            }
                            Text(
                                text = buildString {
                                    append(if (state.isOutgoing) "OUTGOING" else "INCOMING")
                                    profile?.source?.let { append(" • ${it.label}") }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = onContainerColor.copy(alpha = 0.8f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onToggleMinimize,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.UnfoldLess,
                                    contentDescription = "Minimize",
                                    tint = onContainerColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss",
                                    tint = onContainerColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Caller Name + Number
                    if (state.isLoading && profile == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height(20.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(onContainerColor.copy(alpha = 0.18f))
                            )
                            Text(
                                text = PhoneNormalizer.formatDisplay(state.rawNumber),
                                style = MaterialTheme.typography.bodyMedium,
                                color = onContainerColor.copy(alpha = 0.8f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = profile?.displayName ?: PhoneNormalizer.formatDisplay(state.rawNumber),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = onContainerColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (profile?.isVerified == true) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = "Verified",
                                        tint = onContainerColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (!profile?.altName.isNullOrBlank() && settings.overlayStyle != CallOverlayStyle.COMPACT) {
                                Text(
                                    text = profile!!.altName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onContainerColor.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Text(
                                text = PhoneNormalizer.formatDisplay(state.rawNumber),
                                style = MaterialTheme.typography.bodyMedium,
                                color = onContainerColor.copy(alpha = 0.85f)
                            )
                        }
                    }

                    // Carrier / Location + Spam Risk Gauge (Standard & Detailed)
                    if (settings.overlayStyle != CallOverlayStyle.COMPACT && profile != null) {
                        if (settings.overlayShowCarrierLocation && (profile.carrier.isNotBlank() || profile.region.isNotBlank())) {
                            val meta = listOfNotNull(
                                profile.carrier.takeIf { it.isNotBlank() },
                                profile.region.takeIf { it.isNotBlank() },
                                profile.numberType.takeIf { it != NumberType.UNKNOWN }?.label
                            ).joinToString(" • ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = onContainerColor.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (settings.overlayShowSpamMeter && (profile.spamScore > 0 || isSpam || isSuspected)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = when {
                                            isSpam -> "HIGH SPAM RISK (${profile.spamScore}/10)"
                                            isSuspected -> "SUSPECTED SPAM (${profile.spamScore}/10)"
                                            else -> "Risk Score ${profile.spamScore}/10"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = onContainerColor
                                    )
                                    if (profile.spamReportsCount > 0) {
                                        Text(
                                            text = "${profile.spamReportsCount} reports",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onContainerColor.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                                SpamRiskBar(
                                    score = profile.spamScore,
                                    barColor = accentTint,
                                    trackColor = onContainerColor.copy(alpha = 0.16f)
                                )
                            }
                        }

                        // Tags & Custom Note in Detailed mode
                        if (settings.overlayStyle == CallOverlayStyle.DETAILED) {
                            if (profile.customNote.isNotBlank()) {
                                Text(
                                    text = "Note: ${profile.customNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onContainerColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (profile.tags.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    profile.tags.take(3).forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = onContainerColor.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = tag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = onContainerColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Compact Mini-Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!state.isOutgoing) {
                            FilledTonalButton(
                                onClick = onSilenceRinger,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeOff, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Silence", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        FilledTonalButton(
                            onClick = { onCopyNumber(state.rawNumber) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Dismiss", color = onContainerColor, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
