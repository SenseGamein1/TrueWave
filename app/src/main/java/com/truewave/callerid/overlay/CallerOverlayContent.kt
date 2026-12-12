package com.truewave.callerid.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.ui.components.CallerAvatar
import com.truewave.callerid.ui.components.SpamRiskBar
import com.truewave.callerid.ui.components.applePressScale
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import com.truewave.callerid.ui.theme.TrueWaveTheme
import com.truewave.callerid.util.PhoneNormalizer
import kotlin.math.abs
import kotlin.math.sin

@Immutable
data class OverlayUiState(
    val visible: Boolean = false,
    val rawNumber: String = "",
    val isOutgoing: Boolean = false,
    val isLoading: Boolean = true,
    val minimized: Boolean = false,
    val profile: CallerProfile? = null
)

/**
 * Signature Pre-Call Ringing Overlay inspired by Apple Contact Posters + Dynamic Island
 * crafted strictly with Material 3 Expressive tonal layers, vector Canvas art, and zero blur shaders.
 */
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
        val style = LocalTrueWaveThemeStyle.current
        val profile = state.profile
        val isSpam = (profile?.spamScore ?: 0) >= settings.spamScoreThreshold ||
            profile?.verdict == SpamVerdict.HIGH_RISK_SPAM ||
            profile?.verdict == SpamVerdict.BLOCKED
        val isSuspected = !isSpam && ((profile?.spamScore ?: 0) >= 4 || profile?.verdict == SpamVerdict.SUSPECTED_SPAM)
        val isBusiness = profile?.isVerified == true || profile?.isBusiness == true

        val topGradientStart = when {
            isSpam -> Color(0xFF4C0D16)
            isSuspected -> Color(0xFF452408)
            isBusiness -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
            else -> Color(0xFF141B29)
        }
        val bottomGradientEnd = when {
            isSpam -> Color(0xFF1A090D)
            isSuspected -> Color(0xFF1B1107)
            isBusiness -> Color(0xFF0C1524)
            else -> Color(0xFF0B0F17)
        }
        val onContainerColor = when {
            isSpam -> Color(0xFFFFE4E6)
            isSuspected -> Color(0xFFFEF3C7)
            else -> Color(0xFFF1F5F9)
        }
        val accentTint = when {
            isSpam -> Color(0xFFFB7185)
            isSuspected -> Color(0xFFFBBF24)
            isBusiness -> MaterialTheme.colorScheme.primary
            else -> Color(0xFF38BDF8)
        }
        val animatedAccent = if (style.ultraLite) {
            accentTint
        } else {
            animateColorAsState(accentTint, label = "overlayAccent").value
        }

        // Smooth radar pulse & equalizer wave animation while ringing
        val pulseTransition = rememberInfiniteTransition(label = "ringPulse")
        val ringPhase by if (style.ultraLite) {
            remember { mutableFloatStateOf(0.4f) }
        } else {
            pulseTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1800, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "ringPhase"
            )
        }
        val orbitDeg by if (style.ultraLite) {
            remember { mutableFloatStateOf(0f) }
        } else {
            pulseTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(3400, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "orbitDeg"
            )
        }

        val enterProgress = remember { Animatable(if (style.ultraLite) 1f else 0f) }
        LaunchedEffect(state.visible) {
            if (state.visible && !style.ultraLite) {
                enterProgress.snapTo(0f)
                enterProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                )
            } else {
                enterProgress.snapTo(1f)
            }
        }

        var horizontalDrag by remember { mutableFloatStateOf(0f) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .graphicsLayer {
                    val p = enterProgress.value
                    val s = 0.93f + 0.07f * p
                    scaleX = s
                    scaleY = s
                    alpha = p
                    translationX = horizontalDrag * 0.35f
                }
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
            // Minimized Dynamic Island Capsule
            if (state.minimized) {
                Surface(
                    onClick = onToggleMinimize,
                    shape = CircleShape,
                    color = Color(0xFF0E131D),
                    border = BorderStroke(1.2.dp, animatedAccent.copy(alpha = 0.55f)),
                    shadowElevation = 10.dp,
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 8.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CallerAvatar(
                            displayName = profile?.displayName ?: state.rawNumber,
                            isSpam = isSpam,
                            isVerified = isBusiness,
                            photoUri = if (settings.overlayShowAvatar) profile?.avatarUrl?.takeIf { it.isNotBlank() } else null,
                            tint = animatedAccent,
                            size = 28.dp
                        )
                        Text(
                            text = profile?.displayName ?: PhoneNormalizer.formatDisplay(state.rawNumber),
                            color = onContainerColor,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(animatedAccent)
                        )
                    }
                }
                return@Box
            }

            // Full Contact-Poster Floating Call Stage
            Surface(
                onClick = { if (settings.overlayTapToDismiss) onDismiss() },
                shape = RoundedCornerShape(30.dp),
                color = Color.Transparent,
                border = BorderStroke(1.15.dp, animatedAccent.copy(alpha = 0.52f)),
                shadowElevation = if (style.ultraLite) 0.dp else 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(topGradientStart, bottomGradientEnd)))
                ) {
                    // Decorative Contact-Poster wave ribbons + subtle breathing radar arcs (pure vector, zero blur)
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val breath = 0.04f * sin(ringPhase * 2f * Math.PI).toFloat()
                        val origin = Offset(size.width * 0.88f, size.height * 0.16f)
                        listOf(0.28f, 0.48f, 0.68f).forEachIndexed { idx, factor ->
                            drawCircle(
                                color = animatedAccent.copy(alpha = (0.09f - idx * 0.022f + breath * 0.3f).coerceIn(0.01f, 0.16f)),
                                radius = size.width * (factor + breath * 0.25f),
                                center = origin,
                                style = Stroke(width = 1.4.dp.toPx())
                            )
                        }
                        val wavePath = Path().apply {
                            val yBase = size.height * 0.82f
                            moveTo(0f, yBase)
                            cubicTo(
                                size.width * 0.3f,
                                yBase - (24.dp.toPx() * (1f + breath * 2f)),
                                size.width * 0.68f,
                                yBase + (18.dp.toPx() * (1f - breath * 2f)),
                                size.width,
                                yBase - 8.dp.toPx()
                            )
                            lineTo(size.width, size.height)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(
                            path = wavePath,
                            brush = Brush.verticalGradient(
                                colors = listOf(animatedAccent.copy(alpha = 0.08f), Color.Transparent)
                            )
                        )
                    }

                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Top Dynamic-Island Style Pill Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.35f),
                                border = BorderStroke(0.75.dp, animatedAccent.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // Live animated equalizer pulse bars
                                    LiveEqualizerBars(accent = animatedAccent, phase = ringPhase, ultraLite = style.ultraLite)
                                    Text(
                                        text = buildString {
                                            append(if (state.isOutgoing) "OUTGOING" else "INCOMING")
                                            profile?.source?.let { append(" · ${it.label}") }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = onContainerColor
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    onClick = onToggleMinimize,
                                    shape = CircleShape,
                                    color = onContainerColor.copy(alpha = 0.12f),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.UnfoldLess, "Minimize", tint = onContainerColor, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Surface(
                                    onClick = onDismiss,
                                    shape = CircleShape,
                                    color = onContainerColor.copy(alpha = 0.12f),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Close, "Dismiss", tint = onContainerColor, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        // Hero Poster Identity Row: Dual Concentric Radar + Orbital Ring + Photo
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(modifier = Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                                if (!style.ultraLite) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val maxR = size.minDimension / 2f
                                        val p1 = ringPhase
                                        val p2 = (ringPhase + 0.5f) % 1f
                                        drawCircle(
                                            color = animatedAccent.copy(alpha = (1f - p1) * 0.48f),
                                            radius = (maxR * 0.72f) + (maxR * 0.28f * p1),
                                            style = Stroke(width = 2.dp.toPx())
                                        )
                                        drawCircle(
                                            color = animatedAccent.copy(alpha = (1f - p2) * 0.35f),
                                            radius = (maxR * 0.72f) + (maxR * 0.28f * p2),
                                            style = Stroke(width = 1.5.dp.toPx())
                                        )
                                        val inset = 6.dp.toPx()
                                        drawArc(
                                            color = animatedAccent.copy(alpha = 0.78f),
                                            startAngle = orbitDeg,
                                            sweepAngle = 72f,
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = Size(size.width - inset * 2, size.height - inset * 2),
                                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                }
                                CallerAvatar(
                                    displayName = profile?.displayName ?: PhoneNormalizer.formatDisplay(state.rawNumber),
                                    isSpam = isSpam,
                                    isVerified = isBusiness,
                                    photoUri = if (settings.overlayShowAvatar) profile?.avatarUrl?.takeIf { it.isNotBlank() } else null,
                                    tint = animatedAccent,
                                    size = 58.dp
                                )
                            }

                            if (state.isLoading && profile == null) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.75f)
                                            .height(22.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(onContainerColor.copy(alpha = 0.18f))
                                    )
                                    Text(
                                        text = PhoneNormalizer.formatDisplay(state.rawNumber),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = onContainerColor.copy(alpha = 0.85f)
                                    )
                                }
                            } else {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = profile?.displayName ?: PhoneNormalizer.formatDisplay(state.rawNumber),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = onContainerColor,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (profile?.isVerified == true) {
                                            Icon(Icons.Rounded.Verified, "Verified", tint = animatedAccent, modifier = Modifier.size(19.dp))
                                        }
                                    }

                                    if (!profile?.altName.isNullOrBlank() && settings.overlayStyle != CallOverlayStyle.COMPACT) {
                                        Text(
                                            text = profile!!.altName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = onContainerColor.copy(alpha = 0.82f),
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
                        }

                        // Metadata Pills + Spam Meter (Standard & Detailed)
                        if (settings.overlayStyle != CallOverlayStyle.COMPACT && profile != null) {
                            if (settings.overlayShowCarrierLocation && (profile.carrier.isNotBlank() || profile.region.isNotBlank())) {
                                val meta = listOfNotNull(
                                    profile.carrier.takeIf { it.isNotBlank() },
                                    profile.region.takeIf { it.isNotBlank() },
                                    profile.numberType.takeIf { it != NumberType.UNKNOWN }?.label
                                ).joinToString(" · ")
                                Surface(
                                    shape = CircleShape,
                                    color = onContainerColor.copy(alpha = 0.08f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Rounded.LocationOn, null, tint = animatedAccent, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onContainerColor.copy(alpha = 0.9f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (settings.overlayShowSpamMeter && (profile.spamScore > 0 || isSpam || isSuspected)) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Black.copy(alpha = 0.28f),
                                    border = BorderStroke(0.75.dp, animatedAccent.copy(alpha = 0.25f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = when {
                                                    isSpam -> "HIGH SPAM RISK · ${profile.spamScore}/10"
                                                    isSuspected -> "SUSPECTED SPAM · ${profile.spamScore}/10"
                                                    else -> "Risk Score · ${profile.spamScore}/10"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = animatedAccent
                                            )
                                            if (profile.spamReportsCount > 0) {
                                                Text(
                                                    text = "${profile.spamReportsCount} reports",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = onContainerColor.copy(alpha = 0.78f)
                                                )
                                            }
                                        }
                                        SpamRiskBar(
                                            score = profile.spamScore,
                                            barColor = animatedAccent,
                                            trackColor = onContainerColor.copy(alpha = 0.16f)
                                        )
                                    }
                                }
                            }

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
                                            Surface(shape = CircleShape, color = onContainerColor.copy(alpha = 0.12f)) {
                                                Text(
                                                    text = tag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = onContainerColor,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom Tactile Action Pill Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!state.isOutgoing) {
                                Surface(
                                    onClick = onSilenceRinger,
                                    shape = CircleShape,
                                    color = onContainerColor.copy(alpha = 0.12f),
                                    border = BorderStroke(0.75.dp, onContainerColor.copy(alpha = 0.18f)),
                                    modifier = Modifier.applePressScale()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.VolumeOff, null, tint = onContainerColor, modifier = Modifier.size(15.dp))
                                        Text("Silence", style = MaterialTheme.typography.labelMedium, color = onContainerColor)
                                    }
                                }
                            }
                            Surface(
                                onClick = { onCopyNumber(state.rawNumber) },
                                shape = CircleShape,
                                color = onContainerColor.copy(alpha = 0.12f),
                                border = BorderStroke(0.75.dp, onContainerColor.copy(alpha = 0.18f)),
                                modifier = Modifier.applePressScale()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, null, tint = onContainerColor, modifier = Modifier.size(15.dp))
                                    Text("Copy", style = MaterialTheme.typography.labelMedium, color = onContainerColor)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Surface(
                                onClick = onDismiss,
                                shape = CircleShape,
                                color = animatedAccent.copy(alpha = 0.22f),
                                modifier = Modifier.applePressScale()
                            ) {
                                Text(
                                    text = "Hide",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = onContainerColor,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveEqualizerBars(accent: Color, phase: Float, ultraLite: Boolean) {
    val heights = if (ultraLite) {
        listOf(0.55f, 0.9f, 0.65f, 0.75f)
    } else {
        listOf(
            0.35f + 0.65f * abs(sin((phase * 2f * Math.PI).toFloat())),
            0.35f + 0.65f * abs(sin(((phase + 0.25f) * 2f * Math.PI).toFloat())),
            0.35f + 0.65f * abs(sin(((phase + 0.50f) * 2f * Math.PI).toFloat())),
            0.35f + 0.65f * abs(sin(((phase + 0.75f) * 2f * Math.PI).toFloat()))
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.height(12.dp)
    ) {
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight(h)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}
