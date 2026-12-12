package com.truewave.callerid.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.ContactsContract
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.truewave.callerid.data.backup.BackupManager
import com.truewave.callerid.data.calllog.CallLogRepository
import com.truewave.callerid.data.local.*
import com.truewave.callerid.data.lookup.LocalRuleProvider
import com.truewave.callerid.data.lookup.LookupRepository
import com.truewave.callerid.data.lookup.MockLookupProvider
import com.truewave.callerid.data.lookup.TruecallerProvider
import com.truewave.callerid.data.settings.SettingsRepository
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.overlay.CallerOverlayManager
import com.truewave.callerid.service.*
import com.truewave.callerid.util.PhoneNormalizer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class RecentsFilter(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing"),
    SPAM("Spam"),
    UNKNOWN("Unknown"),
    BLOCKED("Blocked")
}

@Immutable
data class PermissionHealth(
    val callScreeningRole: Boolean = false,
    val overlay: Boolean = false,
    val callLog: Boolean = false,
    val contacts: Boolean = false,
    val phoneState: Boolean = false,
    val notifications: Boolean = false,
    val batteryUnrestricted: Boolean = false
) {
    val allCoreGranted: Boolean
        get() = overlay && callLog && phoneState && notifications
}

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val lookupRepository: LookupRepository,
    private val callLogRepository: CallLogRepository,
    private val localRuleProvider: LocalRuleProvider,
    private val truecallerProvider: TruecallerProvider,
    private val mockLookupProvider: MockLookupProvider,
    private val backupManager: BackupManager,
    private val overlayManager: CallerOverlayManager,
    private val postCallNotifier: PostCallNotifier,
    private val gitHubUpdateChecker: GitHubUpdateChecker
) : ViewModel() {

    val settings: StateFlow<TrueWaveSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TrueWaveSettings())

    val cacheCount: StateFlow<Int> = lookupRepository.observeCacheCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val cachedCallers: StateFlow<List<CallerCacheEntity>> = lookupRepository.observeAllCache()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rules: StateFlow<List<BlockRuleEntity>> = lookupRepository.observeRules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedTags: StateFlow<List<CustomTagEntity>> = lookupRepository.observeBlockedTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vipTags: StateFlow<List<CustomTagEntity>> = lookupRepository.observeVipTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val insights: StateFlow<List<CallInsightEntity>> = lookupRepository.observeInsights()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedLog: StateFlow<List<CallInsightEntity>> = lookupRepository.observeBlockedLog()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = lookupRepository.observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _recents = MutableStateFlow<List<RecentCallItem>>(emptyList())
    val recents: StateFlow<List<RecentCallItem>> = _recents.asStateFlow()

    private val _recentsFilter = MutableStateFlow(RecentsFilter.ALL)
    val recentsFilter: StateFlow<RecentsFilter> = _recentsFilter.asStateFlow()

    private val _isBatchLookingUp = MutableStateFlow(false)
    val isBatchLookingUp: StateFlow<Boolean> = _isBatchLookingUp.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResult = MutableStateFlow<CallerProfile?>(null)
    val searchResult: StateFlow<CallerProfile?> = _searchResult.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _clipboardNumber = MutableStateFlow<String?>(null)
    val clipboardNumber: StateFlow<String?> = _clipboardNumber.asStateFlow()

    private val _selectedCallProfile = MutableStateFlow<CallerProfile?>(null)
    val selectedCallProfile: StateFlow<CallerProfile?> = _selectedCallProfile.asStateFlow()

    private val _permissionHealth = MutableStateFlow(PermissionHealth())
    val permissionHealth: StateFlow<PermissionHealth> = _permissionHealth.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _updateResult = MutableStateFlow<UpdateCheckResult?>(null)
    val updateResult: StateFlow<UpdateCheckResult?> = _updateResult.asStateFlow()

    private val _connectionTestMessage = MutableStateFlow<String?>(null)
    val connectionTestMessage: StateFlow<String?> = _connectionTestMessage.asStateFlow()

    @Volatile
    private var forceDemoRecents: Boolean = false
    private var refreshRecentsJob: kotlinx.coroutines.Job? = null

    fun enableDemoShowcase() {
        forceDemoRecents = true
        refreshRecents()
    }

    init {
        refreshPermissions()
        refreshRecents()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun postStatus(msg: String) {
        _statusMessage.value = msg
    }

    fun updateSettings(transform: (TrueWaveSettings) -> TrueWaveSettings) {
        viewModelScope.launch {
            settingsRepository.update(transform)
        }
    }

    fun refreshPermissions() {
        val roleGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        } else {
            true
        }
        val overlay = Settings.canDrawOverlays(context)
        val callLog = hasPerm(Manifest.permission.READ_CALL_LOG)
        val contacts = hasPerm(Manifest.permission.READ_CONTACTS)
        val phoneState = hasPerm(Manifest.permission.READ_PHONE_STATE)
        val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPerm(Manifest.permission.POST_NOTIFICATIONS)
        } else true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryOk = pm?.isIgnoringBatteryOptimizations(context.packageName) == true

        _permissionHealth.value = PermissionHealth(
            callScreeningRole = roleGranted,
            overlay = overlay,
            callLog = callLog,
            contacts = contacts,
            phoneState = phoneState,
            notifications = notifications,
            batteryUnrestricted = batteryOk
        )
    }

    private fun hasPerm(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun refreshRecents() {
        refreshRecentsJob?.cancel()
        refreshRecentsJob = viewModelScope.launch {
            val loaded = if (forceDemoRecents) emptyList() else callLogRepository.loadRecentCalls()
            if (loaded.isEmpty() && (settings.value.demoModeEnabled || forceDemoRecents)) {
                val now = System.currentTimeMillis()
                val demoProfiles = mockLookupProvider.sampleProfiles()
                val demoRecents = listOf(
                    RecentCallItem(
                        id = 101L,
                        rawNumber = "+918045678900",
                        normalizedNumber = "+918045678900",
                        contactName = null,
                        direction = CallDirection.INCOMING,
                        timestampMs = now - 8 * 60_000L,
                        durationSec = 94,
                        simSlot = 1,
                        profile = demoProfiles.getOrNull(0)
                    ),
                    RecentCallItem(
                        id = 102L,
                        rawNumber = "+911409876543",
                        normalizedNumber = "+911409876543",
                        contactName = null,
                        direction = CallDirection.REJECTED,
                        timestampMs = now - 35 * 60_000L,
                        durationSec = 0,
                        simSlot = 1,
                        profile = demoProfiles.getOrNull(1)
                    ),
                    RecentCallItem(
                        id = 103L,
                        rawNumber = "+919811223344",
                        normalizedNumber = "+919811223344",
                        contactName = null,
                        direction = CallDirection.MISSED,
                        timestampMs = now - 2 * 3600_000L,
                        durationSec = 0,
                        simSlot = 2,
                        profile = demoProfiles.getOrNull(2)
                    ),
                    RecentCallItem(
                        id = 104L,
                        rawNumber = "+917940012345",
                        normalizedNumber = "+917940012345",
                        contactName = null,
                        direction = CallDirection.INCOMING,
                        timestampMs = now - 5 * 3600_000L,
                        durationSec = 23,
                        simSlot = 1,
                        profile = demoProfiles.getOrNull(3)
                    ),
                    RecentCallItem(
                        id = 105L,
                        rawNumber = "+919820112233",
                        normalizedNumber = "+919820112233",
                        contactName = null,
                        direction = CallDirection.OUTGOING,
                        timestampMs = now - 9 * 3600_000L,
                        durationSec = 185,
                        simSlot = 1,
                        profile = null
                    )
                )
                _recents.value = demoRecents
            } else {
                _recents.value = loaded
            }
        }
    }

    fun setRecentsFilter(filter: RecentsFilter) {
        _recentsFilter.value = filter
    }

    fun lookupSingleRecent(item: RecentCallItem) {
        viewModelScope.launch {
            val profile = lookupRepository.lookupFull(
                rawNumber = item.rawNumber,
                contactName = item.contactName,
                forceRefresh = true
            )
            _recents.value = _recents.value.map {
                if (it.id == item.id || it.normalizedNumber == item.normalizedNumber) {
                    it.copy(
                        profile = profile,
                        contactPhotoUri = it.contactPhotoUri ?: profile.avatarUrl.takeIf { url -> url.isNotBlank() }
                    )
                } else it
            }
        }
    }

    fun batchLookupUnknowns() {
        if (_isBatchLookingUp.value) return
        viewModelScope.launch {
            _isBatchLookingUp.value = true
            try {
                val unknowns = _recents.value
                    .filter { it.contactName.isNullOrBlank() && it.profile == null && it.normalizedNumber.isNotBlank() }
                    .distinctBy { it.normalizedNumber }
                    .take(15)
                for (item in unknowns) {
                    val resolved = lookupRepository.lookupFull(item.rawNumber, item.contactName)
                    _recents.value = _recents.value.map {
                        if (it.normalizedNumber == item.normalizedNumber) {
                            it.copy(
                                profile = resolved,
                                contactPhotoUri = it.contactPhotoUri ?: resolved.avatarUrl.takeIf { url -> url.isNotBlank() }
                            )
                        } else it
                    }
                    delay(250L)
                }
                postStatus("Looked up ${unknowns.size} unknown numbers")
            } finally {
                _isBatchLookingUp.value = false
            }
        }
    }

    fun openCallDetail(item: RecentCallItem) {
        viewModelScope.launch {
            val base = item.profile ?: lookupRepository.lookupFull(item.rawNumber, item.contactName)
            val mergedPhoto = base.avatarUrl.ifBlank { item.contactPhotoUri.orEmpty() }
            _selectedCallProfile.value = base.copy(avatarUrl = mergedPhoto)
        }
    }

    fun openProfileByNumber(rawNumber: String) {
        viewModelScope.launch {
            val contact = callLogRepository.findContactInfo(rawNumber)
            val profile = lookupRepository.lookupFull(rawNumber, contact.displayName)
            val mergedPhoto = profile.avatarUrl.ifBlank { contact.photoUri.orEmpty() }
            _selectedCallProfile.value = profile.copy(avatarUrl = mergedPhoto)
        }
    }

    fun closeCallDetail() {
        _selectedCallProfile.value = null
    }

    fun refreshProfileDetail(normalizedNumber: String) {
        viewModelScope.launch {
            val contact = callLogRepository.findContactInfo(normalizedNumber)
            val profile = lookupRepository.lookupFull(normalizedNumber, contact.displayName, forceRefresh = true)
            val merged = profile.copy(avatarUrl = profile.avatarUrl.ifBlank { contact.photoUri.orEmpty() })
            _selectedCallProfile.value = merged
            _searchResult.value = if (_searchResult.value?.normalizedNumber == normalizedNumber) merged else _searchResult.value
            refreshRecents()
        }
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun performSearch(rawInput: String = _searchQuery.value, forceRefresh: Boolean = false) {
        val clean = rawInput.trim()
        if (clean.isEmpty()) return
        _searchQuery.value = clean
        viewModelScope.launch {
            _isSearching.value = true
            try {
                val contact = callLogRepository.findContactInfo(clean)
                val profile = lookupRepository.lookupFull(
                    rawNumber = clean,
                    contactName = contact.displayName,
                    forceRefresh = forceRefresh,
                    recordSearchHistory = true
                )
                _searchResult.value = profile.copy(
                    avatarUrl = profile.avatarUrl.ifBlank { contact.photoUri.orEmpty() }
                )
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { lookupRepository.clearSearchHistory() }
    }

    fun checkClipboardForNumber() {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
            val digits = text.filter { it.isDigit() }
            if (digits.length in 7..15 && text.length <= 24) {
                val normalized = PhoneNormalizer.normalize(text, settings.value.defaultCountryCode)
                if (normalized.isNotBlank() && normalized != _searchQuery.value) {
                    _clipboardNumber.value = normalized
                }
            }
        }
    }

    fun dismissClipboardHint() {
        _clipboardNumber.value = null
    }

    fun saveCustomTag(
        number: String,
        nickname: String? = null,
        note: String? = null,
        isBlocked: Boolean? = null,
        isVip: Boolean? = null,
        markedSpam: Boolean? = null,
        clearSpamOverride: Boolean = false
    ) {
        viewModelScope.launch {
            lookupRepository.setCustomTag(
                rawNumber = number,
                nickname = nickname,
                note = note,
                isBlocked = isBlocked,
                isVip = isVip,
                markedSpamOverride = markedSpam,
                clearSpamOverride = clearSpamOverride
            )
            refreshRecents()
            _selectedCallProfile.value?.let { cur ->
                if (cur.normalizedNumber == number) {
                    _selectedCallProfile.value = lookupRepository.lookupCachedOnly(number) ?: cur
                }
            }
            _searchResult.value?.let { cur ->
                if (cur.normalizedNumber == number) {
                    _searchResult.value = lookupRepository.lookupCachedOnly(number) ?: cur
                }
            }
            postStatus("Updated caller preferences")
        }
    }

    fun addBlockRule(pattern: String, matchType: RuleMatchType, action: RuleAction, label: String) {
        viewModelScope.launch {
            val result = lookupRepository.addBlockRule(pattern, matchType, action, label)
            result.onSuccess { postStatus("Rule saved") }
                .onFailure { postStatus(it.message ?: "Invalid rule") }
        }
    }

    fun isValidRegex(pattern: String): Boolean = localRuleProvider.validateRegex(pattern)
    fun toggleRule(id: Long, enabled: Boolean) { viewModelScope.launch { lookupRepository.toggleRule(id, enabled) } }
    fun deleteRule(id: Long) { viewModelScope.launch { lookupRepository.deleteRule(id) } }
    fun clearCache() { viewModelScope.launch { lookupRepository.clearCache(); postStatus("Local cache cleared") } }

    fun testTruecallerConnection() {
        viewModelScope.launch {
            _connectionTestMessage.value = "Testing connection..."
            val (_, msg) = truecallerProvider.testConnection(settings.value)
            _connectionTestMessage.value = msg
        }
    }

    fun previewRingingOverlay() {
        viewModelScope.launch {
            val sample = lookupRepository.lookupFull("+911409876543")
            overlayManager.showOrUpdate(
                rawNumber = sample.normalizedNumber,
                isOutgoing = false,
                isLoading = false,
                profile = sample
            )
            if (!overlayManager.canDrawOverlay()) {
                postStatus("Grant 'Display over other apps' permission first")
            }
        }
    }

    fun testPostCallNotification(forceHeadsUp: Boolean = false) {
        viewModelScope.launch {
            val sample = lookupRepository.lookupFull("+918045678900")
            val summary = CallSessionSummary(
                number = sample.normalizedNumber,
                direction = CallDirection.INCOMING,
                startedAtMs = System.currentTimeMillis() - 75_000L,
                endedAtMs = System.currentTimeMillis(),
                durationSeconds = 75L,
                simSlot = 1
            )
            postCallNotifier.showPostCallNotification(summary, sample, settings.value, forceHeadsUp = forceHeadsUp)
            postStatus("Post-call notification posted")
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            val res = gitHubUpdateChecker.checkLatestRelease()
            res.onSuccess { _updateResult.value = it }
                .onFailure { postStatus("Update check failed: ${it.message}") }
        }
    }

    fun clearUpdateResult() { _updateResult.value = null }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val payload = backupManager.exportFullJson(includeSecrets = false)
                context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
            }.onSuccess { postStatus("Backup exported successfully") }
                .onFailure { postStatus("Export failed: ${it.message}") }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                backupManager.importFullJson(text).getOrThrow()
            }.onSuccess { count ->
                refreshRecents()
                postStatus("Restored settings + $count entries")
            }.onFailure { postStatus("Import failed: ${it.message}") }
        }
    }

    fun exportCommunitySpamCsv(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val csv = backupManager.exportCommunitySpamCsv()
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
            }.onSuccess { postStatus("Spam list exported") }
                .onFailure { postStatus("Export failed: ${it.message}") }
        }
    }

    fun importCommunitySpamUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                backupManager.importCommunitySpam(text, settings.value.defaultCountryCode).getOrThrow()
            }.onSuccess { count -> postStatus("Imported $count spam rules/numbers") }
                .onFailure { postStatus("Import failed: ${it.message}") }
        }
    }

    // External intent helpers
    fun dialNumber(number: String) = launchIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
    fun sendSms(number: String) = launchIntent(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")))
    fun openWhatsApp(number: String) {
        val digits = number.filter { it.isDigit() }
        launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")))
    }
    fun openTelegram(number: String) {
        val digits = number.filter { it.isDigit() }
        launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/+$digits")))
    }
    fun saveContact(number: String, name: String) {
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.PHONE, number)
            if (name.isNotBlank() && name != number) {
                putExtra(ContactsContract.Intents.Insert.NAME, name)
            }
        }
        launchIntent(intent)
    }
    fun copyNumber(number: String) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("Phone Number", number))
            postStatus("Copied $number")
        }
    }
    fun openUrl(url: String) = launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    private fun launchIntent(intent: Intent) {
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            postStatus("Unable to open target app")
        }
    }
}
