package com.truewave.callerid.data.settings

import com.truewave.callerid.domain.model.*
import kotlinx.serialization.Serializable

@Serializable
data class TrueWaveSettings(
    // Appearance & Material You
    val dynamicMonet: Boolean = false,
    val paletteId: String = "truewave_signature",
    val useCustomAccent: Boolean = false,
    val customAccentHue: Float = 205f,
    val customAccentSaturation: Float = 0.78f,
    val customAccentLightness: Float = 0.45f,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeCharacter: ThemeCharacter = ThemeCharacter.SIGNATURE,
    val cornerPersonality: CornerPersonality = CornerPersonality.EXPRESSIVE,
    val surfaceStyle: SurfaceStyle = SurfaceStyle.TONAL,
    val showMonogramAvatars: Boolean = true,
    val gradientHeroCards: Boolean = true,
    val ultraLiteMode: Boolean = false,
    val listDensity: ListDensity = ListDensity.COMFORTABLE,
    val fontScale: Float = 1.0f,
    val startupTab: StartupTab = StartupTab.RECENTS,
    val hapticsEnabled: Boolean = true,

    // Pre-Call Overlay
    val overlayIncomingEnabled: Boolean = true,
    val overlayOutgoingEnabled: Boolean = false,
    val overlaySkipSavedContacts: Boolean = true,
    val overlayStyle: CallOverlayStyle = CallOverlayStyle.STANDARD,
    val overlayPresentationMode: OverlayPresentationMode = OverlayPresentationMode.DYNAMIC_ISLAND,
    val overlayDefaultPosition: OverlayDefaultPosition = OverlayDefaultPosition.CENTER,
    val overlayDraggedOffsetY: Int = 0,
    val overlayAutoHideSeconds: Int = 15, // 0 = until hangup
    val overlayShowCarrierLocation: Boolean = true,
    val overlayShowSpamMeter: Boolean = true,
    val overlayShowAvatar: Boolean = true,
    val overlayTapToDismiss: Boolean = true,

    // Post-Call Notification (NEVER popups)
    val postCallNotificationEnabled: Boolean = true,
    val postCallUnknownOnly: Boolean = true,
    val postCallImportance: NotificationImportanceMode = NotificationImportanceMode.SILENT,
    val postCallAutoDismissMinutes: Int = 0, // 0 = persistent until swiped
    val postCallActions: List<PostCallAction> = listOf(
        PostCallAction.SAVE_CONTACT,
        PostCallAction.BLOCK_NUMBER,
        PostCallAction.WHATSAPP
    ),

    // Spam & Blocking
    val masterSpamShieldEnabled: Boolean = false,
    val autoRejectTopSpammers: Boolean = true,
    val autoSilenceSuspectedSpam: Boolean = false,
    val blockPrivateHiddenNumbers: Boolean = false,
    val blockForeignNumbers: Boolean = false,
    val blockNeighborSpoofing: Boolean = false,
    val indianTelemarketer140Shield: Boolean = true,
    val strictFocusMode: Boolean = false,
    val spamScoreThreshold: Int = 6,
    val rejectMethod: RejectMethod = RejectMethod.HANG_UP,
    val waitForNetworkAutoReject: Boolean = false, // guarded <= 1500ms when enabled
    val simProtectionScope: SimProtectionScope = SimProtectionScope.BOTH,
    val notifyOnAutoBlocked: Boolean = true,
    val ownPhoneNumberHint: String = "",

    // Quiet Hours
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartMinute: Int = 23 * 60, // 23:00
    val quietHoursEndMinute: Int = 7 * 60,    // 07:00
    val quietHoursBlockAllNonVip: Boolean = false,

    // Lookup & Providers
    val truecallerInstallationId: String = "",
    val truecallerRegion: TruecallerRegion = TruecallerRegion.AUTO,
    val defaultCountryCode: String = "+91",
    val networkTimeoutMs: Int = 2500,
    val wifiOnlyLookup: Boolean = false,
    val demoModeEnabled: Boolean = false,
    val webhookEnabled: Boolean = false,
    val webhookUrlTemplate: String = "",
    val webhookMethod: String = "GET",
    val webhookCustomHeadersJson: String = "",
    val webhookNameField: String = "name",
    val webhookSpamField: String = "spamScore",
    val webhookCarrierField: String = "carrier",

    // Privacy, Storage & Onboarding
    val appLockEnabled: Boolean = false,
    val cacheTtl: CacheTtlOption = CacheTtlOption.DAYS_30,
    val onboardingCompleted: Boolean = false,
    val tokenBannerDismissed: Boolean = false
)
