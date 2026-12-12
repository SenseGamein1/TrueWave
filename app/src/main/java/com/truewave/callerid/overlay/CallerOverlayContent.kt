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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 * Flagship Pre-Call Ringing Overlay inspired by Apple Contact Posters + Dynamic Island,
 * built 100% with Material 3 tonal surfaces, multi-stop editorial gradients, and pure Compose
 * acoustic Canvas ribbons (zero blur / RenderEffect shaders).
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

        val gradientStops = when {
            isSpam -> listOf(Color(0xFF5C0B1F), Color(0xFF330814), Color(0xFF120408))
            isSuspected -> listOf(Color(0xFF4E2707), Color(0xFF2C1504), Color(0xFF120902))
            isBusiness -> listOf(Color(0xFF09243E), Color(0xFF0F3B57), Color(0xFF071222))
            else -> listOf(Color(0xFF111938), Color(0xFF201742), Color(0xFF090D19))
        }
        val onContainerColor = when {
            isSpam -> Color(0xFFFFE4E8)
            isSuspected -> Color(0xFFFEF3C7)
            else -> Color(0xFFF8FAFC)
        }
        val accentTint = when {
            isSpam -> Color(0xFFFB7185)
            isSuspected -> Color(0xFFFBBF24)
            isBusiness -> Color(0xFF2DD4BF)
            else -> Color(0xFF38BDF8)
        }
        val secondaryWaveTint = when {
            isSpam -> Color(0xFFFDA4AF)
            isSuspected -> Color(0xFFFDE68A)
            isBusiness -> Color(0xFF60A5FA)
            else -> Color(0xFFA78BFA)
        }
        val animatedAccent = if (style.ultraLite) {
            accentTint
        } else {
            animateColorAsState(accentTint, label = "overlayAccent").value
        }

        val pulseTransition = rememberInfiniteTransition(label = "ringPulse")
        val ringPhase by if (style.ultraLite) {
            remember { mutableFloatStateOf(0.35f) }
        } else {
            pulseTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2000, easing = LinearEasing),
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
                    animation = tween(3200, easing = LinearEasing),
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
            // Minimized Dynamic Island Floating Pill
            if (state.minimized) {
                Surface(
                    onClick = onToggleMinimize,
                    shape = CircleShape,
                    color = Color(0xFF090D18),
                    border = BorderStroke(1.2.dp, animatedAccent.copy(alpha = 0.65f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier.align(Alignment.CenterEnd).applePressScale()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 7.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        CallerAvatar(
                            displayName = profile?.displayName ?: state.rawNumber,
                            isSpam = isSpam,
                            isVerified = isBusiness,
                            photoUri = if (settings.overlayShowAvatar) profile?.avatarUrl?.takeIf { it.isNotBlank() } else null,
                            tint = animatedAccent,
                            size = 30.dp
                        )
                        LiveEqualizerBars(accent = animatedAccent, phase = ringPhase, ultraLite = style.ultraLite)
                        Text(
                            text = profile?.displayName ?: PhoneNormalizer.formatDisplay(state.rawNumber),
                            color = onContainerColor,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                return@Box
            }

            // Full Studio Contact-Poster Floating Stage
            Surface(
                onClick = { if (settings.overlayTapToDismiss) onDismiss() },
                shape = RoundedCornerShape(32.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, animatedAccent.copy(alpha = 0.55f)),
                shadowElevation = if (style.ultraLite) 0.dp else 18.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(gradientStops))
                ) {
                    // Artistic Acoustic Wave Poster Canvas (pure vector, zero blur)
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val breath = 0.05f * sin(ringPhase * 2f * Math.PI).toFloat()
                        val origin = Offset(size.width * 0.88f, size.height * 0.14f)
                        listOf(0.24f, 0.44f, 0.64f).forEachIndexed { idx, factor ->
                            drawCircle(
                                color = animatedAccent.copy(alpha = (0.10f - idx * 0.025f + breath * 0.25f).coerceIn(0.01f, 0.16f)),
                                radius = size.width * (factor + breath * 0.2f),
                                center = origin,
                                style = Stroke(width = 1.4.dp.toPx())
                            )
                        }
                        // Twin sculptural TrueWave acoustic wave ribbons along lower poster
                        val w = size.width
                        val h = size.height
                        val ribbonA = Path().apply {
                            val y0 = h * 0.78f
                            moveTo(0f, y0)
                            cubicTo(
                                w * 0.25f, y0 - (22.dp.toPx() * (1f + breath * 2.5f)),
                                w * 0.62f, y0 + (18.dp.toPx() * (1f - breath * 2.5f)),
                                w, y0 - 12.dp.toPx()
                            )
                        }
                        drawPath(
                            path = ribbonA,
                            color = animatedAccent.copy(alpha = 0.16f),
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        val ribbonB = Path().apply {
                            val y0 = h * 0.84f
                            moveTo(0f, y0 + 6.dp.toPx())
                            cubicTo(
                                w * 0.34f, y0 + (16.dp.toPx() * (1f - breath * 2f)),
                                w * 0.70f, y0 - (20.dp.toPx() * (1f + breath * 2f)),
                                w, y0 + 4.dp.toPx()
                            )
                        }
                        drawPath(
                            path = ribbonB,
                            color = secondaryWaveTint.copy(alpha = 0.14f),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Top Dynamic-Island Live Pill & Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF070A13).copy(alpha = 0.72f),
                                border = BorderStroke(0.9.dp, animatedAccent.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    LiveEqualizerBars(accent = animatedAccent, phase = ringPhase, ultraLite = style.ultraLite)
                                    Text(
                                        text = buildString {
                                            append(if (state.isOutgoing) "OUTGOING" else "INCOMING")
                                            profile?.source?.let { append(" · ${it.label.uppercase()}") }
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = onContainerColor
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = onToggleMinimize,
                                    shape = CircleShape,
                                    color = onContainerColor.copy(alpha = 0.12f),
                                    border = BorderStroke(0.75.dp, onContainerColor.copy(alpha = 0.16f)),
                                    modifier = Modifier.size(32.dp).applePressScale()
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.UnfoldLess, "Minimize", tint = onContainerColor, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Surface(
                                    onClick = onDismiss,
                                    shape = CircleShape,
                                    color = onContainerColor.copy(alpha = 0.12f),
                                    border = BorderStroke(0.75.dp, onContainerColor.copy(alpha = 0.16f)),
                                    modifier = Modifier.size(32.dp).applePressScale()
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Close, "Dismiss", tint = onContainerColor, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        // Focal Contact-Poster Identity Stage
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(15.dp)
                        ) {
                            Box(modifier = Modifier.size(82.dp), contentAlignment = Alignment.Center) {
                                if (!style.ultraLite) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val maxR = size.minDimension / 2f
                                        val p1 = ringPhase
                                        val p2 = (ringPhase + 0.5f) % 1f
                                        drawCircle(
                                            color = animatedAccent.copy(alpha = (1f - p1) * 0.50f),
                                            radius = (maxR * 0.72f) + (maxR * 0.28f * p1),
                                            style = Stroke(width = 2.dp.toPx())
                                        )
                                        drawCircle(
                                            color = secondaryWaveTint.copy(alpha = (1f - p2) * 0.38f),
                                            radius = (maxR * 0.72f) + (maxR * 0.28f * p2),
                                            style = Stroke(width = 1.6.dp.toPx())
                                        )
                                        val inset = 6.dp.toPx()
                                        drawArc(
                                            color = animatedAccent.copy(alpha = 0.85f),
                                            startAngle = orbitDeg,
                                            sweepAngle = 84f,
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = Size(size.width - inset * 2, size.height - inset * 2),
                                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                }
                                CallerAvatar(
                                    displayName = profile?.displayName ?: PhoneNormalizer.formatDisplay(state.rawNumber),
                                    isSpam = isSpam,
                                    isVerified = isBusiness,
                                    photoUri = if (settings.overlayShowAvatar) profile?.avatarUrl?.takeIf { it.isNotBlank() } else null,
                                    tint = animatedAccent,
                                    size = 64.dp
                                )
                            }

                            if (state.isLoading && profile == null) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.78f)
                                            .height(24.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(onContainerColor.copy(alpha = 0.18f))
                                    )
                                    Text(
                                        text = PhoneNormalizer.formatDisplay(state.rawNumber),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = onContainerColor.copy(alpha = 0.88f)
                                    )
                                }
                            } else {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = profile?.displayName ?: PhoneNormalizer.formatDisplay(state.rawNumber),
                                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, lineHeight = 26.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = onContainerColor,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (profile?.isVerified == true) {
                                            Icon(Icons.Rounded.Verified, "Verified", tint = animatedAccent, modifier = Modifier.size(20.dp))
                                        }
                                    }

                                    if (!profile?.altName.isNullOrBlank() && settings.overlayStyle != CallOverlayStyle.COMPACT) {
                                        Text(
                                            text = profile!!.altName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = secondaryWaveTint.copy(alpha = 0.92f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = onContainerColor.copy(alpha = 0.10f)
                                    ) {
                                        Text(
                                            text = PhoneNormalizer.formatDisplay(state.rawNumber),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = onContainerColor.copy(alpha = 0.92f),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Metadata Pill + Risk Meter Card
                        if (settings.overlayStyle != CallOverlayStyle.COMPACT && profile != null) {
                            if (settings.overlayShowCarrierLocation && (profile.carrier.isNotBlank() || profile.region.isNotBlank())) {
                                val meta = listOfNotNull(
                                    profile.carrier.takeIf { it.isNotBlank() },
                                    profile.region.takeIf { it.isNotBlank() },
                                    profile.numberType.takeIf { it != NumberType.UNKNOWN }?.label
                                ).joinToString(" · ")
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF070A13).copy(alpha = 0.42f),
                                    border = BorderStroke(0.6.dp, onContainerColor.copy(alpha = 0.12f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.LocationOn, null, tint = animatedAccent, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = onContainerColor.copy(alpha = 0.92f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (settings.overlayShowSpamMeter && (profile.spamScore > 0 || isSpam || isSuspected)) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0xFF070A13).copy(alpha = 0.48f),
                                    border = BorderStroke(0.85.dp, animatedAccent.copy(alpha = 0.34f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(7.dp)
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
                                                    color = onContainerColor.copy(alpha = 0.80f)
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
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom Action Dock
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
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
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
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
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
                                color = animatedAccent.copy(alpha = 0.25f),
                                border = BorderStroke(0.75.dp, animatedAccent.copy(alpha = 0.4f)),
                                modifier = Modifier.applePressScale()
                            ) {
                                Text(
                                    text = "Hide",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = onContainerColor,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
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
        listOf(0.55f, 0.9f, 0.65f, 0.8f, 0.5f)
    } else {
        listOf(
            0.30f + 0.70f * abs(sin((phase * 2f * Math.PI).toFloat())),
            0.30f + 0.70f * abs(sin(((phase + 0.20f) * 2f * Math.PI).toFloat())),
            0.30f + 0.70f * abs(sin(((phase + 0.40f) * 2f * Math.PI).toFloat())),
            0.30f + 0.70f * abs(sin(((phase + 0.60f) * 2f * Math.PI).toFloat())),
            0.30f + 0.70f * abs(sin(((phase + 0.80f) * 2f * Math.PI).toFloat()))
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.height(13.dp)
    ) {
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(2.4.dp)
                    .fillMaxHeight(h)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}
