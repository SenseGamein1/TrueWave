package com.truewave.callerid.data.lookup

import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.util.PhoneNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class TruecallerSearchResponse(
    val data: List<TruecallerContactDto> = emptyList()
)

@Serializable
data class TruecallerContactDto(
    val id: String = "",
    val name: String = "",
    val altName: String = "",
    val score: Double = 0.0,
    val image: String = "",
    val badges: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val spamInfo: TruecallerSpamInfoDto? = null,
    val phones: List<TruecallerPhoneDto> = emptyList(),
    val addresses: List<TruecallerAddressDto> = emptyList(),
    val internetAddresses: List<TruecallerInternetAddressDto> = emptyList()
)

@Serializable
data class TruecallerSpamInfoDto(
    val spamType: String = "",
    val spamScore: Int = 0,
    val spamStats: TruecallerSpamStatsDto? = null
)

@Serializable
data class TruecallerSpamStatsDto(
    val numReports: Int = 0,
    val numReports60days: Int = 0
)

@Serializable
data class TruecallerPhoneDto(
    val e164Format: String = "",
    val nationalFormat: String = "",
    val carrier: String = "",
    val type: String = ""
)

@Serializable
data class TruecallerAddressDto(
    val city: String = "",
    val countryCode: String = ""
)

@Serializable
data class TruecallerInternetAddressDto(
    val id: String = "",
    val service: String = ""
)

@Singleton
class TruecallerProvider @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) : LookupProvider {

    override val providerName: String = "Truecaller"

    @Volatile
    var cooldownUntilEpochMs: Long = 0L
        private set

    @Volatile
    var lastStatusMessage: String = "Ready"
        private set

    internal var testUrlBuilder: ((host: String, queryDigits: String, countryIso: String) -> String)? = null

    internal fun sanitizeToken(raw: String): String {
        var t = raw.trim().removeSurrounding("\"").removeSurrounding("'")
        if (t.startsWith("authorization:", ignoreCase = true)) {
            t = t.substringAfter(':').trim()
        }
        if (t.startsWith("Bearer ", ignoreCase = true)) {
            t = t.substring(7).trim()
        }
        return t
    }

    override suspend fun lookup(normalizedNumber: String, settings: TrueWaveSettings): LookupResult {
        val token = sanitizeToken(settings.truecallerInstallationId)
        if (token.isEmpty()) return LookupResult.NotFound
        if (normalizedNumber.isBlank()) return LookupResult.NotFound

        val now = System.currentTimeMillis()
        if (now < cooldownUntilEpochMs) {
            val remaining = ((cooldownUntilEpochMs - now) / 1000L).toInt().coerceAtLeast(1)
            return LookupResult.RateLimited(remaining)
        }

        val hosts = when (settings.truecallerRegion) {
            TruecallerRegion.AUTO -> listOf("search5-noneu.truecaller.com", "search5.truecaller.com")
            TruecallerRegion.NON_EU -> listOf("search5-noneu.truecaller.com")
            TruecallerRegion.EU -> listOf("search5.truecaller.com")
        }

        val cc = countryIsoFromDialCode(settings.defaultCountryCode)
        val queryDigits = normalizedNumber.removePrefix("+")

        var lastResult: LookupResult = LookupResult.NotFound
        for (host in hosts) {
            val res = executeSearch(
                host = host,
                queryDigits = queryDigits,
                normalizedNumber = normalizedNumber,
                countryIso = cc,
                token = token,
                timeoutMs = settings.networkTimeoutMs,
                includeAvatar = settings.overlayShowAvatar
            )
            when (res) {
                is LookupResult.Found -> {
                    lastStatusMessage = "Connected ($host)"
                    return res
                }
                is LookupResult.AuthExpired -> {
                    lastStatusMessage = "Token expired (HTTP 401)"
                    return res
                }
                is LookupResult.RateLimited -> {
                    cooldownUntilEpochMs = System.currentTimeMillis() + res.cooldownSeconds * 1000L
                    lastStatusMessage = "Rate limited (HTTP 429)"
                    return res
                }
                else -> lastResult = res
            }
        }
        return lastResult
    }

    suspend fun testConnection(settings: TrueWaveSettings): Pair<Boolean, String> {
        val token = sanitizeToken(settings.truecallerInstallationId)
        if (token.isEmpty()) return false to "Please enter an installationId token first."
        return when (val result = lookup("+9118001031906", settings)) {
            is LookupResult.Found -> true to "Success! Resolved: ${result.profile.displayName} via ${result.profile.source.label}"
            is LookupResult.NotFound -> true to "Connected cleanly (token valid, no entry for test number)."
            is LookupResult.AuthExpired -> false to "HTTP 401: installationId expired or invalid. Generate a fresh token."
            is LookupResult.RateLimited -> false to "HTTP 429: Rate limited. Wait ${result.cooldownSeconds}s."
            is LookupResult.NetworkError -> false to "Network error: ${result.message}"
        }
    }

