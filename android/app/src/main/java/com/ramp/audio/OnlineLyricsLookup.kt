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

data class OnlineLrcCandidate(
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val isSynced: Boolean,
    val rawLrc: String
)

object OnlineLyricsLookup {

    private fun cacheFileFor(context: Context, trackUri: String): File {
        val dir = File(context.filesDir, "lyrics_cache")
        if (!dir.exists()) dir.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(trackUri.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)
        return File(dir, "$digest.lrc")
    }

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

    suspend fun saveCachedLyrics(context: Context, trackUri: String, rawLrc: String): LyricsData =
        withContext(Dispatchers.IO) {
            try {
                cacheFileFor(context, trackUri).writeText(rawLrc)
            } catch (_: Exception) {
            }
            parseLyricsText(rawLrc, "LRCLIB")
        }

    suspend fun searchLrclib(query: String): Result<List<OnlineLrcCandidate>> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Empty query"))
            try {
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
                out.sortByDescending { it.isSynced }
                Result.success(out)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
