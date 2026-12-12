package com.truewave.callerid.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

enum class LookupSource(val label: String) {
    LOCAL_TAG("Local Tag"),
    CONTACTS("Contacts"),
    CACHE("Local Cache"),
    TRUECALLER("Truecaller"),
    OFFLINE_RULE("Offline Rule"),
    WEBHOOK("Webhook"),
    DEMO("Demo Mode"),
    UNKNOWN("Unresolved")
}

enum class NumberType(val label: String) {
    MOBILE("Mobile"),
    LANDLINE("Landline"),
    VOIP("VoIP"),
    TOLL_FREE("Toll-Free"),
    TELEMARKETER("Telemarketer"),
    SERVICE("Service / Bank"),
    UNKNOWN("Unknown")
}

enum class SpamVerdict(val label: String) {
    SAFE("Safe"),
    BUSINESS("Verified Business"),
    SUSPECTED_SPAM("Suspected Spam"),
    HIGH_RISK_SPAM("High-Risk Spam"),
    BLOCKED("Blocked")
}

@Immutable
@Serializable
data class CallerProfile(
    val normalizedNumber: String,
    val displayName: String,
    val altName: String = "",
    val spamScore: Int = 0, // 0..10
    val spamReportsCount: Int = 0,
    val spamType: String = "",
    val carrier: String = "",
    val region: String = "",
    val numberType: NumberType = NumberType.UNKNOWN,
    val tags: List<String> = emptyList(),
    val isVerified: Boolean = false,
    val isBusiness: Boolean = false,
    val isVip: Boolean = false,
    val isBlocked: Boolean = false,
    val customNote: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val source: LookupSource = LookupSource.UNKNOWN,
    val verdict: SpamVerdict = SpamVerdict.SAFE,
    val fetchedAtEpochMs: Long = System.currentTimeMillis()
)

enum class CallDirection(val label: String) {
    INCOMING("Incoming"),
    OUTGOING("Outgoing"),
    MISSED("Missed"),
    REJECTED("Blocked"),
    UNKNOWN("Call")
}

@Immutable
data class RecentCallItem(
    val id: Long,
    val rawNumber: String,
    val normalizedNumber: String,
    val contactName: String?,
    val contactPhotoUri: String? = null,
    val direction: CallDirection,
    val timestampMs: Long,
    val durationSec: Long,
    val simSlot: Int, // 0 = unknown/single, 1 = SIM 1, 2 = SIM 2
    val profile: CallerProfile?
)

enum class RuleMatchType(val label: String) {
    EXACT("Exact"),
    PREFIX("Prefix"),
    CONTAINS("Contains"),
    WILDCARD("Wildcard (*)"),
    REGEX("Regex")
}

enum class RuleAction(val label: String) {
    BLOCK("Block"),
    ALLOW_VIP("VIP Allow"),
    TAG_SPAM("Flag Spam")
}

@Immutable
@Serializable
data class BlockRule(
    val id: Long = 0,
    val pattern: String,
    val matchType: RuleMatchType = RuleMatchType.PREFIX,
    val action: RuleAction = RuleAction.BLOCK,
    val label: String = "",
    val enabled: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class PostCallAction(val label: String) {
    SAVE_CONTACT("Save"),
    COPY_NUMBER("Copy"),
    BLOCK_NUMBER("Block"),
    WHATSAPP("WhatsApp"),
    CALL_BACK("Call Back"),
    ADD_NOTE("Add Note")
}

enum class OverlayPresentationMode(
    val label: String,
    val tagline: String
) {
    DYNAMIC_ISLAND("Dynamic Island", "Top notch pill · Never blocks Answer/Cut"),
    HORIZON_RIBBON("Horizon Strip", "Slim top bar with luminous acoustic crest"),
    SIDE_BEACON("Edge Beacon", "Compact side chip · Tap to unfold details"),
    CONTACT_POSTER("Contact Poster", "Full artwork card · Positioned above Cut")
}

enum class CallOverlayStyle(val label: String) {
    COMPACT("Compact"),
    STANDARD("Standard"),
    DETAILED("Detailed")
}

enum class OverlayDefaultPosition(val label: String) {
    TOP("Top"),
    CENTER("Center"),
    BOTTOM("Bottom"),
    REMEMBER_DRAGGED("Remember Dragged Y")
}

enum class NotificationImportanceMode(val label: String) {
    SILENT("Silent"),
    DEFAULT("Default"),
    HEADS_UP("Heads-Up")
}

enum class RejectMethod(val label: String) {
    HANG_UP("Hang Up"),
    SILENCE_RINGER("Silence Ringer")
}

enum class SimProtectionScope(val label: String) {
    BOTH("Both SIMs"),
    SIM_1("SIM 1 Only"),
    SIM_2("SIM 2 Only")
}

enum class TruecallerRegion(val label: String, val endpointHost: String) {
    AUTO("Auto (Non-EU -> EU)", "search5-noneu.truecaller.com"),
    NON_EU("Global / India (Non-EU)", "search5-noneu.truecaller.com"),
    EU("Europe (EU)", "search5.truecaller.com")
}

enum class CacheTtlOption(val label: String, val millis: Long) {
    DAYS_7("7 Days", 7L * 24 * 60 * 60 * 1000),
    DAYS_30("30 Days", 30L * 24 * 60 * 60 * 1000),
    DAYS_90("90 Days", 90L * 24 * 60 * 60 * 1000),
    FOREVER("Forever", Long.MAX_VALUE)
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("Pure Black AMOLED")
}

enum class ThemeCharacter(val label: String, val subtitle: String) {
    BASIC_LIGHTWEIGHT("Basic Lightweight", "Flat, crisp borders, zero clutter"),
    EXPRESSIVE("Expressive", "Soft tonal Material You layers"),
    NEO_MINIMAL("Neo-Minimal", "Crisp hairline borders & bold contrast"),
    SIGNATURE("TrueWave", "Coastal accent wave & rich badges")
}

enum class CornerPersonality(val label: String, val cardDp: Int, val pillDp: Int) {
    CRISP("Crisp", 10, 8),
    BALANCED("Balanced", 18, 14),
    EXPRESSIVE("Expressive", 26, 18),
    PILL("Soft Pill", 30, 24)
}

enum class SurfaceStyle(val label: String) {
    TONAL("Tonal Fill"),
    OUTLINED("Crisp Outline"),
    ELEVATED("Soft Elevated")
}

enum class ListDensity(val label: String, val verticalPaddingDp: Int) {
    COMPACT("Compact", 8),
    COMFORTABLE("Comfortable", 12),
    COZY("Cozy", 16)
}

enum class StartupTab(val label: String, val route: String) {
    RECENTS("Recents", "recents"),
    SEARCH("Search", "search"),
    PROTECTION("Protection", "protection"),
    SETTINGS("Settings", "settings")
}
