package com.truewave.callerid.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import com.truewave.callerid.util.PhoneNormalizer

@Composable
fun CallerProfileCard(
    profile: CallerProfile,
    spamThreshold: Int,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onTelegram: () -> Unit,
    onSms: () -> Unit,
    onSave: () -> Unit,
    onCopy: () -> Unit,
    onToggleBlock: () -> Unit,
    onToggleVip: () -> Unit,
    onToggleSpamOverride: (Boolean) -> Unit,
    onSaveNote: (nickname: String, note: String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSpam = profile.isBlocked || profile.spamScore >= spamThreshold || profile.verdict == SpamVerdict.HIGH_RISK_SPAM
    val isSuspected = !isSpam && (profile.spamScore >= 4 || profile.verdict == SpamVerdict.SUSPECTED_SPAM)
    val isBusiness = profile.isVerified || profile.isBusiness

    val style = LocalTrueWaveThemeStyle.current
    val containerColor = when {
        isSpam -> style.semantic.spamContainer
        isSuspected -> style.semantic.suspectContainer
        isBusiness -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (style.isDark) 0.55f else 0.72f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when {
        isSpam -> style.semantic.onSpamContainer
        isSuspected -> style.semantic.onSuspectContainer
        isBusiness -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val accentTint = when {
        isSpam -> style.semantic.spamAccent
        isSuspected -> style.semantic.suspectAccent
        else -> MaterialTheme.colorScheme.primary
    }

    var showNoteDialog by remember { mutableStateOf(false) }
    val border = BorderStroke(
        width = if (style.surfaceStyle == SurfaceStyle.OUTLINED || style.isBasicLightweight) 1.dp else 0.85.dp,
        color = when {
            isSpam -> style.semantic.spamAccent.copy(alpha = 0.35f)
            isSuspected -> style.semantic.suspectAccent.copy(alpha = 0.35f)
            isBusiness -> MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        }
    )

    Surface(
        shape = style.cardShape,
        color = containerColor,
        border = border,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CallerAvatar(
                    displayName = profile.displayName,
                    isSpam = isSpam,
                    isVerified = isBusiness,
                    tint = contentColor,
                    size = 52.dp
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = contentColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (profile.isVerified) {
                            Icon(Icons.Rounded.Verified, "Verified", tint = contentColor, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (profile.altName.isNotBlank()) {
                        Text(
                            text = profile.altName,
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.85f)
                        )
                    }
                    Text(
                        text = PhoneNormalizer.formatDisplay(profile.normalizedNumber),
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor.copy(alpha = 0.85f)
                    )
                }

                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, "Re-fetch", tint = contentColor)
                }
            }

            // Carrier, Region, Source Badges
            val metaChips = buildList {
                if (profile.carrier.isNotBlank()) add(profile.carrier)
                if (profile.region.isNotBlank()) add(profile.region)
                if (profile.numberType != NumberType.UNKNOWN) add(profile.numberType.label)
                add(profile.source.label)
            }
            FlowRowCompat(items = metaChips, tint = contentColor)

            // Spam Risk Gauge
            if (profile.spamScore > 0 || isSpam || isSuspected) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${profile.verdict.label} • Risk ${profile.spamScore}/10",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = accentTint
                            )
                            if (profile.spamReportsCount > 0) {
                                Text(
                                    text = "${profile.spamReportsCount} reports",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = contentColor.copy(alpha = 0.8f)
                                )
                            }
                        }
                        SpamRiskBar(
                            score = profile.spamScore,
                            barColor = accentTint,
                            trackColor = contentColor.copy(alpha = 0.16f)
                        )
                }
            }

            if (profile.customNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = contentColor.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = "Note: ${profile.customNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Primary Quick Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionPill(Icons.Rounded.Call, "Call", onCall, contentColor, Modifier.weight(1f))
                ActionPill(Icons.AutoMirrored.Rounded.Chat, "WhatsApp", onWhatsApp, contentColor, Modifier.weight(1f))
                ActionPill(Icons.AutoMirrored.Rounded.Send, "Telegram", onTelegram, contentColor, Modifier.weight(1f))
                ActionPill(Icons.Rounded.Sms, "SMS", onSms, contentColor, Modifier.weight(1f))
            }

            // Secondary Management Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionPill(Icons.Rounded.PersonAdd, "Save", onSave, contentColor, Modifier.weight(1f))
                ActionPill(Icons.Rounded.ContentCopy, "Copy", onCopy, contentColor, Modifier.weight(1f))
                ActionPill(Icons.Rounded.EditNote, "Note", { showNoteDialog = true }, contentColor, Modifier.weight(1f))
                ActionPill(
                    if (profile.isBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                    if (profile.isBlocked) "Unblock" else "Block",
                    onToggleBlock,
                    contentColor,
                    Modifier.weight(1f)
                )
            }

            // VIP & Local Spam Override Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = profile.isVip,
                    onClick = onToggleVip,
                    label = { Text(if (profile.isVip) "VIP Allowed" else "Add to VIP") },
                    leadingIcon = { Icon(Icons.Rounded.Star, null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = isSpam,
                    onClick = { onToggleSpamOverride(!isSpam) },
                    label = { Text(if (isSpam) "Mark Safe" else "Flag Spam") },
                    leadingIcon = { Icon(Icons.Rounded.Flag, null, modifier = Modifier.size(16.dp)) }
                )
            }
        }
    }

    if (showNoteDialog) {
        var nickname by remember { mutableStateOf(if (profile.source == LookupSource.LOCAL_TAG) profile.displayName else "") }
        var note by remember { mutableStateOf(profile.customNote) }
        val quickTags = listOf("Delivery", "Courier", "Bank", "Work", "Family", "Scam", "Loan", "Sales")
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Custom Tag & Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Quick Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickTags.forEach { tag ->
                            FilterChip(
                                selected = note.contains(tag, ignoreCase = true),
                                onClick = {
                                    note = if (note.isBlank()) tag else if (note.contains(tag, true)) note else "$note • $tag"
                                },
                                label = { Text(tag, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        label = { Text("Custom Nickname") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Private Note (saved locally)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveNote(nickname.trim(), note.trim())
                    showNoteDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val style = LocalTrueWaveThemeStyle.current
    Surface(
        onClick = onClick,
        shape = style.pillShape,
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(0.75.dp, tint.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRowCompat(items: List<String>, tint: Color) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { text ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tint.copy(alpha = 0.13f)
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}
