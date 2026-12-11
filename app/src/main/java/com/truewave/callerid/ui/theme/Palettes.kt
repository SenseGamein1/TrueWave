package com.truewave.callerid.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.CornerPersonality
import com.truewave.callerid.domain.model.SurfaceStyle
import com.truewave.callerid.domain.model.ThemeCharacter
import com.truewave.callerid.domain.model.ThemeMode
import kotlin.math.abs

data class MaterialPalettePreset(
    val id: String,
    val name: String,
    val primarySeed: Color,
    val secondarySeed: Color,
    val tertiarySeed: Color
)

@Immutable
data class TrueWaveThemeStyle(
    val character: ThemeCharacter = ThemeCharacter.SIGNATURE,
    val cornerPersonality: CornerPersonality = CornerPersonality.EXPRESSIVE,
    val surfaceStyle: SurfaceStyle = SurfaceStyle.TONAL,
    val ultraLite: Boolean = false,
    val showMonograms: Boolean = true
) {
    val cardCornerDp: Dp get() = cornerPersonality.cardDp.dp
    val pillCornerDp: Dp get() = cornerPersonality.pillDp.dp
    val cardShape: RoundedCornerShape get() = RoundedCornerShape(cardCornerDp)
    val pillShape: RoundedCornerShape get() = RoundedCornerShape(pillCornerDp)
    val isBasicLightweight: Boolean get() = character == ThemeCharacter.BASIC_LIGHTWEIGHT
}

val LocalTrueWaveThemeStyle = staticCompositionLocalOf { TrueWaveThemeStyle() }
val LocalUltraLiteMode = staticCompositionLocalOf { false }

/**
 * 20 curated Material You preset palettes so Android 7-11 phones look just as expressive as Android 12+ Monet.
 */
object TrueWavePalettes {
    val all: List<MaterialPalettePreset> = listOf(
        MaterialPalettePreset("ocean", "Ocean", Color(0xFF0284C7), Color(0xFF0369A1), Color(0xFF14B8A6)),
        MaterialPalettePreset("crimson", "Crimson", Color(0xFFDC2626), Color(0xFF991B1B), Color(0xFFF97316)),
        MaterialPalettePreset("emerald", "Emerald", Color(0xFF059669), Color(0xFF047857), Color(0xFF0EA5E9)),
        MaterialPalettePreset("sunset", "Sunset", Color(0xFFEA580C), Color(0xFFC2410C), Color(0xFFE11D48)),
        MaterialPalettePreset("lavender", "Lavender", Color(0xFF7C3AED), Color(0xFF6D28D9), Color(0xFFEC4899)),
        MaterialPalettePreset("nord", "Nord", Color(0xFF5E81AC), Color(0xFF4C566A), Color(0xFF88C0D0)),
        MaterialPalettePreset("gruvbox", "Gruvbox", Color(0xFFD79921), Color(0xFF98971A), Color(0xFFCC241D)),
        MaterialPalettePreset("mocha", "Mocha", Color(0xFF89B4FA), Color(0xFFA6E3A1), Color(0xFFF38BA8)),
        MaterialPalettePreset("pitch_indigo", "Pitch Indigo", Color(0xFF4F46E5), Color(0xFF3730A3), Color(0xFF06B6D4)),
        MaterialPalettePreset("sakura", "Sakura", Color(0xFFDB2777), Color(0xFFBE185D), Color(0xFFFB7185)),
        MaterialPalettePreset("slate", "Slate", Color(0xFF475569), Color(0xFF334155), Color(0xFF38BDF8)),
        MaterialPalettePreset("forest", "Forest", Color(0xFF15803D), Color(0xFF166534), Color(0xFF84CC16)),
        MaterialPalettePreset("amber", "Amber", Color(0xFFD97706), Color(0xFFB45309), Color(0xFF0D9488)),
        MaterialPalettePreset("teal", "Teal", Color(0xFF0D9488), Color(0xFF115E59), Color(0xFF6366F1)),
        MaterialPalettePreset("berry", "Berry", Color(0xFF9333EA), Color(0xFF7E22CE), Color(0xFFF43F5E)),
        MaterialPalettePreset("cobalt", "Cobalt", Color(0xFF2563EB), Color(0xFF1D4ED8), Color(0xFF10B981)),
        MaterialPalettePreset("terracotta", "Terracotta", Color(0xFFC2410C), Color(0xFF9A3412), Color(0xFFCA8A04)),
        MaterialPalettePreset("mint", "Mint", Color(0xFF10B981), Color(0xFF059669), Color(0xFF3B82F6)),
        MaterialPalettePreset("midnight", "Midnight", Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFFA855F7)),
        MaterialPalettePreset("graphite", "Graphite", Color(0xFF52525B), Color(0xFF3F3F46), Color(0xFF22D3EE))
    )

    fun find(id: String): MaterialPalettePreset = all.firstOrNull { it.id == id } ?: all.first()

    fun hslToColor(h: Float, s: Float, l: Float): Color {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f)
        )
    }

    fun shapesFor(personality: CornerPersonality): Shapes = Shapes(
        extraSmall = RoundedCornerShape((personality.pillDp * 0.5f).dp),
        small = RoundedCornerShape(personality.pillDp.dp),
        medium = RoundedCornerShape(personality.cardDp.dp),
        large = RoundedCornerShape(personality.cardDp.dp),
        extraLarge = RoundedCornerShape((personality.cardDp + 4).dp)
    )
}

