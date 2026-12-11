package com.truewave.callerid.util

/**
 * Deterministic E.164 phone number normalizer so variations like
 * "+91 98765-43210", "09876543210", and "9876543210" resolve to the same canonical key.
 */
object PhoneNormalizer {

    private val nonDialableRegex = Regex("[^0-9+]")

    fun normalize(raw: String?, defaultCountryCode: String = "+91"): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        if (trimmed.equals("Private", ignoreCase = true) ||
            trimmed.equals("Unknown", ignoreCase = true) ||
            trimmed.equals("Restricted", ignoreCase = true) ||
            trimmed.startsWith("-1") ||
            trimmed.startsWith("-2")
        ) {
            return ""
        }

        // Convert international 00 prefix to +
        var cleaned = nonDialableRegex.replace(trimmed, "")
        if (cleaned.startsWith("00") && cleaned.length > 4) {
            cleaned = "+" + cleaned.substring(2)
        }

        val ccDigits = defaultCountryCode.filter { it.isDigit() }.ifEmpty { "91" }
        val normalizedCc = "+$ccDigits"

        if (cleaned.startsWith("+")) {
            val digitsAfterPlus = cleaned.substring(1).filter { it.isDigit() }
            if (digitsAfterPlus.isEmpty()) return ""
            // Handle "+9109876543210" edge case when country code is followed by trunk 0
            if (digitsAfterPlus.startsWith(ccDigits) &&
                digitsAfterPlus.length == ccDigits.length + 11 &&
                digitsAfterPlus[ccDigits.length] == '0'
            ) {
                return "+$ccDigits${digitsAfterPlus.substring(ccDigits.length + 1)}"
            }
            return "+$digitsAfterPlus"
        }

        val digitsOnly = cleaned.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return ""

        // Short service / emergency codes (3-5 digits) stay unprefixed
        if (digitsOnly.length <= 5) {
            return digitsOnly
        }

        // Indian 140 / 160 telemarketer prefixes without country code (e.g., 1409123456)
        if (ccDigits == "91" && (digitsOnly.startsWith("140") || digitsOnly.startsWith("160")) && digitsOnly.length == 10) {
            return "$normalizedCc$digitsOnly"
        }

        // Strip leading trunk zeros (e.g., 09876543210 -> 9876543210)
        val withoutTrunkZero = digitsOnly.dropWhile { it == '0' }
        if (withoutTrunkZero.isEmpty()) return ""

        // If already starts with country code and length > 10 (e.g. 919876543210)
        if (withoutTrunkZero.startsWith(ccDigits) && withoutTrunkZero.length >= ccDigits.length + 10) {
            return "+$withoutTrunkZero"
        }

        return "$normalizedCc$withoutTrunkZero"
    }

    fun isForeignNumber(normalizedE164: String, homeCountryCode: String = "+91"): Boolean {
        if (!normalizedE164.startsWith("+")) return false
        val ccDigits = "+" + homeCountryCode.filter { it.isDigit() }.ifEmpty { "91" }
        return !normalizedE164.startsWith(ccDigits)
    }

    fun nationalNumber(normalizedE164: String, homeCountryCode: String = "+91"): String {
        val ccDigits = "+" + homeCountryCode.filter { it.isDigit() }.ifEmpty { "91" }
        return if (normalizedE164.startsWith(ccDigits)) {
            normalizedE164.removePrefix(ccDigits)
        } else {
            normalizedE164.removePrefix("+")
        }
    }

    fun formatDisplay(normalizedE164: String): String {
        if (normalizedE164.isBlank()) return "Private / Hidden Number"
        if (normalizedE164.startsWith("+91") && normalizedE164.length == 13) {
            val local = normalizedE164.substring(3)
            return "+91 ${local.substring(0, 5)} ${local.substring(5)}"
        }
        return normalizedE164
    }

    fun isNeighborSpoof(incomingE164: String, ownNumberE164: String?, homeCountryCode: String = "+91"): Boolean {
        if (ownNumberE164.isNullOrBlank() || incomingE164.isBlank()) return false
        val inNat = nationalNumber(incomingE164, homeCountryCode)
        val ownNat = nationalNumber(ownNumberE164, homeCountryCode)
        if (inNat.length < 10 || ownNat.length < 10) return false
        return inNat != ownNat && inNat.take(6) == ownNat.take(6)
    }
}
