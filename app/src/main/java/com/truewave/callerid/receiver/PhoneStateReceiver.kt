package com.truewave.callerid.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.truewave.callerid.service.CallCoordinator
import com.truewave.callerid.service.TelephonyCallState
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class PhoneStateReceiver : BroadcastReceiver() {

    @Inject
    lateinit var callCoordinator: CallCoordinator

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        @Suppress("DEPRECATION")
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        val state = when (stateStr) {
            TelephonyManager.EXTRA_STATE_RINGING -> TelephonyCallState.RINGING
            TelephonyManager.EXTRA_STATE_OFFHOOK -> TelephonyCallState.OFFHOOK
            TelephonyManager.EXTRA_STATE_IDLE -> TelephonyCallState.IDLE
            else -> return
        }
        callCoordinator.onTelephonyState(state, number)
    }
}
