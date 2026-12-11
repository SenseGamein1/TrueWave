package com.truewave.callerid.receiver

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.truewave.callerid.data.lookup.LookupRepository
import com.truewave.callerid.service.PostCallNotifier
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class PostCallActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_COPY = "com.truewave.callerid.action.COPY_NUMBER"
        const val ACTION_BLOCK = "com.truewave.callerid.action.BLOCK_NUMBER"
    }

    @Inject
    lateinit var lookupRepository: LookupRepository

    override fun onReceive(context: Context, intent: Intent) {
        val number = intent.getStringExtra(PostCallNotifier.EXTRA_NUMBER).orEmpty()
        val notifId = intent.getIntExtra(PostCallNotifier.EXTRA_NOTIF_ID, 0)
        if (number.isBlank()) return

        when (intent.action) {
            ACTION_COPY -> {
                runCatching {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Phone Number", number))
                    Toast.makeText(context, "Copied $number", Toast.LENGTH_SHORT).show()
                }
            }
            ACTION_BLOCK -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        lookupRepository.setCustomTag(
                            rawNumber = number,
                            isBlocked = true,
                            markedSpamOverride = true
                        )
                        if (notifId != 0) {
                            NotificationManagerCompat.from(context).cancel(notifId)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
