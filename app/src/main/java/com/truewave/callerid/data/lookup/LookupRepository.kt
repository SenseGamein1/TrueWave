package com.truewave.callerid.data.lookup

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.truewave.callerid.data.local.*
import com.truewave.callerid.data.settings.SettingsRepository
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.util.PhoneNormalizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LookupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cacheDao: CallerCacheDao,
    private val customTagDao: CustomTagDao,
    private val blockRuleDao: BlockRuleDao,
    private val callInsightDao: CallInsightDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val settingsRepository: SettingsRepository,
    private val localRuleProvider: LocalRuleProvider,
    private val truecallerProvider: TruecallerProvider,
    private val webhookProvider: WebhookProvider,
    private val mockLookupProvider: MockLookupProvider
) {

    fun observeCacheCount(): Flow<Int> = cacheDao.observeCount()
    fun observeAllCache(): Flow<List<CallerCacheEntity>> = cacheDao.observeAll()
    fun observeAllCustomTags(): Flow<List<CustomTagEntity>> = customTagDao.observeAll()
    fun observeBlockedTags(): Flow<List<CustomTagEntity>> = customTagDao.observeBlocked()
    fun observeVipTags(): Flow<List<CustomTagEntity>> = customTagDao.observeVip()
    fun observeRules(): Flow<List<BlockRuleEntity>> = blockRuleDao.observeAll()
    fun observeInsights(): Flow<List<CallInsightEntity>> = callInsightDao.observeRecent()
    fun observeBlockedLog(): Flow<List<CallInsightEntity>> = callInsightDao.observeBlockedLog()
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>> = searchHistoryDao.observeRecent()

    /**
     * Synchronous-fast (<50ms) local evaluation used by CallScreeningService before calling respondToCall().
     */
    suspend fun evaluateLocalScreening(
        rawNumber: String?,
        contactName: String?,
        simSlot: Int = 0
    ): ScreeningDecision {
        val settings = settingsRepository.current()
        if (!settings.masterSpamShieldEnabled) {
            return ScreeningDecision(shouldReject = false, shouldSilence = false)
        }

        // Check Dual-SIM scope
        val scopeMatches = when (settings.simProtectionScope) {
            SimProtectionScope.BOTH -> true
            SimProtectionScope.SIM_1 -> simSlot == 0 || simSlot == 1
            SimProtectionScope.SIM_2 -> simSlot == 0 || simSlot == 2
        }
        if (!scopeMatches) return ScreeningDecision()

        val normalized = PhoneNormalizer.normalize(rawNumber, settings.defaultCountryCode)
        val tag = if (normalized.isNotEmpty()) customTagDao.get(normalized) else null

        // VIP Allowlist always wins
        if (tag?.isVip == true) {
            val profile = buildProfileFromTag(normalized, tag, contactName)
            return ScreeningDecision(shouldReject = false, shouldSilence = false, reason = "VIP Allowlist", profile = profile)
        }

        // Check custom VIP rules
        val rules = blockRuleDao.getEnabled()
        val matchedRule = rules.firstOrNull { localRuleProvider.matchesRule(normalized, it, settings.defaultCountryCode) }
        if (matchedRule?.action == RuleAction.ALLOW_VIP.name) {
            return ScreeningDecision(shouldReject = false, reason = "VIP Rule: ${matchedRule.label.ifBlank { matchedRule.pattern }}")
        }

        // Hidden / Private number check
        if (normalized.isEmpty()) {
            val hint = localRuleProvider.evaluateBuiltInHints("", settings)
            return if (settings.blockPrivateHiddenNumbers) {
                ScreeningDecision(shouldReject = true, reason = "Private / Hidden Number Blocked", profile = hint)
            } else {
                ScreeningDecision(profile = hint)
            }
        }

        // Explicit local block or forced spam override
        if (tag?.isBlocked == true) {
            return ScreeningDecision(
                shouldReject = true,
                shouldSilence = settings.rejectMethod == RejectMethod.SILENCE_RINGER,
                reason = "Blocked List",
                profile = buildProfileFromTag(normalized, tag, contactName)?.copy(isBlocked = true, verdict = SpamVerdict.BLOCKED)
            )
        }

        // User Block Rules (Exact/Prefix/Contains/Wildcard/Regex)
        if (matchedRule != null) {
            val label = matchedRule.label.ifBlank { matchedRule.pattern }
            if (matchedRule.action == RuleAction.BLOCK.name) {
                return ScreeningDecision(
                    shouldReject = true,
                    shouldSilence = settings.rejectMethod == RejectMethod.SILENCE_RINGER,
                    reason = "Rule: $label"
                )
            }
        }

        // Quiet Hours non-VIP blocker
        if (settings.quietHoursEnabled && settings.quietHoursBlockAllNonVip) {
            val cal = Calendar.getInstance()
            val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            if (localRuleProvider.isWithinQuietHours(minute, settings.quietHoursStartMinute, settings.quietHoursEndMinute)) {
                return ScreeningDecision(
                    shouldReject = settings.rejectMethod == RejectMethod.HANG_UP,
                    shouldSilence = settings.rejectMethod == RejectMethod.SILENCE_RINGER,
                    reason = "Quiet Hours Active"
                )
            }
        }

        // Strict Focus Mode (block all non-contacts)
        if (settings.strictFocusMode && contactName.isNullOrBlank()) {
            return ScreeningDecision(
                shouldReject = settings.rejectMethod == RejectMethod.HANG_UP,
                shouldSilence = settings.rejectMethod == RejectMethod.SILENCE_RINGER,
                reason = "Strict Focus Mode"
            )
        }

        // Foreign / International blocker
        if (settings.blockForeignNumbers && PhoneNormalizer.isForeignNumber(normalized, settings.defaultCountryCode)) {
            return ScreeningDecision(
                shouldReject = settings.rejectMethod == RejectMethod.HANG_UP,
                shouldSilence = settings.rejectMethod == RejectMethod.SILENCE_RINGER,
                reason = "International Number Blocked"
            )
        }

        // Indian +91140* Telemarketer Shield
        if (settings.indianTelemarketer140Shield && normalized.startsWith("+91140")) {
            val hint = localRuleProvider.evaluateBuiltInHints(normalized, settings)
            return ScreeningDecision(
                shouldReject = settings.rejectMethod == RejectMethod.HANG_UP,
                shouldSilence = settings.rejectMethod == RejectMethod.SILENCE_RINGER,
                reason = "TRAI 140 Telemarketer Shield",
                profile = hint
            )
        }

        // Cached Spam check
        val cached = getValidCachedProfile(normalized, settings.cacheTtl)
        if (cached != null && settings.autoRejectTopSpammers && cached.spamScore >= settings.spamScoreThreshold) {
            return ScreeningDecision(
                shouldReject = settings.rejectMethod == RejectMethod.HANG_UP,
                shouldSilence = settings.rejectMethod == RejectMethod.SILENCE_RINGER,
                reason = "Spam Score ${cached.spamScore}/10",
                profile = applyLocalOverrides(cached, tag, contactName)
            )
        }

        return ScreeningDecision(profile = cached?.let { applyLocalOverrides(it, tag, contactName) })
    }

    suspend fun buildLocalLookupSnapshot(settings: TrueWaveSettings): LocalLookupSnapshot {
        val now = System.currentTimeMillis()
        val ttlMillis = if (settings.cacheTtl == CacheTtlOption.FOREVER) Long.MAX_VALUE else settings.cacheTtl.millis
        val cacheMap = cacheDao.getAll().associateBy { it.normalizedNumber }
        val tagMap = customTagDao.getAll().associateBy { it.normalizedNumber }
        return LocalLookupSnapshot(
            settings = settings,
            cacheByNumber = cacheMap,
            tagsByNumber = tagMap,
            nowMs = now,
            ttlMillis = ttlMillis
        )
    }

    inner class LocalLookupSnapshot(
        private val settings: TrueWaveSettings,
        private val cacheByNumber: Map<String, CallerCacheEntity>,
        private val tagsByNumber: Map<String, CustomTagEntity>,
        private val nowMs: Long,
        private val ttlMillis: Long
    ) {
        fun resolveCached(normalized: String, contactName: String? = null): CallerProfile? {
            if (normalized.isEmpty()) return localRuleProvider.evaluateBuiltInHints("", settings)
            val tag = tagsByNumber[normalized]
            val entity = cacheByNumber[normalized]
            val validCached = if (entity != null && (ttlMillis == Long.MAX_VALUE || (nowMs - entity.fetchedAtEpochMs) <= ttlMillis)) {
                entity.toDomain()
            } else {
                null
            }
            if (validCached != null) return applyLocalOverrides(validCached, tag, contactName)
            if (tag != null) return buildProfileFromTag(normalized, tag, contactName)
            return null
        }
    }

    suspend fun lookupCachedOnly(rawNumber: String, contactName: String? = null): CallerProfile? {
        val settings = settingsRepository.current()
        val normalized = PhoneNormalizer.normalize(rawNumber, settings.defaultCountryCode)
        if (normalized.isEmpty()) return localRuleProvider.evaluateBuiltInHints("", settings)
        val tag = customTagDao.get(normalized)
        val cached = getValidCachedProfile(normalized, settings.cacheTtl)
        if (cached != null) return applyLocalOverrides(cached, tag, contactName)
        if (tag != null) return buildProfileFromTag(normalized, tag, contactName)
        return null
    }

    suspend fun lookupFull(
        rawNumber: String,
        contactName: String? = null,
        forceRefresh: Boolean = false,
        recordSearchHistory: Boolean = false
    ): CallerProfile {
        val settings = settingsRepository.current()
        val normalized = PhoneNormalizer.normalize(rawNumber, settings.defaultCountryCode)
        if (normalized.isEmpty()) {
            return localRuleProvider.evaluateBuiltInHints("", settings)
                ?: localRuleProvider.inferFallbackProfile("")
        }

        val tag = customTagDao.get(normalized)

        // 1. Saved contact bypass if not forcing refresh
        if (!forceRefresh && !contactName.isNullOrBlank()) {
            val contactProfile = CallerProfile(
                normalizedNumber = normalized,
                displayName = contactName,
                carrier = localRuleProvider.countryHint(normalized),
                numberType = NumberType.MOBILE,
                source = LookupSource.CONTACTS,
                verdict = SpamVerdict.SAFE
            )
            return applyLocalOverrides(contactProfile, tag, contactName)
        }

        // 2. Room cache (<5ms)
        if (!forceRefresh) {
            val cached = getValidCachedProfile(normalized, settings.cacheTtl)
            if (cached != null) {
                val merged = applyLocalOverrides(cached, tag, contactName)
                if (recordSearchHistory) saveSearchHistory(merged)
                return merged
            }
        }

        // 3. Offline Rule Engine (+91140 / +91160 / Toll-free / Neighbor spoof)
        val builtIn = localRuleProvider.evaluateBuiltInHints(normalized, settings)
        if (builtIn != null && (normalized.startsWith("+91140") || normalized.startsWith("+91160"))) {
            saveToCache(builtIn)
            val merged = applyLocalOverrides(builtIn, tag, contactName)
            if (recordSearchHistory) saveSearchHistory(merged)
            return merged
        }

        // 4. Network lookup (respecting Wi-Fi Only toggle)
        var networkProfile: CallerProfile? = null
        val canUseNetwork = !settings.wifiOnlyLookup || isOnWifi()
        if (canUseNetwork) {
            if (settings.truecallerInstallationId.isNotBlank()) {
                when (val tc = truecallerProvider.lookup(normalized, settings)) {
                    is LookupResult.Found -> networkProfile = tc.profile
                    else -> Unit
                }
            }
            if (networkProfile == null && settings.webhookEnabled) {
                when (val wh = webhookProvider.lookup(normalized, settings)) {
                    is LookupResult.Found -> networkProfile = wh.profile
                    else -> Unit
                }
            }
        }

        // 5. Demo Mode fallback if enabled & no live result
        if (networkProfile == null && settings.demoModeEnabled) {
            when (val demo = mockLookupProvider.lookup(normalized, settings)) {
                is LookupResult.Found -> networkProfile = demo.profile
                else -> Unit
            }
        }

        val finalBase = networkProfile ?: builtIn ?: localRuleProvider.inferFallbackProfile(normalized)
        if (networkProfile != null || builtIn != null) {
            saveToCache(finalBase)
        }
        val merged = applyLocalOverrides(finalBase, tag, contactName)
        if (recordSearchHistory) saveSearchHistory(merged)
        return merged
    }

    suspend fun getValidCachedProfile(normalizedNumber: String, ttl: CacheTtlOption): CallerProfile? {
        val entity = cacheDao.get(normalizedNumber) ?: return null
        if (ttl != CacheTtlOption.FOREVER) {
            val age = System.currentTimeMillis() - entity.fetchedAtEpochMs
            if (age > ttl.millis) return null
        }
        return entity.toDomain()
    }

    private suspend fun saveToCache(profile: CallerProfile) {
        if (profile.normalizedNumber.isBlank()) return
        cacheDao.upsert(profile.toEntity())
    }

    private suspend fun saveSearchHistory(profile: CallerProfile) {
        if (profile.normalizedNumber.isBlank()) return
        searchHistoryDao.upsert(
            SearchHistoryEntity(
                normalizedNumber = profile.normalizedNumber,
                displayName = profile.displayName,
                searchedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun setCustomTag(
        rawNumber: String,
        nickname: String? = null,
        note: String? = null,
        isBlocked: Boolean? = null,
        isVip: Boolean? = null,
        markedSpamOverride: Boolean? = null,
        clearSpamOverride: Boolean = false
    ) {
        val settings = settingsRepository.current()
        val normalized = PhoneNormalizer.normalize(rawNumber, settings.defaultCountryCode)
        if (normalized.isEmpty()) return
        val existing = customTagDao.get(normalized) ?: CustomTagEntity(normalizedNumber = normalized)
        customTagDao.upsert(
            existing.copy(
                customNickname = nickname ?: existing.customNickname,
                customNote = note ?: existing.customNote,
                isBlocked = isBlocked ?: existing.isBlocked,
                isVip = isVip ?: existing.isVip,
                markedSpamOverride = if (clearSpamOverride) null else (markedSpamOverride ?: existing.markedSpamOverride),
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun addBlockRule(
        pattern: String,
        matchType: RuleMatchType,
        action: RuleAction,
        label: String
    ): Result<Unit> {
        val clean = pattern.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Pattern cannot be empty"))
        if (matchType == RuleMatchType.REGEX && !localRuleProvider.validateRegex(clean)) {
            return Result.failure(IllegalArgumentException("Invalid regular expression syntax"))
        }
        blockRuleDao.insert(
            BlockRuleEntity(
                pattern = clean,
                matchType = matchType.name,
                action = action.name,
                label = label.trim(),
                enabled = true
            )
        )
        return Result.success(Unit)
    }

    suspend fun toggleRule(id: Long, enabled: Boolean) = blockRuleDao.setEnabled(id, enabled)
    suspend fun deleteRule(id: Long) = blockRuleDao.delete(id)
    suspend fun clearCache() = cacheDao.clearAll()
    suspend fun clearSearchHistory() = searchHistoryDao.clearAll()

    suspend fun recordInsight(
        normalizedNumber: String,
        displayLabel: String,
        wasBlocked: Boolean,
        wasSpam: Boolean,
        wasCacheHit: Boolean,
        simSlot: Int = 0,
        reason: String = ""
    ) {
        callInsightDao.insert(
            CallInsightEntity(
                normalizedNumber = normalizedNumber,
                displayLabel = displayLabel,
                timestampMs = System.currentTimeMillis(),
                wasBlocked = wasBlocked,
                wasSpam = wasSpam,
                wasCacheHit = wasCacheHit,
                simSlot = simSlot,
                reason = reason
            )
        )
    }

    private fun applyLocalOverrides(
        base: CallerProfile,
        tag: CustomTagEntity?,
        contactName: String?
    ): CallerProfile {
        val effectiveName = when {
            tag?.customNickname?.isNotBlank() == true -> tag.customNickname
            !contactName.isNullOrBlank() -> contactName
            else -> base.displayName
        }
        val forcedSpam = tag?.markedSpamOverride
        val adjustedScore = when (forcedSpam) {
            true -> maxOf(base.spamScore, 8)
            false -> 0
            null -> base.spamScore
        }
        val isBlocked = tag?.isBlocked == true || base.isBlocked
        val isVip = tag?.isVip == true
        val verdict = when {
            isBlocked -> SpamVerdict.BLOCKED
            isVip || forcedSpam == false -> SpamVerdict.SAFE
            adjustedScore >= 7 -> SpamVerdict.HIGH_RISK_SPAM
            adjustedScore >= 4 -> SpamVerdict.SUSPECTED_SPAM
            base.isVerified || base.isBusiness -> SpamVerdict.BUSINESS
            else -> base.verdict
        }
        return base.copy(
            displayName = effectiveName,
            spamScore = adjustedScore,
            isBlocked = isBlocked,
            isVip = isVip,
            customNote = tag?.customNote.orEmpty(),
            source = if (tag?.customNickname?.isNotBlank() == true) LookupSource.LOCAL_TAG else base.source,
            verdict = verdict
        )
    }

    private fun buildProfileFromTag(
        normalized: String,
        tag: CustomTagEntity?,
        contactName: String?
    ): CallerProfile? {
        if (tag == null && contactName.isNullOrBlank()) return null
        val name = tag?.customNickname?.takeIf { it.isNotBlank() }
            ?: contactName
            ?: PhoneNormalizer.formatDisplay(normalized)
        return CallerProfile(
            normalizedNumber = normalized,
            displayName = name,
            customNote = tag?.customNote.orEmpty(),
            isBlocked = tag?.isBlocked == true,
            isVip = tag?.isVip == true,
            spamScore = if (tag?.markedSpamOverride == true) 8 else 0,
            source = LookupSource.LOCAL_TAG,
            verdict = when {
                tag?.isBlocked == true -> SpamVerdict.BLOCKED
                tag?.markedSpamOverride == true -> SpamVerdict.HIGH_RISK_SPAM
                else -> SpamVerdict.SAFE
            }
        )
    }

    private fun isOnWifi(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } catch (_: Exception) {
            true
        }
    }
}

fun CallerCacheEntity.toDomain(): CallerProfile = CallerProfile(
    normalizedNumber = normalizedNumber,
    displayName = displayName,
    altName = altName,
    spamScore = spamScore,
    spamReportsCount = spamReportsCount,
    spamType = spamType,
    carrier = carrier,
    region = region,
    numberType = runCatching { NumberType.valueOf(numberType) }.getOrDefault(NumberType.UNKNOWN),
    tags = tagsCsv.split("|").filter { it.isNotBlank() },
    isVerified = isVerified,
    isBusiness = isBusiness,
    email = email,
    avatarUrl = avatarUrl,
    source = runCatching { LookupSource.valueOf(source) }.getOrDefault(LookupSource.CACHE),
    verdict = runCatching { SpamVerdict.valueOf(verdict) }.getOrDefault(SpamVerdict.SAFE),
    fetchedAtEpochMs = fetchedAtEpochMs
)

fun CallerProfile.toEntity(): CallerCacheEntity = CallerCacheEntity(
    normalizedNumber = normalizedNumber,
    displayName = displayName,
    altName = altName,
    spamScore = spamScore,
    spamReportsCount = spamReportsCount,
    spamType = spamType,
    carrier = carrier,
    region = region,
    numberType = numberType.name,
    tagsCsv = tags.joinToString("|"),
    isVerified = isVerified,
    isBusiness = isBusiness,
    email = email,
    avatarUrl = avatarUrl,
    source = source.name,
    verdict = verdict.name,
    fetchedAtEpochMs = fetchedAtEpochMs
)
