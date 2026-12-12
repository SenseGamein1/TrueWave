package com.truewave.callerid.service

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import com.truewave.callerid.data.calllog.CallLogRepository
import com.truewave.callerid.data.lookup.LookupRepository
import com.truewave.callerid.data.settings.SettingsRepository
import com.truewave.callerid.domain.model.RejectMethod
import com.truewave.callerid.overlay.CallerOverlayManager
import com.truewave.callerid.util.PhoneNormalizer
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import javax.inject.Inject

@AndroidEntryPoint
class TrueWaveCallScreeningService : CallScreeningService() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var lookupRepository: LookupRepository
    @Inject lateinit var callLogRepository: CallLogRepository
    @Inject lateinit var overlayManager: CallerOverlayManager
    @Inject lateinit var postCallNotifier: PostCallNotifier
    @Inject lateinit var callCoordinator: CallCoordinator

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        val rawNumber = callDetails.handle?.schemeSpecificPart
        val isOutgoing = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            callDetails.callDirection == Call.Details.DIRECTION_OUTGOING
        } else {
            false
        }

        serviceScope.launch {
            val settings = settingsRepository.current()
            val contactInfo = callLogRepository.findContactInfo(rawNumber)
            val contactName = contactInfo.displayName
            val normalized = PhoneNormalizer.normalize(rawNumber, settings.defaultCountryCode)

            // 1. Evaluate synchronous-fast local rules (<50ms)
            var decision = lookupRepository.evaluateLocalScreening(
                rawNumber = rawNumber,
                contactName = contactName
            )

            // 2. Optional guarded <=1.5s network wait if enabled by user and local was inconclusive
            if (!isOutgoing &&
                !decision.shouldReject &&
                !decision.shouldSilence &&
                settings.waitForNetworkAutoReject &&
                settings.masterSpamShieldEnabled &&
                contactName.isNullOrBlank() &&
                normalized.isNotEmpty()
            ) {
                val quickProfile = withTimeoutOrNull(1500L) {
                    lookupRepository.lookupFull(normalized, contactName)
                }
                if (quickProfile != null) {
                    val isHighSpam = quickProfile.spamScore >= settings.spamScoreThreshold
                    decision = decision.copy(
                        shouldReject = isHighSpam && settings.autoRejectTopSpammers && settings.rejectMethod == RejectMethod.HANG_UP,
                        shouldSilence = isHighSpam && (settings.autoSilenceSuspectedSpam || settings.rejectMethod == RejectMethod.SILENCE_RINGER),
                        reason = if (isHighSpam) "Live Spam Score ${quickProfile.spamScore}/10" else "",
                        profile = quickProfile
                    )
                }
            }

            // 3. Respond to Telecom immediately so ringing never stalls
            val response = CallResponse.Builder()
                .setDisallowCall(decision.shouldReject)
                .setRejectCall(decision.shouldReject)
                .setSilenceCall(decision.shouldSilence)
                .setSkipCallLog(false)
                .setSkipNotification(decision.shouldReject)
                .build()
            respondToCall(callDetails, response)

            // 4. Record local Call Insights
            val wasCacheHit = decision.profile != null
            val isSpam = decision.shouldReject || decision.shouldSilence ||
                (decision.profile?.spamScore ?: 0) >= settings.spamScoreThreshold
            lookupRepository.recordInsight(
                normalizedNumber = normalized.ifBlank { "PRIVATE" },
                displayLabel = decision.profile?.displayName ?: PhoneNormalizer.formatDisplay(normalized),
                wasBlocked = decision.shouldReject,
                wasSpam = isSpam,
                wasCacheHit = wasCacheHit,
                reason = decision.reason
            )

            if (decision.shouldReject) {
                callCoordinator.markAutoBlocked(normalized.ifBlank { rawNumber.orEmpty() })
                if (settings.notifyOnAutoBlocked) {
                    postCallNotifier.showBlockedCallNotification(
                        rawNumber = normalized.ifBlank { "Private / Hidden" },
                        reason = decision.reason.ifBlank { "Spam Shield" }
                    )
                }
                return@launch
            }

            // 5. Show Pre-Call Overlay ONLY while ringing (or outgoing if enabled)
            val shouldShowOverlay = if (isOutgoing) settings.overlayOutgoingEnabled else settings.overlayIncomingEnabled
            if (shouldShowOverlay && !(settings.overlaySkipSavedContacts && !contactName.isNullOrBlank())) {
                val displayRaw = normalized.ifBlank { rawNumber.orEmpty() }
                overlayManager.showOrUpdate(
                    rawNumber = displayRaw,
                    isOutgoing = isOutgoing,
                    isLoading = decision.profile == null,
                    profile = decision.profile
                )

                val fullProfile = lookupRepository.lookupFull(displayRaw, contactName)
                overlayManager.updateProfile(fullProfile.copy(avatarUrl = fullProfile.avatarUrl.ifBlank { contactInfo.photoUri.orEmpty() }))
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
