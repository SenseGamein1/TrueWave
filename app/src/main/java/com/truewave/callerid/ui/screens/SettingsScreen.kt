package com.truewave.callerid.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.truewave.callerid.BuildConfig
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.ui.MainViewModel
import com.truewave.callerid.ui.PermissionHealth
import com.truewave.callerid.ui.components.*
import com.truewave.callerid.ui.theme.LocalTrueWaveThemeStyle
import com.truewave.callerid.ui.theme.TrueWavePalettes
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    settings: TrueWaveSettings,
    permissionHealth: PermissionHealth,
    onRequestCallScreeningRole: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestRuntimePermissions: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onOpenAppInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cacheCount by viewModel.cacheCount.collectAsState()
    val connTestMsg by viewModel.connectionTestMessage.collectAsState()
    val updateResult by viewModel.updateResult.collectAsState()

    var expandedSection by remember { mutableStateOf("appearance") }
    var showTokenGuide by remember { mutableStateOf(false) }
    var showWebhookDialog by remember { mutableStateOf(false) }
    var showLicenseDialog by remember { mutableStateOf(false) }
    var showRestrictedHelper by remember { mutableStateOf(false) }
    var tokenText by remember(settings.truecallerInstallationId) { mutableStateOf(settings.truecallerInstallationId) }
    var tokenVisible by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportBackupToUri(it) } }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importBackupFromUri(it) } }

    val permGrantedCount = listOf(
        permissionHealth.callScreeningRole,
        permissionHealth.overlay,
        permissionHealth.callLog && permissionHealth.phoneState,
        permissionHealth.notifications,
        permissionHealth.batteryUnrestricted
    ).count { it }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Theme studio, permissions, caller ID & privacy",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Top Live Theme Poster Preview
        item {
            ThemeLivePreviewCard(settings = settings)
        }

        // Apple-style Grouped Accordion Sections
        item {
            AppleGroupedSection(title = "Personalization & Health") {
                AccordionHeaderRow(
                    icon = Icons.Rounded.Palette,
                    badgeColor = Color(0xFF0EA5E9),
                    title = "Appearance & Theme Studio",
                    summary = "${settings.themeCharacter.label} · ${TrueWavePalettes.find(settings.paletteId).name}",
                    expanded = expandedSection == "appearance",
                    onToggle = { expandedSection = if (expandedSection == "appearance") "" else "appearance" }
                )
                AnimatedVisibility(visible = expandedSection == "appearance") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Style & Character Preset", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeCharacter.entries.forEach { character ->
                                FilterChip(
                                    selected = settings.themeCharacter == character,
                                    onClick = {
                                        viewModel.updateSettings { cur ->
                                            when (character) {
                                                ThemeCharacter.BASIC_LIGHTWEIGHT -> cur.copy(
                                                    themeCharacter = character,
                                                    cornerPersonality = CornerPersonality.CRISP,
                                                    surfaceStyle = SurfaceStyle.OUTLINED,
                                                    ultraLiteMode = true,
                                                    gradientHeroCards = false,
                                                    dynamicMonet = false,
                                                    useCustomAccent = false,
                                                    paletteId = "slate"
                                                )
                                                ThemeCharacter.EXPRESSIVE -> cur.copy(
                                                    themeCharacter = character,
                                                    cornerPersonality = CornerPersonality.EXPRESSIVE,
                                                    surfaceStyle = SurfaceStyle.TONAL,
                                                    ultraLiteMode = false,
                                                    gradientHeroCards = true
                                                )
                                                ThemeCharacter.NEO_MINIMAL -> cur.copy(
                                                    themeCharacter = character,
                                                    cornerPersonality = CornerPersonality.BALANCED,
                                                    surfaceStyle = SurfaceStyle.OUTLINED,
                                                    ultraLiteMode = false
                                                )
                                                ThemeCharacter.SIGNATURE -> cur.copy(
                                                    themeCharacter = character,
                                                    cornerPersonality = CornerPersonality.EXPRESSIVE,
                                                    surfaceStyle = SurfaceStyle.TONAL,
                                                    ultraLiteMode = false,
                                                    gradientHeroCards = true
                                                )
                                            }
                                        }
                                    },
                                    label = { Text(character.label) }
                                )
                            }
                        }

                        Text("Card Shape", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CornerPersonality.entries.forEach { corner ->
                                FilterChip(
                                    selected = settings.cornerPersonality == corner,
                                    onClick = { viewModel.updateSettings { it.copy(cornerPersonality = corner) } },
                                    label = { Text(corner.label) }
                                )
                            }
                        }

                        Text("Surface Style", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SurfaceStyle.entries.forEach { surface ->
                                FilterChip(
                                    selected = settings.surfaceStyle == surface,
                                    onClick = { viewModel.updateSettings { it.copy(surfaceStyle = surface) } },
                                    label = { Text(surface.label) }
                                )
                            }
                        }

                        Text("Theme Mode", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { viewModel.updateSettings { it.copy(themeMode = mode) } },
                                    label = { Text(mode.label) }
                                )
                            }
                        }

                        SettingSwitch("Dynamic Monet (Android 12+)", "Match system wallpaper palette", settings.dynamicMonet) { v ->
                            viewModel.updateSettings { it.copy(dynamicMonet = v, useCustomAccent = false) }
                        }

                        Text("${TrueWavePalettes.all.size} Curated Palettes", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TrueWavePalettes.all.forEach { preset ->
                                val selected = !settings.useCustomAccent && settings.paletteId == preset.id
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            viewModel.updateSettings {
                                                it.copy(dynamicMonet = false, useCustomAccent = false, paletteId = preset.id)
                                            }
                                        }
                                        .padding(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(preset.primarySeed)
                                            .then(
                                                if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                                else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(15.dp)
                                                .clip(CircleShape)
                                                .background(preset.tertiarySeed)
                                        )
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }

                        SettingSwitch("Custom HSL Accent", "Craft Hue, Saturation & Lightness", settings.useCustomAccent) { v ->
                            viewModel.updateSettings { it.copy(useCustomAccent = v) }
                        }
                        if (settings.useCustomAccent) {
                            Slider(value = settings.customAccentHue, onValueChange = { h -> viewModel.updateSettings { it.copy(customAccentHue = h) } }, valueRange = 0f..360f)
                            Slider(value = settings.customAccentSaturation, onValueChange = { s -> viewModel.updateSettings { it.copy(customAccentSaturation = s) } }, valueRange = 0.15f..1f)
                            Slider(value = settings.customAccentLightness, onValueChange = { l -> viewModel.updateSettings { it.copy(customAccentLightness = l) } }, valueRange = 0.25f..0.72f)
                        }

                        SettingSwitch("Caller Initials Monograms", "Gradient monogram fallback when no photo exists", settings.showMonogramAvatars) { v ->
                            viewModel.updateSettings { it.copy(showMonogramAvatars = v) }
                        }
                        SettingSwitch("Rich Gradient Hero Cards", "Subtle dual-tone gradients on hero posters", settings.gradientHeroCards) { v ->
                            viewModel.updateSettings { it.copy(gradientHeroCards = v) }
                        }
                        SettingSwitch("Ultra-Lite Mode (2GB RAM)", "Disable animations & gradients for 60fps", settings.ultraLiteMode) { v ->
                            viewModel.updateSettings { it.copy(ultraLiteMode = v) }
                        }

                        Text("List Density", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ListDensity.entries.forEach { density ->
                                FilterChip(
                                    selected = settings.listDensity == density,
                                    onClick = { viewModel.updateSettings { it.copy(listDensity = density) } },
                                    label = { Text(density.label) }
                                )
                            }
                        }

                        Text("Font Scale (${String.format("%.2fx", settings.fontScale)})", style = MaterialTheme.typography.labelLarge)
                        Slider(value = settings.fontScale, onValueChange = { s -> viewModel.updateSettings { it.copy(fontScale = s) } }, valueRange = 0.85f..1.25f)

                        Text("Startup Tab", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StartupTab.entries.forEach { tab ->
                                FilterChip(
                                    selected = settings.startupTab == tab,
                                    onClick = { viewModel.updateSettings { it.copy(startupTab = tab) } },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                        SettingSwitch("Tactile Haptics", "Haptic pulse on dock and actions", settings.hapticsEnabled) { v ->
                            viewModel.updateSettings { it.copy(hapticsEnabled = v) }
                        }
                    }
                }

                GroupedInsetDivider()

                AccordionHeaderRow(
                    icon = Icons.Rounded.VerifiedUser,
                    badgeColor = if (permGrantedCount == 5) Color(0xFF10B981) else Color(0xFFF59E0B),
                    title = "Permissions & Sideload Health",
                    summary = "$permGrantedCount/5 ready",
                    expanded = expandedSection == "permissions",
                    onToggle = { expandedSection = if (expandedSection == "permissions") "" else "permissions" }
                )
                AnimatedVisibility(visible = expandedSection == "permissions") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PermissionRow("Default Call Screening App", permissionHealth.callScreeningRole, "Grant", onRequestCallScreeningRole)
                        PermissionRow("Display Over Other Apps", permissionHealth.overlay, "Grant", onRequestOverlayPermission)
                        PermissionRow("Call Log, Contacts & Phone", permissionHealth.callLog && permissionHealth.phoneState, "Grant", onRequestRuntimePermissions)
                        PermissionRow("Post-Call Notifications", permissionHealth.notifications, "Grant", onRequestRuntimePermissions)
                        PermissionRow("Unrestricted Battery", permissionHealth.batteryUnrestricted, "Allow", onRequestBatteryOptimization)

                        FilledTonalButton(onClick = { showRestrictedHelper = !showRestrictedHelper }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Security, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Samsung / Android 13+ Restricted Settings Helper")
                        }
                        if (showRestrictedHelper) {
                            TrueWaveCard(containerColor = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("3-Tap Unlock on One UI / Android 13+", fontWeight = FontWeight.Bold)
                                    Text("1. Tap Open App Info.\n2. Tap ⋮ in top-right.\n3. Tap Allow restricted settings & confirm PIN.", style = MaterialTheme.typography.bodySmall)
                                    Button(onClick = onOpenAppInfo) { Text("Open TrueWave App Info") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Calling & Lookup Group
        item {
            AppleGroupedSection(title = "Calling & Lookup Engine") {
                AccordionHeaderRow(
                    icon = Icons.Rounded.Layers,
                    badgeColor = Color(0xFF6366F1),
                    title = "Pre-Call Ringing Experience",
                    summary = if (settings.overlayIncomingEnabled) "${settings.overlayPresentationMode.label} · Clear of Answer/Cut" else "Disabled",
                    expanded = expandedSection == "overlay",
                    onToggle = { expandedSection = if (expandedSection == "overlay") "" else "overlay" }
                )
                AnimatedVisibility(visible = expandedSection == "overlay") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Presentation Style (Dialer-Safe)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OverlayPresentationMode.entries.chunked(2).forEach { rowModes ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowModes.forEach { mode ->
                                        val selected = settings.overlayPresentationMode == mode
                                        Surface(
                                            onClick = { viewModel.updateSettings { it.copy(overlayPresentationMode = mode) } },
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            border = BorderStroke(
                                                width = if (selected) 1.4.dp else 0.75.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                            ),
                                            modifier = Modifier.weight(1f).applePressScale()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(
                                                    text = mode.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = mode.tagline,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        SettingSwitch("Show on Incoming Calls", "Coordinated overlay only while ringing", settings.overlayIncomingEnabled) { v ->
                            viewModel.updateSettings { it.copy(overlayIncomingEnabled = v) }
                        }
                        SettingSwitch("Show on Outgoing Calls", "Optional card when dialing", settings.overlayOutgoingEnabled) { v ->
                            viewModel.updateSettings { it.copy(overlayOutgoingEnabled = v) }
                        }
                        SettingSwitch("Skip Saved Contacts", "Only pop overlay for unsaved numbers", settings.overlaySkipSavedContacts) { v ->
                            viewModel.updateSettings { it.copy(overlaySkipSavedContacts = v) }
                        }
                        SettingSwitch("Show Caller Profile Photo", "Display contact/caller avatar on overlay", settings.overlayShowAvatar) { v ->
                            viewModel.updateSettings { it.copy(overlayShowAvatar = v) }
                        }
                        SettingSwitch("Show Carrier & Region", "Display telecom circle and city", settings.overlayShowCarrierLocation) { v ->
                            viewModel.updateSettings { it.copy(overlayShowCarrierLocation = v) }
                        }
                        SettingSwitch("Show Spam Risk Meter", "Display 0-10 score bar and reports", settings.overlayShowSpamMeter) { v ->
                            viewModel.updateSettings { it.copy(overlayShowSpamMeter = v) }
                        }
                        SettingSwitch("Tap Card to Dismiss", "Dismiss overlay immediately on tap", settings.overlayTapToDismiss) { v ->
                            viewModel.updateSettings { it.copy(overlayTapToDismiss = v) }
                        }
                        Text("Detail Level", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CallOverlayStyle.entries.forEach { st ->
                                FilterChip(selected = settings.overlayStyle == st, onClick = { viewModel.updateSettings { it.copy(overlayStyle = st) } }, label = { Text(st.label) })
                            }
                        }
                        if (settings.overlayPresentationMode == OverlayPresentationMode.CONTACT_POSTER) {
                            Text("Poster Position (Cut-Safe)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OverlayDefaultPosition.entries.forEach { pos ->
                                    FilterChip(selected = settings.overlayDefaultPosition == pos, onClick = { viewModel.updateSettings { it.copy(overlayDefaultPosition = pos) } }, label = { Text(pos.label) })
                                }
                            }
                        }
                        val autoHideLabel = if (settings.overlayAutoHideSeconds == 0) "Until Hangup" else "${settings.overlayAutoHideSeconds}s"
                        Text("Auto-Hide Timer: $autoHideLabel", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = settings.overlayAutoHideSeconds.toFloat(),
                            onValueChange = { v -> viewModel.updateSettings { it.copy(overlayAutoHideSeconds = v.roundToInt()) } },
                            valueRange = 0f..30f,
                            steps = 5
                        )
                        Button(onClick = { viewModel.previewRingingOverlay() }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Preview, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Live Preview Ringing Overlay")
                        }
                    }
                }

                GroupedInsetDivider()

                AccordionHeaderRow(
                    icon = Icons.Rounded.NotificationsActive,
                    badgeColor = Color(0xFF10B981),
                    title = "Post-Call Notification",
                    summary = if (settings.postCallNotificationEnabled) "${settings.postCallImportance.label} · No Popups" else "Off",
                    expanded = expandedSection == "postcall",
                    onToggle = { expandedSection = if (expandedSection == "postcall") "" else "postcall" }
                )
                AnimatedVisibility(visible = expandedSection == "postcall") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SettingSwitch("Post-Call Summary Notification", "Clean Android notification after hangup", settings.postCallNotificationEnabled) { v ->
                            viewModel.updateSettings { it.copy(postCallNotificationEnabled = v) }
                        }
                        SettingSwitch("Unknown Numbers Only", "Skip notification for saved contacts", settings.postCallUnknownOnly) { v ->
                            viewModel.updateSettings { it.copy(postCallUnknownOnly = v) }
                        }
                        Text("Importance", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NotificationImportanceMode.entries.forEach { imp ->
                                FilterChip(selected = settings.postCallImportance == imp, onClick = { viewModel.updateSettings { it.copy(postCallImportance = imp) } }, label = { Text(imp.label) })
                            }
                        }
                        Text("Action Buttons (Up to 3)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PostCallAction.entries.forEach { act ->
                                val selected = act in settings.postCallActions
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val next = if (selected) settings.postCallActions - act else (settings.postCallActions + act).takeLast(3)
                                        viewModel.updateSettings { it.copy(postCallActions = next) }
                                    },
                                    label = { Text(act.label) }
                                )
                            }
                        }
                        FilledTonalButton(onClick = { viewModel.testPostCallNotification() }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.NotificationsActive, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Test Post-Call Notification")
                        }
                    }
                }

                GroupedInsetDivider()

                AccordionHeaderRow(
                    icon = Icons.Rounded.Key,
                    badgeColor = Color(0xFFF59E0B),
                    title = "Lookup Providers & Truecaller Key",
                    summary = if (settings.truecallerInstallationId.isNotBlank()) "Key Configured" else if (settings.demoModeEnabled) "Demo Mode" else "Offline Only",
                    expanded = expandedSection == "providers",
                    onToggle = { expandedSection = if (expandedSection == "providers") "" else "providers" }
                )
                AnimatedVisibility(visible = expandedSection == "providers") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = tokenText,
                            onValueChange = { tokenText = it },
                            label = { Text("Truecaller installationId (Keystore Encrypted)") },
                            visualTransformation = if (tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { tokenVisible = !tokenVisible }) {
                                    Icon(if (tokenVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                val cleaned = sanitizeTokenInput(tokenText)
                                tokenText = cleaned
                                viewModel.updateSettings { it.copy(truecallerInstallationId = cleaned) }
                                viewModel.postStatus("Encrypted key saved")
                            }) { Text("Save") }
                            FilledTonalButton(onClick = {
                                val cleaned = sanitizeTokenInput(tokenText)
                                tokenText = cleaned
                                viewModel.updateSettings { it.copy(truecallerInstallationId = cleaned) }
                                viewModel.testTruecallerConnection()
                            }) { Text("Test") }
                            TextButton(onClick = { showTokenGuide = true }) { Text("Setup Guide") }
                        }
                        if (!connTestMsg.isNullOrBlank()) {
                            Text(connTestMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        SettingSwitch("Demo / Mock Lookup Mode", "Return sample callers offline for testing", settings.demoModeEnabled) { v ->
                            viewModel.updateSettings { it.copy(demoModeEnabled = v) }
                        }
                        SettingSwitch("Wi-Fi Only Network Lookup", "Avoid mobile data for lookups", settings.wifiOnlyLookup) { v ->
                            viewModel.updateSettings { it.copy(wifiOnlyLookup = v) }
                        }
                        Text("Region Endpoint", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TruecallerRegion.entries.forEach { reg ->
                                FilterChip(selected = settings.truecallerRegion == reg, onClick = { viewModel.updateSettings { it.copy(truecallerRegion = reg) } }, label = { Text(reg.label) })
                            }
                        }
                        Text("Network Timeout: ${String.format("%.1fs", settings.networkTimeoutMs / 1000f)}", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = settings.networkTimeoutMs.toFloat(),
                            onValueChange = { v -> viewModel.updateSettings { it.copy(networkTimeoutMs = (v / 500f).roundToInt() * 500) } },
                            valueRange = 500f..4000f,
                            steps = 6
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Custom Self-Hosted Webhook", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(if (settings.webhookEnabled) settings.webhookUrlTemplate else "Disabled", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { showWebhookDialog = true }) { Text("Configure") }
                        }
                    }
                }

                GroupedInsetDivider()

                AccordionHeaderRow(
                    icon = Icons.Rounded.GppBad,
                    badgeColor = Color(0xFFDC2626),
                    title = "Spam & Dual-SIM Behavior",
                    summary = "${settings.rejectMethod.label} · ${settings.simProtectionScope.label}",
                    expanded = expandedSection == "spam",
                    onToggle = { expandedSection = if (expandedSection == "spam") "" else "spam" }
                )
                AnimatedVisibility(visible = expandedSection == "spam") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Reject Method", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RejectMethod.entries.forEach { method ->
                                FilterChip(selected = settings.rejectMethod == method, onClick = { viewModel.updateSettings { it.copy(rejectMethod = method) } }, label = { Text(method.label) })
                            }
                        }
                        SettingSwitch("Wait up to 1.5s for Live Auto-Reject", "Brief network check before ringing", settings.waitForNetworkAutoReject) { v ->
                            viewModel.updateSettings { it.copy(waitForNetworkAutoReject = v) }
                        }
                        SettingSwitch("Notify on Auto-Blocked Call", "Silent alert when a spam call is dropped", settings.notifyOnAutoBlocked) { v ->
                            viewModel.updateSettings { it.copy(notifyOnAutoBlocked = v) }
                        }
                        Text("Dual-SIM Scope", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SimProtectionScope.entries.forEach { scope ->
                                FilterChip(selected = settings.simProtectionScope == scope, onClick = { viewModel.updateSettings { it.copy(simProtectionScope = scope) } }, label = { Text(scope.label) })
                            }
                        }
                        var ownNum by remember(settings.ownPhoneNumberHint) { mutableStateOf(settings.ownPhoneNumberHint) }
                        OutlinedTextField(
                            value = ownNum,
                            onValueChange = {
                                ownNum = it
                                viewModel.updateSettings { s -> s.copy(ownPhoneNumberHint = it) }
                            },
                            label = { Text("Your Number Hint (for Neighbor Spoof)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Privacy, Cache & About Group
        item {
            AppleGroupedSection(title = "Privacy, Backup & About") {
                AccordionHeaderRow(
                    icon = Icons.Rounded.Lock,
                    badgeColor = Color(0xFF8B5CF6),
                    title = "Privacy, Storage & Backup",
                    summary = "$cacheCount cached · ${settings.cacheTtl.label}",
                    expanded = expandedSection == "privacy",
                    onToggle = { expandedSection = if (expandedSection == "privacy") "" else "privacy" }
                )
                AnimatedVisibility(visible = expandedSection == "privacy") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SettingSwitch("App Lock (Biometric / PIN)", "Require verification on launch", settings.appLockEnabled) { v ->
                            viewModel.updateSettings { it.copy(appLockEnabled = v) }
                        }
                        Text("Room Cache TTL", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CacheTtlOption.entries.forEach { ttl ->
                                FilterChip(selected = settings.cacheTtl == ttl, onClick = { viewModel.updateSettings { it.copy(cacheTtl = ttl) } }, label = { Text(ttl.label) })
                            }
                        }
                        val estimatedKb = (cacheCount * 1.2f).roundToInt()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Cached Callers: $cacheCount (~$estimatedKb KB)", style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { viewModel.clearCache() }) { Text("Clear Cache") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(onClick = { exportBackupLauncher.launch("truewave-backup.json") }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Backup, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export JSON")
                            }
                            FilledTonalButton(onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import JSON")
                            }
                        }
                    }
                }

                GroupedInsetDivider()

                AccordionHeaderRow(
                    icon = Icons.Rounded.Info,
                    badgeColor = Color(0xFF475569),
                    title = "About TrueWave v${BuildConfig.VERSION_NAME}",
                    summary = "GPL-3.0 · Updates & GitHub",
                    expanded = expandedSection == "about",
                    onToggle = { expandedSection = if (expandedSection == "about") "" else "about" }
                )
                AnimatedVisibility(visible = expandedSection == "about") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("100% Open-Source · Zero Ads · Zero Analytics · GPL-3.0", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(onClick = { viewModel.checkForUpdates() }, modifier = Modifier.weight(1f)) { Text("Check Updates") }
                            FilledTonalButton(onClick = { viewModel.openUrl("https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}") }, modifier = Modifier.weight(1f)) {
                                Text("GitHub Repo")
                            }
                        }
                        TextButton(onClick = { showLicenseDialog = true }) { Text("View GPL-3.0 License & Credits") }
                    }
                }
            }
        }
    }

    if (showTokenGuide) {
        AlertDialog(
            onDismissRequest = { showTokenGuide = false },
            title = { Text("Connect Live Caller ID", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Old CLI tools like truecallerjs/truecallerpy often fail now because automated CLI OTP logins are blocked. Use either reliable method below:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Method 1: Truecaller Web Session (PC Browser)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "1. Open truecaller.com in Chrome or Edge on your PC/Mac and sign in with your account.\n" +
                                    "2. Press F12 (DevTools) -> open Network tab -> search any number.\n" +
                                    "3. Click the search request, open Request Headers, and copy the Authorization token (a1i0...).\n" +
                                    "4. Paste it here (TrueWave strips \"Bearer \" automatically), tap Save, then tap Test.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Method 2: Personal Webhook (No Key Needed)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "Prefer zero third-party login? Tap Configure under Custom Self-Hosted Webhook to connect any Cloudflare Worker or JSON directory API using {number}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        "Troubleshooting: If Test shows HTTP 401, sign out & back into truecaller.com to refresh your session token, and keep Room Cache TTL at 30 Days to prevent HTTP 429 limits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showTokenGuide = false }) { Text("Got It") } }
        )
    }

    if (showWebhookDialog) {
        WebhookEditorDialog(
            settings = settings,
            onDismiss = { showWebhookDialog = false },
            onSave = { enabled, url, method, headers, nameF, spamF, carrierF ->
                viewModel.updateSettings {
                    it.copy(
                        webhookEnabled = enabled,
                        webhookUrlTemplate = url,
                        webhookMethod = method,
                        webhookCustomHeadersJson = headers,
                        webhookNameField = nameF,
                        webhookSpamField = spamF,
                        webhookCarrierField = carrierF
                    )
                }
                showWebhookDialog = false
            }
        )
    }

    if (showLicenseDialog) {
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            title = { Text("GPL-3.0 & Open-Source Credits") },
            text = {
                Text(
                    "TrueWave is licensed under GNU GPL-3.0.\n\n" +
                        "Built with Jetpack Compose, Material 3 Expressive, Hilt, Room, DataStore, OkHttp, Kotlinx Serialization, and Jetpack Glance."
                )
            },
            confirmButton = { TextButton(onClick = { showLicenseDialog = false }) { Text("Close") } }
        )
    }

    updateResult?.let { upd ->
        AlertDialog(
            onDismissRequest = { viewModel.clearUpdateResult() },
            title = { Text(if (upd.isUpdateAvailable) "Update Available: ${upd.latestTag}" else "Up to Date (${upd.latestTag})") },
            text = { Text(upd.releaseNotes.take(400)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.openUrl(upd.apkDownloadUrl ?: upd.releaseUrl)
                    viewModel.clearUpdateResult()
                }) { Text(if (upd.isUpdateAvailable) "Download APK" else "Open Release") }
            },
            dismissButton = { TextButton(onClick = { viewModel.clearUpdateResult() }) { Text("Close") } }
        )
    }
}

