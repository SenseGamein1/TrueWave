package com.truewave.callerid.data.lookup

import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.CallerProfile

sealed class LookupResult {
    data class Found(val profile: CallerProfile) : LookupResult()
    data object NotFound : LookupResult()
    data object AuthExpired : LookupResult()
    data class RateLimited(val cooldownSeconds: Int = 60) : LookupResult()
    data class NetworkError(val message: String) : LookupResult()
}

interface LookupProvider {
    val providerName: String
    suspend fun lookup(normalizedNumber: String, settings: TrueWaveSettings): LookupResult
}

data class ScreeningDecision(
    val shouldReject: Boolean = false,
    val shouldSilence: Boolean = false,
    val reason: String = "",
    val profile: CallerProfile? = null
)
