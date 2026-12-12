package com.truewave.callerid.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.truewave.callerid.domain.model.CallDirection
import com.truewave.callerid.domain.model.SurfaceStyle
import com.truewave.callerid.domain.model.ThemeCharacter
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import kotlin.math.abs

/**
 * Tactile Apple-inspired spring scale down on touch without intercepting click handlers.
 */
fun Modifier.applePressScale(enabled: Boolean = true): Modifier = composed {
    val ultraLite = com.truewave.callerid.ui.theme.LocalUltraLiteMode.current
    if (!enabled || ultraLite) return@composed this
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "pressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
        }
}

/**
 * Unified expressive card container that adapts automatically to SurfaceStyle,
 * CornerPersonality, ThemeCharacter, and optional gradient Brush.
 */
@Composable
fun TrueWaveCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    borderColor: Color? = null,
    backgroundBrush: Brush? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalTrueWaveThemeStyle.current
    val resolvedContainer = when {
        backgroundBrush != null -> Color.Transparent
        containerColor != null -> containerColor
        style.surfaceStyle == SurfaceStyle.TONAL -> MaterialTheme.colorScheme.surfaceContainerLow
        style.surfaceStyle == SurfaceStyle.OUTLINED -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val border: BorderStroke? = when {
        borderColor != null -> BorderStroke(1.dp, borderColor)
        style.surfaceStyle == SurfaceStyle.OUTLINED || style.isBasicLightweight ->
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        style.character == ThemeCharacter.NEO_MINIMAL ->
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
        else -> BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    }
    val tonalElevation = if (style.ultraLite || style.surfaceStyle != SurfaceStyle.ELEVATED) 0.dp else 3.dp
    val shadowElevation = if (style.ultraLite || style.surfaceStyle != SurfaceStyle.ELEVATED) 0.dp else 2.dp
    val innerMod = if (backgroundBrush != null) Modifier.background(backgroundBrush) else Modifier

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = style.cardShape,
            color = resolvedContainer,
            border = border,
            tonalElevation = tonalElevation,
            shadowElevation = shadowElevation,
            modifier = modifier
        ) {
            Column(modifier = innerMod, content = content)
        }
    } else {
        Surface(
            shape = style.cardShape,
            color = resolvedContainer,
            border = border,
            tonalElevation = tonalElevation,
            shadowElevation = shadowElevation,
            modifier = modifier
        ) {
            Column(modifier = innerMod, content = content)
        }
    }
}

/**
 * Apple-inspired grouped inset section header + unified surface container.
 */