@Composable
private fun AccordionHeaderRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val style = LocalTrueWaveThemeStyle.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (style.ultraLite) androidx.compose.animation.core.snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "accordionArrow"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsIconBadge(icon = icon, badgeColor = badgeColor)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer { rotationZ = rotation }
        )
    }
}

@Composable
private fun ThemeLivePreviewCard(settings: TrueWaveSettings) {
    val style = LocalTrueWaveThemeStyle.current
    val start = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (style.isDark) 0.65f else 0.85f)
    val end = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (style.isDark) 0.38f else 0.55f)
    TrueWaveCard(
        containerColor = start,
        backgroundBrush = if (style.useGradients) Brush.linearGradient(listOf(start, end)) else null,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CallerAvatar(
                displayName = "Elena Vance",
                isSpam = false,
                isVerified = true,
                tint = MaterialTheme.colorScheme.primary,
                size = 50.dp
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Elena Vance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${settings.themeCharacter.label} · ${settings.cornerPersonality.label} · ${settings.surfaceStyle.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                Text(
                    text = if (style.ultraLite) "Lite" else "Live",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (granted) Color(0xFF10B981) else Color(0xFFF59E0B),
                modifier = Modifier.size(20.dp)
            )
            Text(title, style = MaterialTheme.typography.bodyMedium)
        }
        if (granted) {
            Text("Granted", style = MaterialTheme.typography.labelMedium, color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
        } else {
            FilledTonalButton(onClick = onGrant, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                Text(actionLabel)
            }
        }
    }
}

private fun sanitizeTokenInput(raw: String): String {
    var t = raw.trim().removeSurrounding("\"").removeSurrounding("'")
    if (t.startsWith("authorization:", ignoreCase = true)) {
        t = t.substringAfter(':').trim()
    }
    if (t.startsWith("Bearer ", ignoreCase = true)) {
        t = t.substring(7).trim()
    }
    return t
}

@Composable
private fun WebhookEditorDialog(
    settings: TrueWaveSettings,
    onDismiss: () -> Unit,
    onSave: (Boolean, String, String, String, String, String, String) -> Unit
) {
    var enabled by remember { mutableStateOf(settings.webhookEnabled) }
    var url by remember { mutableStateOf(settings.webhookUrlTemplate) }
    var method by remember { mutableStateOf(settings.webhookMethod) }
    var headers by remember { mutableStateOf(settings.webhookCustomHeadersJson) }
    var nameField by remember { mutableStateOf(settings.webhookNameField) }
    var spamField by remember { mutableStateOf(settings.webhookSpamField) }
    var carrierField by remember { mutableStateOf(settings.webhookCarrierField) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Webhook Provider") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Webhook")
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL ({number}, {country})") },
                    placeholder = { Text("https://api.example.com/lookup?num={number}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("GET", "POST").forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                    }
                }
                OutlinedTextField(
                    value = headers,
                    onValueChange = { headers = it },
                    label = { Text("Headers JSON (encrypted)") },
                    placeholder = { Text("""{"X-Api-Key":"secret"}""") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = nameField, onValueChange = { nameField = it }, label = { Text("JSON Name Field") }, singleLine = true)
                OutlinedTextField(value = spamField, onValueChange = { spamField = it }, label = { Text("JSON Spam Score Field") }, singleLine = true)
                OutlinedTextField(value = carrierField, onValueChange = { carrierField = it }, label = { Text("JSON Carrier Field") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(enabled, url.trim(), method, headers.trim(), nameField.trim(), spamField.trim(), carrierField.trim()) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
