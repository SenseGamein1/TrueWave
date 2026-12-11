package com.truewave.callerid.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.truewave.callerid.MainActivity
import com.truewave.callerid.R
import com.truewave.callerid.data.settings.TrueWaveSettings
import com.truewave.callerid.domain.model.*
import com.truewave.callerid.receiver.PostCallActionReceiver
import com.truewave.callerid.util.PhoneNormalizer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PostCallNotifier @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val CHANNEL_SILENT = "truewave_post_call_silent"
        const val CHANNEL_DEFAULT = "truewave_post_call_default"
        const val CHANNEL_HEADS_UP = "truewave_post_call_headsup"
        const val CHANNEL_BLOCKED = "truewave_blocked_calls"

        const val EXTRA_NUMBER = "extra_number"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val EXTRA_OPEN_NOTE_NUMBER = "extra_open_note_number"
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channels = listOf(
            NotificationChannel(CHANNEL_SILENT, "Post-Call Summary (Silent)", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Clean post-call caller summary with zero sound or popups."
                setShowBadge(false)
            },
            NotificationChannel(CHANNEL_DEFAULT, "Post-Call Summary (Standard)", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Post-call summary notification."
            },
            NotificationChannel(CHANNEL_HEADS_UP, "Post-Call Summary (Heads-Up)", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "High-priority post-call caller summary."
            },
            NotificationChannel(CHANNEL_BLOCKED, "Auto-Blocked Spam Alerts", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Silent log notifications when TrueWave blocks a spam call."
                setShowBadge(false)
            }
        )
        channels.forEach { nm.createNotificationChannel(it) }
    }

    fun showPostCallNotification(
        summary: CallSessionSummary,
        profile: CallerProfile?,
        settings: TrueWaveSettings,
        forceHeadsUp: Boolean = false
    ) {
        if (!settings.postCallNotificationEnabled) return
        if (!canPostNotifications()) return
        ensureChannels()

        val displayNumber = PhoneNormalizer.formatDisplay(
            profile?.normalizedNumber?.ifBlank { summary.number } ?: summary.number
        )
        val callerName = profile?.displayName?.takeIf { it.isNotBlank() } ?: displayNumber
        val spamBadge = when {
            profile == null -> "Unknown"
            profile.isBlocked || profile.verdict == SpamVerdict.BLOCKED -> "BLOCKED"
            profile.spamScore >= settings.spamScoreThreshold -> "SPAM ${profile.spamScore}/10"
            profile.spamScore >= 4 -> "Suspected Spam (${profile.spamScore}/10)"
            profile.isVerified -> "Verified"
            else -> "Safe"
        }

        val durationText = formatDuration(summary.durationSeconds)
        val metaParts = buildList {
            add("${summary.direction.label}${if (durationText.isNotEmpty()) " ($durationText)" else ""}")
            if (callerName != displayNumber) add(displayNumber)
            val carrierRegion = listOfNotNull(
                profile?.carrier?.takeIf { it.isNotBlank() },
                profile?.region?.takeIf { it.isNotBlank() }
            ).joinToString(", ")
            if (carrierRegion.isNotBlank()) add(carrierRegion)
        }

        val effectiveImportance = if (forceHeadsUp) NotificationImportanceMode.HEADS_UP else settings.postCallImportance
        val channelId = when (effectiveImportance) {
            NotificationImportanceMode.SILENT -> CHANNEL_SILENT
            NotificationImportanceMode.DEFAULT -> CHANNEL_DEFAULT
            NotificationImportanceMode.HEADS_UP -> CHANNEL_HEADS_UP
        }
        val priority = when (effectiveImportance) {
            NotificationImportanceMode.SILENT -> NotificationCompat.PRIORITY_LOW
            NotificationImportanceMode.DEFAULT -> NotificationCompat.PRIORITY_DEFAULT
            NotificationImportanceMode.HEADS_UP -> NotificationCompat.PRIORITY_HIGH
        }

        val notifColor = when {
            profile?.isBlocked == true || (profile?.spamScore ?: 0) >= settings.spamScoreThreshold -> Color.parseColor("#EF4444")
            (profile?.spamScore ?: 0) >= 4 -> Color.parseColor("#F59E0B")
            else -> Color.parseColor("#0EA5E9")
        }
        val largeBitmap = createAvatarBitmap(callerName, notifColor)

        val notifId = (summary.number.hashCode() xor summary.endedAtMs.toInt()).let {
            if (it == 0) 4001 else kotlin.math.abs(it)
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NUMBER, summary.number)
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_tile_shield)
            .setLargeIcon(largeBitmap)
            .setColor(notifColor)
            .setSubText("Call Summary • $spamBadge")
            .setContentTitle(callerName)
            .setContentText(metaParts.joinToString(" • "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(metaParts.joinToString(" • ")))
            .setContentIntent(openAppPending)
            .setAutoCancel(true)
            .setPriority(priority)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (settings.postCallAutoDismissMinutes > 0) {
            builder.setTimeoutAfter(settings.postCallAutoDismissMinutes * 60_000L)
        }

        val actionNumber = profile?.normalizedNumber?.ifBlank { summary.number } ?: summary.number
        if (actionNumber.isNotBlank()) {
            settings.postCallActions.take(3).forEachIndexed { idx, action ->
                buildAction(action, actionNumber, callerName, notifId, idx)?.let {
                    builder.addAction(it)
                }
            }
        }

        runCatching {
            @Suppress("MissingPermission")
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
    }

    fun showBlockedCallNotification(rawNumber: String, reason: String) {
        if (!canPostNotifications()) return
        ensureChannels()
        val notifId = kotlin.math.abs(rawNumber.hashCode().coerceAtLeast(100)) + 9000
        val openIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_BLOCKED)
            .setSmallIcon(R.drawable.ic_tile_shield)
            .setContentTitle("Blocked Spam Call")
            .setContentText("${PhoneNormalizer.formatDisplay(rawNumber)} • $reason")
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        runCatching {
            @Suppress("MissingPermission")
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }

    private fun buildAction(
        action: PostCallAction,
        number: String,
        callerName: String,
        notifId: Int,
        index: Int
    ): NotificationCompat.Action? {
        val reqCode = notifId * 10 + index
        val pending: PendingIntent = when (action) {
            PostCallAction.SAVE_CONTACT -> {
                val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                    type = ContactsContract.RawContacts.CONTENT_TYPE
                    putExtra(ContactsContract.Intents.Insert.PHONE, number)
                    if (callerName != number) {
                        putExtra(ContactsContract.Intents.Insert.NAME, callerName)
                    }
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                PendingIntent.getActivity(
                    context, reqCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            PostCallAction.COPY_NUMBER -> {
                val intent = Intent(context, PostCallActionReceiver::class.java).apply {
                    this.action = PostCallActionReceiver.ACTION_COPY
                    putExtra(EXTRA_NUMBER, number)
                    putExtra(EXTRA_NOTIF_ID, notifId)
                }
                PendingIntent.getBroadcast(
                    context, reqCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            PostCallAction.BLOCK_NUMBER -> {
                val intent = Intent(context, PostCallActionReceiver::class.java).apply {
                    this.action = PostCallActionReceiver.ACTION_BLOCK
                    putExtra(EXTRA_NUMBER, number)
                    putExtra(EXTRA_NOTIF_ID, notifId)
                }
                PendingIntent.getBroadcast(
                    context, reqCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            PostCallAction.WHATSAPP -> {
                val digits = number.filter { it.isDigit() }
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                PendingIntent.getActivity(
                    context, reqCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            PostCallAction.CALL_BACK -> {
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                PendingIntent.getActivity(
                    context, reqCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            PostCallAction.ADD_NOTE -> {
                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_OPEN_NOTE_NUMBER, number)
                }
                PendingIntent.getActivity(
                    context, reqCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }
        return NotificationCompat.Action.Builder(0, action.label, pending).build()
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun createAvatarBitmap(name: String, bgColor: Int): Bitmap {
        val sizePx = 128
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, circlePaint)

        val words = name.trim().split(Regex("\\s+")).filter { it.any { c -> c.isLetter() } }
        val initials = when {
            words.isEmpty() -> "TW"
            words.size == 1 -> words[0].filter { it.isLetter() }.take(2).uppercase()
            else -> "${words[0].first { it.isLetter() }.uppercaseChar()}${words[1].first { it.isLetter() }.uppercaseChar()}"
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 48f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val yOffset = (canvas.height / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(initials, sizePx / 2f, yOffset, textPaint)
        return bmp
    }

    private fun formatDuration(seconds: Long): String {
        if (seconds <= 0) return ""
        val mins = seconds / 60
        val secs = seconds % 60
        return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
    }
}
