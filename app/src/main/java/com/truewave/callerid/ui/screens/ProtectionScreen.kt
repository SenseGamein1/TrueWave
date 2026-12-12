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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Rule
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.truewave.callerid.data.local.CallInsightEntity
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.RuleAction
import com.truewave.callerid.domain.model.RuleMatchType
import com.truewave.callerid.ui.MainViewModel
import com.truewave.callerid.ui.components.TrueWaveCard
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ProtectionScreen(
    viewModel: MainViewModel,
    settings: TrueWaveSettings,
    modifier: Modifier = Modifier
) {
    val rules by viewModel.rules.collectAsState()
    val blockedTags by viewModel.blockedTags.collectAsState()
    val vipTags by viewModel.vipTags.collectAsState()
    val insights by viewModel.insights.collectAsState()
    val blockedLog by viewModel.blockedLog.collectAsState()

    var showAddRuleDialog by remember { mutableStateOf(false) }
    var showQuietHoursDialog by remember { mutableStateOf(false) }
    var selectedSection by remember { mutableIntStateOf(0) } // 0=Shields, 1=Rules, 2=Lists & Log

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let { viewModel.exportCommunitySpamCsv(it) } }

    val importSpamLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importCommunitySpamUri(it) } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Spam Protection",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Block Spam Calls Hero Card
        item {
            val active = settings.masterSpamShieldEnabled
            val style = LocalTrueWaveThemeStyle.current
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
            val heroBrush = if (style.useGradients && active) {
                Brush.linearGradient(listOf(heroStart, heroEnd))
            } else null
            val heroTint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            TrueWaveCard(
                containerColor = heroStart,
                backgroundBrush = heroBrush,
                borderColor = if (active) heroTint.copy(alpha = 0.42f) else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(modifier = Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(color = heroTint.copy(alpha = 0.14f))
                                drawCircle(
                                    color = heroTint.copy(alpha = 0.35f),
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                            }
                            Icon(
                                imageVector = if (active) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = heroTint
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (active) "Block Spam Calls: ON" else "Block Spam Calls: OFF",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (active) {
                                    "Blocking spammers ≥${settings.spamScoreThreshold}/10 • ${rules.count { it.enabled }} active rules"
                                } else {
                                    "Caller ID stays active • Turn on anytime to auto-block spam"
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
                        listOf(
                            8 to "Relaxed (8+)",
                            6 to "Balanced (6+)",
                            4 to "Strict (4+)"
                        ).forEach { (thresh, label) ->
                            FilterChip(
                                selected = settings.spamScoreThreshold == thresh,
                                onClick = { viewModel.updateSettings { it.copy(spamScoreThreshold = thresh) } },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        // Pure Compose Canvas Call & Spam Insights Card
        item {
            CallInsightsCard(insights = insights, demoMode = settings.demoModeEnabled)
        }

        // Section Tabs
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
                    TrueWaveCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ShieldToggleRow(
                                title = "Auto-Reject Top Spammers",
                                subtitle = "Reject calls scoring ≥${settings.spamScoreThreshold}/10",
                                checked = settings.autoRejectTopSpammers,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoRejectTopSpammers = v) } }
                            )
                            ShieldToggleRow(
                                title = "Auto-Silence Suspected Spam",
                                subtitle = "Mute ringtone for mid-risk telemarketers",
                                checked = settings.autoSilenceSuspectedSpam,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(autoSilenceSuspectedSpam = v) } }
                            )
                            ShieldToggleRow(
                                title = "Indian +91140* Telemarketer Shield",
                                subtitle = "Offline TRAI 140 promo auto-block (+91160* kept safe)",
                                checked = settings.indianTelemarketer140Shield,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(indianTelemarketer140Shield = v) } }
                            )
                            ShieldToggleRow(
                                title = "Block Private / Hidden Numbers",
                                subtitle = "Reject calls with withheld caller ID",
                                checked = settings.blockPrivateHiddenNumbers,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(blockPrivateHiddenNumbers = v) } }
                            )
                            ShieldToggleRow(
                                title = "Block International Numbers",
                                subtitle = "Block calls outside ${settings.defaultCountryCode}",
                                checked = settings.blockForeignNumbers,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(blockForeignNumbers = v) } }
                            )
                            ShieldToggleRow(
                                title = "Neighbor Spoofing Blocker",
                                subtitle = "Flag numbers mimicking your first 6 digits",
                                checked = settings.blockNeighborSpoofing,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(blockNeighborSpoofing = v) } }
                            )
                            ShieldToggleRow(
                                title = "Strict Focus Mode",
                                subtitle = "Block all callers not saved in Contacts or VIP",
                                checked = settings.strictFocusMode,
                                onCheckedChange = { v -> viewModel.updateSettings { it.copy(strictFocusMode = v) } }
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Scheduled Quiet Hours", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    val startStr = formatMinuteOfDay(settings.quietHoursStartMinute)
                                    val endStr = formatMinuteOfDay(settings.quietHoursEndMinute)
                                    Text(
                                        text = if (settings.quietHoursEnabled) "$startStr – $endStr (VIP allowed)" else "Off • Tap Schedule to set hours",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { showQuietHoursDialog = true }) { Text("Schedule") }
                                    Switch(
                                        checked = settings.quietHoursEnabled,
                                        onCheckedChange = { v -> viewModel.updateSettings { it.copy(quietHoursEnabled = v) } }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showAddRuleDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Rule")
                        }
                        FilledTonalButton(
                            onClick = { importSpamLauncher.launch(arrayOf("text/*", "application/json")) },
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.FileUpload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import")
                        }
                        FilledTonalButton(
                            onClick = { exportCsvLauncher.launch("truewave-spam-list.csv") },
                            shape = RoundedCornerShape(18.dp)
                        ) {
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
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Rule, null, modifier = Modifier.size(34.dp))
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
                    items(rules, key = { it.id }) { rule ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rule.label.ifBlank { rule.pattern },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${rule.matchType} • ${rule.pattern} • ${rule.action}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { viewModel.toggleRule(rule.id, it) }
                                )
                                IconButton(onClick = { viewModel.deleteRule(rule.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, "Delete")
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    Text("VIP Allowlist (${vipTags.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (vipTags.isEmpty()) {
                    item {
                        Text(
                            "No VIP numbers added yet. Open any caller profile to mark them VIP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(vipTags, key = { "vip_${it.normalizedNumber}" }) { tag ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(tag.customNickname.ifBlank { tag.normalizedNumber }, fontWeight = FontWeight.SemiBold)
                                    Text(tag.normalizedNumber, style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = { viewModel.saveCustomTag(tag.normalizedNumber, isVip = false) }) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Blocked Numbers (${blockedTags.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (blockedTags.isEmpty()) {
                    item {
                        Text(
                            "No individually blocked numbers yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(blockedTags, key = { "blk_${it.normalizedNumber}" }) { tag ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(tag.customNickname.ifBlank { tag.normalizedNumber }, fontWeight = FontWeight.SemiBold)
                                    Text(tag.normalizedNumber, style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = { viewModel.saveCustomTag(tag.normalizedNumber, isBlocked = false) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Auto-Blocked Call Log (${blockedLog.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                items(blockedLog.take(25), key = { "log_${it.id}" }) { log ->
                    val ts = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(log.timestampMs))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.displayLabel.ifBlank { log.normalizedNumber }, fontWeight = FontWeight.SemiBold)
                                Text("${log.reason.ifBlank { "Spam" }} • $ts", style = MaterialTheme.typography.bodySmall)
                            }
                            Icon(Icons.Rounded.Block, null, tint = MaterialTheme.colorScheme.error)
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
private fun CallInsightsCard(
    insights: List<CallInsightEntity>,
    demoMode: Boolean
) {
    val screened = if (insights.isNotEmpty()) insights.size else if (demoMode) 28 else 0
    val blocked = if (insights.isNotEmpty()) insights.count { it.wasBlocked } else if (demoMode) 9 else 0
    val cacheHits = if (insights.isNotEmpty()) insights.count { it.wasCacheHit } else if (demoMode) 24 else 0
    val cacheRate = if (screened > 0) (cacheHits * 100f / screened).toInt() else 100

    val weeklyBars = remember(insights, demoMode) {
        if (insights.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val dayMs = 86_400_000L
            (6 downTo 0).map { d ->
                val start = now - (d + 1) * dayMs
                val end = now - d * dayMs
                insights.count { it.timestampMs in start..end }.coerceAtLeast(1)
            }
        } else if (demoMode) {
            listOf(3, 5, 2, 7, 4, 6, 8)
        } else {
            listOf(0, 0, 0, 0, 0, 0, 0)
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    TrueWaveCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Call & Spam Insights", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("100% Local", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Pure Compose Canvas Ring Gauge for Cache Hit Rate
                val style = LocalTrueWaveThemeStyle.current
                val animatedSweep by animateFloatAsState(
                    targetValue = 3.6f * cacheRate,
                    animationSpec = if (style.ultraLite) snap() else tween(600, easing = FastOutSlowInEasing),
                    label = "ringSweep"
                )
                Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 7.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = primary,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$cacheRate%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Hit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        InsightStat("Screened", screened.toString())
                        InsightStat("Blocked", blocked.toString())
                        InsightStat("Speed", "<5ms")
                    }
                    // Pure Compose Canvas 7-day rounded activity bars
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                    ) {
                        val maxVal = (weeklyBars.maxOrNull() ?: 1).coerceAtLeast(1)
                        val count = weeklyBars.size
                        val spacing = 10.dp.toPx()
                        val barWidth = ((size.width - spacing * (count - 1)) / count).coerceAtLeast(5f)
                        weeklyBars.forEachIndexed { idx, value ->
                            val ratio = value.toFloat() / maxVal.toFloat()
                            val barH = (size.height * ratio).coerceAtLeast(6.dp.toPx())
                            val x = idx * (barWidth + spacing)
                            // Subtle track behind bar
                            drawRoundRect(
                                color = trackColor.copy(alpha = 0.5f),
                                topLeft = Offset(x, 0f),
                                size = Size(barWidth, size.height),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                            drawRoundRect(
                                color = if (idx == count - 1) errorColor else primary,
                                topLeft = Offset(x, size.height - barH),
                                size = Size(barWidth, barH),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                            Text(day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightStat(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ShieldToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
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
                Slider(
                    value = startHour.toFloat(),
                    onValueChange = { startHour = it.toInt() },
                    valueRange = 0f..23f,
                    steps = 22
                )
                Text("End Hour: ${formatMinuteOfDay(endHour * 60)}")
                Slider(
                    value = endHour.toFloat(),
                    onValueChange = { endHour = it.toInt() },
                    valueRange = 0f..23f,
                    steps = 22
                )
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
