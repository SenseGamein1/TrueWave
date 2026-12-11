package com.truewave.callerid.data.lookup

import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.CallerProfile
import com.truewave.callerid.domain.model.LookupSource
import com.truewave.callerid.domain.model.SpamVerdict
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WebhookProvider @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) : LookupProvider {

    override val providerName: String = "Custom Webhook"

    override suspend fun lookup(normalizedNumber: String, settings: TrueWaveSettings): LookupResult {
        if (!settings.webhookEnabled || settings.webhookUrlTemplate.isBlank() || normalizedNumber.isBlank()) {
            return LookupResult.NotFound
        }

        return withContext(Dispatchers.IO) {
            val encodedNum = URLEncoder.encode(normalizedNumber, "UTF-8")
            val cc = settings.defaultCountryCode.removePrefix("+")
            val url = settings.webhookUrlTemplate
                .replace("{number}", encodedNum)
                .replace("{country}", cc)

            val builder = Request.Builder().url(url)
            if (settings.webhookCustomHeadersJson.isNotBlank()) {
                runCatching {
                    val obj = json.parseToJsonElement(settings.webhookCustomHeadersJson).jsonObject
                    obj.forEach { (k, v) ->
                        val strVal = v.jsonPrimitive.contentOrNull
                        if (!strVal.isNullOrBlank()) builder.header(k, strVal)
                    }
                }
            }

            if (settings.webhookMethod.equals("POST", ignoreCase = true)) {
                val payload = buildJsonObject {
                    put("number", normalizedNumber)
                    put("country", cc)
                }.toString().toRequestBody("application/json".toMediaType())
                builder.post(payload)
            } else {
                builder.get()
            }

            val client = okHttpClient.newBuilder()
                .callTimeout(settings.networkTimeoutMs.toLong().coerceIn(500L, 6000L), TimeUnit.MILLISECONDS)
                .build()

            try {
                client.newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext LookupResult.NetworkError("Webhook HTTP ${resp.code}")
                    }
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@withContext LookupResult.NotFound
                    val root = json.parseToJsonElement(body).jsonObject
                    val name = extractString(root, settings.webhookNameField)
                    if (name.isBlank()) return@withContext LookupResult.NotFound
                    val spam = extractString(root, settings.webhookSpamField).toIntOrNull()?.coerceIn(0, 10) ?: 0
                    val carrier = extractString(root, settings.webhookCarrierField)

                    LookupResult.Found(
                        CallerProfile(
                            normalizedNumber = normalizedNumber,
                            displayName = name,
                            spamScore = spam,
                            carrier = carrier,
                            source = LookupSource.WEBHOOK,
                            verdict = when {
                                spam >= 7 -> SpamVerdict.HIGH_RISK_SPAM
                                spam >= 4 -> SpamVerdict.SUSPECTED_SPAM
                                else -> SpamVerdict.SAFE
                            }
                        )
                    )
                }
            } catch (e: Exception) {
                LookupResult.NetworkError(e.message ?: "Webhook failure")
            }
        }
    }

    private fun extractString(obj: JsonObject, path: String): String {
        if (path.isBlank()) return ""
        var current: JsonElement? = obj
        for (segment in path.split(".")) {
            current = (current as? JsonObject)?.get(segment) ?: return ""
        }
        return (current as? JsonPrimitive)?.contentOrNull.orEmpty()
    }
}
