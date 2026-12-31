package com.ramp.audio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import uniffi.ramp_core.LyricsData
import uniffi.ramp_core.parseLyricsText
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * [ID] Kandidat hasil pencarian lirik daring dari layanan LRCLIB.
 * [EN] Online lyrics search candidate returned by LRCLIB.
 *
 * @property trackName [ID] Judul lagu. / [EN] Track title.
 * @property artistName [ID] Nama artis. / [EN] Artist name.
 * @property albumName [ID] Nama album (opsional). / [EN] Album name (optional).
 * @property isSynced [ID] `true` jika lirik memiliki timestamp LRC. / [EN] `true` if timestamped synced LRC.
 * @property rawLrc [ID] Konten mentah lirik (LRC/plain text). / [EN] Raw lyrics content (LRC or plain text).
 */
data class OnlineLrcCandidate(
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val isSynced: Boolean,
    val rawLrc: String
)

/**
 * [ID] Pengelola pencarian lirik daring (LRCLIB) beserta cache `.lrc` lokal di internal storage.
 * [EN] Manages online lyrics lookup (LRCLIB) and local `.lrc` disk caching in internal storage.
 */
object OnlineLyricsLookup {

    /**
     * [ID] Menghasilkan berkas cache `.lrc` untuk [trackUri] memakai 24 karakter hex SHA-256 agar nama berkas aman.
     * [EN] Resolves the `.lrc` cache file for [trackUri] using a 24-char SHA-256 hex digest for filesystem safety.
     */
    private fun cacheFileFor(context: Context, trackUri: String): File {
        val dir = File(context.filesDir, "lyrics_cache")
        if (!dir.exists()) dir.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(trackUri.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)
        return File(dir, "$digest.lrc")
    }

    /**
     * [ID] Memuat dan mem-parse lirik dari cache lokal untuk [trackUri], atau `null` bila belum ada/kosong.
     * [EN] Loads and parses locally cached lyrics for [trackUri], returning `null` if absent or blank.
     */
    suspend fun loadCachedLyrics(context: Context, trackUri: String): LyricsData? =
        withContext(Dispatchers.IO) {
            val file = cacheFileFor(context, trackUri)
            if (!file.exists()) return@withContext null
            try {
                val raw = file.readText()
                if (raw.isBlank()) null else parseLyricsText(raw, "Cached LRC")
            } catch (_: Exception) {
                null
            }
        }

    /**
     * [ID] Menyimpan teks lirik mentah [rawLrc] ke cache lokal lalu mem-parse-nya menjadi [LyricsData].
     * [EN] Persists [rawLrc] to the local cache and returns the parsed [LyricsData].
     */
    suspend fun saveCachedLyrics(context: Context, trackUri: String, rawLrc: String): LyricsData =
        withContext(Dispatchers.IO) {
            try {
                cacheFileFor(context, trackUri).writeText(rawLrc)
            } catch (_: Exception) {
            }
            parseLyricsText(rawLrc, "LRCLIB")
        }

    /**
     * [ID] Mencari kandidat lirik melalui API publik LRCLIB (`https://lrclib.net/api/search`) dengan prioritas lirik tersinkronisasi.
     * [EN] Queries the public LRCLIB search API (`https://lrclib.net/api/search`), prioritizing synced lyrics over plain text.
     *
     * @param query [ID] Kata kunci pencarian (judul/artis). / [EN] Search query (title/artist).
     */
    suspend fun searchLrclib(query: String): Result<List<OnlineLrcCandidate>> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Empty query"))
            try {
                // ID: Permintaan HTTP GET ke LRCLIB dengan timeout & User-Agent | EN: HTTP GET request to LRCLIB with timeouts and User-Agent
                val encoded = URLEncoder.encode(q, "UTF-8")
                val url = URL("https://lrclib.net/api/search?q=$encoded")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 10000
                    setRequestProperty("User-Agent", "RAMP-Android/0.1.0")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext Result.failure(RuntimeException("HTTP $code from LRCLIB"))
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(body)
                val out = mutableListOf<OnlineLrcCandidate>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    // ID: Utamakan syncedLyrics, fallback ke plainLyrics, lewati bila kosong | EN: Prefer syncedLyrics, fall back to plainLyrics, skip if neither exists
                    val synced = obj.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" }
                    val plain = obj.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" }
                    val best = synced ?: plain ?: continue
                    out.add(
                        OnlineLrcCandidate(
                            trackName = obj.optString("trackName", "Unknown"),
                            artistName = obj.optString("artistName", "Unknown Artist"),
                            albumName = obj.optString("albumName", ""),
                            isSynced = synced != null,
                            rawLrc = best
                        )
                    )
                }
                // ID: Urutkan lirik tersinkronisasi di bagian atas | EN: Sort synced lyrics candidates first
                out.sortByDescending { it.isSynced }
                Result.success(out)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
