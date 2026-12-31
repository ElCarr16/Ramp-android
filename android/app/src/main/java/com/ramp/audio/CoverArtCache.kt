package com.ramp.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import uniffi.ramp_core.extractCoverArtFromFd

@OptIn(ExperimentalCoroutinesApi::class)
object CoverArtCache {

    private val cache = LruCache<String, ImageBitmap>(240)
    private val missing = HashSet<String>()
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(3)

    fun peek(uri: String): ImageBitmap? = cache.get(uri)

    fun invalidate(uri: String) {
        cache.remove(uri)
        synchronized(missing) { missing.remove(uri) }
    }

    suspend fun getThumbnail(
        context: Context,
        uri: String,
        fileName: String
    ): ImageBitmap? {
        cache.get(uri)?.let { return it }
        val isMissing = synchronized(missing) { uri in missing }
        if (isMissing) return null

        return withContext(decodeDispatcher) {
            cache.get(uri)?.let { return@withContext it }

            val customBytes = OnlineServices.loadCustomCoverBytes(context, uri)
            val rawBytes = customBytes ?: try {
                context.contentResolver.openFileDescriptor(Uri.parse(uri), "r")?.use { pfd ->
                    extractCoverArtFromFd(pfd.detachFd(), fileName)
                }
            } catch (_: Exception) {
                null
            }

            val bmp = if (rawBytes != null) {
                try {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 200 || bounds.outHeight / sample > 200) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)?.asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            } else null

            if (bmp != null) {
                cache.put(uri, bmp)
            } else {
                synchronized(missing) { missing.add(uri) }
            }
            bmp
        }
    }
}
