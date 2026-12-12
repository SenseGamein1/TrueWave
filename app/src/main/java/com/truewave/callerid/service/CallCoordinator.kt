package com.truewave.callerid.service

import com.truewave.callerid.data.calllog.CallLogRepository
import com.truewave.callerid.data.lookup.LookupRepository
import com.truewave.callerid.data.settings.SettingsRepository
import com.truewave.callerid.domain.model.LookupSource
import com.truewave.callerid.overlay.CallerOverlayManager
import com.truewave.callerid.util.PhoneNormalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallCoordinator @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val lookupRepository: LookupRepository,
    private val callLogRepository: CallLogRepository,
    private val overlayManager: CallerOverlayManager,
    private val postCallNotifier: PostCallNotifier
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateMachine = CallStateMachine()

    @Volatile
    private var lastAutoBlockedNumber: String = ""

    @Volatile
    private var lastAutoBlockedAtMs: Long = 0L

    fun markAutoBlocked(number: String) {
        lastAutoBlockedNumber = number
        lastAutoBlockedAtMs = System.currentTimeMillis()
    }

    fun onTelephonyState(state: TelephonyCallState, rawNumber: String?, simSlot: Int = 0) {
        val now = System.currentTimeMillis()
        val summary = synchronized(this) {
            stateMachine.onStateChanged(state, rawNumber, simSlot, now)
        }

        when (state) {
            TelephonyCallState.RINGING -> {
                val num = rawNumber.orEmpty()
                if (num == lastAutoBlockedNumber && (now - lastAutoBlockedAtMs) < 4000L) {
                    return
                }
                scope.launch {
                    val settings = settingsRepository.current()
                    if (!settings.overlayIncomingEnabled) return@launch
                    val contactInfo = callLogRepository.findContactInfo(num)
                    val contactName = contactInfo.displayName
                    if (settings.overlaySkipSavedContacts && !contactName.isNullOrBlank()) return@launch
                    val cached = lookupRepository.lookupCachedOnly(num, contactName)?.let {
                        it.copy(avatarUrl = it.avatarUrl.ifBlank { contactInfo.photoUri.orEmpty() })
                    }
                    overlayManager.showOrUpdate(
                        rawNumber = num,
                        isOutgoing = false,
                        isLoading = cached == null,
                        profile = cached
                    )
                    if (cached == null || cached.source == LookupSource.UNKNOWN) {
                        val resolved = lookupRepository.lookupFull(num, contactName)
                        overlayManager.updateProfile(resolved.copy(avatarUrl = resolved.avatarUrl.ifBlank { contactInfo.photoUri.orEmpty() }))
                    }
                }
            }

            TelephonyCallState.OFFHOOK -> {
                val num = rawNumber.orEmpty()
                scope.launch {
                    val settings = settingsRepository.current()
                    if (settings.overlayOutgoingEnabled && num.isNotBlank()) {
                        val contactInfo = callLogRepository.findContactInfo(num)
                        val contactName = contactInfo.displayName
                        if (settings.overlaySkipSavedContacts && !contactName.isNullOrBlank()) return@launch
                        val cached = lookupRepository.lookupCachedOnly(num, contactName)?.let {
                            it.copy(avatarUrl = it.avatarUrl.ifBlank { contactInfo.photoUri.orEmpty() })
                        }
                        overlayManager.showOrUpdate(
                            rawNumber = num,
                            isOutgoing = true,
                            isLoading = cached == null,
                            profile = cached
                        )
                        val resolved = lookupRepository.lookupFull(num, contactName)
                        overlayManager.updateProfile(resolved.copy(avatarUrl = resolved.avatarUrl.ifBlank { contactInfo.photoUri.orEmpty() }))
                    }
                }
            }

            TelephonyCallState.IDLE -> {
                // MANDATORY: Dismiss pre-call overlay immediately on IDLE
                overlayManager.dismiss()
                if (summary != null) {
                    handlePostCallNotification(summary)
                }
            }
        }
    }

    private fun handlePostCallNotification(summary: CallSessionSummary) {
        scope.launch {
            val settings = settingsRepository.current()
            if (!settings.postCallNotificationEnabled) return@launch

            val cleanNum = PhoneNormalizer.normalize(summary.number, settings.defaultCountryCode)
            if (cleanNum == lastAutoBlockedNumber && (summary.endedAtMs - lastAutoBlockedAtMs) < 6000L) {
                return@launch
            }

            val contactName = callLogRepository.findContactName(summary.number)
            if (settings.postCallUnknownOnly && !contactName.isNullOrBlank()) {
                return@launch
            }

            val profile = if (summary.number.isNotBlank()) {
                lookupRepository.lookupCachedOnly(summary.number, contactName)
                    ?: lookupRepository.lookupFull(summary.number, contactName)
            } else null

            postCallNotifier.showPostCallNotification(summary, profile, settings)
        }
    }
}
