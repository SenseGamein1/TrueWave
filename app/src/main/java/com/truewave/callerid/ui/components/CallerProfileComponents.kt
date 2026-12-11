package com.truewave.callerid.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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

    val containerColor = when {
        isSpam -> MaterialTheme.colorScheme.errorContainer
        isSuspected -> Color(0xFF422006)
        isBusiness -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        isSpam -> MaterialTheme.colorScheme.onErrorContainer
        isSuspected -> Color(0xFFFEF3C7)
        isBusiness -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    var showNoteDialog by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = containerColor,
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
                Surface(
                    shape = CircleShape,
                    color = contentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                profile.isBlocked -> Icons.Rounded.Block
                                isSpam -> Icons.Rounded.GppBad
                                isBusiness -> Icons.Rounded.Verified
                                profile.isVip -> Icons.Rounded.Star
                                else -> Icons.Rounded.Person
                            },
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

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
                            color = contentColor
                        )
                        if (profile.spamReportsCount > 0) {
                            Text(
                                text = "${profile.spamReportsCount} reports",
                                style = MaterialTheme.typography.labelMedium,
                                color = contentColor.copy(alpha = 0.85f)
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { (profile.spamScore / 10f).coerceIn(0.06f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = contentColor,
                        trackColor = contentColor.copy(alpha = 0.2f)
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
                ActionPill(Icons.Rounded.Chat, "WhatsApp", onWhatsApp, contentColor, Modifier.weight(1f))
                ActionPill(Icons.Rounded.Send, "Telegram", onTelegram, contentColor, Modifier.weight(1f))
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
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Custom Tag & Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = tint.copy(alpha = 0.12f),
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
