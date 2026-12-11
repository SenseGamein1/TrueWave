package com.truewave.callerid.data.lookup

import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deterministic, ad-free Demo / Mock Lookup Provider so first-time users and ADB tests
 * can experience Verified Business, High-Risk Telemarketer, Suspected Spam, and Normal Caller cards immediately.
 */
@Singleton
class MockLookupProvider @Inject constructor() : LookupProvider {

    override val providerName: String = "Demo Mode"

    private val demoDirectory = mapOf(
        "+918045678900" to CallerProfile(
            normalizedNumber = "+918045678900",
            displayName = "Zomato Order Delivery",
            altName = "Zomato Partner Dispatch",
            spamScore = 0,
            spamReportsCount = 2,
            carrier = "Airtel Business",
            region = "Bengaluru, KA",
            numberType = NumberType.MOBILE,
            tags = listOf("Food Delivery", "Verified Partner"),
            isVerified = true,
            isBusiness = true,
            source = LookupSource.DEMO,
            verdict = SpamVerdict.BUSINESS
        ),
        "+911409876543" to CallerProfile(
            normalizedNumber = "+911409876543",
            displayName = "Instant Loan & Credit Offer",
            altName = "Promotional Telemarketer",
            spamScore = 9,
            spamReportsCount = 1482,
            spamType = "Loan / Insurance Telemarketer",
            carrier = "TRAI 140 DLT",
            region = "Mumbai, MH",
            numberType = NumberType.TELEMARKETER,
            tags = listOf("Telemarketer", "Loan Spam"),
            source = LookupSource.DEMO,
            verdict = SpamVerdict.HIGH_RISK_SPAM
        ),
        "+919811223344" to CallerProfile(
            normalizedNumber = "+919811223344",
            displayName = "Aarav Sharma",
            altName = "Courier Pickup Coordinator",
            spamScore = 1,
            spamReportsCount = 0,
            carrier = "Jio 5G",
            region = "New Delhi, DL",
            numberType = NumberType.MOBILE,
            tags = listOf("Delivery"),
            source = LookupSource.DEMO,
            verdict = SpamVerdict.SAFE
        ),
        "+917940012345" to CallerProfile(
            normalizedNumber = "+917940012345",
            displayName = "Credit Card Rewards Desk",
            altName = "Cold Call Sales",
            spamScore = 7,
            spamReportsCount = 319,
            spamType = "Financial Cold Call",
            carrier = "Vi Business",
            region = "Ahmedabad, GJ",
            numberType = NumberType.LANDLINE,
            tags = listOf("Sales", "Suspected Spam"),
            source = LookupSource.DEMO,
            verdict = SpamVerdict.SUSPECTED_SPAM
        )
    )

    fun sampleProfiles(): List<CallerProfile> = demoDirectory.values.toList()

    override suspend fun lookup(normalizedNumber: String, settings: TrueWaveSettings): LookupResult {
        if (!settings.demoModeEnabled || normalizedNumber.isBlank()) return LookupResult.NotFound
        demoDirectory[normalizedNumber]?.let { return LookupResult.Found(it) }

        val lastDigit = normalizedNumber.lastOrNull()?.digitToIntOrNull() ?: 0
        val profile = when {
            normalizedNumber.startsWith("+91140") -> CallerProfile(
                normalizedNumber = normalizedNumber,
                displayName = "Promotional Telemarketer",
                spamScore = 9,
                spamReportsCount = 840,
                spamType = "TRAI 140 Spam",
                carrier = "TRAI DLT",
                region = "India",
                numberType = NumberType.TELEMARKETER,
                tags = listOf("Telemarketer"),
                source = LookupSource.DEMO,
                verdict = SpamVerdict.HIGH_RISK_SPAM
            )
            lastDigit in listOf(0, 5) -> CallerProfile(
                normalizedNumber = normalizedNumber,
                displayName = "HDFC Bank Concierge",
                altName = "Verified Financial Support",
                spamScore = 0,
                carrier = "Airtel Enterprise",
                region = "Mumbai, India",
                numberType = NumberType.SERVICE,
                tags = listOf("Banking", "Verified"),
                isVerified = true,
                isBusiness = true,
                source = LookupSource.DEMO,
                verdict = SpamVerdict.BUSINESS
            )
            lastDigit in listOf(3, 8) -> CallerProfile(
                normalizedNumber = normalizedNumber,
                displayName = "Aggressive Telemarketing Center",
                spamScore = 8,
                spamReportsCount = 412,
                spamType = "Telemarketer",
                carrier = "Vi India",
                region = "Noida, UP",
                numberType = NumberType.VOIP,
                tags = listOf("Spam", "Cold Call"),
                source = LookupSource.DEMO,
                verdict = SpamVerdict.HIGH_RISK_SPAM
            )
            else -> CallerProfile(
                normalizedNumber = normalizedNumber,
                displayName = "Rohan Verma",
                spamScore = 1,
                carrier = "Jio India",
                region = "Pune, MH",
                numberType = NumberType.MOBILE,
                tags = listOf("Personal"),
                source = LookupSource.DEMO,
                verdict = SpamVerdict.SAFE
            )
        }
        return LookupResult.Found(profile)
    }
}
