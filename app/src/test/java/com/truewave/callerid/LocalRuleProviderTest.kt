package com.truewave.callerid

import com.truewave.callerid.data.local.BlockRuleEntity
import com.truewave.callerid.data.lookup.LocalRuleProvider
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class LocalRuleProviderTest {

    private val provider = LocalRuleProvider()

    @Test
    fun `invalid regex never throws PatternSyntaxException`() {
        assertFalse(provider.validateRegex("[unclosed("))
        assertTrue(provider.validateRegex("^\\+91140\\d+$"))

        val invalidRule = BlockRuleEntity(
            pattern = "[unclosed(",
            matchType = RuleMatchType.REGEX.name,
            action = RuleAction.BLOCK.name
        )
        assertFalse(provider.matchesRule("+919876543210", invalidRule))
    }

    @Test
    fun `matches exact prefix contains wildcard and regex rules`() {
        val prefixRule = BlockRuleEntity(pattern = "+91140", matchType = RuleMatchType.PREFIX.name, action = RuleAction.BLOCK.name)
        assertTrue(provider.matchesRule("+911409876543", prefixRule))

        val exactRule = BlockRuleEntity(pattern = "9876543210", matchType = RuleMatchType.EXACT.name, action = RuleAction.BLOCK.name)
        assertTrue(provider.matchesRule("+919876543210", exactRule))

        val wildcardRule = BlockRuleEntity(pattern = "+91140*43", matchType = RuleMatchType.WILDCARD.name, action = RuleAction.BLOCK.name)
        assertTrue(provider.matchesRule("+911409876543", wildcardRule))

        val regexRule = BlockRuleEntity(pattern = "^\\+91(140|141)\\d{7}$", matchType = RuleMatchType.REGEX.name, action = RuleAction.BLOCK.name)
        assertTrue(provider.matchesRule("+911401234567", regexRule))
        assertFalse(provider.matchesRule("+919876543210", regexRule))

        val containsVipRule = BlockRuleEntity(pattern = "555019", matchType = RuleMatchType.CONTAINS.name, action = RuleAction.ALLOW_VIP.name)
        assertTrue(provider.matchesRule("+14155550199", containsVipRule, "+1"))
    }

    @Test
    fun `evaluates TRAI 140 promotional spam and TRAI 160 banking service offline`() {
        val settings = TrueWaveSettings(indianTelemarketer140Shield = true)
        val promo = provider.evaluateBuiltInHints("+911409876543", settings)
        assertNotNull(promo)
        assertEquals(9, promo!!.spamScore)
        assertEquals(NumberType.TELEMARKETER, promo.numberType)
        assertEquals(SpamVerdict.BLOCKED, promo.verdict)

        val bank = provider.evaluateBuiltInHints("+911600998877", settings)
        assertNotNull(bank)
        assertEquals(1, bank!!.spamScore)
        assertEquals(NumberType.SERVICE, bank.numberType)
        assertEquals(SpamVerdict.BUSINESS, bank.verdict)
        assertTrue(bank.isVerified)
    }

    @Test
    fun `quiet hours handles overnight wrap around midnight`() {
        val start = 23 * 60 // 23:00
        val end = 7 * 60    // 07:00
        assertTrue(provider.isWithinQuietHours(23 * 60 + 30, start, end))
        assertTrue(provider.isWithinQuietHours(2 * 60, start, end))
        assertFalse(provider.isWithinQuietHours(14 * 60, start, end))
        assertFalse(provider.isWithinQuietHours(7 * 60, start, end))
    }
}
