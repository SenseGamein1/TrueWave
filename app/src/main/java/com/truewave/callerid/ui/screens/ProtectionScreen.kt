package com.truewave.callerid.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Rule
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.truewave.callerid.data.local.CallInsightEntity
import com.truewave.callerid.data.settings.TrueWaveSettings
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

    var showAddRuleDialog by remember { mutableStateOf(false) }
    var showQuietHoursDialog by remember { mutableStateOf(false) }
    var selectedSection by remember { mutableIntStateOf(0) }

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
                            icon = Icons.Rounded.VolumeOff,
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