private fun buildTonalScheme(
    seedPrimary: Color,
    seedSecondary: Color,
    seedTertiary: Color,
    dark: Boolean,
    amoled: Boolean,
    basicLightweight: Boolean
): ColorScheme {
    return if (dark) {
        val bg = when {
            amoled -> Color(0xFF000000)
            basicLightweight -> Color(0xFF101214)
            else -> Color(0xFF0D1117)
        }
        val surf = if (amoled) Color(0xFF000000) else bg
        val containerLow = when {
            amoled -> Color(0xFF0A0C10)
            basicLightweight -> Color(0xFF16191D)
            else -> Color(0xFF171C24)
        }
        val container = when {
            amoled -> Color(0xFF11141B)
            basicLightweight -> Color(0xFF1C2026)
            else -> Color(0xFF1D232D)
        }
        val containerHigh = if (amoled) Color(0xFF181C24) else Color(0xFF252C38)
        darkColorScheme(
            primary = seedPrimary.copy(alpha = 1f),
            onPrimary = Color(0xFF04131E),
            primaryContainer = seedPrimary.copy(alpha = if (basicLightweight) 0.16f else 0.24f),
            onPrimaryContainer = Color(0xFFE2F2FF),
            secondary = seedSecondary,
            onSecondary = Color(0xFF061621),
            secondaryContainer = seedSecondary.copy(alpha = 0.22f),
            onSecondaryContainer = Color(0xFFDCEEFF),
            tertiary = seedTertiary,
            onTertiary = Color(0xFF041A18),
            tertiaryContainer = seedTertiary.copy(alpha = 0.22f),
            onTertiaryContainer = Color(0xFFD7FFF9),
            background = bg,
            onBackground = Color(0xFFEAF0F6),
            surface = surf,
            onSurface = Color(0xFFEAF0F6),
            surfaceVariant = container,
            onSurfaceVariant = Color(0xFFA9B4C4),
            surfaceContainerLowest = bg,
            surfaceContainerLow = containerLow,
            surfaceContainer = container,
            surfaceContainerHigh = containerHigh,
            surfaceContainerHighest = Color(0xFF2C3442),
            outline = Color(0xFF3C4657),
            outlineVariant = Color(0xFF28303D),
            error = Color(0xFFF87171),
            onError = Color(0xFF2B0505),
            errorContainer = Color(0xFF5C1515),
            onErrorContainer = Color(0xFFFEE2E2)
        )
    } else {
        val bg = if (basicLightweight) Color(0xFFFAFAFC) else Color(0xFFF6F8FC)
        val containerLow = if (basicLightweight) Color(0xFFFFFFFF) else Color(0xFFF0F4FA)
        val container = if (basicLightweight) Color(0xFFF3F5F8) else Color(0xFFE9EFF7)
        lightColorScheme(
            primary = seedPrimary,
            onPrimary = Color.White,
            primaryContainer = seedPrimary.copy(alpha = if (basicLightweight) 0.11f else 0.15f),
            onPrimaryContainer = Color(0xFF0B1F33),
            secondary = seedSecondary,
            onSecondary = Color.White,
            secondaryContainer = seedSecondary.copy(alpha = 0.14f),
            onSecondaryContainer = Color(0xFF0F2133),
            tertiary = seedTertiary,
            onTertiary = Color.White,
            tertiaryContainer = seedTertiary.copy(alpha = 0.15f),
            onTertiaryContainer = Color(0xFF052925),
            background = bg,
            onBackground = Color(0xFF111827),
            surface = bg,
            onSurface = Color(0xFF111827),
            surfaceVariant = container,
            onSurfaceVariant = Color(0xFF475569),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = containerLow,
            surfaceContainer = container,
            surfaceContainerHigh = Color(0xFFE1E8F2),
            surfaceContainerHighest = Color(0xFFD7E0EC),
            outline = Color(0xFF94A3B8),
            outlineVariant = Color(0xFFD5DEE9),
            error = Color(0xFFDC2626),
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF7F1D1D)
        )
    }
}

@Composable
fun TrueWaveTheme(
    settings: TrueWaveSettings = TrueWaveSettings(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val isAmoled = settings.themeMode == ThemeMode.AMOLED
    val isBasic = settings.themeCharacter == ThemeCharacter.BASIC_LIGHTWEIGHT
    val context = LocalContext.current

    val colorScheme = when {
        settings.useCustomAccent -> {
            val custom = TrueWavePalettes.hslToColor(
                settings.customAccentHue,
                settings.customAccentSaturation,
                settings.customAccentLightness
            )
            buildTonalScheme(custom, custom.copy(alpha = 0.85f), Color(0xFF14B8A6), isDark, isAmoled, isBasic)
        }
        settings.dynamicMonet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val dynamic = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isAmoled) {
                dynamic.copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceContainerLowest = Color.Black,
                    surfaceContainerLow = Color(0xFF0A0C10),
                    surfaceContainer = Color(0xFF11141B),
                    surfaceContainerHigh = Color(0xFF181C24)
                )
            } else dynamic
        }
        else -> {
            val preset = TrueWavePalettes.find(settings.paletteId)
            buildTonalScheme(
                seedPrimary = preset.primarySeed,
                seedSecondary = preset.secondarySeed,
                seedTertiary = preset.tertiarySeed,
                dark = isDark,
                amoled = isAmoled,
                basicLightweight = isBasic
            )
        }
    }

    val themeStyle = TrueWaveThemeStyle(
        character = settings.themeCharacter,
        cornerPersonality = settings.cornerPersonality,
        surfaceStyle = settings.surfaceStyle,
        ultraLite = settings.ultraLiteMode || isBasic,
        showMonograms = settings.showMonogramAvatars
    )

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * settings.fontScale.coerceIn(0.85f, 1.3f)
    )

    CompositionLocalProvider(
        LocalTrueWaveThemeStyle provides themeStyle,
        LocalUltraLiteMode provides themeStyle.ultraLite,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = TrueWavePalettes.shapesFor(settings.cornerPersonality),
            content = content
        )
    }
}
