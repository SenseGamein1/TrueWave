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
 * and remote caller avatar URLs (https://), with synchronous peek() and power-of-2 inSampleSize decoding.
 */
object AvatarBitmapLoader {

    private val cache = LruCache<String, ImageBitmap>(180)
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    fun peek(uriOrUrl: String?): ImageBitmap? {
        val key = uriOrUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return cache.get(key)
    }

    suspend fun load(context: Context, uriOrUrl: String?): ImageBitmap? {
        val key = uriOrUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            val bytes: ByteArray? = when {
                key.startsWith("content://") || key.startsWith("file://") -> {
                    runCatching {
                        context.contentResolver.openInputStream(Uri.parse(key))?.use { it.readBytes() }
                    }.getOrNull()
                }
                key.startsWith("https://") || key.startsWith("http://") -> {
                    runCatching {
                        val req = Request.Builder().url(key).get().build()
                        httpClient.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) resp.body?.bytes() else null
                        }
                    }.getOrNull()
                }
                else -> null
            }

            val imageBitmap = bytes?.let { decodeSampled(it, targetPx = 192)?.asImageBitmap() }
            if (imageBitmap != null) {
                cache.put(key, imageBitmap)
            }
            imageBitmap
        }
    }

    private fun decodeSampled(data: ByteArray, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return null

        var sample = 1
        while (w / (sample * 2) >= targetPx && h / (sample * 2) >= targetPx) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeByteArray(data, 0, data.size, decodeOpts) ?: return null
        return if (bmp.width > targetPx * 2 || bmp.height > targetPx * 2) {
            Bitmap.createScaledBitmap(bmp, targetPx, targetPx, true).also {
                if (it !== bmp) bmp.recycle()
            }
        } else {
            bmp
        }
    }
}
