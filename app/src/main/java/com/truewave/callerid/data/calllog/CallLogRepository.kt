package com.truewave.callerid.data.calllog

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.CallLog
import android.provider.ContactsContract
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.truewave.callerid.data.lookup.LookupRepository
import com.truewave.callerid.data.settings.SettingsRepository
import com.truewave.callerid.domain.model.CallDirection
import com.truewave.callerid.domain.model.RecentCallItem
import com.truewave.callerid.util.PhoneNormalizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class ContactLookupInfo(
    val displayName: String? = null,
    val photoUri: String? = null
)

@Singleton
class CallLogRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val lookupRepository: LookupRepository,
    private val settingsRepository: SettingsRepository
) {

    fun hasCallLogPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    suspend fun findContactInfo(rawNumber: String?): ContactLookupInfo = withContext(Dispatchers.IO) {
        if (rawNumber.isNullOrBlank() || !hasContactsPermission()) return@withContext ContactLookupInfo()
        try {
            val lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(rawNumber)
            )
            context.contentResolver.query(
                lookupUri,
                arrayOf(
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)?.takeIf { it.isNotBlank() }
                    val photo = cursor.getString(1)?.takeIf { it.isNotBlank() }
                    return@withContext ContactLookupInfo(name, photo)
                }
            }
            ContactLookupInfo()
        } catch (_: SecurityException) {
            ContactLookupInfo()
        } catch (_: Exception) {
            ContactLookupInfo()
        }
    }

    suspend fun findContactName(rawNumber: String?): String? = findContactInfo(rawNumber).displayName

    suspend fun loadRecentCalls(limit: Int = 120): List<RecentCallItem> = withContext(Dispatchers.IO) {
        if (!hasCallLogPermission()) return@withContext emptyList()
        val settings = settingsRepository.current()
        val simSlotMap = buildSimSlotMap()
        val items = mutableListOf<RecentCallItem>()
        val contactsAllowed = hasContactsPermission()
        val photoCache = if (contactsAllowed) preloadContactPhotosMap(settings.defaultCountryCode) else emptyMap()
        val lookupSnapshot = lookupRepository.buildLocalLookupSnapshot(settings)

        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.CACHED_PHOTO_URI,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.PHONE_ACCOUNT_ID
        )

        try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val photoIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_PHOTO_URI)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
                val accIdx = cursor.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)

                var count = 0
                while (cursor.moveToNext() && count < limit) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else count.toLong()
                    val rawNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    val cachedContact = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    var photoUri = if (photoIdx >= 0) cursor.getString(photoIdx)?.takeIf { it.isNotBlank() } else null
                    val type = if (typeIdx >= 0) cursor.getInt(typeIdx) else CallLog.Calls.INCOMING_TYPE
                    val dateMs = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    val durationSec = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                    val phoneAccountId = if (accIdx >= 0) cursor.getString(accIdx).orEmpty() else ""

                    val normalized = PhoneNormalizer.normalize(rawNumber, settings.defaultCountryCode)
                    if (photoUri == null && contactsAllowed && normalized.isNotEmpty()) {
                        photoUri = photoCache[normalized]
                    }

                    val direction = when (type) {
                        CallLog.Calls.INCOMING_TYPE -> CallDirection.INCOMING
                        CallLog.Calls.OUTGOING_TYPE -> CallDirection.OUTGOING
                        CallLog.Calls.MISSED_TYPE -> CallDirection.MISSED
                        CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> CallDirection.REJECTED
                        else -> CallDirection.UNKNOWN
                    }
                    val simSlot = resolveSimSlot(phoneAccountId, simSlotMap)
                    val cachedProfile = lookupSnapshot.resolveCached(normalized, cachedContact)

                    items += RecentCallItem(
                        id = id,
                        rawNumber = rawNumber,
                        normalizedNumber = normalized,
                        contactName = cachedContact?.takeIf { it.isNotBlank() },
                        contactPhotoUri = photoUri ?: cachedProfile?.avatarUrl?.takeIf { it.isNotBlank() },
                        direction = direction,
                        timestampMs = dateMs,
                        durationSec = durationSec,
                        simSlot = simSlot,
                        profile = cachedProfile
                    )
                    count++
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Exception) {
            return@withContext emptyList()
        }

        items
    }

    private fun preloadContactPhotosMap(defaultCountryCode: String): Map<String, String> {
        val map = HashMap<String, String>(64)
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
                ),
                "${ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI} IS NOT NULL",
                null,
                null
            )?.use { cursor ->
                val numCol = 0
                val photoCol = 1
                while (cursor.moveToNext()) {
                    val raw = cursor.getString(numCol) ?: continue
                    val photo = cursor.getString(photoCol)?.takeIf { it.isNotBlank() } ?: continue
                    val norm = PhoneNormalizer.normalize(raw, defaultCountryCode)
                    if (norm.isNotEmpty() && !map.containsKey(norm)) {
                        map[norm] = photo
                    }
                }
            }
        } catch (_: SecurityException) {
            return emptyMap()
        } catch (_: Exception) {
            return emptyMap()
        }
        return map
    }

    private fun buildSimSlotMap(): Map<String, Int> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            return emptyMap()
        }
        return try {
            val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                ?: return emptyMap()
            val list = sm.activeSubscriptionInfoList ?: return emptyMap()
            buildMap {
                list.forEach { info ->
                    val slot = info.simSlotIndex + 1
                    put(info.subscriptionId.toString(), slot)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        info.iccId?.takeIf { it.isNotBlank() }?.let { put(it, slot) }
                    }
                }
            }
        } catch (_: SecurityException) {
            emptyMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun resolveSimSlot(phoneAccountId: String, simMap: Map<String, Int>): Int {
        if (phoneAccountId.isBlank()) return 0
        simMap[phoneAccountId]?.let { return it }
        simMap.entries.firstOrNull { phoneAccountId.contains(it.key) }?.let { return it.value }
        return when {
            phoneAccountId.endsWith("0") -> 1
            phoneAccountId.endsWith("1") -> 2
            else -> 0
        }
    }
}
