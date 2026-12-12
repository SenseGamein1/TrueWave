package com.truewave.callerid.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Rule
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.truewave.callerid.data.local.CallInsightEntity
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.CallDirection
import com.truewave.callerid.domain.model.RecentCallItem
import com.truewave.callerid.domain.model.RuleAction
import com.truewave.callerid.domain.model.RuleMatchType
import com.truewave.callerid.ui.MainViewModel
import com.truewave.callerid.ui.components.*
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ProtectionScreen(
    viewModel: MainViewModel,
    settings: TrueWaveSettings,
    modifier: Modifier = Modifier
) {
    val style = LocalTrueWaveThemeStyle.current
    val rules by viewModel.rules.collectAsState()
    val blockedTags by viewModel.blockedTags.collectAsState()
    val vipTags by viewModel.vipTags.collectAsState()
    val insights by viewModel.insights.collectAsState()
    val blockedLog by viewModel.blockedLog.collectAsState()
    val recents by viewModel.recents.collectAsState()

    var showAddRuleDialog by remember { mutableStateOf(false) }
    var showQuietHoursDialog by remember { mutableStateOf(false) }
    var showWrappedDialog by remember { mutableStateOf(false) }
    var selectedSection by remember { mutableIntStateOf(0) }

    val wrappedStats = remember(recents, insights, settings.demoModeEnabled) {
        computeCallWrapped(recents, insights, settings.demoModeEnabled)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let { viewModel.exportCommunitySpamCsv(it) } }

    val importSpamLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importCommunitySpamUri(it) } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "Spam Shield",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Offline rules, telemarketer defense & call analytics",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 240-Degree Sweeping Shield Dial Hero Card
        item {
            val active = settings.masterSpamShieldEnabled
            val heroStart = if (active) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (style.isDark) 0.72f else 0.85f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val heroEnd = if (active) {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (style.isDark) 0.45f else 0.6f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
            val heroTint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            val enabledGuardsCount = listOf(
                settings.autoRejectTopSpammers,
                settings.autoSilenceSuspectedSpam,
                settings.indianTelemarketer140Shield,
                settings.blockPrivateHiddenNumbers,
                settings.blockForeignNumbers,
                settings.blockNeighborSpoofing,
                settings.strictFocusMode,
                settings.quietHoursEnabled
            ).count { it }
            val dialRatio = if (active) (0.35f + enabledGuardsCount * 0.08f).coerceAtMost(1f) else 0.12f
            val sweepAngle by animateFloatAsState(
                targetValue = 240f * dialRatio,
                animationSpec = if (style.ultraLite) snap() else tween(700, easing = FastOutSlowInEasing),
                label = "shieldDial"
            )
            val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

            TrueWaveCard(
                containerColor = heroStart,
                backgroundBrush = if (style.useGradients && active) Brush.linearGradient(listOf(heroStart, heroEnd)) else null,
                borderColor = if (active) heroTint.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 6.5.dp.toPx()
                                drawArc(
                                    color = trackColor,
                                    startAngle = 150f,
                                    sweepAngle = 240f,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = heroTint,
                                    startAngle = 150f,
                                    sweepAngle = sweepAngle,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Icon(
                                imageVector = if (active) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = heroTint,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (active) "Block Spam Calls: ON" else "Block Spam Calls: OFF",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (active) {
                                    "Threshold ≥${settings.spamScoreThreshold}/10 · $enabledGuardsCount guards · ${rules.count { it.enabled }} rules"
                                } else {
                                    "Caller ID stays active · Flip on anytime to auto-block"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = active,
                            onCheckedChange = { checked ->
                                viewModel.updateSettings { it.copy(masterSpamShieldEnabled = checked) }
                            }
                        )
                    }

                    // 1-Tap Sensitivity Presets
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(8 to "Relaxed (8+)", 6 to "Balanced (6+)", 4 to "Strict (4+)").forEach { (thresh, label) ->
                            val selected = settings.spamScoreThreshold == thresh
                            Surface(
                                onClick = { viewModel.updateSettings { it.copy(spamScoreThreshold = thresh) } },
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bento Metrics + Smooth Bezier Spline Insights Chart
        item {
            ProtectionBentoInsights(insights = insights, demoMode = settings.demoModeEnabled, activeRules = rules.count { it.enabled })
        }

        // Spotify-Wrapped Style Basic Call Recap Card
        item {
            CallWrappedTeaserCard(
                stats = wrappedStats,
                onOpenStory = { showWrappedDialog = true }
            )
        }

        // Segmented Pill Tabs
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Shields", "Rules (${rules.size})", "Lists & Log").forEachIndexed { idx, title ->
                    SegmentedButton(
                        selected = selectedSection == idx,
                        onClick = { selectedSection = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3)
                    ) {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        when (selectedSection) {
            0 -> {
                item {
                    AppleGroupedSection(title = "Automated Call Guards") {
                        ShieldGroupedSwitch(
                            icon = Icons.Rounded.GppBad,
                            badgeColor = Color(0xFFDC2626),
                            title = "Auto-Reject Top Spammers",
                            subtitle = "Reject calls scoring ≥${settings.spamScoreThreshold}/10",
                            checked = settings.autoRejectTopSpammers,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoRejectTopSpammers = v) } }
                        )
                        GroupedInsetDivider()
                        ShieldGroupedSwitch(
                            icon = Icons.AutoMirrored.Rounded.VolumeOff,
                            badgeColor = Color(0xFFD97706),
                            title = "Auto-Silence Suspected Spam",
                            subtitle = "Mute ringtone for mid-risk telemarketers",
                            checked = settings.autoSilenceSuspectedSpam,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoSilenceSuspectedSpam = v) } }
                        )
                        GroupedInsetDivider()
                        ShieldGroupedSwitch(
                            icon = Icons.Rounded.Campaign,
                            badgeColor = Color(0xFFEA580C),
                            title = "Indian +91140* Telemarketer Shield",
                            subtitle = "Offline TRAI 140 promo auto-block (+91160* kept safe)",
                            checked = settings.indianTelemarketer140Shield,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(indianTelemarketer140Shield = v) } }
                        )
                        GroupedInsetDivider()
                        ShieldGroupedSwitch(
                            icon = Icons.Rounded.VisibilityOff,
                            badgeColor = Color(0xFF6366F1),
                            title = "Block Private / Hidden Numbers",
                            subtitle = "Reject calls with withheld caller ID",
                            checked = settings.blockPrivateHiddenNumbers,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(blockPrivateHiddenNumbers = v) } }
                        )
                        GroupedInsetDivider()
                        ShieldGroupedSwitch(
                            icon = Icons.Rounded.PublicOff,
                            badgeColor = Color(0xFF0EA5E9),
                            title = "Block International Numbers",
                            subtitle = "Block calls outside ${settings.defaultCountryCode}",
                            checked = settings.blockForeignNumbers,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(blockForeignNumbers = v) } }
                        )
                        GroupedInsetDivider()
                        ShieldGroupedSwitch(
                            icon = Icons.Rounded.PhonelinkLock,
                            badgeColor = Color(0xFF8B5CF6),
                            title = "Neighbor Spoofing Blocker",
                            subtitle = "Flag numbers mimicking your first 6 digits",
                            checked = settings.blockNeighborSpoofing,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(blockNeighborSpoofing = v) } }
                        )
                        GroupedInsetDivider()
                        ShieldGroupedSwitch(
                            icon = Icons.Rounded.DoNotDisturbOn,
                            badgeColor = Color(0xFFDB2777),
                            title = "Strict Focus Mode",
                            subtitle = "Block all callers not saved in Contacts or VIP",
                            checked = settings.strictFocusMode,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(strictFocusMode = v) } }
                        )
                        GroupedInsetDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SettingsIconBadge(Icons.Rounded.Bedtime, Color(0xFF4F46E5))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Scheduled Quiet Hours", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                val startStr = formatMinuteOfDay(settings.quietHoursStartMinute)
                                val endStr = formatMinuteOfDay(settings.quietHoursEndMinute)
                                Text(
                                    text = if (settings.quietHoursEnabled) "$startStr – $endStr (VIP allowed)" else "Off · Tap Schedule",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { showQuietHoursDialog = true }) { Text("Schedule") }
                            Switch(
                                checked = settings.quietHoursEnabled,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(quietHoursEnabled = v) } }
                            )
                        }
                    }
                }
            }

            1 -> {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showAddRuleDialog = true }, modifier = Modifier.weight(1f), shape = CircleShape) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Rule")
                        }
                        FilledTonalButton(onClick = { importSpamLauncher.launch(arrayOf("text/*", "application/json")) }, shape = CircleShape) {
                            Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import")
                        }
                        FilledTonalButton(onClick = { exportCsvLauncher.launch("truewave-spam-list.csv") }, shape = CircleShape) {
                            Icon(Icons.Rounded.FileDownload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export")
                        }
                    }
                }

                if (rules.isEmpty()) {
                    item {
                        TrueWaveCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Rule, null, modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                                Text("No Custom Rules Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Create Exact, Prefix, Contains, Wildcard (*), or Regex rules for spam blocking or VIP allowlisting.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    item {
                        AppleGroupedSection(title = "Active Screening Rules") {
                            rules.forEachIndexed { idx, rule ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SettingsIconBadge(
                                        icon = if (rule.action == RuleAction.ALLOW_VIP.name) Icons.Rounded.Star else Icons.Rounded.RuleFolder,
                                        badgeColor = if (rule.action == RuleAction.ALLOW_VIP.name) Color(0xFFF59E0B) else Color(0xFFDC2626)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rule.label.ifBlank { rule.pattern }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${rule.matchType} · ${rule.pattern} · ${rule.action}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = rule.enabled, onCheckedChange = { viewModel.toggleRule(rule.id, it) })
                                    IconButton(onClick = { viewModel.deleteRule(rule.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Delete")
                                    }
                                }
                                if (idx < rules.lastIndex) GroupedInsetDivider()
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    AppleGroupedSection(title = "VIP Allowlist (${vipTags.size})") {
                        if (vipTags.isEmpty()) {
                            Text(
                                "No VIP numbers added yet. Open any caller profile to mark them VIP.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            vipTags.forEachIndexed { idx, tag ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(tag.customNickname.ifBlank { tag.normalizedNumber }, fontWeight = FontWeight.SemiBold)
                                        Text(tag.normalizedNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { viewModel.saveCustomTag(tag.normalizedNumber, isVip = false) }) { Text("Remove") }
                                }
                                if (idx < vipTags.lastIndex) GroupedInsetDivider(startIndent = 14.dp)
                            }
                        }
                    }
                }

                item {
                    AppleGroupedSection(title = "Blocked Numbers (${blockedTags.size})") {
                        if (blockedTags.isEmpty()) {
                            Text(
                                "No individually blocked numbers yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            blockedTags.forEachIndexed { idx, tag ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(tag.customNickname.ifBlank { tag.normalizedNumber }, fontWeight = FontWeight.SemiBold)
                                        Text(tag.normalizedNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { viewModel.saveCustomTag(tag.normalizedNumber, isBlocked = false) }) { Text("Unblock") }
                                }
                                if (idx < blockedTags.lastIndex) GroupedInsetDivider(startIndent = 14.dp)
                            }
                        }
                    }
                }

                if (blockedLog.isNotEmpty()) {
                    item {
                        AppleGroupedSection(title = "Auto-Blocked Log (${blockedLog.size})") {
                            blockedLog.take(20).forEachIndexed { idx, log ->
                                val ts = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(log.timestampMs))
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(log.displayLabel.ifBlank { log.normalizedNumber }, fontWeight = FontWeight.SemiBold)
                                        Text("${log.reason.ifBlank { "Spam" }} · $ts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Rounded.Block, null, tint = style.semantic.spamAccent)
                                }
                                if (idx < blockedLog.take(20).lastIndex) GroupedInsetDivider(startIndent = 14.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddRuleDialog) {
        AddRuleDialog(
            validateRegex = { viewModel.isValidRegex(it) },
            onDismiss = { showAddRuleDialog = false },
            onSave = { pattern, type, action, label ->
                viewModel.addBlockRule(pattern, type, action, label)
                showAddRuleDialog = false
            }
        )
    }

    if (showQuietHoursDialog) {
        QuietHoursDialog(
            startMinute = settings.quietHoursStartMinute,
            endMinute = settings.quietHoursEndMinute,
            blockNonVip = settings.quietHoursBlockAllNonVip,
            onDismiss = { showQuietHoursDialog = false },
            onSave = { start, end, blockNonVip ->
                viewModel.updateSettings {
                    it.copy(
                        quietHoursEnabled = true,
                        quietHoursStartMinute = start,
                        quietHoursEndMinute = end,
                        quietHoursBlockAllNonVip = blockNonVip
                    )
                }
                showQuietHoursDialog = false
            }
        )
    }

    if (showWrappedDialog) {
        CallWrappedStoryDialog(
            stats = wrappedStats,
            onDismiss = { showWrappedDialog = false }
        )
    }
}

private data class CallWrappedStats(
    val totalCalls: Int,
    val talkMinutes: Int,
    val spamDodged: Int,
    val minutesSaved: Int,
    val clarityPercent: Int,
    val peakPeriodTitle: String,
    val peakWindowSub: String,
    val topCaller: String,
    val topCarrier: String,
    val isSamplePreview: Boolean
)

private fun computeCallWrapped(
    recents: List<RecentCallItem>,
    insights: List<CallInsightEntity>,
    demoMode: Boolean
): CallWrappedStats {
    if (recents.isEmpty() && insights.isEmpty() && demoMode) {
        return CallWrappedStats(
            totalCalls = 42,
            talkMinutes = 118,
            spamDodged = 11,
            minutesSaved = 28,
            clarityPercent = 94,
            peakPeriodTitle = "Afternoon Connector",
            peakWindowSub = "Most calls ring between 12 PM – 5 PM",
            topCaller = "Zomato Order Delivery",
            topCarrier = "Airtel / Jio 5G",
            isSamplePreview = true
        )
    }
    val total = maxOf(recents.size, insights.size)
    val totalSec = recents.sumOf { it.durationSec }
    val talkMins = ((totalSec + 59) / 60).toInt().coerceAtLeast(if (totalSec > 0) 1 else 0)
    val spamFromInsights = insights.count { it.wasBlocked || it.wasSpam }
    val spamFromRecents = recents.count { (it.profile?.spamScore ?: 0) >= 6 || it.direction == CallDirection.REJECTED }
    val spamDodged = maxOf(spamFromInsights, spamFromRecents)
    val minutesSaved = spamDodged * 2
    val identified = recents.count { !it.contactName.isNullOrBlank() || (it.profile != null && it.profile.displayName.isNotBlank()) }
    val clarityPct = if (recents.isEmpty()) {
        if (insights.isEmpty()) 100 else (insights.count { it.wasCacheHit } * 100 / insights.size).coerceIn(0, 100)
    } else {
        (identified * 100 / recents.size).coerceIn(0, 100)
    }

    val buckets = IntArray(4)
    val cal = Calendar.getInstance()
    recents.forEach {
        cal.timeInMillis = it.timestampMs
        when (cal.get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> buckets[0]++
            in 12..16 -> buckets[1]++
            in 17..20 -> buckets[2]++
            else -> buckets[3]++
        }
    }
    val peakIdx = buckets.indices.maxByOrNull { buckets[it] } ?: 1
    val (peakTitle, peakSub) = when (peakIdx) {
        0 -> "Morning Starter" to "Peak calling between 5 AM – 12 PM"
        1 -> "Afternoon Connector" to "Peak calling between 12 PM – 5 PM"
        2 -> "Evening Closer" to "Peak calling between 5 PM – 9 PM"
        else -> "Night Owl" to "Most activity after 9 PM"
    }

    val topCaller = recents
        .mapNotNull { it.profile?.displayName?.takeIf { n -> n.isNotBlank() } ?: it.contactName?.takeIf { n -> n.isNotBlank() } }
        .groupingBy { it }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key ?: "No Frequent Caller Yet"

    val topCarrier = recents
        .mapNotNull { it.profile?.carrier?.takeIf { c -> c.isNotBlank() } }
        .groupingBy { it }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key ?: "Local Telecom"

    return CallWrappedStats(
        totalCalls = total,
        talkMinutes = talkMins,
        spamDodged = spamDodged,
        minutesSaved = minutesSaved,
        clarityPercent = clarityPct,
        peakPeriodTitle = peakTitle,
        peakWindowSub = peakSub,
        topCaller = topCaller,
        topCarrier = topCarrier,
        isSamplePreview = false
    )
}

@Composable
private fun CallWrappedTeaserCard(
    stats: CallWrappedStats,
    onOpenStory: () -> Unit
) {
    val style = LocalTrueWaveThemeStyle.current
    val grad = Brush.linearGradient(
        listOf(
            Color(0xFF1A1542),
            Color(0xFF281C54),
            Color(0xFF112A46)
        )
    )
    TrueWaveCard(
        backgroundBrush = if (style.isBasicLightweight) null else grad,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        borderColor = Color(0xFFA78BFA).copy(alpha = 0.45f),
        onClick = onOpenStory,
        modifier = Modifier.fillMaxWidth().applePressScale()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val p = Path().apply {
                    moveTo(0f, size.height * 0.72f)
                    cubicTo(size.width * 0.3f, size.height * 0.42f, size.width * 0.65f, size.height * 0.95f, size.width, size.height * 0.56f)
                }
                drawPath(p, color = Color(0xFF38BDF8).copy(alpha = 0.18f), style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFA78BFA).copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, Color(0xFFC4B5FD).copy(alpha = 0.5f)),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFE9D5FF), modifier = Modifier.size(22.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Call Wrapped · Your Recap",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (style.isBasicLightweight) MaterialTheme.colorScheme.onSurface else Color.White
                    )
                    Text(
                        text = "${stats.totalCalls} calls · ${stats.spamDodged} spam dodged · ${stats.peakPeriodTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (style.isBasicLightweight) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFCBD5E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(shape = CircleShape, color = Color(0xFF38BDF8)) {
                    Text(
                        text = "View",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF041624),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CallWrappedStoryDialog(
    stats: CallWrappedStats,
    onDismiss: () -> Unit
) {
    var slide by remember { mutableIntStateOf(0) }
    val slideThemes = listOf(
        listOf(Color(0xFF131B3E), Color(0xFF28194E), Color(0xFF0C1022)) to Color(0xFF38BDF8),
        listOf(Color(0xFF3D1334), Color(0xFF28123B), Color(0xFF13081C)) to Color(0xFFF472B6),
        listOf(Color(0xFF0A2E38), Color(0xFF0D4243), Color(0xFF07161B)) to Color(0xFF2DD4BF),
        listOf(Color(0xFF2C1E0B), Color(0xFF1F163A), Color(0xFF0B0D18)) to Color(0xFFFBBF24)
    )
    val (gradStops, accent) = slideThemes[slide]

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = Color.Transparent,
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(gradStops))
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(
                        color = accent.copy(alpha = 0.10f),
                        radius = size.width * 0.42f,
                        center = Offset(size.width * 0.85f, size.height * 0.16f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    val ribbon = Path().apply {
                        moveTo(0f, size.height * 0.85f)
                        cubicTo(size.width * 0.35f, size.height * 0.72f, size.width * 0.70f, size.height * 0.96f, size.width, size.height * 0.78f)
                    }
                    drawPath(ribbon, color = accent.copy(alpha = 0.22f), style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
                }

                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0..3) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(if (i <= slide) accent else Color.White.copy(alpha = 0.22f))
                                    .clickable { slide = i }
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }

                    AnimatedContent(
                        targetState = slide,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                        label = "wrappedSlide"
                    ) { idx ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            when (idx) {
                                0 -> {
                                    Text("TRUEWAVE WRAPPED", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
                                    Text("${stats.totalCalls} Calls Screen-Ready", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(
                                        "${stats.talkMinutes} minutes of real conversations and ${stats.spamDodged} spam interruptions kept away (~${stats.minutesSaved} mins reclaimed).",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFE2E8F0)
                                    )
                                }
                                1 -> {
                                    Text("YOUR CALLING RHYTHM", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
                                    Text(stats.peakPeriodTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(stats.peakWindowSub, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE2E8F0))
                                }
                                2 -> {
                                    Text("FREQUENT CIRCLES", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
                                    Text(stats.topCaller, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(
                                        "Top recurring caller · Most traffic routed via ${stats.topCarrier}.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFE2E8F0)
                                    )
                                }
                                else -> {
                                    Text("PRIVACY & CLARITY SCORE", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
                                    Text("${stats.clarityPercent}% Caller Clarity", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(
                                        "Zero ads. Zero contact-book uploads. 100% encrypted & evaluated locally on your phone.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFE2E8F0)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { if (slide > 0) slide-- },
                            enabled = slide > 0
                        ) {
                            Text("Previous", color = if (slide > 0) Color.White else Color.White.copy(alpha = 0.3f))
                        }
                        Button(
                            onClick = { if (slide < 3) slide++ else onDismiss() },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF090D16))
                        ) {
                            Text(if (slide < 3) "Next" else "Done", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProtectionBentoInsights(
    insights: List<CallInsightEntity>,
    demoMode: Boolean,
    activeRules: Int
) {
    val style = LocalTrueWaveThemeStyle.current
    val screened = if (insights.isNotEmpty()) insights.size else if (demoMode) 28 else 0
    val blocked = if (insights.isNotEmpty()) insights.count { it.wasBlocked } else if (demoMode) 9 else 0
    val cacheHits = if (insights.isNotEmpty()) insights.count { it.wasCacheHit } else if (demoMode) 24 else 0
    val cacheRate = if (screened > 0) (cacheHits * 100f / screened).toInt() else 100

    val weeklySeries = remember(insights, demoMode) {
        if (insights.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val dayMs = 86_400_000L
            (6 downTo 0).map { d ->
                val start = now - (d + 1) * dayMs
                val end = now - d * dayMs
                insights.count { it.timestampMs in start..end }
            }
        } else if (demoMode) {
            listOf(3, 5, 2, 7, 4, 6, 8)
        } else {
            listOf(0, 1, 0, 2, 1, 2, 1)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 2x2 Bento Stat Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BentoMetricTile(
                label = "Screened",
                value = screened.toString(),
                accent = MaterialTheme.colorScheme.primary,
                icon = Icons.Rounded.PhoneInTalk,
                modifier = Modifier.weight(1f)
            )
            BentoMetricTile(
                label = "Blocked",
                value = blocked.toString(),
                accent = style.semantic.spamAccent,
                icon = Icons.Rounded.Block,
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BentoMetricTile(
                label = "Cache Hit",
                value = "$cacheRate%",
                accent = style.semantic.safeAccent,
                icon = Icons.Rounded.Bolt,
                modifier = Modifier.weight(1f)
            )
            BentoMetricTile(
                label = "Custom Rules",
                value = activeRules.toString(),
                accent = Color(0xFF8B5CF6),
                icon = Icons.AutoMirrored.Rounded.Rule,
                modifier = Modifier.weight(1f)
            )
        }

        TrueWaveCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("7-Day Call Activity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("100% On-Device", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                BezierInsightChart(
                    values = weeklySeries,
                    lineColor = MaterialTheme.colorScheme.primary,
                    accentPointColor = style.semantic.spamAccent
                )
            }
        }
    }
}

@Composable
private fun BentoMetricTile(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    TrueWaveCard(modifier = modifier) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsIconBadge(icon = icon, badgeColor = accent)
            Column {
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ShieldGroupedSwitch(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsIconBadge(icon = icon, badgeColor = badgeColor)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AddRuleDialog(
    validateRegex: (String) -> Boolean,
    onDismiss: () -> Unit,
    onSave: (String, RuleMatchType, RuleAction, String) -> Unit
) {
    var pattern by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var matchType by remember { mutableStateOf(RuleMatchType.PREFIX) }
    var action by remember { mutableStateOf(RuleAction.BLOCK) }
    val regexInvalid = matchType == RuleMatchType.REGEX && pattern.isNotBlank() && !validateRegex(pattern)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Screening Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Pattern (e.g. +91140 or ^\\+9180.*)") },
                    isError = regexInvalid,
                    supportingText = if (regexInvalid) { { Text("Invalid regular expression") } } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Rule Label (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Match Type", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(RuleMatchType.PREFIX, RuleMatchType.EXACT, RuleMatchType.WILDCARD, RuleMatchType.REGEX).forEach { type ->
                        FilterChip(
                            selected = matchType == type,
                            onClick = { matchType = type },
                            label = { Text(type.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Action", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RuleAction.entries.forEach { act ->
                        FilterChip(
                            selected = action == act,
                            onClick = { action = act },
                            label = { Text(act.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(pattern, matchType, action, label) },
                enabled = pattern.isNotBlank() && !regexInvalid
            ) { Text("Save Rule") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun QuietHoursDialog(
    startMinute: Int,
    endMinute: Int,
    blockNonVip: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Boolean) -> Unit
) {
    var startHour by remember { mutableIntStateOf(startMinute / 60) }
    var endHour by remember { mutableIntStateOf(endMinute / 60) }
    var nonVip by remember { mutableStateOf(blockNonVip) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quiet Hours Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Start Hour: ${formatMinuteOfDay(startHour * 60)}")
                Slider(value = startHour.toFloat(), onValueChange = { startHour = it.toInt() }, valueRange = 0f..23f, steps = 22)
                Text("End Hour: ${formatMinuteOfDay(endHour * 60)}")
                Slider(value = endHour.toFloat(), onValueChange = { endHour = it.toInt() }, valueRange = 0f..23f, steps = 22)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Block all non-VIP calls", modifier = Modifier.weight(1f))
                    Switch(checked = nonVip, onCheckedChange = { nonVip = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(startHour * 60, endHour * 60, nonVip) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatMinuteOfDay(minute: Int): String {
    val h = (minute / 60) % 24
    val m = minute % 60
    val amPm = if (h < 12) "AM" else "PM"
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return String.format(Locale.getDefault(), "%d:%02d %s", h12, m, amPm)
}
