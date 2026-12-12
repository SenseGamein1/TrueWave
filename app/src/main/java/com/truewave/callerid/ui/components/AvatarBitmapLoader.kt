package com.truewave.callerid.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Lightweight, zero-bloat in-memory LRU image loader for Android Contact photo URIs (content://)
 * and remote caller avatar URLs (https://).
 */
object AvatarBitmapLoader {

    private val cache = LruCache<String, ImageBitmap>(120)
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    suspend fun load(context: Context, uriOrUrl: String?): ImageBitmap? {
        val key = uriOrUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            val bitmap: Bitmap? = when {
                key.startsWith("content://") || key.startsWith("file://") -> {
                    runCatching {
                        context.contentResolver.openInputStream(Uri.parse(key))?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }.getOrNull()
                }
                key.startsWith("https://") || key.startsWith("http://") -> {
                    runCatching {
                        val req = Request.Builder().url(key).get().build()
                        httpClient.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                resp.body?.byteStream()?.use { stream ->
                                    BitmapFactory.decodeStream(stream)
                                }
                            } else null
                        }
                    }.getOrNull()
                }
                else -> null
            }

            val imageBitmap = bitmap?.let { bmp ->
                val scaled = if (bmp.width > 256 || bmp.height > 256) {
                    Bitmap.createScaledBitmap(bmp, 256, 256, true)
                } else bmp
                scaled.asImageBitmap()
            }
            if (imageBitmap != null) {
                cache.put(key, imageBitmap)
            }
            imageBitmap
        }
    }
}
