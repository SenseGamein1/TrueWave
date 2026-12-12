package com.truewave.callerid

import android.Manifest
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.truewave.callerid.domain.model.StartupTab
import com.truewave.callerid.service.PostCallNotifier
import com.truewave.callerid.ui.MainViewModel
import com.truewave.callerid.ui.PermissionHealth
import com.truewave.callerid.ui.components.CallerProfileCard
import com.truewave.callerid.ui.components.applePressScale
import com.truewave.callerid.ui.screens.*
import com.truewave.callerid.ui.theme.TrueWaveTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var requestedTabOverride by mutableStateOf<StartupTab?>(null)

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        handleDeepLinkIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            val permissionHealth by viewModel.permissionHealth.collectAsState()
            val selectedProfile by viewModel.selectedCallProfile.collectAsState()
            val statusMessage by viewModel.statusMessage.collectAsState()

            var isUnlocked by remember { mutableStateOf(!settings.appLockEnabled) }
            LaunchedEffect(settings.appLockEnabled) {
                if (settings.appLockEnabled && !isUnlocked) {
                    promptBiometricUnlock { success ->
                        if (success) isUnlocked = true
                    }
                } else if (!settings.appLockEnabled) {
                    isUnlocked = true
                }
            }

            val startTab = remember(settings.startupTab) {
                when (intent.getStringExtra("open_tab")) {
                    "search" -> StartupTab.SEARCH
                    "protection" -> StartupTab.PROTECTION
                    "settings" -> StartupTab.SETTINGS
                    else -> settings.startupTab
                }
            }
            var currentTab by remember(startTab) { mutableStateOf(startTab) }
            LaunchedEffect(requestedTabOverride) {
                requestedTabOverride?.let {
                    currentTab = it
                    requestedTabOverride = null
                }
            }
            var showOnboarding by remember(settings.onboardingCompleted) { mutableStateOf(!settings.onboardingCompleted) }

            val snackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(statusMessage) {
                statusMessage?.let {
                    snackbarHostState.showSnackbar(it)
                    viewModel.clearStatusMessage()
                }
            }

            val roleLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { viewModel.refreshPermissions() }

            val runtimePermsLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.refreshPermissions()
                viewModel.refreshRecents()
            }

            val requestRuntimePerms = {
                val perms = buildList {
                    add(Manifest.permission.READ_CALL_LOG)
                    add(Manifest.permission.READ_CONTACTS)
                    add(Manifest.permission.READ_PHONE_STATE)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        add(Manifest.permission.ANSWER_PHONE_CALLS)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }.toTypedArray()
                runtimePermsLauncher.launch(perms)
            }

            val requestScreeningRole = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val rm = getSystemService(RoleManager::class.java)
                    if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                        roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                    }
                }
            }

            val requestOverlay = {
                val i = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                startActivity(i)
            }

            @SuppressLint("BatteryLife")
            val requestBattery: () -> Unit = {
                runCatching {
                    val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
                    startActivity(i)
                }
            }

            val openAppInfo = {
                val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                startActivity(i)
            }

            TrueWaveTheme(settings = settings) {
                val haptic = LocalHapticFeedback.current

                if (!isUnlocked && settings.appLockEnabled) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(16.dp))
                            Text("TrueWave Locked", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = {
                                promptBiometricUnlock { ok -> if (ok) isUnlocked = true }
                            }) {
                                Text("Unlock with Biometric / PIN")
                            }
                        }
                    }
                    return@TrueWaveTheme
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    val isUltraLite = com.truewave.callerid.ui.theme.LocalUltraLiteMode.current
                    val saveableStateHolder = rememberSaveableStateHolder()
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                if (isUltraLite) {
                                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                } else {
                                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                    (slideInHorizontally(
                                        animationSpec = tween(240, easing = FastOutSlowInEasing),
                                        initialOffsetX = { fullWidth -> (fullWidth * 0.08f * dir).toInt() }
                                    ) + fadeIn(tween(220)) + scaleIn(
                                        initialScale = 0.985f,
                                        animationSpec = tween(240, easing = FastOutSlowInEasing)
                                    )) togetherWith (slideOutHorizontally(
                                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                                        targetOffsetX = { fullWidth -> (-fullWidth * 0.06f * dir).toInt() }
                                    ) + fadeOut(tween(150)) + scaleOut(
                                        targetScale = 0.985f,
                                        animationSpec = tween(180)
                                    ))
                                }
                            },
                            label = "tabTransition"
                        ) { activeTab ->
                            saveableStateHolder.SaveableStateProvider(activeTab.name) {
                                when (activeTab) {
                                    StartupTab.RECENTS -> RecentsScreen(
                                        viewModel = viewModel,
                                        settings = settings,
                                        permissionHealth = permissionHealth,
                                        onRequestCallLogPermission = requestRuntimePerms,
                                        onNavigateToProtection = { currentTab = StartupTab.PROTECTION },
                                        onNavigateToSearch = { currentTab = StartupTab.SEARCH },
                                        onNavigateToSettings = { currentTab = StartupTab.SETTINGS }
                                    )
                                    StartupTab.SEARCH -> SearchScreen(
                                        viewModel = viewModel,
                                        settings = settings
                                    )
                                    StartupTab.PROTECTION -> ProtectionScreen(
                                        viewModel = viewModel,
                                        settings = settings
                                    )
                                    StartupTab.SETTINGS -> SettingsScreen(
                                        viewModel = viewModel,
                                        settings = settings,
                                        permissionHealth = permissionHealth,
                                        onRequestCallScreeningRole = requestScreeningRole,
                                        onRequestOverlayPermission = requestOverlay,
                                        onRequestRuntimePermissions = requestRuntimePerms,
                                        onRequestBatteryOptimization = requestBattery,
                                        onOpenAppInfo = openAppInfo
                                    )
                                }
                            }
                        }

                        // Floating Apple + Material 3 Expressive Capsule Dock
                        TrueWaveFloatingCapsuleDock(
                            currentTab = currentTab,
                            ultraLite = isUltraLite,
                            onSelect = { tab ->
                                if (settings.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                currentTab = tab
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }

                // Rich Contact-Poster Call Detail Bottom Sheet
                selectedProfile?.let { profile ->
                    ModalBottomSheet(onDismissRequest = { viewModel.closeCallDetail() }) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            CallerProfileCard(
                                profile = profile,
                                spamThreshold = settings.spamScoreThreshold,
                                onCall = { viewModel.dialNumber(profile.normalizedNumber) },
                                onWhatsApp = { viewModel.openWhatsApp(profile.normalizedNumber) },
                                onTelegram = { viewModel.openTelegram(profile.normalizedNumber) },
                                onSms = { viewModel.sendSms(profile.normalizedNumber) },
                                onSave = { viewModel.saveContact(profile.normalizedNumber, profile.displayName) },
                                onCopy = { viewModel.copyNumber(profile.normalizedNumber) },
                                onToggleBlock = {
                                    viewModel.saveCustomTag(profile.normalizedNumber, isBlocked = !profile.isBlocked)
                                },
                                onToggleVip = {
                                    viewModel.saveCustomTag(profile.normalizedNumber, isVip = !profile.isVip)
                                },
                                onToggleSpamOverride = { markSpam ->
                                    viewModel.saveCustomTag(profile.normalizedNumber, markedSpam = markSpam)
                                },
                                onSaveNote = { nick, note ->
                                    viewModel.saveCustomTag(profile.normalizedNumber, nickname = nick, note = note)
                                },
                                onRefresh = { viewModel.refreshProfileDetail(profile.normalizedNumber) }
                            )
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                }

                if (showOnboarding) {
                    OnboardingDialog(
                        health = permissionHealth,
                        onGrantRuntime = requestRuntimePerms,
                        onGrantOverlay = requestOverlay,
                        onGrantRole = requestScreeningRole,
                        onFinish = {
                            showOnboarding = false
                            viewModel.updateSettings { it.copy(onboardingCompleted = true) }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
        viewModel.refreshRecents()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("demo_showcase", false) == true) {
            viewModel.enableDemoShowcase()
        }
        when (intent?.getStringExtra("open_tab")) {
            "recents" -> requestedTabOverride = StartupTab.RECENTS
            "search" -> requestedTabOverride = StartupTab.SEARCH
            "protection" -> requestedTabOverride = StartupTab.PROTECTION
            "settings" -> requestedTabOverride = StartupTab.SETTINGS
        }
        when (intent?.getStringExtra("showcase_action")) {
            "preview_overlay" -> viewModel.previewRingingOverlay()
            "test_postcall" -> viewModel.testPostCallNotification(forceHeadsUp = true)
        }
        val number = intent?.getStringExtra(PostCallNotifier.EXTRA_OPEN_NOTE_NUMBER)
            ?: intent?.getStringExtra(PostCallNotifier.EXTRA_NUMBER)
        if (!number.isNullOrBlank()) {
            viewModel.openProfileByNumber(number)
        }
    }

    private fun promptBiometricUnlock(onResult: (Boolean) -> Unit) {
        val bm = BiometricManager.from(this)
        val canAuth = bm.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            onResult(true)
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(true)
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onResult(false)
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock TrueWave")
            .setSubtitle("Verify your identity to access call logs & spam rules")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }
}

@Composable
private fun TrueWaveFloatingCapsuleDock(
    currentTab: StartupTab,
    ultraLite: Boolean,
    onSelect: (StartupTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val items: List<Triple<StartupTab, ImageVector, String>> = listOf(
        Triple(StartupTab.RECENTS, Icons.Rounded.History, "Recents"),
        Triple(StartupTab.SEARCH, Icons.Rounded.Search, "Lookup"),
        Triple(StartupTab.PROTECTION, Icons.Rounded.Shield, "Shield"),
        Triple(StartupTab.SETTINGS, Icons.Rounded.Tune, "Settings")
    )
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
        shadowElevation = if (ultraLite) 0.dp else 10.dp,
        tonalElevation = if (ultraLite) 0.dp else 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (tab, icon, label) ->
                val selected = currentTab == tab
                val itemWeight by animateFloatAsState(
                    targetValue = if (selected) 1.55f else 0.85f,
                    animationSpec = if (ultraLite) androidx.compose.animation.core.snap() else spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dockWeight"
                )
                val pillBg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dockPillBg"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dockTint"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected && !ultraLite) 1.1f else 1f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                    label = "dockIconScale"
                )
                Surface(
                    onClick = { onSelect(tab) },
                    shape = CircleShape,
                    color = pillBg,
                    modifier = Modifier.weight(itemWeight).applePressScale()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = iconTint,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        AnimatedVisibility(
                            visible = selected,
                            enter = expandHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                            exit = shrinkHorizontally(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(tween(120))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingDialog(
    health: PermissionHealth,
    onGrantRuntime: () -> Unit,
    onGrantOverlay: () -> Unit,
    onGrantRole: () -> Unit,
    onFinish: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onFinish,
        title = { Text("Welcome to TrueWave", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "100% open-source, ad-free Caller ID & Spam Shield designed for fast 60fps performance.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Quick 3-Tap Setup:", fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("1. Call Screening Role", modifier = Modifier.weight(1f))
                            TextButton(onClick = onGrantRole) {
                                Text(if (health.callScreeningRole) "Done" else "Set")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("2. Caller Overlay", modifier = Modifier.weight(1f))
                            TextButton(onClick = onGrantOverlay) {
                                Text(if (health.overlay) "Done" else "Allow")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("3. Call Log & Alerts", modifier = Modifier.weight(1f))
                            TextButton(onClick = onGrantRuntime) {
                                Text(if (health.callLog && health.notifications) "Done" else "Grant")
                            }
                        }
                    }
                }
                Text(
                    "TrueWave starts in real Caller ID mode with auto-blocking OFF by default — turn on Block Spam Calls anytime in the Shield tab, and add your Truecaller key in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onFinish) { Text("Start Using TrueWave") }
        }
    )
}
