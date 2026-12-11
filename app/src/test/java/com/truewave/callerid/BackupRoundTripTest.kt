package com.truewave.callerid

import com.truewave.callerid.data.backup.TrueWaveBackupPayload
import com.truewave.callerid.data.local.BlockRuleEntity
import com.truewave.callerid.data.local.CallerCacheEntity
import com.truewave.callerid.data.local.CustomTagEntity
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.CacheTtlOption
import com.truewave.callerid.domain.model.RuleAction
import com.truewave.callerid.domain.model.RuleMatchType
import com.truewave.callerid.domain.model.ThemeMode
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
}
