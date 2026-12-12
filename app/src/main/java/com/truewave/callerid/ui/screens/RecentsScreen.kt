package com.truewave.callerid.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.ui.MainViewModel
import com.truewave.callerid.ui.PermissionHealth
import com.truewave.callerid.ui.RecentsFilter
import com.truewave.callerid.ui.components.CallerAvatar
import com.truewave.callerid.ui.components.GroupedInsetDivider
import com.truewave.callerid.ui.components.TrueWaveCard
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import com.truewave.callerid.util.PhoneNormalizer
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun RecentsScreen(
    viewModel: MainViewModel,
    settings: TrueWaveSettings,
    permissionHealth: PermissionHealth,
    onRequestCallLogPermission: () -> Unit,
    onNavigateToProtection: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalTrueWaveThemeStyle.current
    val recents by viewModel.recents.collectAsState()
    val filter by viewModel.recentsFilter.collectAsState()
    val isBatch by viewModel.isBatchLookingUp.collectAsState()

    val counts = remember(recents, settings.spamScoreThreshold) {
        RecentsFilter.entries.associateWith { f ->
            recents.count { item ->
                val p = item.profile
                when (f) {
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
    }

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

    val groupedByDay = remember(filtered) {
        val calNow = Calendar.getInstance()
        val todayDay = calNow.get(Calendar.DAY_OF_YEAR)
        val todayYear = calNow.get(Calendar.YEAR)
        calNow.add(Calendar.DAY_OF_YEAR, -1)
        val yestDay = calNow.get(Calendar.DAY_OF_YEAR)
        val yestYear = calNow.get(Calendar.YEAR)

        filtered.groupBy { item ->
            val c = Calendar.getInstance().apply { timeInMillis = item.timestampMs }
            val d = c.get(Calendar.DAY_OF_YEAR)
            val y = c.get(Calendar.YEAR)
            when {
                y == todayYear && d == todayDay -> "Today"
                y == yestYear && d == yestDay -> "Yesterday"
                else -> "Earlier"
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Editorial Apple-inspired Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Recents",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (settings.masterSpamShieldEnabled) "Spam Blocking Active" else "Caller ID Active",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (settings.masterSpamShieldEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = { if (!isBatch) viewModel.batchLookupUnknowns() },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isBatch) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.TravelExplore, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                                Text(if (isBatch) "Scanning" else "Scan", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Surface(
                            onClick = onNavigateToProtection,
                            shape = CircleShape,
                            color = if (settings.masterSpamShieldEnabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (settings.masterSpamShieldEnabled) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield,
                                    contentDescription = "Shield",
                                    tint = if (settings.masterSpamShieldEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Sleek Pill Filters
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RecentsFilter.entries.forEach { entry ->
                        val selected = filter == entry
                        val count = counts[entry] ?: 0
                        val label = if (count > 0 && entry != RecentsFilter.ALL) "${entry.label} · $count" else entry.label
                        Surface(
                            onClick = { viewModel.setRecentsFilter(entry) },
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = if (selected) null else BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Permission Banner if Call Log missing
            if (!permissionHealth.callLog) {
                item {
                    TrueWaveCard(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Allow Call Log Access", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Display your calls with contact photos and live spam tags.", style = MaterialTheme.typography.bodySmall)
                            }
                            Button(onClick = onRequestCallLogPermission, shape = CircleShape) {
                                Text("Allow")
                            }
                        }
                    }
                }
            }

            // Non-blocking Connect Caller ID Key banner in real user mode
            if (settings.truecallerInstallationId.isBlank() && !settings.demoModeEnabled && !settings.tokenBannerDismissed) {
                item {
                    TrueWaveCard(
                        backgroundBrush = if (style.useGradients) {
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.38f)
                                )
                            )
                        } else null,
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Key, null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Connect Live Caller ID", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Add your Truecaller key or webhook in Settings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FilledTonalButton(onClick = onNavigateToSettings, shape = CircleShape) {
                                Text("Setup")
                            }
                            IconButton(
                                onClick = { viewModel.updateSettings { it.copy(tokenBannerDismissed = true) } },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.Close, "Dismiss", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    TrueWaveCard(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Call, null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("No Calls Here", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Try switching filters or tap the dialpad button to look up any number.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                groupedByDay.forEach { (sectionTitle, dayItems) ->
                    item(key = "header_$sectionTitle") {
                        Text(
                            text = sectionTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                        )
                    }
                    item(key = "group_$sectionTitle") {
                        Surface(
                            shape = style.cardShape,
                            color = when (style.surfaceStyle) {
                                SurfaceStyle.OUTLINED -> MaterialTheme.colorScheme.surface
                                SurfaceStyle.ELEVATED -> MaterialTheme.colorScheme.surfaceContainer
                                SurfaceStyle.TONAL -> MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (style.surfaceStyle == SurfaceStyle.OUTLINED || style.isBasicLightweight) 1.dp else 0.75.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                dayItems.forEachIndexed { idx, item ->
                                    val targetNum = item.normalizedNumber.ifBlank { item.rawNumber }
                                    val dismissState = rememberSwipeToDismissBoxState(
                                        confirmValueChange = { value ->
                                            when (value) {
                                                SwipeToDismissBoxValue.StartToEnd -> if (targetNum.isNotBlank()) viewModel.dialNumber(targetNum)
                                                SwipeToDismissBoxValue.EndToStart -> if (targetNum.isNotBlank()) viewModel.openWhatsApp(targetNum)
                                                SwipeToDismissBoxValue.Settled -> Unit
                                            }
                                            false
                                        }
                                    )
                                    SwipeToDismissBox(
                                        state = dismissState,
                                        backgroundContent = {
                                            val dir = dismissState.dismissDirection
                                            val bg = when (dir) {
                                                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                                                SwipeToDismissBoxValue.EndToStart -> Color(0xFF064E3B)
                                                else -> Color.Transparent
                                            }
                                            Surface(color = bg, modifier = Modifier.fillMaxSize()) {
                                                Row(
                                                    modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = if (dir == SwipeToDismissBoxValue.StartToEnd) Arrangement.Start else Arrangement.End
                                                ) {
                                                    if (dir == SwipeToDismissBoxValue.StartToEnd) {
                                                        Icon(Icons.Rounded.Call, "Call", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                                    } else if (dir == SwipeToDismissBoxValue.EndToStart) {
                                                        Icon(Icons.AutoMirrored.Rounded.Chat, "WhatsApp", tint = Color(0xFFA7F3D0))
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        RecentCallRow(
                                            item = item,
                                            settings = settings,
                                            onClick = { viewModel.openCallDetail(item) },
                                            onLookupClick = { viewModel.lookupSingleRecent(item) },
                                            onBlockClick = {
                                                val currentlyBlocked = item.profile?.isBlocked == true
                                                viewModel.saveCustomTag(number = targetNum, isBlocked = !currentlyBlocked)
                                            }
                                        )
                                    }
                                    if (idx < dayItems.lastIndex) {
                                        GroupedInsetDivider(startIndent = 76.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Lookup Floating Action Orb
        FloatingActionButton(
            onClick = onNavigateToSearch,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 92.dp)
        ) {
            Icon(Icons.Rounded.Dialpad, "Quick Lookup")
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
    onBlockClick: () -> Unit
) {
    val profile = item.profile
    val style = LocalTrueWaveThemeStyle.current
    val isSpam = profile?.isBlocked == true ||
        item.direction == CallDirection.REJECTED ||
        (profile?.spamScore ?: 0) >= settings.spamScoreThreshold
    val isSuspected = !isSpam && (profile?.spamScore ?: 0) >= 4
    val isVerified = profile?.isVerified == true || profile?.isBusiness == true

    val titleColor = when {
        isSpam -> style.semantic.spamAccent
        item.direction == CallDirection.MISSED -> style.semantic.spamAccent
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
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(item.timestampMs))
    }
    val resolvedPhoto = item.contactPhotoUri ?: profile?.avatarUrl?.takeIf { it.isNotBlank() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onBlockClick)
            .padding(horizontal = 14.dp, vertical = settings.listDensity.verticalPaddingDp.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CallerAvatar(
            displayName = displayName,
            isSpam = isSpam,
            isVerified = isVerified,
            photoUri = resolvedPhoto,
            direction = item.direction,
            tint = badgeAccent,
            size = 48.dp
        )

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (item.simSlot > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = "S${item.simSlot}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = when (item.direction) {
                        CallDirection.MISSED -> Icons.AutoMirrored.Rounded.CallMissed
                        CallDirection.OUTGOING -> Icons.AutoMirrored.Rounded.CallMade
                        CallDirection.REJECTED -> Icons.Rounded.Block
                        else -> Icons.AutoMirrored.Rounded.CallReceived
                    },
                    contentDescription = null,
                    tint = if (item.direction == CallDirection.MISSED || isSpam) style.semantic.spamAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                val meta = buildList {
                    add(item.direction.label)
                    if (item.durationSec > 0) add("${item.durationSec}s")
                    if (profile?.carrier?.isNotBlank() == true) add(profile.carrier)
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSpam || isSuspected || profile?.tags?.isNotEmpty() == true) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                    if (isSpam || isSuspected) {
                        Surface(shape = CircleShape, color = badgeAccent.copy(alpha = 0.14f)) {
                            Text(
                                text = "Spam ${profile?.spamScore ?: 0}/10",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeAccent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    profile?.tags?.firstOrNull()?.let { tag ->
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isUnresolved && item.normalizedNumber.isNotBlank()) {
                Surface(
                    onClick = onLookupClick,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Identify",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "Details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
