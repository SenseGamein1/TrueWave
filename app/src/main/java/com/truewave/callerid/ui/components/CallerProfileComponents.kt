package com.truewave.callerid.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import com.truewave.callerid.util.PhoneNormalizer

/**
 * Apple Contact-Poster inspired + Material 3 Expressive Caller Profile Card.
 * Features a full-bleed upper poster band with 84dp Profile Picture, circular Action Orbs,
 * SpamRiskBar, and grouped management rows.
 */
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
    val style = LocalTrueWaveThemeStyle.current
    val isSpam = profile.isBlocked || profile.spamScore >= spamThreshold || profile.verdict == SpamVerdict.HIGH_RISK_SPAM
    val isSuspected = !isSpam && (profile.spamScore >= 4 || profile.verdict == SpamVerdict.SUSPECTED_SPAM)
    val isBusiness = profile.isVerified || profile.isBusiness

    val posterStart = when {
        isSpam -> style.semantic.spamContainer
        isSuspected -> style.semantic.suspectContainer
        isBusiness -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (style.isDark) 0.72f else 0.85f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val posterEnd = when {
        isSpam -> MaterialTheme.colorScheme.surfaceContainerLow
        isSuspected -> MaterialTheme.colorScheme.surfaceContainerLow
        isBusiness -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (style.isDark) 0.35f else 0.45f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when {
        isSpam -> style.semantic.onSpamContainer
        isSuspected -> style.semantic.onSuspectContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val accentTint = when {
        isSpam -> style.semantic.spamAccent
        isSuspected -> style.semantic.suspectAccent
        else -> MaterialTheme.colorScheme.primary
    }

    var showNoteDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Upper Contact-Poster Hero Card
        TrueWaveCard(
            containerColor = posterStart,
            backgroundBrush = if (style.useGradients) Brush.verticalGradient(listOf(posterStart, posterEnd)) else null,
            borderColor = accentTint.copy(alpha = 0.28f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                // Re-fetch pill top-right
                Surface(
                    onClick = onRefresh,
                    shape = CircleShape,
                    color = contentColor.copy(alpha = 0.08f),
                    modifier = Modifier.align(Alignment.TopEnd).size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Refresh, "Re-fetch", tint = contentColor, modifier = Modifier.size(18.dp))
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CallerAvatar(
                        displayName = profile.displayName,
                        isSpam = isSpam,
                        isVerified = isBusiness,
                        photoUri = profile.avatarUrl.takeIf { it.isNotBlank() },
                        tint = accentTint,
                        size = 84.dp
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = contentColor,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (profile.isVerified) {
                                Icon(Icons.Rounded.Verified, "Verified", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                        }
                        if (profile.altName.isNotBlank()) {
                            Text(
                                text = profile.altName,
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.78f),
                                textAlign = TextAlign.Center
                            )
                        }
                        Text(
                            text = PhoneNormalizer.formatDisplay(profile.normalizedNumber),
                            style = MaterialTheme.typography.bodyLarge,
                            color = contentColor.copy(alpha = 0.88f)
                        )
                    }

                    // Metadata Pills
                    val metaChips = buildList {
                        if (profile.carrier.isNotBlank()) add(profile.carrier)
                        if (profile.region.isNotBlank()) add(profile.region)
                        if (profile.numberType != NumberType.UNKNOWN) add(profile.numberType.label)
                        add(profile.source.label)
                    }
                    FlowRowCompat(items = metaChips, tint = contentColor)

                    // Spam Risk Meter
                    if (profile.spamScore > 0 || isSpam || isSuspected) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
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
                                        color = contentColor.copy(alpha = 0.75f)
                                    )
                                }
                            }
                            SpamRiskBar(
                                score = profile.spamScore,
                                barColor = accentTint,
                                trackColor = contentColor.copy(alpha = 0.14f)
                            )
                        }
                    }

                    if (profile.customNote.isNotBlank()) {
                        Surface(
                            shape = style.pillShape,
                            color = contentColor.copy(alpha = 0.09f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Note: ${profile.customNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // 4 Apple-style Circular Action Orbs
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        PosterActionOrb(Icons.Rounded.Call, "Call", MaterialTheme.colorScheme.primary, onCall)
                        PosterActionOrb(Icons.AutoMirrored.Rounded.Chat, "WhatsApp", Color(0xFF10B981), onWhatsApp)
                        PosterActionOrb(Icons.AutoMirrored.Rounded.Send, "Telegram", Color(0xFF0EA5E9), onTelegram)
                        PosterActionOrb(Icons.Rounded.Sms, "SMS", Color(0xFF8B5CF6), onSms)
                    }
                }
            }
        }

        // Apple Grouped Inset List for Management Actions
        AppleGroupedSection(title = "Caller Controls") {
            ProfileControlRow(Icons.Rounded.PersonAdd, Color(0xFF2563EB), "Save to Contacts", onClick = onSave)
            GroupedInsetDivider()
            ProfileControlRow(Icons.Rounded.ContentCopy, Color(0xFF0EA5E9), "Copy Number", onClick = onCopy)
            GroupedInsetDivider()
            ProfileControlRow(
                icon = Icons.Rounded.EditNote,
                badgeColor = Color(0xFF8B5CF6),
                title = if (profile.customNote.isBlank()) "Add Note or Category Tag" else "Edit Note & Tag",
                onClick = { showNoteDialog = true }
            )
            GroupedInsetDivider()
            ProfileControlRow(
                icon = Icons.Rounded.Star,
                badgeColor = Color(0xFFF59E0B),
                title = if (profile.isVip) "Remove from VIP Allowlist" else "Add to VIP Allowlist",
                trailingText = if (profile.isVip) "VIP" else null,
                onClick = onToggleVip
            )
            GroupedInsetDivider()
            ProfileControlRow(
                icon = Icons.Rounded.Flag,
                badgeColor = Color(0xFFEA580C),
                title = if (isSpam) "Mark as Safe Locally" else "Flag as Spam Locally",
                onClick = { onToggleSpamOverride(!isSpam) }
            )
            GroupedInsetDivider()
            ProfileControlRow(
                icon = if (profile.isBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                badgeColor = Color(0xFFDC2626),
                title = if (profile.isBlocked) "Unblock Caller" else "Block Caller",
                titleColor = if (profile.isBlocked) MaterialTheme.colorScheme.primary else style.semantic.spamAccent,
                onClick = onToggleBlock
            )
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
private fun PosterActionOrb(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = accent.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
            modifier = Modifier.size(50.dp).applePressScale()
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, label, tint = accent, modifier = Modifier.size(22.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ProfileControlRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    trailingText: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsIconBadge(icon = icon, badgeColor = badgeColor)
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = titleColor,
            modifier = Modifier.weight(1f)
        )
        if (!trailingText.isNullOrBlank()) {
            Text(trailingText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRowCompat(items: List<String>, tint: Color) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { text ->
            Surface(
                shape = RoundedCornerShape(50),
                color = tint.copy(alpha = 0.11f)
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
