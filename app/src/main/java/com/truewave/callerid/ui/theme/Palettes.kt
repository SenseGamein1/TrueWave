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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
data class TrueWaveSemanticColors(
    val spamContainer: Color,
    val onSpamContainer: Color,
    val spamAccent: Color,
    val suspectContainer: Color,
    val onSuspectContainer: Color,
    val suspectAccent: Color,
    val safeAccent: Color
)

@Immutable
data class TrueWaveThemeStyle(
    val character: ThemeCharacter = ThemeCharacter.SIGNATURE,
    val cornerPersonality: CornerPersonality = CornerPersonality.EXPRESSIVE,
    val surfaceStyle: SurfaceStyle = SurfaceStyle.TONAL,
    val ultraLite: Boolean = false,
    val showMonograms: Boolean = true,
    val useGradients: Boolean = true,
    val isDark: Boolean = true,
    val semantic: TrueWaveSemanticColors = DefaultDarkSemantics
) {
    val cardCornerDp: Dp get() = cornerPersonality.cardDp.dp
    val pillCornerDp: Dp get() = cornerPersonality.pillDp.dp
    val cardShape: RoundedCornerShape get() = RoundedCornerShape(cardCornerDp)
    val pillShape: RoundedCornerShape get() = RoundedCornerShape(pillCornerDp)
    val isBasicLightweight: Boolean get() = character == ThemeCharacter.BASIC_LIGHTWEIGHT
}

private val DefaultDarkSemantics = TrueWaveSemanticColors(
    spamContainer = Color(0xFF281216),
    onSpamContainer = Color(0xFFFEE2E2),
    spamAccent = Color(0xFFF87171),
    suspectContainer = Color(0xFF271B09),
    onSuspectContainer = Color(0xFFFEF3C7),
    suspectAccent = Color(0xFFFBBF24),
    safeAccent = Color(0xFF34D399)
)

private val DefaultLightSemantics = TrueWaveSemanticColors(
    spamContainer = Color(0xFFFEE2E2),
    onSpamContainer = Color(0xFF7F1D1D),
    spamAccent = Color(0xFFDC2626),
    suspectContainer = Color(0xFFFEF3C7),
    onSuspectContainer = Color(0xFF78350F),
    suspectAccent = Color(0xFFD97706),
    safeAccent = Color(0xFF059669)
)

val LocalTrueWaveThemeStyle = staticCompositionLocalOf { TrueWaveThemeStyle() }
val LocalUltraLiteMode = staticCompositionLocalOf { false }

val TrueWaveTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = "tnum"
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum"
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.15.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.35.sp,
        fontFeatureSettings = "tnum"
    )
)

/**
 * 20 curated Material You preset palettes so Android 7-11 phones look just as expressive as Android 12+ Monet.
 */
