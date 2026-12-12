package com.truewave.callerid.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.security.CryptoManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "truewave_settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cryptoManager: CryptoManager,
    private val json: Json
) {
    private object Keys {
        val DYNAMIC_MONET = booleanPreferencesKey("dynamic_monet")
        val PALETTE_ID = stringPreferencesKey("palette_id")
        val USE_CUSTOM_ACCENT = booleanPreferencesKey("use_custom_accent")
        val CUSTOM_HUE = floatPreferencesKey("custom_hue")
        val CUSTOM_SAT = floatPreferencesKey("custom_sat")
        val CUSTOM_LIGHT = floatPreferencesKey("custom_light")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_CHARACTER = stringPreferencesKey("theme_character")
        val CORNER_PERSONALITY = stringPreferencesKey("corner_personality")
        val SURFACE_STYLE = stringPreferencesKey("surface_style")
        val SHOW_MONOGRAMS = booleanPreferencesKey("show_monograms")
        val GRADIENT_HERO = booleanPreferencesKey("gradient_hero")
        val ULTRA_LITE = booleanPreferencesKey("ultra_lite")
        val LIST_DENSITY = stringPreferencesKey("list_density")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val STARTUP_TAB = stringPreferencesKey("startup_tab")
        val HAPTICS = booleanPreferencesKey("haptics")

        val OVERLAY_INCOMING = booleanPreferencesKey("overlay_incoming")
        val OVERLAY_OUTGOING = booleanPreferencesKey("overlay_outgoing")
        val OVERLAY_SKIP_SAVED = booleanPreferencesKey("overlay_skip_saved")
        val OVERLAY_STYLE = stringPreferencesKey("overlay_style")
        val OVERLAY_PRESENTATION = stringPreferencesKey("overlay_presentation")
        val OVERLAY_POS = stringPreferencesKey("overlay_pos")
        val OVERLAY_DRAG_Y = intPreferencesKey("overlay_drag_y")
        val OVERLAY_AUTO_HIDE_SEC = intPreferencesKey("overlay_auto_hide_sec")
        val OVERLAY_SHOW_CARRIER = booleanPreferencesKey("overlay_show_carrier")
        val OVERLAY_SHOW_SPAM = booleanPreferencesKey("overlay_show_spam")
        val OVERLAY_SHOW_AVATAR = booleanPreferencesKey("overlay_show_avatar")
        val OVERLAY_TAP_DISMISS = booleanPreferencesKey("overlay_tap_dismiss")

        val POST_CALL_ENABLED = booleanPreferencesKey("post_call_enabled")
        val POST_CALL_UNKNOWN_ONLY = booleanPreferencesKey("post_call_unknown_only")
        val POST_CALL_IMPORTANCE = stringPreferencesKey("post_call_importance")
        val POST_CALL_DISMISS_MIN = intPreferencesKey("post_call_dismiss_min")
        val POST_CALL_ACTIONS = stringPreferencesKey("post_call_actions")

        val MASTER_SHIELD = booleanPreferencesKey("master_shield")
        val AUTO_REJECT_TOP = booleanPreferencesKey("auto_reject_top")
        val AUTO_SILENCE_SUSPECTED = booleanPreferencesKey("auto_silence_suspected")
        val BLOCK_PRIVATE = booleanPreferencesKey("block_private")
        val BLOCK_FOREIGN = booleanPreferencesKey("block_foreign")
        val BLOCK_NEIGHBOR = booleanPreferencesKey("block_neighbor")
        val INDIAN_140_SHIELD = booleanPreferencesKey("indian_140_shield")
        val STRICT_FOCUS = booleanPreferencesKey("strict_focus")
        val SPAM_THRESHOLD = intPreferencesKey("spam_threshold")
        val REJECT_METHOD = stringPreferencesKey("reject_method")
        val WAIT_NETWORK_REJECT = booleanPreferencesKey("wait_network_reject")
        val SIM_SCOPE = stringPreferencesKey("sim_scope")
        val NOTIFY_AUTO_BLOCKED = booleanPreferencesKey("notify_auto_blocked")
        val OWN_NUMBER_HINT = stringPreferencesKey("own_number_hint")

        val QUIET_ENABLED = booleanPreferencesKey("quiet_enabled")
        val QUIET_START_MIN = intPreferencesKey("quiet_start_min")
        val QUIET_END_MIN = intPreferencesKey("quiet_end_min")
        val QUIET_BLOCK_NON_VIP = booleanPreferencesKey("quiet_block_non_vip")

        val TRUECALLER_ID_ENC = stringPreferencesKey("truecaller_id_enc")
        val TRUECALLER_REGION = stringPreferencesKey("truecaller_region")
        val DEFAULT_COUNTRY_CODE = stringPreferencesKey("default_country_code")
        val NETWORK_TIMEOUT_MS = intPreferencesKey("network_timeout_ms")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val WEBHOOK_ENABLED = booleanPreferencesKey("webhook_enabled")
        val WEBHOOK_URL = stringPreferencesKey("webhook_url")
        val WEBHOOK_METHOD = stringPreferencesKey("webhook_method")
        val WEBHOOK_HEADERS_ENC = stringPreferencesKey("webhook_headers_enc")
        val WEBHOOK_NAME_FIELD = stringPreferencesKey("webhook_name_field")
        val WEBHOOK_SPAM_FIELD = stringPreferencesKey("webhook_spam_field")
        val WEBHOOK_CARRIER_FIELD = stringPreferencesKey("webhook_carrier_field")

        val APP_LOCK = booleanPreferencesKey("app_lock")
        val CACHE_TTL = stringPreferencesKey("cache_ttl")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val TOKEN_BANNER_DISMISSED = booleanPreferencesKey("token_banner_dismissed")
    }

    val settingsFlow: Flow<TrueWaveSettings> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs -> mapPrefs(prefs) }

    suspend fun current(): TrueWaveSettings = settingsFlow.first()

    suspend fun update(transform: (TrueWaveSettings) -> TrueWaveSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = mapPrefs(prefs)
            val next = transform(current)
            writePrefs(prefs, next, current)
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String?, default: T): T {
        if (value == null) return default
        return runCatching { enumValueOf<T>(value) }.getOrDefault(default)
    }

    private fun mapPrefs(p: Preferences): TrueWaveSettings {
        val actionsRaw = p[Keys.POST_CALL_ACTIONS]
        val parsedActions = if (actionsRaw.isNullOrBlank()) {
            listOf(PostCallAction.SAVE_CONTACT, PostCallAction.BLOCK_NUMBER, PostCallAction.WHATSAPP)
        } else {
            runCatching { json.decodeFromString<List<PostCallAction>>(actionsRaw) }
                .getOrDefault(listOf(PostCallAction.SAVE_CONTACT, PostCallAction.BLOCK_NUMBER, PostCallAction.WHATSAPP))
        }

        val encToken = p[Keys.TRUECALLER_ID_ENC].orEmpty()
        val decToken = if (encToken.isNotEmpty()) cryptoManager.decrypt(encToken) else ""

        val encHeaders = p[Keys.WEBHOOK_HEADERS_ENC].orEmpty()
        val decHeaders = if (encHeaders.isNotEmpty()) cryptoManager.decrypt(encHeaders) else ""

        return TrueWaveSettings(
            dynamicMonet = p[Keys.DYNAMIC_MONET] ?: false,
            paletteId = p[Keys.PALETTE_ID] ?: "truewave_signature",
            useCustomAccent = p[Keys.USE_CUSTOM_ACCENT] ?: false,
            customAccentHue = p[Keys.CUSTOM_HUE] ?: 205f,
            customAccentSaturation = p[Keys.CUSTOM_SAT] ?: 0.78f,
            customAccentLightness = p[Keys.CUSTOM_LIGHT] ?: 0.45f,
            themeMode = enumOrDefault(p[Keys.THEME_MODE], ThemeMode.SYSTEM),
            themeCharacter = enumOrDefault(p[Keys.THEME_CHARACTER], ThemeCharacter.SIGNATURE),
            cornerPersonality = enumOrDefault(p[Keys.CORNER_PERSONALITY], CornerPersonality.EXPRESSIVE),
            surfaceStyle = enumOrDefault(p[Keys.SURFACE_STYLE], SurfaceStyle.TONAL),
            showMonogramAvatars = p[Keys.SHOW_MONOGRAMS] ?: true,
            gradientHeroCards = p[Keys.GRADIENT_HERO] ?: true,
            ultraLiteMode = p[Keys.ULTRA_LITE] ?: false,
            listDensity = enumOrDefault(p[Keys.LIST_DENSITY], ListDensity.COMFORTABLE),
            fontScale = p[Keys.FONT_SCALE] ?: 1.0f,
            startupTab = enumOrDefault(p[Keys.STARTUP_TAB], StartupTab.RECENTS),
            hapticsEnabled = p[Keys.HAPTICS] ?: true,

            overlayIncomingEnabled = p[Keys.OVERLAY_INCOMING] ?: true,
            overlayOutgoingEnabled = p[Keys.OVERLAY_OUTGOING] ?: false,
            overlaySkipSavedContacts = p[Keys.OVERLAY_SKIP_SAVED] ?: true,
            overlayStyle = enumOrDefault(p[Keys.OVERLAY_STYLE], CallOverlayStyle.STANDARD),
            overlayPresentationMode = enumOrDefault(p[Keys.OVERLAY_PRESENTATION], OverlayPresentationMode.DYNAMIC_ISLAND),
            overlayDefaultPosition = enumOrDefault(p[Keys.OVERLAY_POS], OverlayDefaultPosition.CENTER),
            overlayDraggedOffsetY = p[Keys.OVERLAY_DRAG_Y] ?: 0,
            overlayAutoHideSeconds = p[Keys.OVERLAY_AUTO_HIDE_SEC] ?: 15,
            overlayShowCarrierLocation = p[Keys.OVERLAY_SHOW_CARRIER] ?: true,
            overlayShowSpamMeter = p[Keys.OVERLAY_SHOW_SPAM] ?: true,
            overlayShowAvatar = p[Keys.OVERLAY_SHOW_AVATAR] ?: true,
            overlayTapToDismiss = p[Keys.OVERLAY_TAP_DISMISS] ?: true,

            postCallNotificationEnabled = p[Keys.POST_CALL_ENABLED] ?: true,
            postCallUnknownOnly = p[Keys.POST_CALL_UNKNOWN_ONLY] ?: true,
            postCallImportance = enumOrDefault(p[Keys.POST_CALL_IMPORTANCE], NotificationImportanceMode.SILENT),
            postCallAutoDismissMinutes = p[Keys.POST_CALL_DISMISS_MIN] ?: 0,
            postCallActions = parsedActions.take(3),

            masterSpamShieldEnabled = p[Keys.MASTER_SHIELD] ?: false,
            autoRejectTopSpammers = p[Keys.AUTO_REJECT_TOP] ?: true,
            autoSilenceSuspectedSpam = p[Keys.AUTO_SILENCE_SUSPECTED] ?: false,
            blockPrivateHiddenNumbers = p[Keys.BLOCK_PRIVATE] ?: false,
            blockForeignNumbers = p[Keys.BLOCK_FOREIGN] ?: false,
            blockNeighborSpoofing = p[Keys.BLOCK_NEIGHBOR] ?: false,
            indianTelemarketer140Shield = p[Keys.INDIAN_140_SHIELD] ?: true,
            strictFocusMode = p[Keys.STRICT_FOCUS] ?: false,
            spamScoreThreshold = p[Keys.SPAM_THRESHOLD] ?: 6,
            rejectMethod = enumOrDefault(p[Keys.REJECT_METHOD], RejectMethod.HANG_UP),
            waitForNetworkAutoReject = p[Keys.WAIT_NETWORK_REJECT] ?: false,
            simProtectionScope = enumOrDefault(p[Keys.SIM_SCOPE], SimProtectionScope.BOTH),
            notifyOnAutoBlocked = p[Keys.NOTIFY_AUTO_BLOCKED] ?: true,
            ownPhoneNumberHint = p[Keys.OWN_NUMBER_HINT] ?: "",

            quietHoursEnabled = p[Keys.QUIET_ENABLED] ?: false,
            quietHoursStartMinute = p[Keys.QUIET_START_MIN] ?: (23 * 60),
            quietHoursEndMinute = p[Keys.QUIET_END_MIN] ?: (7 * 60),
            quietHoursBlockAllNonVip = p[Keys.QUIET_BLOCK_NON_VIP] ?: false,

            truecallerInstallationId = decToken,
            truecallerRegion = enumOrDefault(p[Keys.TRUECALLER_REGION], TruecallerRegion.AUTO),
            defaultCountryCode = p[Keys.DEFAULT_COUNTRY_CODE] ?: "+91",
            networkTimeoutMs = p[Keys.NETWORK_TIMEOUT_MS] ?: 2500,
            wifiOnlyLookup = p[Keys.WIFI_ONLY] ?: false,
            demoModeEnabled = p[Keys.DEMO_MODE] ?: false,
            webhookEnabled = p[Keys.WEBHOOK_ENABLED] ?: false,
            webhookUrlTemplate = p[Keys.WEBHOOK_URL] ?: "",
            webhookMethod = p[Keys.WEBHOOK_METHOD] ?: "GET",
            webhookCustomHeadersJson = decHeaders,
            webhookNameField = p[Keys.WEBHOOK_NAME_FIELD] ?: "name",
            webhookSpamField = p[Keys.WEBHOOK_SPAM_FIELD] ?: "spamScore",
            webhookCarrierField = p[Keys.WEBHOOK_CARRIER_FIELD] ?: "carrier",

            appLockEnabled = p[Keys.APP_LOCK] ?: false,
            cacheTtl = enumOrDefault(p[Keys.CACHE_TTL], CacheTtlOption.DAYS_30),
            onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
            tokenBannerDismissed = p[Keys.TOKEN_BANNER_DISMISSED] ?: false
        )
    }

    private fun writePrefs(p: MutablePreferences, next: TrueWaveSettings, prev: TrueWaveSettings) {
        p[Keys.DYNAMIC_MONET] = next.dynamicMonet
        p[Keys.PALETTE_ID] = next.paletteId
        p[Keys.USE_CUSTOM_ACCENT] = next.useCustomAccent
        p[Keys.CUSTOM_HUE] = next.customAccentHue
        p[Keys.CUSTOM_SAT] = next.customAccentSaturation
        p[Keys.CUSTOM_LIGHT] = next.customAccentLightness
        p[Keys.THEME_MODE] = next.themeMode.name
        p[Keys.THEME_CHARACTER] = next.themeCharacter.name
        p[Keys.CORNER_PERSONALITY] = next.cornerPersonality.name
        p[Keys.SURFACE_STYLE] = next.surfaceStyle.name
        p[Keys.SHOW_MONOGRAMS] = next.showMonogramAvatars
        p[Keys.GRADIENT_HERO] = next.gradientHeroCards
        p[Keys.ULTRA_LITE] = next.ultraLiteMode
        p[Keys.LIST_DENSITY] = next.listDensity.name
        p[Keys.FONT_SCALE] = next.fontScale
        p[Keys.STARTUP_TAB] = next.startupTab.name
        p[Keys.HAPTICS] = next.hapticsEnabled

        p[Keys.OVERLAY_INCOMING] = next.overlayIncomingEnabled
        p[Keys.OVERLAY_OUTGOING] = next.overlayOutgoingEnabled
        p[Keys.OVERLAY_SKIP_SAVED] = next.overlaySkipSavedContacts
        p[Keys.OVERLAY_STYLE] = next.overlayStyle.name
        p[Keys.OVERLAY_PRESENTATION] = next.overlayPresentationMode.name
        p[Keys.OVERLAY_POS] = next.overlayDefaultPosition.name
        p[Keys.OVERLAY_DRAG_Y] = next.overlayDraggedOffsetY
        p[Keys.OVERLAY_AUTO_HIDE_SEC] = next.overlayAutoHideSeconds
        p[Keys.OVERLAY_SHOW_CARRIER] = next.overlayShowCarrierLocation
        p[Keys.OVERLAY_SHOW_SPAM] = next.overlayShowSpamMeter
        p[Keys.OVERLAY_SHOW_AVATAR] = next.overlayShowAvatar
        p[Keys.OVERLAY_TAP_DISMISS] = next.overlayTapToDismiss

        p[Keys.POST_CALL_ENABLED] = next.postCallNotificationEnabled
        p[Keys.POST_CALL_UNKNOWN_ONLY] = next.postCallUnknownOnly
        p[Keys.POST_CALL_IMPORTANCE] = next.postCallImportance.name
        p[Keys.POST_CALL_DISMISS_MIN] = next.postCallAutoDismissMinutes
        p[Keys.POST_CALL_ACTIONS] = json.encodeToString(next.postCallActions.take(3))

        p[Keys.MASTER_SHIELD] = next.masterSpamShieldEnabled
        p[Keys.AUTO_REJECT_TOP] = next.autoRejectTopSpammers
        p[Keys.AUTO_SILENCE_SUSPECTED] = next.autoSilenceSuspectedSpam
        p[Keys.BLOCK_PRIVATE] = next.blockPrivateHiddenNumbers
        p[Keys.BLOCK_FOREIGN] = next.blockForeignNumbers
        p[Keys.BLOCK_NEIGHBOR] = next.blockNeighborSpoofing
        p[Keys.INDIAN_140_SHIELD] = next.indianTelemarketer140Shield
        p[Keys.STRICT_FOCUS] = next.strictFocusMode
        p[Keys.SPAM_THRESHOLD] = next.spamScoreThreshold
        p[Keys.REJECT_METHOD] = next.rejectMethod.name
        p[Keys.WAIT_NETWORK_REJECT] = next.waitForNetworkAutoReject
        p[Keys.SIM_SCOPE] = next.simProtectionScope.name
        p[Keys.NOTIFY_AUTO_BLOCKED] = next.notifyOnAutoBlocked
        p[Keys.OWN_NUMBER_HINT] = next.ownPhoneNumberHint

        p[Keys.QUIET_ENABLED] = next.quietHoursEnabled
        p[Keys.QUIET_START_MIN] = next.quietHoursStartMinute
        p[Keys.QUIET_END_MIN] = next.quietHoursEndMinute
        p[Keys.QUIET_BLOCK_NON_VIP] = next.quietHoursBlockAllNonVip

        if (next.truecallerInstallationId != prev.truecallerInstallationId) {
            p[Keys.TRUECALLER_ID_ENC] = if (next.truecallerInstallationId.isBlank()) {
                ""
            } else {
                cryptoManager.encrypt(next.truecallerInstallationId)
            }
        }
        p[Keys.TRUECALLER_REGION] = next.truecallerRegion.name
        p[Keys.DEFAULT_COUNTRY_CODE] = next.defaultCountryCode
        p[Keys.NETWORK_TIMEOUT_MS] = next.networkTimeoutMs
        p[Keys.WIFI_ONLY] = next.wifiOnlyLookup
        p[Keys.DEMO_MODE] = next.demoModeEnabled
        p[Keys.WEBHOOK_ENABLED] = next.webhookEnabled
        p[Keys.WEBHOOK_URL] = next.webhookUrlTemplate
        p[Keys.WEBHOOK_METHOD] = next.webhookMethod
        if (next.webhookCustomHeadersJson != prev.webhookCustomHeadersJson) {
            p[Keys.WEBHOOK_HEADERS_ENC] = if (next.webhookCustomHeadersJson.isBlank()) {
                ""
            } else {
                cryptoManager.encrypt(next.webhookCustomHeadersJson)
            }
        }
        p[Keys.WEBHOOK_NAME_FIELD] = next.webhookNameField
        p[Keys.WEBHOOK_SPAM_FIELD] = next.webhookSpamField
        p[Keys.WEBHOOK_CARRIER_FIELD] = next.webhookCarrierField

        p[Keys.APP_LOCK] = next.appLockEnabled
        p[Keys.CACHE_TTL] = next.cacheTtl.name
        p[Keys.ONBOARDING_DONE] = next.onboardingCompleted
        p[Keys.TOKEN_BANNER_DISMISSED] = next.tokenBannerDismissed
    }
}
