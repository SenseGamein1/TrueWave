package com.truewave.callerid.data.lookup

import com.truewave.callerid.data.local.BlockRuleEntity
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.util.PhoneNormalizer
import java.util.regex.PatternSyntaxException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalRuleProvider @Inject constructor() {

    fun validateRegex(pattern: String): Boolean {
        if (pattern.isBlank()) return false
        return try {
            Regex(pattern)
            true
        } catch (_: PatternSyntaxException) {
            false
        }
    }

    fun matchesRule(normalizedNumber: String, rule: BlockRuleEntity, defaultCountryCode: String = "+91"): Boolean {
        if (!rule.enabled || normalizedNumber.isBlank() || rule.pattern.isBlank()) return false
        val matchType = runCatching { RuleMatchType.valueOf(rule.matchType) }.getOrDefault(RuleMatchType.PREFIX)
        val national = PhoneNormalizer.nationalNumber(normalizedNumber, defaultCountryCode)
        val cleanPattern = rule.pattern.trim()

        return when (matchType) {
            RuleMatchType.EXACT -> {
                val pNorm = PhoneNormalizer.normalize(cleanPattern, defaultCountryCode)
                normalizedNumber == pNorm || normalizedNumber == cleanPattern || national == cleanPattern
            }
            RuleMatchType.PREFIX -> {
                val pNorm = PhoneNormalizer.normalize(cleanPattern, defaultCountryCode)
                normalizedNumber.startsWith(cleanPattern) ||
                    (pNorm.isNotEmpty() && normalizedNumber.startsWith(pNorm)) ||
                    national.startsWith(cleanPattern.removePrefix("+"))
            }
            RuleMatchType.CONTAINS -> {
                normalizedNumber.contains(cleanPattern, ignoreCase = true) ||
                    national.contains(cleanPattern, ignoreCase = true)
            }
            RuleMatchType.WILDCARD -> {
                val regexStr = "^" + cleanPattern.split("*").joinToString(".*") { Regex.escape(it) } + "$"
                try {
                    val rx = Regex(regexStr)
                    rx.matches(normalizedNumber) || rx.matches(national)
                } catch (_: PatternSyntaxException) {
                    false
                }
            }
            RuleMatchType.REGEX -> {
                try {
                    val rx = Regex(cleanPattern)
                    rx.containsMatchIn(normalizedNumber) || rx.containsMatchIn(national)
                } catch (_: PatternSyntaxException) {
                    false
                }
            }
        }
    }

    fun isWithinQuietHours(minuteOfDay: Int, startMinute: Int, endMinute: Int): Boolean {
        val m = minuteOfDay.coerceIn(0, 1439)
        return if (startMinute <= endMinute) {
            m in startMinute until endMinute
        } else {
            // Overnight range e.g. 23:00 (1380) -> 07:00 (420)
            m >= startMinute || m < endMinute
        }
    }

    fun evaluateBuiltInHints(
        normalizedNumber: String,
        settings: TrueWaveSettings
    ): CallerProfile? {
        if (normalizedNumber.isBlank()) {
            return CallerProfile(
                normalizedNumber = "",
                displayName = "Private / Hidden Number",
                spamScore = if (settings.blockPrivateHiddenNumbers) 8 else 2,
                numberType = NumberType.UNKNOWN,
                tags = listOf("Hidden Caller ID"),
                source = LookupSource.OFFLINE_RULE,
                verdict = if (settings.blockPrivateHiddenNumbers) SpamVerdict.BLOCKED else SpamVerdict.SAFE
            )
        }

        // Indian TRAI 140 Promotional Telemarketers
        if (normalizedNumber.startsWith("+91140")) {
            return CallerProfile(
                normalizedNumber = normalizedNumber,
                displayName = "Promotional Telemarketer (140)",
                altName = "TRAI Registered Telemarketer",
                spamScore = 9,
                spamReportsCount = 140,
                spamType = "Telemarketer / Promotional",
                carrier = "TRAI DLT Network",
                region = "India",
                numberType = NumberType.TELEMARKETER,
                tags = listOf("TRAI 140", "Promotional"),
                source = LookupSource.OFFLINE_RULE,
                verdict = if (settings.indianTelemarketer140Shield) SpamVerdict.BLOCKED else SpamVerdict.HIGH_RISK_SPAM
            )
        }

        // Indian TRAI 160 Service / Banking / Transactional
        if (normalizedNumber.startsWith("+91160")) {
            return CallerProfile(
                normalizedNumber = normalizedNumber,
                displayName = "Verified Service / Banking (160)",
                altName = "TRAI Transactional Service",
                spamScore = 1,
                carrier = "TRAI 160 Service",
                region = "India",
                numberType = NumberType.SERVICE,
                tags = listOf("TRAI 160", "Banking / Govt / Service"),
                isVerified = true,
                isBusiness = true,
                source = LookupSource.OFFLINE_RULE,
                verdict = SpamVerdict.BUSINESS
            )
        }

        // Toll-free numbers
        if (normalizedNumber.startsWith("+911800") || normalizedNumber.startsWith("+1800") ||
            normalizedNumber.startsWith("+1888") || normalizedNumber.startsWith("+1877")
        ) {
            return CallerProfile(
                normalizedNumber = normalizedNumber,
                displayName = "Toll-Free Helpline",
                spamScore = 1,
                region = countryHint(normalizedNumber),
                numberType = NumberType.TOLL_FREE,
                tags = listOf("Toll-Free"),
                isBusiness = true,
                source = LookupSource.OFFLINE_RULE,
                verdict = SpamVerdict.SAFE
            )
        }

        // Neighbor Spoofing detection
        if (settings.blockNeighborSpoofing &&
            PhoneNormalizer.isNeighborSpoof(normalizedNumber, settings.ownPhoneNumberHint, settings.defaultCountryCode)
        ) {
            return CallerProfile(
                normalizedNumber = normalizedNumber,
                displayName = "Suspected Neighbor Spoof",
                spamScore = 8,
                spamType = "Neighbor Prefix Spoofing",
                region = countryHint(normalizedNumber),
                numberType = NumberType.MOBILE,
                tags = listOf("Neighbor Spoof"),
                source = LookupSource.OFFLINE_RULE,
                verdict = SpamVerdict.HIGH_RISK_SPAM
            )
        }

        return null
    }

    fun inferFallbackProfile(normalizedNumber: String): CallerProfile {
        if (normalizedNumber.isBlank()) {
            return CallerProfile(
                normalizedNumber = "",
                displayName = "Private / Hidden Number",
                source = LookupSource.OFFLINE_RULE
            )
        }
        val region = countryHint(normalizedNumber)
        val carrier = indianCarrierHint(normalizedNumber)
        return CallerProfile(
            normalizedNumber = normalizedNumber,
            displayName = PhoneNormalizer.formatDisplay(normalizedNumber),
            carrier = carrier,
            region = region,
            numberType = if (normalizedNumber.length >= 10) NumberType.MOBILE else NumberType.UNKNOWN,
            source = LookupSource.OFFLINE_RULE,
            verdict = SpamVerdict.SAFE
        )
    }

    fun countryHint(normalizedNumber: String): String = when {
        normalizedNumber.startsWith("+91") -> "India"
        normalizedNumber.startsWith("+1") -> "USA / Canada"
        normalizedNumber.startsWith("+44") -> "United Kingdom"
        normalizedNumber.startsWith("+971") -> "UAE"
        normalizedNumber.startsWith("+65") -> "Singapore"
        normalizedNumber.startsWith("+61") -> "Australia"
        normalizedNumber.startsWith("+49") -> "Germany"
        normalizedNumber.startsWith("+33") -> "France"
        normalizedNumber.startsWith("+81") -> "Japan"
        else -> "International"
    }

    private fun indianCarrierHint(normalizedNumber: String): String {
        if (!normalizedNumber.startsWith("+91") || normalizedNumber.length < 7) return ""
        val prefix = normalizedNumber.substring(3, 5)
        return when (prefix) {
            "98", "99", "96", "97" -> "Airtel / Vi India"
            "70", "88", "89", "63", "93" -> "Jio India"
            "94" -> "BSNL Mobile"
            else -> "India Telecom"
        }
    }
}