    private suspend fun executeSearch(
        host: String,
        queryDigits: String,
        normalizedNumber: String,
        countryIso: String,
        token: String,
        timeoutMs: Int,
        includeAvatar: Boolean
    ): LookupResult = withContext(Dispatchers.IO) {
        val url = testUrlBuilder?.invoke(host, queryDigits, countryIso)
            ?: "https://$host/v2/search?q=$queryDigits&countryCode=$countryIso&type=4&encoding=json"
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .header("User-Agent", "Truecaller/14.12.7 (Android;14)")
            .build()

        val client = okHttpClient.newBuilder()
            .callTimeout(timeoutMs.toLong().coerceIn(500L, 6000L), TimeUnit.MILLISECONDS)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    401, 403 -> return@withContext LookupResult.AuthExpired
                    429 -> {
                        val retryAfter = response.header("Retry-After")?.toIntOrNull() ?: 60
                        return@withContext LookupResult.RateLimited(retryAfter.coerceIn(10, 600))
                    }
                    in 200..299 -> {
                        val body = response.body?.string().orEmpty()
                        if (body.isBlank()) return@withContext LookupResult.NotFound
                        val profile = parseResponseJson(body, normalizedNumber, includeAvatar)
                            ?: return@withContext LookupResult.NotFound
                        return@withContext LookupResult.Found(profile)
                    }
                    else -> return@withContext LookupResult.NetworkError("HTTP ${response.code}")
                }
            }
        } catch (e: IOException) {
            LookupResult.NetworkError(e.message ?: "Timeout / I/O error")
        } catch (e: Exception) {
            LookupResult.NetworkError(e.message ?: "Unexpected parse error")
        }
    }

    internal fun parseResponseJson(
        rawJson: String,
        fallbackNormalizedNumber: String,
        includeAvatar: Boolean = false
    ): CallerProfile? {
        val parsed = runCatching { json.decodeFromString<TruecallerSearchResponse>(rawJson) }
            .getOrNull() ?: return null
        val dto = parsed.data.firstOrNull() ?: return null
        if (dto.name.isBlank() && dto.altName.isBlank()) return null

        val normalized = dto.phones.firstOrNull()?.e164Format?.takeIf { it.isNotBlank() }
            ?: fallbackNormalizedNumber
        val rawSpamScore = dto.spamInfo?.spamScore ?: (dto.score * 10.0).toInt()
        val spamScore = rawSpamScore.coerceIn(0, 10)
        val reports = dto.spamInfo?.spamStats?.numReports ?: 0
        val carrier = dto.phones.firstOrNull()?.carrier.orEmpty()
        val address = dto.addresses.firstOrNull()
        val region = listOfNotNull(
            address?.city?.takeIf { it.isNotBlank() },
            address?.countryCode?.takeIf { it.isNotBlank() }
        ).joinToString(", ")

        val badgesLower = dto.badges.map { it.lowercase() }
        val isVerified = badgesLower.any { it.contains("verified") }
        val isBusiness = badgesLower.any { it.contains("business") || it.contains("gold") }

        val typeStr = dto.phones.firstOrNull()?.type.orEmpty().lowercase()
        val numberType = when {
            typeStr.contains("mobile") -> NumberType.MOBILE
            typeStr.contains("land") || typeStr.contains("fixed") -> NumberType.LANDLINE
            typeStr.contains("voip") -> NumberType.VOIP
            typeStr.contains("toll") -> NumberType.TOLL_FREE
            else -> NumberType.UNKNOWN
        }

        val verdict = when {
            spamScore >= 7 -> SpamVerdict.HIGH_RISK_SPAM
            spamScore >= 4 -> SpamVerdict.SUSPECTED_SPAM
            isVerified || isBusiness -> SpamVerdict.BUSINESS
            else -> SpamVerdict.SAFE
        }

        return CallerProfile(
            normalizedNumber = normalized,
            displayName = dto.name.ifBlank { dto.altName },
            altName = if (dto.altName != dto.name) dto.altName else "",
            spamScore = spamScore,
            spamReportsCount = reports,
            spamType = dto.spamInfo?.spamType.orEmpty(),
            carrier = carrier,
            region = region,
            numberType = numberType,
            tags = dto.tags.distinct().take(4),
            isVerified = isVerified,
            isBusiness = isBusiness,
            email = dto.internetAddresses.firstOrNull { it.service.equals("email", true) || it.id.contains("@") }?.id.orEmpty(),
            avatarUrl = if (includeAvatar) dto.image else "",
            source = LookupSource.TRUECALLER,
            verdict = verdict
        )
    }

    private fun countryIsoFromDialCode(dialCode: String): String = when (dialCode.trim()) {
        "+91", "91" -> "IN"
        "+1", "1" -> "US"
        "+44", "44" -> "GB"
        "+971", "971" -> "AE"
        "+65", "65" -> "SG"
        "+61", "61" -> "AU"
        "+49", "49" -> "DE"
        else -> "IN"
    }
}