@Composable
fun AppleGroupedSection(
    title: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalTrueWaveThemeStyle.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!title.isNullOrBlank() || trailing != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                trailing?.invoke()
            }
        }
        Surface(
            shape = style.cardShape,
            color = when (style.surfaceStyle) {
                SurfaceStyle.OUTLINED -> MaterialTheme.colorScheme.surface
                SurfaceStyle.ELEVATED -> MaterialTheme.colorScheme.surfaceContainer
                SurfaceStyle.TONAL -> MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
                width = if (style.surfaceStyle == SurfaceStyle.OUTLINED || style.isBasicLightweight) 1.dp else 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

/**
 * Signature minimalist TrueWave Acoustic Crest logo rendered in pure Compose Canvas.
 */
@Composable
fun TrueWaveBrandMark(
    size: Dp = 30.dp,
    primaryTint: Color = MaterialTheme.colorScheme.primary,
    secondaryTint: Color = MaterialTheme.colorScheme.secondary,
    tertiaryTint: Color = MaterialTheme.colorScheme.tertiary
) {
    Surface(
        shape = RoundedCornerShape(size * 0.3f),
        color = Color(0xFF0B0E1D),
        border = BorderStroke(0.9.dp, primaryTint.copy(alpha = 0.45f)),
        modifier = Modifier.size(size)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.16f)) {
            val w = this.size.width
            val h = this.size.height
            val harmonic = Path().apply {
                moveTo(0f, h * 0.56f)
                cubicTo(w * 0.18f, h * 0.28f, w * 0.34f, h * 0.80f, w * 0.52f, h * 0.50f)
                cubicTo(w * 0.68f, h * 0.24f, w * 0.82f, h * 0.72f, w, h * 0.48f)
            }
            drawPath(
                path = harmonic,
                color = secondaryTint.copy(alpha = 0.78f),
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val crest = Path().apply {
                moveTo(0f, h * 0.54f)
                cubicTo(w * 0.15f, h * 0.54f, w * 0.22f, h * 0.18f, w * 0.35f, h * 0.18f)
                cubicTo(w * 0.48f, h * 0.18f, w * 0.48f, h * 0.84f, w * 0.62f, h * 0.84f)
                cubicTo(w * 0.76f, h * 0.84f, w * 0.78f, h * 0.26f, w * 0.90f, h * 0.26f)
                cubicTo(w * 0.96f, h * 0.26f, w * 0.98f, h * 0.52f, w, h * 0.52f)
            }
            drawPath(
                path = crest,
                brush = Brush.linearGradient(listOf(primaryTint, tertiaryTint)),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun SettingsIconBadge(
    icon: ImageVector,
    badgeColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = badgeColor,
        modifier = modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun GroupedInsetDivider(startIndent: Dp = 58.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startIndent, end = 16.dp),
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    )
}

/**
 * Smooth animated rounded spam-risk pill meter.
 */
@Composable
fun SpamRiskBar(
    score: Int,
    barColor: Color,
    trackColor: Color = barColor.copy(alpha = 0.18f),
    modifier: Modifier = Modifier
) {
    val style = LocalTrueWaveThemeStyle.current
    val targetFraction = (score.coerceIn(0, 10) / 10f).coerceAtLeast(0.08f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (style.ultraLite) snap() else spring(stiffness = Spring.StiffnessLow),
        label = "spamBar"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedFraction)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(barColor)
        )
    }
}

/**
 * Smooth shimmer loading placeholder card for live reverse lookups.
 */
@Composable
fun ShimmerLookupCard(modifier: Modifier = Modifier) {
    val style = LocalTrueWaveThemeStyle.current
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest

    val brush = if (style.ultraLite) {
        Brush.linearGradient(listOf(base, base))
    } else {
        val transition = rememberInfiniteTransition(label = "shimmer")
        val translate by transition.animateFloat(
            initialValue = 0f,
            targetValue = 900f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmerX"
        )
        Brush.linearGradient(
            colors = listOf(base, highlight, base),
            start = Offset(translate - 300f, 0f),
            end = Offset(translate, 220f)
        )
    }

    TrueWaveCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(56.dp).clip(CircleShape).background(brush))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.fillMaxWidth(0.65f).height(18.dp).clip(RoundedCornerShape(8.dp)).background(brush))
                    Box(modifier = Modifier.fillMaxWidth(0.45f).height(13.dp).clip(RoundedCornerShape(6.dp)).background(brush))
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(42.dp).clip(style.pillShape).background(brush))
        }
    }
}

/**
 * Real Profile Picture + Expressive Gradient Monogram Avatar.
 * Loads local Android Contact photos (content://) and remote Truecaller avatar URLs (https://)
 * via AvatarBitmapLoader with smooth Crossfade, falling back to warm gradient monogram initials.
 */
