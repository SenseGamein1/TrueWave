package com.truewave.callerid.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
 * Multi-mode Dialer-Coordinated Pre-Call Overlay:
 * 1. DYNAMIC_ISLAND: Top punch-hole pill + unfoldable details, 100% clear of Answer/Cut.
 * 2. HORIZON_RIBBON: Slim upper-edge companion strip with luminous acoustic crest.
 * 3. SIDE_BEACON: Right-edge minimal chip with vertical risk accent, tap to expand.
 * 4. CONTACT_POSTER: Full studio poster artwork stage positioned above Answer/Cut.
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

        val containerModifier = if (settings.overlayPresentationMode == OverlayPresentationMode.SIDE_BEACON) {
            Modifier.wrapContentWidth().padding(end = 10.dp, top = 4.dp, bottom = 4.dp)
        } else {
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
        }

        Box(
            modifier = containerModifier
                .graphicsLayer {
                    val p = enterProgress.value
                    val s = 0.93f + 0.07f * p
                    scaleX = s
                    scaleY = s
                    alpha = p
                    translationX = horizontalDrag * 0.35f
                }
                .pointerInput(settings.overlayPresentationMode) {
                    detectDragGestures(
                        onDragEnd = {
                            if (abs(horizontalDrag) > 160f) {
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
                MinimizedDynamicPill(
                    state = state,
                    settings = settings,
                    isSpam = isSpam,
                    isBusiness = isBusiness,
                    animatedAccent = animatedAccent,
                    onContainerColor = onContainerColor,
                    ringPhase = ringPhase,
                    ultraLite = style.ultraLite,
                    onToggleMinimize = onToggleMinimize,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
                return@Box
            }

            when (settings.overlayPresentationMode) {
                OverlayPresentationMode.DYNAMIC_ISLAND -> DynamicIslandStage(
                    state = state,
                    settings = settings,
                    isSpam = isSpam,
                    isSuspected = isSuspected,
                    isBusiness = isBusiness,
                    gradientStops = gradientStops,
                    onContainerColor = onContainerColor,
                    animatedAccent = animatedAccent,
                    secondaryWaveTint = secondaryWaveTint,
                    ringPhase = ringPhase,
                    orbitDeg = orbitDeg,
                    ultraLite = style.ultraLite,
                    onDismiss = onDismiss,
                    onCopyNumber = onCopyNumber,
                    onSilenceRinger = onSilenceRinger
                )

                OverlayPresentationMode.HORIZON_RIBBON -> HorizonRibbonStage(
                    state = state,
                    settings = settings,
                    isSpam = isSpam,
                    isSuspected = isSuspected,
                    isBusiness = isBusiness,
                    gradientStops = gradientStops,
                    onContainerColor = onContainerColor,
                    animatedAccent = animatedAccent,
                    secondaryWaveTint = secondaryWaveTint,
                    ringPhase = ringPhase,
                    ultraLite = style.ultraLite,
                    onDismiss = onDismiss,
                    onToggleMinimize = onToggleMinimize,
                    onCopyNumber = onCopyNumber,
                    onSilenceRinger = onSilenceRinger
                )

                OverlayPresentationMode.SIDE_BEACON -> SideBeaconStage(
                    state = state,
                    settings = settings,
                    isSpam = isSpam,
                    isSuspected = isSuspected,
                    isBusiness = isBusiness,
                    gradientStops = gradientStops,
                    onContainerColor = onContainerColor,
                    animatedAccent = animatedAccent,
                    ringPhase = ringPhase,
                    ultraLite = style.ultraLite,
                    onDismiss = onDismiss,
                    onCopyNumber = onCopyNumber,
                    onSilenceRinger = onSilenceRinger
                )

                OverlayPresentationMode.CONTACT_POSTER -> ContactPosterStage(
                    state = state,
                    settings = settings,
                    isSpam = isSpam,
                    isSuspected = isSuspected,
                    isBusiness = isBusiness,
                    gradientStops = gradientStops,
                    onContainerColor = onContainerColor,
                    animatedAccent = animatedAccent,
                    secondaryWaveTint = secondaryWaveTint,
                    ringPhase = ringPhase,
                    orbitDeg = orbitDeg,
                    ultraLite = style.ultraLite,
                    onDismiss = onDismiss,
                    onToggleMinimize = onToggleMinimize,
                    onCopyNumber = onCopyNumber,
                    onSilenceRinger = onSilenceRinger
                )
            }
        }
    }
}

@Composable
private fun DynamicIslandStage(
    state: OverlayUiState,
    settings: TrueWaveSettings,
    isSpam: Boolean,
    isSuspected: Boolean,
    isBusiness: Boolean,
    gradientStops: List<Color>,
    onContainerColor: Color,
    animatedAccent: Color,
    secondaryWaveTint: Color,
    ringPhase: Float,
    orbitDeg: Float,
    ultraLite: Boolean,
    onDismiss: () -> Unit,
    onCopyNumber: (String) -> Unit,
    onSilenceRinger: () -> Unit
) {
    val profile = state.profile
    var expanded by remember(state.rawNumber, settings.overlayStyle) {
        mutableStateOf(settings.overlayStyle != CallOverlayStyle.COMPACT)
    }
    val displayName = profile?.displayName ?: PhoneNormalizer.formatDisplay(state.rawNumber)

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = Color(0xFF070A14),
        border = BorderStroke(1.2.dp, animatedAccent.copy(alpha = 0.62f)),
        shadowElevation = if (ultraLite) 0.dp else 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(Color(0xFF060912), gradientStops.first().copy(alpha = 0.55f), Color(0xFF060912))))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Compact Top Punch-Hole Pill Row (Never collides with Answer / Cut)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        if (!ultraLite) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val inset = 2.dp.toPx()
                                drawArc(
                                    color = animatedAccent.copy(alpha = 0.85f),
                                    startAngle = orbitDeg,
                                    sweepAngle = 90f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = Size(size.width - inset * 2, size.height - inset * 2),
                                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
                        CallerAvatar(
                            displayName = displayName,
                            isSpam = isSpam,
                            isVerified = isBusiness,
                            photoUri = if (settings.overlayShowAvatar) profile?.avatarUrl?.takeIf { it.isNotBlank() } else null,
                            tint = animatedAccent,
                            size = 38.dp
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LiveEqualizerBars(accent = animatedAccent, phase = ringPhase, ultraLite = ultraLite)
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = onContainerColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (profile?.isVerified == true) {
                                Icon(Icons.Rounded.Verified, null, tint = animatedAccent, modifier = Modifier.size(16.dp))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val tagText = when {
                                isSpam -> "SPAM ${profile?.spamScore ?: 8}/10"
                                isSuspected -> "SUSPECTED SPAM"
                                isBusiness -> "VERIFIED"
                                else -> if (state.isOutgoing) "OUTGOING" else "INCOMING"
                            }
                            Surface(shape = CircleShape, color = animatedAccent.copy(alpha = 0.22f)) {
                                Text(
                                    text = tagText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = animatedAccent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = PhoneNormalizer.formatDisplay(state.rawNumber),
                                style = MaterialTheme.typography.labelMedium,
                                color = onContainerColor.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        onClick = { expanded = !expanded },
                        shape = CircleShape,
                        color = onContainerColor.copy(alpha = 0.10f),
                        modifier = Modifier.size(28.dp).applePressScale()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                "Expand",
                                tint = onContainerColor,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = onContainerColor.copy(alpha = 0.10f),
                        modifier = Modifier.size(28.dp).applePressScale()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, "Dismiss", tint = onContainerColor, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                // Smooth Horizon Unfold Details (Never reaches Dialer Answer/Cut zone)
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                    exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(tween(120))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (profile != null && settings.overlayShowCarrierLocation && (profile.carrier.isNotBlank() || profile.region.isNotBlank())) {
                            val meta = listOfNotNull(
                                profile.carrier.takeIf { it.isNotBlank() },
                                profile.region.takeIf { it.isNotBlank() },
                                profile.source.label
                            ).joinToString(" · ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryWaveTint.copy(alpha = 0.90f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (profile != null && settings.overlayShowSpamMeter && (profile.spamScore > 0 || isSpam || isSuspected)) {
                            SpamRiskBar(
                                score = profile.spamScore,
                                barColor = animatedAccent,
                                trackColor = onContainerColor.copy(alpha = 0.14f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!state.isOutgoing) {
                                CompactOverlayPill(
                                    icon = Icons.AutoMirrored.Rounded.VolumeOff,
                                    label = "Silence",
                                    tint = onContainerColor,
                                    bg = onContainerColor.copy(alpha = 0.10f),
                                    onClick = onSilenceRinger
                                )
                            }
                            CompactOverlayPill(
                                icon = Icons.Rounded.ContentCopy,
                                label = "Copy",
                                tint = onContainerColor,
                                bg = onContainerColor.copy(alpha = 0.10f),
                                onClick = { onCopyNumber(state.rawNumber) }
                            )
                            Spacer(Modifier.weight(1f))
                            CompactOverlayPill(
                                icon = null,
                                label = "Hide",
                                tint = onContainerColor,
                                bg = animatedAccent.copy(alpha = 0.25f),
                                onClick = onDismiss
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizonRibbonStage(
    state: OverlayUiState,
    settings: TrueWaveSettings,
    isSpam: Boolean,
    isSuspected: Boolean,
    isBusiness: Boolean,
    gradientStops: List<Color>,
    onContainerColor: Color,
    animatedAccent: Color,
    secondaryWaveTint: Color,
    ringPhase: Float,
    ultraLite: Boolean,
    onDismiss: () -> Unit,
    onToggleMinimize: () -> Unit,
    onCopyNumber: (String) -> Unit,
    onSilenceRinger: () -> Unit
) {
    val profile = state.profile
    val displayName = profile?.displayName ?: PhoneNormalizer.formatDisplay(state.rawNumber)

    Surface(
        onClick = { if (settings.overlayTapToDismiss) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, animatedAccent.copy(alpha = 0.50f)),
        shadowElevation = if (ultraLite) 0.dp else 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(gradientStops[0], gradientStops[1], gradientStops[2])))
        ) {
            // Subtle luminous top acoustic crest contour along top edge (zero blur)
            Canvas(modifier = Modifier.matchParentSize()) {
                val breath = 0.5f + 0.5f * sin(ringPhase * 2f * Math.PI).toFloat()
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, animatedAccent.copy(alpha = 0.85f * (0.6f + 0.4f * breath)), secondaryWaveTint.copy(alpha = 0.7f), Color.Transparent)
                    ),
                    start = Offset(24.dp.toPx(), 1.5.dp.toPx()),
                    end = Offset(size.width - 24.dp.toPx(), 1.5.dp.toPx()),
                    strokeWidth = 2.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            Column(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CallerAvatar(
                        displayName = displayName,
                        isSpam = isSpam,
                        isVerified = isBusiness,
                        photoUri = if (settings.overlayShowAvatar) profile?.avatarUrl?.takeIf { it.isNotBlank() } else null,
                        tint = animatedAccent,
                        size = 46.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = onContainerColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (profile?.isVerified == true) {
                                Icon(Icons.Rounded.Verified, null, tint = animatedAccent, modifier = Modifier.size(16.dp))
                            }
                        }
                        val line2 = listOfNotNull(
                            PhoneNormalizer.formatDisplay(state.rawNumber),
                            profile?.carrier?.takeIf { settings.overlayShowCarrierLocation && it.isNotBlank() }
                        ).joinToString(" · ")
                        Text(
                            text = line2,
                            style = MaterialTheme.typography.bodySmall,
                            color = onContainerColor.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(shape = CircleShape, color = animatedAccent.copy(alpha = 0.22f)) {
                        Text(
                            text = when {
                                isSpam -> "Spam ${profile?.spamScore ?: 8}/10"
                                isSuspected -> "Suspected"
                                isBusiness -> "Verified"
                                else -> profile?.source?.label ?: "Caller ID"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = animatedAccent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiveEqualizerBars(accent = animatedAccent, phase = ringPhase, ultraLite = ultraLite)
                    Spacer(Modifier.width(2.dp))
                    if (!state.isOutgoing) {
                        CompactOverlayPill(Icons.AutoMirrored.Rounded.VolumeOff, "Silence", onContainerColor, onContainerColor.copy(alpha = 0.12f), onSilenceRinger)
                    }
                    CompactOverlayPill(Icons.Rounded.ContentCopy, "Copy", onContainerColor, onContainerColor.copy(alpha = 0.12f)) { onCopyNumber(state.rawNumber) }
                    Spacer(Modifier.weight(1f))
                    CompactOverlayPill(null, "Mini", onContainerColor, onContainerColor.copy(alpha = 0.10f), onToggleMinimize)
                    CompactOverlayPill(null, "Hide", onContainerColor, animatedAccent.copy(alpha = 0.24f), onDismiss)
                }
            }
        }
    }
}

@Composable
private fun SideBeaconStage(
    state: OverlayUiState,
    settings: TrueWaveSettings,
    isSpam: Boolean,
    isSuspected: Boolean,
    isBusiness: Boolean,
    gradientStops: List<Color>,
    onContainerColor: Color,
    animatedAccent: Color,
    ringPhase: Float,
    ultraLite: Boolean,
    onDismiss: () -> Unit,
    onCopyNumber: (String) -> Unit,
    onSilenceRinger: () -> Unit
) {
    val profile = state.profile
    val displayName = profile?.displayName ?: PhoneNormalizer.formatDisplay(state.rawNumber)
    var unfolded by remember(state.rawNumber) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 16.dp, bottomEnd = 16.dp),
        color = Color(0xFF090D1A),
        border = BorderStroke(1.1.dp, animatedAccent.copy(alpha = 0.60f)),
        shadowElevation = if (ultraLite) 0.dp else 14.dp,
        modifier = Modifier
            .widthIn(min = 180.dp, max = 276.dp)
            .clickable { unfolded = !unfolded }
    ) {
        Row(modifier = Modifier.background(Brush.linearGradient(gradientStops))) {
            // Left vertical luminous status ribbon
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .heightIn(min = 58.dp)
                    .background(animatedAccent)
            )
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    CallerAvatar(
                        displayName = displayName,
                        isSpam = isSpam,
                        isVerified = isBusiness,
                        photoUri = if (settings.overlayShowAvatar) profile?.avatarUrl?.takeIf { it.isNotBlank() } else null,
                        tint = animatedAccent,
                        size = 36.dp
                    )
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = onContainerColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isSpam -> "Spam ${profile?.spamScore ?: 8}/10"
                                isSuspected -> "Suspected Spam"
                                isBusiness -> "Verified Business"
                                else -> PhoneNormalizer.formatDisplay(state.rawNumber)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = animatedAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = onContainerColor.copy(alpha = 0.12f),
                        modifier = Modifier.size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, "Dismiss", tint = onContainerColor, modifier = Modifier.size(13.dp))
                        }
                    }
                }

                AnimatedVisibility(visible = unfolded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = PhoneNormalizer.formatDisplay(state.rawNumber) +
                                (profile?.carrier?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = onContainerColor.copy(alpha = 0.85f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!state.isOutgoing) {
                                CompactOverlayPill(Icons.AutoMirrored.Rounded.VolumeOff, "Mute", onContainerColor, onContainerColor.copy(alpha = 0.12f), onSilenceRinger)
                            }
                            CompactOverlayPill(Icons.Rounded.ContentCopy, "Copy", onContainerColor, onContainerColor.copy(alpha = 0.12f)) { onCopyNumber(state.rawNumber) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactPosterStage(
    state: OverlayUiState,
    settings: TrueWaveSettings,
    isSpam: Boolean,
    isSuspected: Boolean,
    isBusiness: Boolean,
    gradientStops: List<Color>,
    onContainerColor: Color,
    animatedAccent: Color,
    secondaryWaveTint: Color,
    ringPhase: Float,
    orbitDeg: Float,
    ultraLite: Boolean,
    onDismiss: () -> Unit,
    onToggleMinimize: () -> Unit,
    onCopyNumber: (String) -> Unit,
    onSilenceRinger: () -> Unit
) {
    val profile = state.profile
    Surface(
        onClick = { if (settings.overlayTapToDismiss) onDismiss() },
        shape = RoundedCornerShape(32.dp),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, animatedAccent.copy(alpha = 0.55f)),
        shadowElevation = if (ultraLite) 0.dp else 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientStops))
        ) {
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
                            LiveEqualizerBars(accent = animatedAccent, phase = ringPhase, ultraLite = ultraLite)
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(15.dp)
                ) {
                    Box(modifier = Modifier.size(80.dp), contentAlignment = Alignment.Center) {
                        if (!ultraLite) {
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
                            size = 62.dp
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

                            Surface(shape = CircleShape, color = onContainerColor.copy(alpha = 0.10f)) {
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!state.isOutgoing) {
                        CompactOverlayPill(Icons.AutoMirrored.Rounded.VolumeOff, "Silence", onContainerColor, onContainerColor.copy(alpha = 0.12f), onSilenceRinger)
                    }
                    CompactOverlayPill(Icons.Rounded.ContentCopy, "Copy", onContainerColor, onContainerColor.copy(alpha = 0.12f)) { onCopyNumber(state.rawNumber) }
                    Spacer(Modifier.weight(1f))
                    CompactOverlayPill(null, "Hide", onContainerColor, animatedAccent.copy(alpha = 0.25f), onDismiss)
                }
            }
        }
    }
}

@Composable
private fun MinimizedDynamicPill(
    state: OverlayUiState,
    settings: TrueWaveSettings,
    isSpam: Boolean,
    isBusiness: Boolean,
    animatedAccent: Color,
    onContainerColor: Color,
    ringPhase: Float,
    ultraLite: Boolean,
    onToggleMinimize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = state.profile
    Surface(
        onClick = onToggleMinimize,
        shape = CircleShape,
        color = Color(0xFF090D18),
        border = BorderStroke(1.2.dp, animatedAccent.copy(alpha = 0.65f)),
        shadowElevation = if (ultraLite) 0.dp else 12.dp,
        modifier = modifier.applePressScale()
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
            LiveEqualizerBars(accent = animatedAccent, phase = ringPhase, ultraLite = ultraLite)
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
}

@Composable
private fun CompactOverlayPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    label: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        border = BorderStroke(0.75.dp, tint.copy(alpha = 0.18f)),
        modifier = Modifier.applePressScale()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(15.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = tint)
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
