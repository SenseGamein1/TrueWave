package com.truewave.callerid.service

import com.truewave.callerid.domain.model.CallDirection

enum class TelephonyCallState {
    IDLE,
    RINGING,
    OFFHOOK
}

data class CallSessionSummary(
    val number: String,
    val direction: CallDirection,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationSeconds: Long,
    val simSlot: Int = 0
)

/**
 * Pure, deterministic Dual-SIM Call State Machine tracking:
 * - IDLE -> RINGING -> OFFHOOK -> IDLE (Answered Incoming)
 * - IDLE -> RINGING -> IDLE (Missed Incoming)
 * - IDLE -> OFFHOOK -> IDLE (Outgoing)
 * Includes a deduplication window so repeated OS broadcasts never spawn duplicate post-call notifications.
 */
class CallStateMachine(
    private val deduplicationWindowMs: Long = 3500L
) {
    private var currentState: TelephonyCallState = TelephonyCallState.IDLE
    private var activeNumber: String = ""
    private var activeSimSlot: Int = 0
    private var wasIncomingRinging: Boolean = false
    private var ringStartMs: Long = 0L
    private var offhookStartMs: Long = 0L

    private var lastSummaryNumber: String = ""
    private var lastSummaryTimestampMs: Long = -10_000L

    fun onStateChanged(
        newState: TelephonyCallState,
        incomingOrOutgoingNumber: String? = null,
        simSlot: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ): CallSessionSummary? {
        val cleanNum = incomingOrOutgoingNumber?.trim().orEmpty()
        if (cleanNum.isNotEmpty()) {
            activeNumber = cleanNum
        }
        if (simSlot > 0) {
            activeSimSlot = simSlot
        }

        return when (newState) {
            TelephonyCallState.RINGING -> {
                if (currentState == TelephonyCallState.IDLE) {
                    wasIncomingRinging = true
                    ringStartMs = nowMs
                    offhookStartMs = 0L
                }
                currentState = TelephonyCallState.RINGING
                null
            }

            TelephonyCallState.OFFHOOK -> {
                if (currentState == TelephonyCallState.IDLE) {
                    wasIncomingRinging = false
                    ringStartMs = nowMs
                }
                if (offhookStartMs == 0L) {
                    offhookStartMs = nowMs
                }
                currentState = TelephonyCallState.OFFHOOK
                null
            }

            TelephonyCallState.IDLE -> {
                val previous = currentState
                currentState = TelephonyCallState.IDLE
                if (previous == TelephonyCallState.IDLE) {
                    return null
                }

                val direction = when {
                    previous == TelephonyCallState.RINGING && wasIncomingRinging -> CallDirection.MISSED
                    wasIncomingRinging -> CallDirection.INCOMING
                    else -> CallDirection.OUTGOING
                }

                val durationSec = if (offhookStartMs > 0L && nowMs >= offhookStartMs) {
                    (nowMs - offhookStartMs) / 1000L
                } else {
                    0L
                }

                val summaryNumber = activeNumber
                val summarySim = activeSimSlot
                val startMs = if (ringStartMs > 0L) ringStartMs else nowMs

                // Reset session state
                activeNumber = ""
                activeSimSlot = 0
                wasIncomingRinging = false
                ringStartMs = 0L
                offhookStartMs = 0L

                // Deduplicate identical consecutive IDLE notifications within window
                val isDuplicate = summaryNumber == lastSummaryNumber &&
                    (nowMs - lastSummaryTimestampMs) in 0..deduplicationWindowMs
                if (isDuplicate) {
                    return null
                }

                lastSummaryNumber = summaryNumber
                lastSummaryTimestampMs = nowMs

                CallSessionSummary(
                    number = summaryNumber,
                    direction = direction,
                    startedAtMs = startMs,
                    endedAtMs = nowMs,
                    durationSeconds = durationSec,
                    simSlot = summarySim
                )
            }
        }
    }

    fun currentState(): TelephonyCallState = currentState
}
