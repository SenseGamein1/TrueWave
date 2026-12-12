package com.truewave.callerid

import com.truewave.callerid.data.lookup.LookupResult
import com.truewave.callerid.data.lookup.TruecallerProvider
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.LookupSource
import com.truewave.callerid.domain.model.NumberType
import com.truewave.callerid.domain.model.SpamVerdict
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class TruecallerProviderTest {

    private lateinit var server: MockWebServer
    private lateinit var provider: TruecallerProvider
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        provider = TruecallerProvider(OkHttpClient(), json).apply {
            testUrlBuilder = { _, _, _ -> server.url("/v2/search").toString() }
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `parses full truecaller json response with spam info and badges`() {
        val sampleJson = """
            {
              "data": [
                {
                  "id": "tc-1",
                  "name": "Instant Loan Scam Desk",
                  "altName": "Promo Dialer",
                  "badges": ["verified"],
                  "tags": ["Finance", "Telemarketer"],
                  "spamInfo": {
                    "spamType": "TOP_SPAMMER",
                    "spamScore": 9,
                    "spamStats": { "numReports": 521, "numReports60days": 110 }
                  },
                  "phones": [
                    { "e164Format": "+911409998877", "carrier": "Airtel", "type": "mobile" }
                  ],
                  "addresses": [
                    { "city": "Bengaluru", "countryCode": "IN" }
                  ],
                  "internetAddresses": [
                    { "id": "desk@example.com", "service": "email" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val profile = provider.parseResponseJson(sampleJson, "+911409998877")
        assertNotNull(profile)
        assertEquals("Instant Loan Scam Desk", profile!!.displayName)
        assertEquals("Promo Dialer", profile.altName)
        assertEquals(9, profile.spamScore)
        assertEquals(521, profile.spamReportsCount)
        assertEquals("Airtel", profile.carrier)
        assertEquals("Bengaluru, IN", profile.region)
        assertEquals(NumberType.MOBILE, profile.numberType)
        assertEquals(LookupSource.TRUECALLER, profile.source)
        assertEquals(SpamVerdict.HIGH_RISK_SPAM, profile.verdict)
        assertTrue(profile.isVerified)
        assertEquals("desk@example.com", profile.email)
    }

    @Test
    fun `handles HTTP 401 as AuthExpired`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        val settings = TrueWaveSettings(truecallerInstallationId = "expired-token")
        val result = provider.lookup("+919876543210", settings)
        assertTrue(result is LookupResult.AuthExpired)
    }

    @Test
    fun `handles HTTP 429 as RateLimited with cooldown`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).addHeader("Retry-After", "45"))
        val settings = TrueWaveSettings(truecallerInstallationId = "valid-token")
        val result = provider.lookup("+919876543210", settings)
        assertTrue(result is LookupResult.RateLimited)
        assertEquals(45, (result as LookupResult.RateLimited).cooldownSeconds)
        assertTrue(provider.cooldownUntilEpochMs > System.currentTimeMillis())
    }

    @Test
    fun `handles network timeout gracefully as NetworkError`() = runTest {
        server.enqueue(MockResponse().setBodyDelay(2500, TimeUnit.MILLISECONDS).setBody("{}"))
        val settings = TrueWaveSettings(
            truecallerInstallationId = "valid-token",
            networkTimeoutMs = 500
        )
        val result = provider.lookup("+919876543210", settings)
        assertTrue(result is LookupResult.NetworkError)
    }

    @Test
    fun `sanitizeToken strips Bearer and authorization prefixes cleanly`() {
        assertEquals("a1i0xyz123", provider.sanitizeToken("  Bearer a1i0xyz123  "))
        assertEquals("a1i0xyz123", provider.sanitizeToken("authorization: Bearer a1i0xyz123"))
        assertEquals("a1i0xyz123", provider.sanitizeToken("\"a1i0xyz123\""))
    }
}
