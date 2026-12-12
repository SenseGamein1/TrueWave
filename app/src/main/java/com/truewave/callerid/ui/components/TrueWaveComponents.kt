package com.truewave.callerid.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.truewave.callerid.domain.model.CallDirection
import com.truewave.callerid.domain.model.SurfaceStyle
import com.truewave.callerid.domain.model.ThemeCharacter
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle

/**
 * Unified expressive card container that adapts automatically to SurfaceStyle
 * (Tonal Fill, Crisp Outline, Soft Elevated), CornerPersonality, ThemeCharacter, and optional gradient Brush.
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
        else -> BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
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
 * Smooth animated rounded spam-risk pill meter (avoids Material 3's default trailing stop dot).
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
        animationSpec = if (style.ultraLite) snap() else tween(450, easing = FastOutSlowInEasing),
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
                Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(brush))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.fillMaxWidth(0.65f).height(18.dp).clip(RoundedCornerShape(8.dp)).background(brush))
                    Box(modifier = Modifier.fillMaxWidth(0.45f).height(13.dp).clip(RoundedCornerShape(6.dp)).background(brush))
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(36.dp).clip(style.pillShape).background(brush))
        }
    }
}

/**
 * Characterful avatar badge: shows monogram initials with subtle verified halo
 * or crisp semantic glyphs for Spam / Verified / Missed / Unknown callers.
 */
@Composable
fun CallerAvatar(
    displayName: String,
    isSpam: Boolean,
    isVerified: Boolean,
    direction: CallDirection? = null,
    tint: Color,
    size: Dp = 46.dp
) {
    val style = LocalTrueWaveThemeStyle.current
    val initials = extractInitials(displayName)
    val showLetters = style.showMonograms && !isSpam && initials.isNotEmpty()

    val avatarShape = when (style.character) {
        ThemeCharacter.BASIC_LIGHTWEIGHT -> style.pillShape
        else -> CircleShape
    }

    val haloBorder = when {
        isSpam -> BorderStroke(1.25.dp, tint.copy(alpha = 0.45f))
        isVerified -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
        style.character == ThemeCharacter.NEO_MINIMAL -> BorderStroke(1.dp, tint.copy(alpha = 0.35f))
        else -> null
    }

    Surface(
        shape = avatarShape,
        color = tint.copy(alpha = if (style.isBasicLightweight) 0.10f else 0.15f),
        border = haloBorder,
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (showLetters) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tint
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
                    modifier = Modifier.size(size * 0.48f)
                )
            }
        }
    }
}

private fun extractInitials(name: String): String {
    val words = name.trim()
        .split(Regex("\\s+"))
        .filter { it.any { ch -> ch.isLetter() } }
    if (words.isEmpty()) return ""
    return if (words.size == 1) {
        words[0].filter { it.isLetter() }.take(2).uppercase()
    } else {
        val a = words[0].firstOrNull { it.isLetter() } ?: return ""
        val b = words[1].firstOrNull { it.isLetter() } ?: return a.uppercase()
        "${a.uppercaseChar()}${b.uppercaseChar()}"
    }
}
