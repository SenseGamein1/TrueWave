package com.truewave.callerid.ui.components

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
 * (Tonal Fill, Crisp Outline, Soft Elevated), CornerPersonality, and ThemeCharacter.
 */
@Composable
fun TrueWaveCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalTrueWaveThemeStyle.current
    val resolvedContainer = containerColor ?: when (style.surfaceStyle) {
        SurfaceStyle.TONAL -> MaterialTheme.colorScheme.surfaceContainerLow
        SurfaceStyle.OUTLINED -> MaterialTheme.colorScheme.surface
        SurfaceStyle.ELEVATED -> MaterialTheme.colorScheme.surfaceContainer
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
            Column(content = content)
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
            Column(content = content)
        }
    }
}

/**
 * Clean, smooth rounded spam-risk pill meter (avoids Material 3's default trailing stop dot).
 */
@Composable
fun SpamRiskBar(
    score: Int,
    barColor: Color,
    trackColor: Color = barColor.copy(alpha = 0.18f),
    modifier: Modifier = Modifier
) {
    val fraction = (score.coerceIn(0, 10) / 10f).coerceAtLeast(0.08f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(barColor)
        )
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
