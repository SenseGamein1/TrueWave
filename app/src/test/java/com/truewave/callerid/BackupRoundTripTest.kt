package com.truewave.callerid

import com.truewave.callerid.data.backup.TrueWaveBackupPayload
import com.truewave.callerid.data.local.BlockRuleEntity
import com.truewave.callerid.data.local.CallerCacheEntity
import com.truewave.callerid.data.local.CustomTagEntity
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.ui.theme.TrueWavePalettes
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class BackupRoundTripTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
    }

    @Test
    fun `json backup round trip preserves settings tags rules and cache`() {
        val payload = TrueWaveBackupPayload(
            version = 1,
            exportedAtEpochMs = 1733900000000L,
            settings = TrueWaveSettings(
                paletteId = "crimson",
                themeMode = ThemeMode.AMOLED,
                themeCharacter = ThemeCharacter.BASIC_LIGHTWEIGHT,
                cornerPersonality = CornerPersonality.CRISP,
                surfaceStyle = SurfaceStyle.OUTLINED,
                showMonogramAvatars = false,
                ultraLiteMode = true,
                spamScoreThreshold = 7,
                cacheTtl = CacheTtlOption.DAYS_90
            ),
            customTags = listOf(
                CustomTagEntity(normalizedNumber = "+919876543210", customNickname = "VIP Courier", isVip = true)
            ),
            blockRules = listOf(
                BlockRuleEntity(id = 1, pattern = "+91140", matchType = RuleMatchType.PREFIX.name, action = RuleAction.BLOCK.name, label = "TRAI Promo")
            ),
            cachedCallers = listOf(
                CallerCacheEntity(normalizedNumber = "+918045678900", displayName = "Zomato Order Delivery", isVerified = true)
            )
        )

        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<TrueWaveBackupPayload>(encoded)

        assertEquals("crimson", decoded.settings.paletteId)
        assertEquals(ThemeMode.AMOLED, decoded.settings.themeMode)
        assertEquals(ThemeCharacter.BASIC_LIGHTWEIGHT, decoded.settings.themeCharacter)
        assertEquals(CornerPersonality.CRISP, decoded.settings.cornerPersonality)
        assertEquals(SurfaceStyle.OUTLINED, decoded.settings.surfaceStyle)
        assertFalse(decoded.settings.showMonogramAvatars)
        assertTrue(decoded.settings.ultraLiteMode)
        assertEquals(7, decoded.settings.spamScoreThreshold)
        assertEquals(1, decoded.customTags.size)
        assertTrue(decoded.customTags.first().isVip)
        assertEquals(1, decoded.blockRules.size)
        assertEquals("TRAI Promo", decoded.blockRules.first().label)
        assertEquals(1, decoded.cachedCallers.size)
        assertEquals("Zomato Order Delivery", decoded.cachedCallers.first().displayName)
    }

    @Test
    fun `cache ttl options compute expected expiration thresholds`() {
        assertEquals(7L * 24 * 60 * 60 * 1000, CacheTtlOption.DAYS_7.millis)
        assertEquals(30L * 24 * 60 * 60 * 1000, CacheTtlOption.DAYS_30.millis)
        assertEquals(Long.MAX_VALUE, CacheTtlOption.FOREVER.millis)
    }

    @Test
    fun `palette engine provides 25 presets and valid HSL colors`() {
        assertEquals(25, TrueWavePalettes.all.size)
        val color = TrueWavePalettes.hslToColor(205f, 0.8f, 0.5f)
        assertTrue(color.red in 0f..1f && color.green in 0f..1f && color.blue in 0f..1f)
    }

    @Test
    fun `default settings start in real user mode with spam blocking off`() {
        val defaults = TrueWaveSettings()
        assertFalse(defaults.demoModeEnabled)
        assertFalse(defaults.masterSpamShieldEnabled)
        assertFalse(defaults.dynamicMonet)
        assertEquals("truewave_signature", defaults.paletteId)
        assertEquals(OverlayPresentationMode.DYNAMIC_ISLAND, defaults.overlayPresentationMode)
        assertTrue(defaults.postCallNotificationEnabled)
        assertTrue(defaults.postCallUnknownOnly)
        assertTrue(defaults.gradientHeroCards)
    }
}
