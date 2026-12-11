package com.truewave.callerid.overlay

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.truewave.callerid.data.settings.SettingsRepository
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.CallerProfile
import com.truewave.callerid.domain.model.OverlayDefaultPosition
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Manages the pre-call WindowManager ComposeView overlay strictly during ringing (or outgoing when enabled).
 * Always attaches OverlayLifecycleOwner before addView() and tears down cleanly inside try/catch on removeView().
 */
@Singleton
class CallerOverlayManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val uiState = MutableStateFlow(OverlayUiState())
    private val settingsState = MutableStateFlow(TrueWaveSettings())

    private var windowManager: WindowManager? = null
    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var overlayLayoutParams: WindowManager.LayoutParams? = null
    private var autoHideJob: Job? = null
    private var watchdogJob: Job? = null

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { settingsState.value = it }
        }
    }

    fun canDrawOverlay(): Boolean = Settings.canDrawOverlays(context)

    fun showOrUpdate(
        rawNumber: String,
        isOutgoing: Boolean,
        isLoading: Boolean,
        profile: CallerProfile?
    ) {
        scope.launch {
            if (!canDrawOverlay()) return@launch
            val settings = settingsRepository.current()
            settingsState.value = settings

            uiState.value = OverlayUiState(
                visible = true,
                rawNumber = rawNumber,
                isOutgoing = isOutgoing,
                isLoading = isLoading,
                minimized = uiState.value.minimized && composeView != null,
                profile = profile
            )

            if (composeView == null) {
                attachOverlay(settings)
            }
            scheduleTimeouts(settings)
        }
    }

    fun updateProfile(profile: CallerProfile) {
        if (composeView == null) return
        uiState.value = uiState.value.copy(
            isLoading = false,
            profile = profile
        )
    }

    fun dismiss() {
        scope.launch {
            detachOverlay()
        }
    }

    private fun attachOverlay(settings: TrueWaveSettings) {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val initialY = when (settings.overlayDefaultPosition) {
            OverlayDefaultPosition.TOP -> -360
            OverlayDefaultPosition.CENTER -> 0
            OverlayDefaultPosition.BOTTOM -> 360
            OverlayDefaultPosition.REMEMBER_DRAGGED -> settings.overlayDraggedOffsetY
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.CENTER_HORIZONTAL
            y = initialY
        }
        overlayLayoutParams = params

        val owner = OverlayLifecycleOwner()
        lifecycleOwner = owner

        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val st by uiState.collectAsState()
                val cfg by settingsState.collectAsState()
                if (st.visible) {
                    CallerOverlayContent(
                        state = st,
                        settings = cfg,
                        onDragDeltaY = { dy ->
                            val lp = overlayLayoutParams ?: return@CallerOverlayContent
                            lp.y = (lp.y + dy.roundToInt()).coerceIn(-700, 700)
                            runCatching { windowManager?.updateViewLayout(this, lp) }
                        },
                        onDragFinished = {
                            val currentY = overlayLayoutParams?.y ?: 0
                            scope.launch {
                                settingsRepository.update { it.copy(overlayDraggedOffsetY = currentY) }
                            }
                        },
                        onDismiss = { dismiss() },
                        onToggleMinimize = {
                            uiState.value = uiState.value.copy(minimized = !uiState.value.minimized)
                        },
                        onCopyNumber = { num ->
                            copyNumber(num)
                        },
                        onSilenceRinger = {
                            silenceRinger()
                        }
                    )
                }
            }
        }
        composeView = view

        runCatching {
            owner.onAttach()
            wm.addView(view, params)
        }.onFailure {
            detachOverlay()
        }
    }

    private fun detachOverlay() {
        autoHideJob?.cancel()
        watchdogJob?.cancel()
        uiState.value = OverlayUiState(visible = false)

        val view = composeView
        val owner = lifecycleOwner
        val wm = windowManager

        composeView = null
        lifecycleOwner = null
        overlayLayoutParams = null

        if (view != null) {
            runCatching { wm?.removeViewImmediate(view) }
                .onFailure { runCatching { wm?.removeView(view) } }
        }
        owner?.onDetach()
    }

    private fun scheduleTimeouts(settings: TrueWaveSettings) {
        autoHideJob?.cancel()
        if (settings.overlayAutoHideSeconds > 0) {
            autoHideJob = scope.launch {
                delay(settings.overlayAutoHideSeconds * 1000L)
                detachOverlay()
            }
        }
        // Hard safety watchdog (90s) so an overlay can NEVER stay stuck permanently
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            delay(90_000L)
            detachOverlay()
        }
    }

    private fun copyNumber(rawNumber: String) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("Phone Number", rawNumber))
        }
    }

    private fun silenceRinger() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                @Suppress("MissingPermission")
                tm?.silenceRinger()
            } else {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.ringerMode = AudioManager.RINGER_MODE_SILENT
            }
        }
    }
}
