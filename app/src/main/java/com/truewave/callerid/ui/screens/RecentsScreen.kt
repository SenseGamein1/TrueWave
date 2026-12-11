package com.truewave.callerid.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.ui.MainViewModel
import com.truewave.callerid.ui.PermissionHealth
import com.truewave.callerid.ui.RecentsFilter
import com.truewave.callerid.ui.components.CallerAvatar
import com.truewave.callerid.ui.components.TrueWaveCard
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import com.truewave.callerid.util.PhoneNormalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecentsScreen(
    viewModel: MainViewModel,
    settings: TrueWaveSettings,
    permissionHealth: PermissionHealth,
    onRequestCallLogPermission: () -> Unit,
    onNavigateToProtection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val recents by viewModel.recents.collectAsState()
    val filter by viewModel.recentsFilter.collectAsState()
    val isBatch by viewModel.isBatchLookingUp.collectAsState()

    val filtered = remember(recents, filter, settings.spamScoreThreshold) {
        recents.filter { item ->
            val p = item.profile
            when (filter) {
                RecentsFilter.ALL -> true
                RecentsFilter.MISSED -> item.direction == CallDirection.MISSED
                RecentsFilter.INCOMING -> item.direction == CallDirection.INCOMING
                RecentsFilter.OUTGOING -> item.direction == CallDirection.OUTGOING
                RecentsFilter.SPAM -> (p?.spamScore ?: 0) >= settings.spamScoreThreshold ||
                    p?.verdict == SpamVerdict.HIGH_RISK_SPAM || p?.verdict == SpamVerdict.SUSPECTED_SPAM
                RecentsFilter.UNKNOWN -> item.contactName.isNullOrBlank() &&
                    (p == null || p.source == LookupSource.UNKNOWN || p.source == LookupSource.OFFLINE_RULE)
                RecentsFilter.BLOCKED -> p?.isBlocked == true || item.direction == CallDirection.REJECTED
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Header + Signal Wave Character Motif + Batch Lookup
        val style = LocalTrueWaveThemeStyle.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!style.isBasicLightweight) {
                    val waveColor = MaterialTheme.colorScheme.primary
                    Surface(
                        shape = style.pillShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                            val w = size.width
                            val h = size.height
                            val path = Path().apply {
                                moveTo(0f, h * 0.55f)
                                lineTo(w * 0.24f, h * 0.55f)
                                lineTo(w * 0.40f, h * 0.18f)
                                lineTo(w * 0.56f, h * 0.85f)
                                lineTo(w * 0.72f, h * 0.32f)
                                lineTo(w * 0.84f, h * 0.55f)
                                lineTo(w, h * 0.55f)
                            }
                            drawPath(
                                path = path,
                                color = waveColor,
                                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                }
                Column {
                    Text(
                        text = "TrueWave",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (settings.masterSpamShieldEnabled) {
                            "${style.character.label} • Shield On"
                        } else {
                            "Shield Paused"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (settings.masterSpamShieldEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = { viewModel.batchLookupUnknowns() },
                    enabled = !isBatch,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    if (isBatch) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.TravelExplore, null, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBatch) "Scanning..." else "Batch Lookup", style = MaterialTheme.typography.labelMedium)
                }

                IconButton(onClick = onNavigateToProtection) {
                    Icon(
                        imageVector = if (settings.masterSpamShieldEnabled) Icons.Rounded.VerifiedUser else Icons.Rounded.GppMaybe,
                        contentDescription = "Spam Shield",
                        tint = if (settings.masterSpamShieldEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RecentsFilter.entries.forEach { entry ->
                FilterChip(
                    selected = filter == entry,
                    onClick = { viewModel.setRecentsFilter(entry) },
                    label = { Text(entry.label) }
                )
            }
        }

        // Permission Card if Call Log not granted
        if (!permissionHealth.callLog) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Call Log Access Needed",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (settings.demoModeEnabled) "Showing Demo callers below. Grant Call Log to enrich your real history." else "Grant Call Log permission to display and identify recent callers.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(onClick = onRequestCallLogPermission) {
                        Text("Grant")
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Call, null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("No calls match this filter", style = MaterialTheme.typography.titleMedium)
                    Text("Try switching to All or searching any number.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = filtered,
                    key = { "${it.id}_${it.normalizedNumber}" }
                ) { item ->
                    RecentCallRow(
                        item = item,
                        settings = settings,
                        onClick = { viewModel.openCallDetail(item) },
                        onLookupClick = { viewModel.lookupSingleRecent(item) },
                        onCallClick = { viewModel.dialNumber(item.normalizedNumber.ifBlank { item.rawNumber }) },
                        onWhatsAppClick = { viewModel.openWhatsApp(item.normalizedNumber.ifBlank { item.rawNumber }) },
                        onBlockClick = {
                            val num = item.normalizedNumber.ifBlank { item.rawNumber }
                            val currentlyBlocked = item.profile?.isBlocked == true
                            viewModel.saveCustomTag(number = num, isBlocked = !currentlyBlocked)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentCallRow(
    item: RecentCallItem,
    settings: TrueWaveSettings,
    onClick: () -> Unit,
    onLookupClick: () -> Unit,
    onCallClick: () -> Unit,
    onWhatsAppClick: () -> Unit,
    onBlockClick: () -> Unit
) {
    val profile = item.profile
    val isSpam = profile?.isBlocked == true ||
        item.direction == CallDirection.REJECTED ||
        (profile?.spamScore ?: 0) >= settings.spamScoreThreshold
    val isSuspected = !isSpam && (profile?.spamScore ?: 0) >= 4
    val isVerified = profile?.isVerified == true || profile?.isBusiness == true

    val style = LocalTrueWaveThemeStyle.current
    val cardColor = when {
        isSpam -> style.semantic.spamContainer
        isSuspected -> style.semantic.suspectContainer
        style.surfaceStyle == SurfaceStyle.OUTLINED || style.isBasicLightweight -> MaterialTheme.colorScheme.surface
        style.surfaceStyle == SurfaceStyle.ELEVATED -> MaterialTheme.colorScheme.surfaceContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = when {
        isSpam -> BorderStroke(0.9.dp, style.semantic.spamAccent.copy(alpha = 0.35f))
        isSuspected -> BorderStroke(0.9.dp, style.semantic.suspectAccent.copy(alpha = 0.35f))
        style.surfaceStyle == SurfaceStyle.OUTLINED || style.isBasicLightweight ->
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        style.character == ThemeCharacter.NEO_MINIMAL ->
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        else -> BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f))
    }
    val textColor = when {
        isSpam -> style.semantic.onSpamContainer
        isSuspected -> style.semantic.onSuspectContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val badgeAccent = when {
        isSpam -> style.semantic.spamAccent
        isSuspected -> style.semantic.suspectAccent
        else -> MaterialTheme.colorScheme.primary
    }

    val displayName = profile?.displayName?.takeIf { it.isNotBlank() }
        ?: item.contactName?.takeIf { it.isNotBlank() }
        ?: PhoneNormalizer.formatDisplay(item.normalizedNumber.ifBlank { item.rawNumber })

    val isUnresolved = item.contactName.isNullOrBlank() &&
        (profile == null || profile.source == LookupSource.UNKNOWN)

    val timeLabel = remember(item.timestampMs) {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(item.timestampMs))
    }

    Surface(
        shape = style.cardShape,
        color = cardColor,
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onBlockClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = settings.listDensity.verticalPaddingDp.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CallerAvatar(
                displayName = displayName,
                isSpam = isSpam,
                isVerified = isVerified,
                direction = item.direction,
                tint = textColor,
                size = 44.dp
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isVerified) {
                        Icon(Icons.Rounded.Verified, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                    if (item.simSlot > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = textColor.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "SIM ${item.simSlot}",
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                val subParts = buildList {
                    add(item.direction.label)
                    if (item.durationSec > 0) add("${item.durationSec}s")
                    add(timeLabel)
                    if (profile?.carrier?.isNotBlank() == true) add(profile.carrier)
                }
                Text(
                    text = subParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = textColor.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (profile != null && (isSpam || isSuspected || profile.tags.isNotEmpty() || profile.customNote.isNotBlank())) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isSpam || isSuspected) {
                            Surface(shape = style.pillShape, color = badgeAccent.copy(alpha = 0.16f)) {
                                Text(
                                    text = "Spam ${profile.spamScore}/10",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeAccent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        profile.tags.firstOrNull()?.let { tag ->
                            Surface(shape = style.pillShape, color = textColor.copy(alpha = 0.10f)) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor.copy(alpha = 0.9f),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isUnresolved && item.normalizedNumber.isNotBlank()) {
                FilledTonalButton(
                    onClick = onLookupClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Lookup", style = MaterialTheme.typography.labelSmall)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onWhatsAppClick, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, "WhatsApp", tint = textColor.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onCallClick, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Call, "Call", tint = textColor, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
