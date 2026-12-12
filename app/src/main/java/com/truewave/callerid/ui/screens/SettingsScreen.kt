package com.truewave.callerid.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.truewave.callerid.BuildConfig
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.ui.MainViewModel
import com.truewave.callerid.ui.PermissionHealth
import com.truewave.callerid.ui.components.CallerAvatar
import com.truewave.callerid.ui.components.TrueWaveCard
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // 1. Appearance, Character & Lightweight Theme Studio
        item {
            SettingsCard(title = "Appearance & Theme Studio") {
                // Live Mini Preview Card
                ThemeLivePreviewCard(settings = settings)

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
                                            dynamicMonet = false,
                                            useCustomAccent = false,
                                            paletteId = "slate"
                                        )
                                        ThemeCharacter.EXPRESSIVE -> cur.copy(
                                            themeCharacter = character,
                                            cornerPersonality = CornerPersonality.EXPRESSIVE,
                                            surfaceStyle = SurfaceStyle.TONAL,
                                            ultraLiteMode = false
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
                                            ultraLiteMode = false
                                        )
                                    }
                                }
                            },
                            label = { Text(character.label) }
                        )
                    }
                }
                Text(
                    text = settings.themeCharacter.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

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

                SettingSwitch("Dynamic Monet Colors (Android 12+)", "Adapt palette to your wallpaper", settings.dynamicMonet) { v ->
                    viewModel.updateSettings { it.copy(dynamicMonet = v, useCustomAccent = false) }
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

                Text("20 Material You Preset Palettes", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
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
                                        .size(16.dp)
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

                SettingSwitch("Custom HSL Accent Color", "Craft any accent with Hue, Saturation & Lightness", settings.useCustomAccent) { v ->
                    viewModel.updateSettings { it.copy(useCustomAccent = v) }
                }
                if (settings.useCustomAccent) {
                    val previewColor = TrueWavePalettes.hslToColor(
                        settings.customAccentHue,
                        settings.customAccentSaturation,
                        settings.customAccentLightness
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(previewColor)
                        )
                        Text(
                            "H ${settings.customAccentHue.roundToInt()}° • S ${(settings.customAccentSaturation * 100).roundToInt()}% • L ${(settings.customAccentLightness * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Slider(
                        value = settings.customAccentHue,
                        onValueChange = { h -> viewModel.updateSettings { it.copy(customAccentHue = h) } },
                        valueRange = 0f..360f
                    )
                    Slider(
                        value = settings.customAccentSaturation,
                        onValueChange = { s -> viewModel.updateSettings { it.copy(customAccentSaturation = s) } },
                        valueRange = 0.15f..1f
                    )
                    Slider(
                        value = settings.customAccentLightness,
                        onValueChange = { l -> viewModel.updateSettings { it.copy(customAccentLightness = l) } },
                        valueRange = 0.25f..0.72f
                    )
                }

                SettingSwitch("Caller Initials Monograms", "Show initials badge for named callers", settings.showMonogramAvatars) { v ->
                    viewModel.updateSettings { it.copy(showMonogramAvatars = v) }
                }

                SettingSwitch("Rich Gradient Hero Cards", "Subtle dual-tone gradients on hero banners", settings.gradientHeroCards) { v ->
                    viewModel.updateSettings { it.copy(gradientHeroCards = v) }
                }

                SettingSwitch("Ultra-Lite Mode (2GB RAM)", "Disable extra shadows & animations for locked 60fps", settings.ultraLiteMode) { v ->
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
                Slider(
                    value = settings.fontScale,
                    onValueChange = { s -> viewModel.updateSettings { it.copy(fontScale = s) } },
                    valueRange = 0.85f..1.25f
                )

                Text("Startup Tab", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StartupTab.entries.forEach { tab ->
                        FilterChip(
                            selected = settings.startupTab == tab,
                            onClick = { viewModel.updateSettings { it.copy(startupTab = tab) } },
                            label = { Text(tab.label) }
                        )
                    }
                }

                SettingSwitch("Tactile Haptics", "Subtle haptic feedback on actions", settings.hapticsEnabled) { v ->
                    viewModel.updateSettings { it.copy(hapticsEnabled = v) }
                }
            }
        }

        // 2. Permissions & Sideload Health Dashboard
        item {
            SettingsCard(title = "Permissions & Sideload Health") {
                PermissionRow("Default Call Screening App", permissionHealth.callScreeningRole, "Grant", onRequestCallScreeningRole)
                PermissionRow("Display Over Other Apps (Overlay)", permissionHealth.overlay, "Grant", onRequestOverlayPermission)
                PermissionRow("Call Log, Contacts & Phone State", permissionHealth.callLog && permissionHealth.phoneState, "Grant", onRequestRuntimePermissions)
                PermissionRow("Post-Call Notifications", permissionHealth.notifications, "Grant", onRequestRuntimePermissions)
                PermissionRow("Unrestricted Battery", permissionHealth.batteryUnrestricted, "Allow", onRequestBatteryOptimization)

                FilledTonalButton(
                    onClick = { showRestrictedHelper = !showRestrictedHelper },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Security, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Android 13+ / Samsung Restricted Settings Helper")
                }

                if (showRestrictedHelper) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("3-Tap Unlock on Samsung One UI / Android 13+", fontWeight = FontWeight.Bold)
                            Text("1. Tap 'Open App Info' below.\n2. Tap the 3-dot menu (⋮) in the top-right corner.\n3. Tap 'Allow restricted settings' and confirm with PIN/biometric.", style = MaterialTheme.typography.bodySmall)
                            Button(onClick = onOpenAppInfo) {
                                Text("Open TrueWave App Info")
                            }
                        }
                    }
                }
            }
        }

        // 3. Pre-Call Ringing Overlay
        item {
            SettingsCard(title = "Pre-Call Ringing Overlay") {
                SettingSwitch("Show on Incoming Calls", "Floating card only while phone is ringing", settings.overlayIncomingEnabled) { v ->
                    viewModel.updateSettings { it.copy(overlayIncomingEnabled = v) }
                }
                SettingSwitch("Show on Outgoing Calls", "Optional caller card when dialing", settings.overlayOutgoingEnabled) { v ->
                    viewModel.updateSettings { it.copy(overlayOutgoingEnabled = v) }
                }
                SettingSwitch("Skip Saved Contacts", "Only pop overlay for unsaved numbers", settings.overlaySkipSavedContacts) { v ->
                    viewModel.updateSettings { it.copy(overlaySkipSavedContacts = v) }
                }
                SettingSwitch("Show Carrier & Region", "Display telecom circle and city", settings.overlayShowCarrierLocation) { v ->
                    viewModel.updateSettings { it.copy(overlayShowCarrierLocation = v) }
                }
                SettingSwitch("Show Spam Risk Meter", "Display 0-10 score bar and report count", settings.overlayShowSpamMeter) { v ->
                    viewModel.updateSettings { it.copy(overlayShowSpamMeter = v) }
                }
                SettingSwitch("Show Caller Avatar (Off saves RAM)", "Fetch optional profile image", settings.overlayShowAvatar) { v ->
                    viewModel.updateSettings { it.copy(overlayShowAvatar = v) }
                }
                SettingSwitch("Tap Card to Dismiss", "Dismiss overlay immediately on tap", settings.overlayTapToDismiss) { v ->
                    viewModel.updateSettings { it.copy(overlayTapToDismiss = v) }
                }

                Text("Card Style", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CallOverlayStyle.entries.forEach { st ->
                        FilterChip(
                            selected = settings.overlayStyle == st,
                            onClick = { viewModel.updateSettings { it.copy(overlayStyle = st) } },
                            label = { Text(st.label) }
                        )
                    }
                }

                Text("Default Position", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OverlayDefaultPosition.entries.forEach { pos ->
                        FilterChip(
                            selected = settings.overlayDefaultPosition == pos,
                            onClick = { viewModel.updateSettings { it.copy(overlayDefaultPosition = pos) } },
                            label = { Text(pos.label) }
                        )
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

                Button(
                    onClick = { viewModel.previewRingingOverlay() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Preview, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Live Preview Ringing Overlay")
                }
            }
        }

        // 4. Post-Call Notification (Notification Only)
        item {
            SettingsCard(title = "Post-Call Notification (No Popups)") {
                SettingSwitch("Post-Call Summary Notification", "Clean Android notification after call ends (never a popup)", settings.postCallNotificationEnabled) { v ->
                    viewModel.updateSettings { it.copy(postCallNotificationEnabled = v) }
                }
                SettingSwitch("Unknown Numbers Only", "Skip notification for saved contacts", settings.postCallUnknownOnly) { v ->
                    viewModel.updateSettings { it.copy(postCallUnknownOnly = v) }
                }

                Text("Notification Importance", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NotificationImportanceMode.entries.forEach { imp ->
                        FilterChip(
                            selected = settings.postCallImportance == imp,
                            onClick = { viewModel.updateSettings { it.copy(postCallImportance = imp) } },
                            label = { Text(imp.label) }
                        )
                    }
                }

                Text("Customize Action Buttons (Pick up to 3)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PostCallAction.entries.forEach { act ->
                        val selected = act in settings.postCallActions
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = if (selected) {
                                    settings.postCallActions - act
                                } else {
                                    (settings.postCallActions + act).takeLast(3)
                                }
                                viewModel.updateSettings { it.copy(postCallActions = next) }
                            },
                            label = { Text(act.label) }
                        )
                    }
                }

                FilledTonalButton(
                    onClick = { viewModel.testPostCallNotification() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.NotificationsActive, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Test Post-Call Notification")
                }
            }
        }

        // 5. Spam & Blocking Engine
        item {
            SettingsCard(title = "Spam & Blocking Controls") {
                Text("Spam Score Threshold: ${settings.spamScoreThreshold}/10", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = settings.spamScoreThreshold.toFloat(),
                    onValueChange = { v -> viewModel.updateSettings { it.copy(spamScoreThreshold = v.roundToInt()) } },
                    valueRange = 1f..10f,
                    steps = 8
                )

                Text("Reject Method", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RejectMethod.entries.forEach { method ->
                        FilterChip(
                            selected = settings.rejectMethod == method,
                            onClick = { viewModel.updateSettings { it.copy(rejectMethod = method) } },
                            label = { Text(method.label) }
                        )
                    }
                }

                SettingSwitch("Wait up to 1.5s for Live Auto-Reject", "Brief network check before ringing (guarded 1.5s max)", settings.waitForNetworkAutoReject) { v ->
                    viewModel.updateSettings { it.copy(waitForNetworkAutoReject = v) }
                }
                SettingSwitch("Notify on Auto-Blocked Call", "Silent alert when a spam call is dropped", settings.notifyOnAutoBlocked) { v ->
                    viewModel.updateSettings { it.copy(notifyOnAutoBlocked = v) }
                }

                Text("Dual-SIM Scope", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SimProtectionScope.entries.forEach { scope ->
                        FilterChip(
                            selected = settings.simProtectionScope == scope,
                            onClick = { viewModel.updateSettings { it.copy(simProtectionScope = scope) } },
                            label = { Text(scope.label) }
                        )
                    }
                }

                var ownNum by remember(settings.ownPhoneNumberHint) { mutableStateOf(settings.ownPhoneNumberHint) }
                OutlinedTextField(
                    value = ownNum,
                    onValueChange = {
                        ownNum = it
                        viewModel.updateSettings { s -> s.copy(ownPhoneNumberHint = it) }
                    },
                    label = { Text("Your Number Hint (for Neighbor Spoof detection)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 6. Lookup & Providers
        item {
            SettingsCard(title = "Lookup Providers & Tokens") {
                SettingSwitch("Demo / Mock Lookup Mode", "Return realistic sample caller profiles offline", settings.demoModeEnabled) { v ->
                    viewModel.updateSettings { it.copy(demoModeEnabled = v) }
                }
                SettingSwitch("Wi-Fi Only Network Lookup", "Use mobile data only for voice calls", settings.wifiOnlyLookup) { v ->
                    viewModel.updateSettings { it.copy(wifiOnlyLookup = v) }
                }

                OutlinedTextField(
                    value = tokenText,
                    onValueChange = { tokenText = it },
                    label = { Text("Truecaller installationId (Encrypted in Keystore)") },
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
                    Button(
                        onClick = {
                            viewModel.updateSettings { it.copy(truecallerInstallationId = tokenText.trim()) }
                            viewModel.postStatus("Encrypted token saved in Keystore")
                        }
                    ) { Text("Save Token") }
                    FilledTonalButton(onClick = {
                        viewModel.updateSettings { it.copy(truecallerInstallationId = tokenText.trim()) }
                        viewModel.testTruecallerConnection()
                    }) { Text("Test Connection") }
                    TextButton(onClick = { showTokenGuide = true }) { Text("Setup Guide") }
                }

                if (!connTestMsg.isNullOrBlank()) {
                    Text(connTestMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                Text("Region Endpoint", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TruecallerRegion.entries.forEach { reg ->
                        FilterChip(
                            selected = settings.truecallerRegion == reg,
                            onClick = { viewModel.updateSettings { it.copy(truecallerRegion = reg) } },
                            label = { Text(reg.label) }
                        )
                    }
                }

                Text("Network Timeout: ${String.format("%.1fs", settings.networkTimeoutMs / 1000f)}", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.networkTimeoutMs.toFloat(),
                    onValueChange = { v -> viewModel.updateSettings { it.copy(networkTimeoutMs = (v / 500f).roundToInt() * 500) } },
                    valueRange = 500f..4000f,
                    steps = 6
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Custom Self-Hosted Webhook", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(if (settings.webhookEnabled) settings.webhookUrlTemplate else "Disabled", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { showWebhookDialog = true }) { Text("Configure") }
                }
            }
        }

        // 7. Privacy, Cache & Backup
        item {
            SettingsCard(title = "Privacy, Storage & Backup") {
                SettingSwitch("App Lock (Biometric / Device PIN)", "Require authentication before opening TrueWave", settings.appLockEnabled) { v ->
                    viewModel.updateSettings { it.copy(appLockEnabled = v) }
                }

                Text("Local Room Cache TTL", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CacheTtlOption.entries.forEach { ttl ->
                        FilterChip(
                            selected = settings.cacheTtl == ttl,
                            onClick = { viewModel.updateSettings { it.copy(cacheTtl = ttl) } },
                            label = { Text(ttl.label) }
                        )
                    }
                }

                val estimatedKb = (cacheCount * 1.2f).roundToInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Cached Callers: $cacheCount (~$estimatedKb KB)", style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { viewModel.clearCache() }) { Text("Clear Cache") }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { exportBackupLauncher.launch("truewave-backup.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Backup, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                    FilledTonalButton(
                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import JSON")
                    }
                }
            }
        }

        // 8. About & Updates
        item {
            SettingsCard(title = "About & Updates") {
                Text("TrueWave v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("100% Open-Source • Zero Ads • Zero Analytics • GPL-3.0", style = MaterialTheme.typography.bodySmall)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { viewModel.checkForUpdates() }, modifier = Modifier.weight(1f)) {
                        Text("Check Updates")
                    }
                    FilledTonalButton(
                        onClick = { viewModel.openUrl("https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("GitHub Repo")
                    }
                }
                TextButton(onClick = { showLicenseDialog = true }) {
                    Text("View GPL-3.0 License & Credits")
                }
            }
        }
    }

    if (showTokenGuide) {
        val termuxCmd = "pkg install nodejs -y && npm i -g truecallerjs && truecallerjs login && truecallerjs -i"
        val pcCmd = "npx truecallerjs login && npx truecallerjs -i"
        AlertDialog(
            onDismissRequest = { showTokenGuide = false },
            title = { Text("How to Get Truecaller installationId") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "TrueWave works out of the box with offline TRAI 140/160 rules & custom blocklists. To unlock global live Caller ID, generate your personal installationId key:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Option A: Directly on Android (Termux)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(termuxCmd, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { viewModel.copyNumber(termuxCmd) }) { Text("Copy Termux Command") }
                        }
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Option B: Windows / Mac / Linux (Node.js)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(pcCmd, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { viewModel.copyNumber(pcCmd) }) { Text("Copy PC Command") }
                        }
                    }
                    Text(
                        "Verify your phone + OTP, copy the printed installationId, paste it in Settings, tap Save Token, then tap Test Connection. Stored locally with Android Keystore AES-256-GCM.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showTokenGuide = false }) { Text("Got It") }
            }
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
                    "TrueWave is licensed under the GNU General Public License v3.0 (GPL-3.0).\n\n" +
                        "Built with Jetpack Compose, Material 3 Expressive, Hilt, Room, DataStore, OkHttp, Kotlinx Serialization, and Jetpack Glance.\n\n" +
                        "Design aesthetic inspired by LastWave Native Material You."
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicenseDialog = false }) { Text("Close") }
            }
        )
    }

    updateResult?.let { upd ->
        AlertDialog(
            onDismissRequest = { viewModel.clearUpdateResult() },
            title = { Text(if (upd.isUpdateAvailable) "Update Available: ${upd.latestTag}" else "You're Up to Date (${upd.latestTag})") },
            text = { Text(upd.releaseNotes.take(400)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.openUrl(upd.apkDownloadUrl ?: upd.releaseUrl)
                    viewModel.clearUpdateResult()
                }) { Text(if (upd.isUpdateAvailable) "Download APK" else "Open Release") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.clearUpdateResult() }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ThemeLivePreviewCard(settings: TrueWaveSettings) {
    val style = LocalTrueWaveThemeStyle.current
    TrueWaveCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(
            alpha = if (style.isBasicLightweight) 0.28f else 0.48f
        ),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CallerAvatar(
                displayName = "Zomato Dispatch",
                isSpam = false,
                isVerified = true,
                tint = MaterialTheme.colorScheme.primary,
                size = 44.dp
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Zomato Order Delivery", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Icon(Icons.Rounded.Verified, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                }
                Text(
                    "${settings.themeCharacter.label} • ${settings.cornerPersonality.label} • ${settings.surfaceStyle.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = style.pillShape,
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = if (style.ultraLite) "60fps" else "Live",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    TrueWaveCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                content()
            }
        )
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