@Composable
fun CallerAvatar(
    displayName: String,
    isSpam: Boolean,
    isVerified: Boolean,
    photoUri: String? = null,
    direction: CallDirection? = null,
    tint: Color,
    size: Dp = 48.dp
) {
    val context = LocalContext.current
    val style = LocalTrueWaveThemeStyle.current
    val syncCached = remember(photoUri) { AvatarBitmapLoader.peek(photoUri) }
    var loadedBitmap by remember(photoUri) { mutableStateOf(syncCached) }
    LaunchedEffect(photoUri) {
        if (loadedBitmap == null && !photoUri.isNullOrBlank()) {
            loadedBitmap = AvatarBitmapLoader.load(context, photoUri)
        }
    }

    val initials = remember(displayName) { extractInitials(displayName) }
    val showLetters = style.showMonograms && !isSpam && initials.isNotEmpty()
    val avatarShape = if (style.character == ThemeCharacter.BASIC_LIGHTWEIGHT) style.pillShape else CircleShape

    val deterministicBg = remember(displayName, isSpam, isVerified) {
        when {
            isSpam -> listOf(Color(0xFFDC2626), Color(0xFF991B1B))
            isVerified -> listOf(Color(0xFF0284C7), Color(0xFF0EA5E9))
            else -> {
                val palettes = listOf(
                    listOf(Color(0xFF2563EB), Color(0xFF38BDF8)),
                    listOf(Color(0xFF7C3AED), Color(0xFFC084FC)),
                    listOf(Color(0xFF059669), Color(0xFF34D399)),
                    listOf(Color(0xFFD97706), Color(0xFFFBBF24)),
                    listOf(Color(0xFFDB2777), Color(0xFFF472B6)),
                    listOf(Color(0xFF0D9488), Color(0xFF2DD4BF))
                )
                palettes[(displayName.hashCode() and 0x7fffffff) % palettes.size]
            }
        }
    }

    Box(modifier = Modifier.size(size)) {
        Surface(
            shape = avatarShape,
            color = Color.Transparent,
            border = BorderStroke(
                width = if (isVerified || isSpam) 1.6.dp else 0.9.dp,
                color = when {
                    isSpam -> style.semantic.spamAccent.copy(alpha = 0.7f)
                    isVerified -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                }
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            Crossfade(targetState = loadedBitmap, label = "avatarCrossfade") { bmp ->
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val bgModifier = if (style.isBasicLightweight) {
                        Modifier.background(tint.copy(alpha = 0.12f))
                    } else {
                        Modifier.background(
                            Brush.linearGradient(
                                listOf(
                                    deterministicBg[0].copy(alpha = if (style.isDark) 0.34f else 0.22f),
                                    deterministicBg[1].copy(alpha = if (style.isDark) 0.18f else 0.12f)
                                )
                            )
                        )
                    }
                    Box(
                        modifier = Modifier.fillMaxSize().then(bgModifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (showLetters) {
                            Text(
                                text = initials,
                                style = if (size >= 64.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (style.isDark) Color.White else deterministicBg[0]
                            )
                        } else {
                            Icon(
                                imageVector = when {
                                    isSpam -> Icons.Rounded.GppBad
                                    isVerified -> Icons.Rounded.Verified
                                    direction == CallDirection.MISSED -> Icons.AutoMirrored.Rounded.CallMissed
                                    direction == CallDirection.OUTGOING -> Icons.AutoMirrored.Rounded.CallMade
                                    direction == CallDirection.INCOMING -> Icons.AutoMirrored.Rounded.CallReceived
                                    else -> Icons.Rounded.Person
                                },
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(size * 0.46f)
                            )
                        }
                    }
                }
            }
        }

        // Crisp mini verification / spam seal badge on bottom-right corner
        if (isVerified || isSpam) {
            Surface(
                shape = CircleShape,
                color = if (isSpam) style.semantic.spamAccent else MaterialTheme.colorScheme.primary,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size * 0.34f).coerceIn(15.dp, 26.dp))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isSpam) Icons.Rounded.Close else Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size((size * 0.21f).coerceIn(9.dp, 15.dp))
                    )
                }
            }
        }
    }
}

/**
 * Smooth Bezier Spline Area Chart (Pure Compose Canvas — zero external chart bloat).
 */
@Composable
fun BezierInsightChart(
    values: List<Int>,
    lineColor: Color,
    accentPointColor: Color,
    modifier: Modifier = Modifier
) {
    val style = LocalTrueWaveThemeStyle.current
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = if (style.ultraLite) snap() else tween(700, easing = FastOutSlowInEasing),
        label = "bezierAnim"
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            if (values.size < 2) return@Canvas
            val maxV = (values.maxOrNull() ?: 1).coerceAtLeast(1).toFloat()
            val padY = 10.dp.toPx()
            val padX = 8.dp.toPx()
            val usableH = size.height - padY * 2
            val stepX = (size.width - padX * 2) / (values.size - 1).coerceAtLeast(1)

            val pts = values.mapIndexed { idx, v ->
                val x = padX + idx * stepX
                val y = size.height - padY - (v / maxV) * usableH * animProgress
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 0 until pts.size - 1) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val ctrlX = (p0.x + p1.x) / 2f
                    cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                }
            }

            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, size.height)
                lineTo(pts.first().x, size.height)
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.01f))
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            pts.forEachIndexed { i, pt ->
                val isLast = i == pts.lastIndex
                drawCircle(
                    color = if (isLast) accentPointColor else lineColor,
                    radius = if (isLast) 4.5.dp.toPx() else 3.dp.toPx(),
                    center = pt
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Today").forEach { day ->
                Text(day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun extractInitials(name: String): String {
    if (name.isBlank()) return ""
    var firstWordLetter: Char? = null
    var secondLetterInFirstWord: Char? = null
    var secondWordLetter: Char? = null
    var inWord = false
    var wordsWithLetters = 0
    for (i in 0 until name.length) {
        val ch = name[i]
        if (ch.isWhitespace()) {
            inWord = false
        } else {
            if (!inWord) {
                inWord = true
                if (ch.isLetter()) {
                    wordsWithLetters++
                    if (firstWordLetter == null) firstWordLetter = ch
                    else if (secondWordLetter == null) {
                        secondWordLetter = ch
                        break
                    }
                }
            } else if (wordsWithLetters == 1 && secondLetterInFirstWord == null && ch.isLetter()) {
                secondLetterInFirstWord = ch
            }
        }
    }
    val c1 = firstWordLetter ?: return ""
    val c2 = secondWordLetter ?: secondLetterInFirstWord
    return if (c2 != null) "${c1.uppercaseChar()}${c2.uppercaseChar()}" else "${c1.uppercaseChar()}"
}
