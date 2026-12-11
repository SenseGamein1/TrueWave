package com.truewave.callerid

import com.truewave.callerid.domain.model.CallDirection
import com.truewave.callerid.service.CallStateMachine
import com.truewave.callerid.service.TelephonyCallState
import org.junit.Assert.*
import org.junit.Test

class CallStateMachineTest {

    @Test
    fun `tracks answered incoming call with accurate duration`() {
        val sm = CallStateMachine()
        assertNull(sm.onStateChanged(TelephonyCallState.RINGING, "+919876543210", simSlot = 1, nowMs = 1000L))
        assertNull(sm.onStateChanged(TelephonyCallState.OFFHOOK, null, simSlot = 1, nowMs = 6000L))
        val summary = sm.onStateChanged(TelephonyCallState.IDLE, null, simSlot = 1, nowMs = 48_000L)

        assertNotNull(summary)
        assertEquals("+919876543210", summary!!.number)
        assertEquals(CallDirection.INCOMING, summary.direction)
        assertEquals(42L, summary.durationSeconds)
        assertEquals(1, summary.simSlot)
    }

    @Test
    fun `tracks missed incoming call when IDLE follows RINGING`() {
        val sm = CallStateMachine()
        assertNull(sm.onStateChanged(TelephonyCallState.RINGING, "+919811223344", nowMs = 1000L))
        val summary = sm.onStateChanged(TelephonyCallState.IDLE, null, nowMs = 15_000L)

        assertNotNull(summary)
        assertEquals(CallDirection.MISSED, summary!!.direction)
        assertEquals(0L, summary.durationSeconds)
    }

    @Test
    fun `tracks outgoing call when OFFHOOK transitions to IDLE`() {
        val sm = CallStateMachine()
        assertNull(sm.onStateChanged(TelephonyCallState.OFFHOOK, "+918045678900", simSlot = 2, nowMs = 2000L))
        val summary = sm.onStateChanged(TelephonyCallState.IDLE, null, simSlot = 2, nowMs = 27_000L)

        assertNotNull(summary)
        assertEquals(CallDirection.OUTGOING, summary!!.direction)
        assertEquals(25L, summary.durationSeconds)
        assertEquals(2, summary.simSlot)
    }

    @Test
    fun `suppresses duplicate consecutive IDLE broadcasts within deduplication window`() {
        val sm = CallStateMachine(deduplicationWindowMs = 3500L)
        sm.onStateChanged(TelephonyCallState.RINGING, "+919876543210", nowMs = 1000L)
        val first = sm.onStateChanged(TelephonyCallState.IDLE, null, nowMs = 5000L)
        assertNotNull(first)

        // Repeated RINGING->IDLE or duplicate IDLE for same number within 3.5s
        sm.onStateChanged(TelephonyCallState.RINGING, "+919876543210", nowMs = 5500L)
        val duplicate = sm.onStateChanged(TelephonyCallState.IDLE, null, nowMs = 6200L)
        assertNull(duplicate)
    }
}