object TrueWavePalettes {
    val all: List<MaterialPalettePreset> = listOf(
        MaterialPalettePreset("truewave_signature", "TrueWave Prism", Color(0xFF38BDF8), Color(0xFFA78BFA), Color(0xFF2DD4BF)),
        MaterialPalettePreset("ocean", "Ocean Blue", Color(0xFF0A84FF), Color(0xFF0066CC), Color(0xFF30D158)),
        MaterialPalettePreset("crimson", "Crimson", Color(0xFFFF453A), Color(0xFFD70015), Color(0xFFFF9F0A)),
        MaterialPalettePreset("emerald", "Emerald", Color(0xFF30D158), Color(0xFF059669), Color(0xFF38BDF8)),
        MaterialPalettePreset("sunset", "Sunset", Color(0xFFFF9F0A), Color(0xFFEA580C), Color(0xFFFF375F)),
        MaterialPalettePreset("lavender", "Lavender", Color(0xFFBF5AF2), Color(0xFF7C3AED), Color(0xFFFF6482)),
        MaterialPalettePreset("nord", "Nord", Color(0xFF88C0D0), Color(0xFF5E81AC), Color(0xFFA3BE8C)),
        MaterialPalettePreset("gruvbox", "Gruvbox", Color(0xFFFABD2F), Color(0xFFD79921), Color(0xFFB8BB26)),
        MaterialPalettePreset("mocha", "Mocha", Color(0xFF89B4FA), Color(0xFFA6E3A1), Color(0xFFF38BA8)),
        MaterialPalettePreset("pitch_indigo", "Pitch Indigo", Color(0xFF5E5CE6), Color(0xFF4F46E5), Color(0xFF64D2FF)),
        MaterialPalettePreset("sakura", "Sakura", Color(0xFFFF375F), Color(0xFFDB2777), Color(0xFFFB7185)),
        MaterialPalettePreset("slate", "Slate", Color(0xFF94A3B8), Color(0xFF475569), Color(0xFF38BDF8)),
        MaterialPalettePreset("forest", "Forest", Color(0xFF32D74B), Color(0xFF15803D), Color(0xFFA3E635)),
        MaterialPalettePreset("amber", "Amber", Color(0xFFFFD60A), Color(0xFFD97706), Color(0xFF2DD4BF)),
        MaterialPalettePreset("teal", "Teal", Color(0xFF64D2FF), Color(0xFF0D9488), Color(0xFF818CF8)),
        MaterialPalettePreset("berry", "Berry", Color(0xFFC084FC), Color(0xFF9333EA), Color(0xFFFB7185)),
        MaterialPalettePreset("cobalt", "Cobalt", Color(0xFF409CFF), Color(0xFF2563EB), Color(0xFF30D158)),
        MaterialPalettePreset("terracotta", "Terracotta", Color(0xFFFF9F0A), Color(0xFFC2410C), Color(0xFFFACC15)),
        MaterialPalettePreset("mint", "Mint", Color(0xFF66D4CF), Color(0xFF10B981), Color(0xFF60A5FA)),
        MaterialPalettePreset("midnight", "Midnight", Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFFC084FC)),
        MaterialPalettePreset("graphite", "Graphite", Color(0xFFA1A1AA), Color(0xFF52525B), Color(0xFF64D2FF)),
        MaterialPalettePreset("aurora", "Aurora", Color(0xFF2DD4BF), Color(0xFF0EA5E9), Color(0xFFA78BFA)),
        MaterialPalettePreset("rose_gold", "Rose Gold", Color(0xFFFF6482), Color(0xFFE11D48), Color(0xFFFFD60A)),
        MaterialPalettePreset("cyber_cyan", "Cyber Cyan", Color(0xFF5AC8FA), Color(0xFF0891B2), Color(0xFFFF375F)),
        MaterialPalettePreset("espresso", "Espresso", Color(0xFFD97706), Color(0xFF92400E), Color(0xFF10B981))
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
            basicLightweight -> Color(0xFF0C0E13)
            else -> Color(0xFF080A14)
        }
        val surf = if (amoled) Color(0xFF000000) else bg
        val containerLow = when {
            amoled -> Color(0xFF0C0F18)
            basicLightweight -> Color(0xFF141820)
            else -> Color(0xFF101524)
        }
        val container = when {
            amoled -> Color(0xFF141925)
            basicLightweight -> Color(0xFF1B202B)
            else -> Color(0xFF171E32)
        }
        val containerHigh = if (amoled) Color(0xFF1C2334) else Color(0xFF202A42)
        darkColorScheme(
            primary = seedPrimary,
            onPrimary = Color(0xFF041624),
            primaryContainer = seedPrimary.copy(alpha = if (basicLightweight) 0.16f else 0.22f),
            onPrimaryContainer = Color(0xFFE8F4FF),
            secondary = seedSecondary,
            onSecondary = Color(0xFF051825),
            secondaryContainer = seedSecondary.copy(alpha = 0.22f),
            onSecondaryContainer = Color(0xFFDCEEFF),
            tertiary = seedTertiary,
            onTertiary = Color(0xFF041A18),
            tertiaryContainer = seedTertiary.copy(alpha = 0.20f),
            onTertiaryContainer = Color(0xFFD7FFF9),
            background = bg,
            onBackground = Color(0xFFF8FAFC),
            surface = surf,
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = container,
            onSurfaceVariant = Color(0xFF98A4B8),
            surfaceContainerLowest = bg,
            surfaceContainerLow = containerLow,
            surfaceContainer = container,
            surfaceContainerHigh = containerHigh,
            surfaceContainerHighest = Color(0xFF2A3346),
            outline = Color(0xFF475569),
            outlineVariant = Color(0xFF232B3B),
            error = Color(0xFFFF453A),
            onError = Color(0xFF2B0505),
            errorContainer = Color(0xFF281216),
            onErrorContainer = Color(0xFFFEE2E2)
        )
    } else {
        val bg = if (basicLightweight) Color(0xFFF9FAFB) else Color(0xFFF2F4F8)
        val containerLow = Color(0xFFFFFFFF)
        val container = if (basicLightweight) Color(0xFFF1F5F9) else Color(0xFFE9EEF6)
        val darkSeed = Color(
            red = (seedPrimary.red * 0.72f).coerceIn(0f, 1f),
            green = (seedPrimary.green * 0.72f).coerceIn(0f, 1f),
            blue = (seedPrimary.blue * 0.72f).coerceIn(0f, 1f)
        )
        lightColorScheme(
            primary = darkSeed,
            onPrimary = Color.White,
            primaryContainer = seedPrimary.copy(alpha = if (basicLightweight) 0.12f else 0.18f),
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
            onBackground = Color(0xFF0F172A),
            surface = bg,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = container,
            onSurfaceVariant = Color(0xFF475569),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = containerLow,
            surfaceContainer = container,
            surfaceContainerHigh = Color(0xFFE2E8F0),
            surfaceContainerHighest = Color(0xFFCBD5E1),
            outline = Color(0xFF94A3B8),
            outlineVariant = Color(0xFFDCE3EE),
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
            buildTonalScheme(custom, custom.copy(alpha = 0.85f), Color(0xFF2DD4BF), isDark, isAmoled, isBasic)
        }
        settings.dynamicMonet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val dynamic = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isAmoled) {
                dynamic.copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceContainerLowest = Color.Black,
                    surfaceContainerLow = Color(0xFF0D1017),
                    surfaceContainer = Color(0xFF141923),
                    surfaceContainerHigh = Color(0xFF1B2230),
                    outlineVariant = Color(0xFF232C3D)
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
        showMonograms = settings.showMonogramAvatars,
        useGradients = settings.gradientHeroCards && !isBasic && !settings.ultraLiteMode,
        isDark = isDark,
        semantic = if (isDark) DefaultDarkSemantics else DefaultLightSemantics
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
            typography = TrueWaveTypography,
            shapes = TrueWavePalettes.shapesFor(settings.cornerPersonality),
            content = content
        )
    }
}
