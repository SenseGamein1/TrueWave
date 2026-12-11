package com.truewave.callerid.data.backup

import com.truewave.callerid.data.local.*
import com.truewave.callerid.data.settings.SettingsRepository
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.RuleAction
import com.truewave.callerid.domain.model.RuleMatchType
import com.truewave.callerid.util.PhoneNormalizer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class TrueWaveBackupPayload(
    val version: Int = 1,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val settings: TrueWaveSettings,
    val customTags: List<CustomTagEntity> = emptyList(),
    val blockRules: List<BlockRuleEntity> = emptyList(),
    val cachedCallers: List<CallerCacheEntity> = emptyList()
)

@Singleton
class BackupManager @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val customTagDao: CustomTagDao,
    private val blockRuleDao: BlockRuleDao,
    private val cacheDao: CallerCacheDao,
    private val json: Json
) {

    suspend fun exportFullJson(includeSecrets: Boolean = false): String {
        val currentSettings = settingsRepository.current()
        val safeSettings = if (includeSecrets) {
            currentSettings
        } else {
            currentSettings.copy(
                truecallerInstallationId = "",
                webhookCustomHeadersJson = ""
            )
        }
        val payload = TrueWaveBackupPayload(
            settings = safeSettings,
            customTags = customTagDao.getAll(),
            blockRules = blockRuleDao.getAll(),
            cachedCallers = cacheDao.getAll()
        )
        return json.encodeToString(payload)
    }

    suspend fun importFullJson(rawJson: String, preserveExistingTokens: Boolean = true): Result<Int> {
        return runCatching {
            val payload = json.decodeFromString<TrueWaveBackupPayload>(rawJson)
            val existing = settingsRepository.current()
            val mergedSettings = if (preserveExistingTokens) {
                payload.settings.copy(
                    truecallerInstallationId = payload.settings.truecallerInstallationId.ifBlank { existing.truecallerInstallationId },
                    webhookCustomHeadersJson = payload.settings.webhookCustomHeadersJson.ifBlank { existing.webhookCustomHeadersJson },
                    onboardingCompleted = true
                )
            } else {
                payload.settings.copy(onboardingCompleted = true)
            }
            settingsRepository.update { mergedSettings }
            if (payload.customTags.isNotEmpty()) customTagDao.upsertAll(payload.customTags)
            if (payload.blockRules.isNotEmpty()) {
                blockRuleDao.insertAll(payload.blockRules.map { it.copy(id = 0) })
            }
            if (payload.cachedCallers.isNotEmpty()) cacheDao.upsertAll(payload.cachedCallers)
            payload.customTags.size + payload.blockRules.size + payload.cachedCallers.size
        }
    }

    suspend fun exportCommunitySpamCsv(): String {
        val sb = StringBuilder("number,label,matchType,action\n")
        val blockedTags = customTagDao.getAll().filter { it.isBlocked }
        blockedTags.forEach { tag ->
            val label = tag.customNickname.ifBlank { tag.customNote.ifBlank { "Blocked Caller" } }
                .replace(",", " ")
            sb.append("${tag.normalizedNumber},$label,EXACT,BLOCK\n")
        }
        val rules = blockRuleDao.getAll()
        rules.forEach { rule ->
            val label = rule.label.replace(",", " ")
            sb.append("${rule.pattern},$label,${rule.matchType},${rule.action}\n")
        }
        return sb.toString()
    }

    suspend fun importCommunitySpam(rawText: String, defaultCountryCode: String = "+91"): Result<Int> {
        return runCatching {
            val trimmed = rawText.trim()
            if (trimmed.isEmpty()) return@runCatching 0
            if (trimmed.startsWith("{")) {
                val payload = json.decodeFromString<TrueWaveBackupPayload>(trimmed)
                if (payload.blockRules.isNotEmpty()) {
                    blockRuleDao.insertAll(payload.blockRules.map { it.copy(id = 0) })
                }
                if (payload.customTags.isNotEmpty()) {
                    customTagDao.upsertAll(payload.customTags)
                }
                return@runCatching payload.blockRules.size + payload.customTags.size
            }

            var imported = 0
            trimmed.lineSequence().forEach { line ->
                val cleanLine = line.trim()
                if (cleanLine.isEmpty() || cleanLine.startsWith("number", ignoreCase = true) || cleanLine.startsWith("#")) {
                    return@forEach
                }
                val cols = cleanLine.split(",").map { it.trim() }
                val pattern = cols.getOrNull(0).orEmpty()
                if (pattern.isEmpty()) return@forEach
                val label = cols.getOrNull(1).orEmpty().ifBlank { "Community Spam" }
                val matchType = cols.getOrNull(2)?.let {
                    runCatching { RuleMatchType.valueOf(it.uppercase()) }.getOrNull()
                } ?: RuleMatchType.EXACT
                val action = cols.getOrNull(3)?.let {
                    runCatching { RuleAction.valueOf(it.uppercase()) }.getOrNull()
                } ?: RuleAction.BLOCK

                if (matchType == RuleMatchType.EXACT && !pattern.contains("*")) {
                    val norm = PhoneNormalizer.normalize(pattern, defaultCountryCode)
                    if (norm.isNotEmpty()) {
                        customTagDao.upsert(
                            CustomTagEntity(
                                normalizedNumber = norm,
                                customNickname = label,
                                isBlocked = action == RuleAction.BLOCK,
                                isVip = action == RuleAction.ALLOW_VIP,
                                markedSpamOverride = if (action == RuleAction.BLOCK) true else null
                            )
                        )
                        imported++
                    }
                } else {
                    blockRuleDao.insert(
                        BlockRuleEntity(
                            pattern = pattern,
                            matchType = matchType.name,
                            action = action.name,
                            label = label,
                            enabled = true
                        )
                    )
                    imported++
                }
            }
            imported
        }
    }
}
