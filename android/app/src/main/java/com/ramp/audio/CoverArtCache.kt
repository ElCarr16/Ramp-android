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

/**
 * [ID] Cache in-memory untuk thumbnail sampul album ([ImageBitmap]) dengan LRU, negative cache, dan batas konkurensi decode.
 * [EN] In-memory album cover art thumbnail cache ([ImageBitmap]) with LRU eviction, negative caching, and bounded decode concurrency.
 */
@OptIn(ExperimentalCoroutinesApi::class)
object CoverArtCache {

    // ID: Cache LRU hingga 240 thumbnail terdecode | EN: LRU cache holding up to 240 decoded thumbnails
    private val cache = LruCache<String, ImageBitmap>(240)

    // ID: Negative cache URI tanpa sampul agar tidak diekstrak ulang | EN: Negative cache of URIs without valid cover art to avoid redundant extraction
    private val missing = HashSet<String>()

    // ID: Batasi paralelisme decode ke 3 worker IO agar CPU/RAM stabil saat scroll | EN: Limit decode parallelism to 3 IO workers to avoid CPU/RAM spikes while scrolling
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(3)

    /**
     * [ID] Mengambil thumbnail dari cache secara sinkron tanpa operasi I/O.
     * [EN] Synchronously retrieves a cached thumbnail without triggering I/O.
     *
     * @param uri [ID] URI lagu sebagai kunci cache. / [EN] Track URI cache key.
     */
    fun peek(uri: String): ImageBitmap? = cache.get(uri)

    /**
     * [ID] Menghapus entri thumbnail dan status missing untuk [uri] (mis. setelah sampul diganti manual).
     * [EN] Evicts both the cached thumbnail and negative-cache entry for [uri] (e.g. after manual cover replacement).
     */
    fun invalidate(uri: String) {
        cache.remove(uri)
        synchronized(missing) { missing.remove(uri) }
    }

    /**
     * [ID] Memuat thumbnail sampul album untuk [uri] dengan urutan: cache memori -> sampul kustom lokal -> ekstraksi tag Rust FFI, lalu downsample <= 200px.
     * [EN] Loads an album cover thumbnail for [uri] via: memory cache -> local custom cover -> Rust FFI embedded tag extraction, then downsamples to <= 200px.
     *
     * @param context [ID] Konteks Android untuk `ContentResolver` & penyimpanan lokal. / [EN] Android context for `ContentResolver` & local storage.
     * @param uri [ID] URI konten berkas audio. / [EN] Audio content URI.
     * @param fileName [ID] Nama berkas sebagai petunjuk format bagi ekstraktor Rust. / [EN] File name format hint for the Rust extractor.
     */
    suspend fun getThumbnail(
        context: Context,
        uri: String,
        fileName: String
    ): ImageBitmap? {
        // ID: Jalur cepat dari LRU atau lewati jika tercatat missing | EN: Fast path from LRU or short-circuit if marked missing
        cache.get(uri)?.let { return it }
        val isMissing = synchronized(missing) { uri in missing }
        if (isMissing) return null

        return withContext(decodeDispatcher) {
            // ID: Double-check setelah masuk worker untuk mencegah decode ganda | EN: Double-check inside worker to prevent duplicate decodes
            cache.get(uri)?.let { return@withContext it }

            // ID: Prioritaskan sampul kustom pengguna sebelum ekstraksi tag dari berkas audio | EN: Prefer user custom cover bytes before extracting embedded art from audio file
            val customBytes = OnlineServices.loadCustomCoverBytes(context, uri)
            val rawBytes = customBytes ?: try {
                context.contentResolver.openFileDescriptor(Uri.parse(uri), "r")?.use { pfd ->
                    // ID: Lepas kepemilikan FD ke Rust agar dibaca dan ditutup di sisi native | EN: Detach FD ownership to Rust for native reading and closing
                    extractCoverArtFromFd(pfd.detachFd(), fileName)
                }
            } catch (_: Exception) {
                null
            }

            val bmp = if (rawBytes != null) {
                try {
                    // ID: Tahap 1 baca dimensi saja, lalu hitung inSampleSize kelipatan 2 target <= 200px | EN: Pass 1 reads bounds only, then computes power-of-2 inSampleSize targeting <= 200px
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 200 || bounds.outHeight / sample > 200) {
                        sample *= 2
                    }
                    // ID: Tahap 2 decode memakai RGB_565 (2 byte/piksel) demi hemat RAM | EN: Pass 2 decodes with RGB_565 (2 bytes/pixel) to minimize RAM usage
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)?.asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            } else null

            // ID: Simpan hasil valid ke LRU atau tandai missing pada negative cache | EN: Store valid bitmap in LRU or record URI in negative cache
            if (bmp != null) {
                cache.put(uri, bmp)
            } else {
                synchronized(missing) { missing.add(uri) }
            }
            bmp
        }
    }
}
