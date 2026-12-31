package com.ramp.audio

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import uniffi.ramp_core.TrackMetadata
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class OnlineCoverCandidate(
    val album: String,
    val artist: String,
    val width: Int,
    val height: Int,
    val bytes: ByteArray,
    val preview: ImageBitmap
)

data class OnlineMetadataCandidate(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val year: Int?
)

data class TrackMetadataOverride(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val year: Int?
)

object OnlineServices {

    private fun hashUri(uri: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(uri.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)
    }

    private fun customCoverFile(context: Context, trackUri: String): File {
        val dir = File(context.filesDir, "custom_covers")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${hashUri(trackUri)}.jpg")
    }

    fun loadCustomCoverBytes(context: Context, trackUri: String): ByteArray? {
        val f = customCoverFile(context, trackUri)
        return if (f.exists()) runCatching { f.readBytes() }.getOrNull() else null
    }

    suspend fun saveCustomCover(context: Context, trackUri: String, bytes: ByteArray) =
        withContext(Dispatchers.IO) {
            try {
                customCoverFile(context, trackUri).writeBytes(bytes)
                CoverArtCache.invalidate(trackUri)
            } catch (_: Exception) {
            }
        }

    suspend fun translateLyricsLines(
        context: Context,
        trackUri: String,
        lines: List<String>,
        targetLangCode: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) return@withContext Result.success(emptyList())
        val cacheDir = File(context.filesDir, "lyrics_cache")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val cacheFile = File(cacheDir, "${hashUri(trackUri)}_tr_${targetLangCode}_${lines.size}.json")

        if (cacheFile.exists()) {
            runCatching {
                val arr = JSONArray(cacheFile.readText())
                if (arr.length() == lines.size) {
                    return@withContext Result.success(List(arr.length()) { arr.getString(it) })
                }
            }
        }

        try {
            val out = MutableList(lines.size) { "" }
            val chunkSize = 18
            for (start in lines.indices step chunkSize) {
                val end = (start + chunkSize).coerceAtMost(lines.size)
                val chunkText = lines.subList(start, end).joinToString("\n")
                val url = URL("https://translate.googleapis.com/translate_a/single")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 7000
                    readTimeout = 12000
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    setRequestProperty("User-Agent", "RAMP-Android/0.1.0")
                }
                val bodyParams = "client=gtx&sl=auto&tl=${URLEncoder.encode(targetLangCode, "UTF-8")}&dt=t&q=${URLEncoder.encode(chunkText, "UTF-8")}"
                conn.outputStream.use { it.write(bodyParams.toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode !in 200..299) {
                    return@withContext Result.failure(RuntimeException("HTTP ${conn.responseCode}"))
                }
                val respStr = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONArray(respStr)
                val segs = root.getJSONArray(0)
                val sb = StringBuilder()
                for (i in 0 until segs.length()) {
                    sb.append(segs.getJSONArray(i).getString(0))
                }
                val translatedChunk = sb.toString().lines()
                for (idx in start until end) {
                    val localIdx = idx - start
                    out[idx] = translatedChunk.getOrElse(localIdx) { lines[idx] }
                }
            }
            runCatching { cacheFile.writeText(JSONArray(out).toString()) }
            Result.success(out)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchItunesCovers(query: String): Result<List<OnlineCoverCandidate>> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Empty query"))
            try {
                val url = URL("https://itunes.apple.com/search?term=${URLEncoder.encode(q, "UTF-8")}&media=music&entity=song&limit=14")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 10000
                    setRequestProperty("User-Agent", "RAMP-Android/0.1.0")
                }
                if (conn.responseCode !in 200..299) {
                    return@withContext Result.failure(RuntimeException("HTTP ${conn.responseCode}"))
                }
                val results = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    .optJSONArray("results") ?: JSONArray()
                val seen = HashSet<String>()
                val out = mutableListOf<OnlineCoverCandidate>()
                for (i in 0 until results.length()) {
                    if (out.size >= 8) break
                    val item = results.getJSONObject(i)
                    val rawUrl = item.optString("artworkUrl100", "").takeIf { it.isNotBlank() } ?: continue
                    val hiUrl = rawUrl
                        .replace("100x100bb.", "1000x1000bb.")
                        .replace("100x100-75.", "1000x1000-75.")
                    if (!seen.add(hiUrl)) continue
                    val bytes = runCatching {
                        val c = (URL(hiUrl).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 6000
                            readTimeout = 10000
                        }
                        if (c.responseCode in 200..299) c.inputStream.use { it.readBytes() } else null
                    }.getOrNull() ?: continue
                    if (bytes.isEmpty()) continue
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
                    out.add(
                        OnlineCoverCandidate(
                            album = item.optString("collectionName", "Album"),
                            artist = item.optString("artistName", "Artist"),
                            width = bmp.width,
                            height = bmp.height,
                            bytes = bytes,
                            preview = bmp.asImageBitmap()
                        )
                    )
                }
                Result.success(out)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun searchItunesMetadata(query: String): Result<List<OnlineMetadataCandidate>> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            if (q.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Empty query"))
            try {
                val url = URL("https://itunes.apple.com/search?term=${URLEncoder.encode(q, "UTF-8")}&media=music&entity=song&limit=12")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 10000
                    setRequestProperty("User-Agent", "RAMP-Android/0.1.0")
                }
                if (conn.responseCode !in 200..299) {
                    return@withContext Result.failure(RuntimeException("HTTP ${conn.responseCode}"))
                }
                val results = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    .optJSONArray("results") ?: JSONArray()
                val out = mutableListOf<OnlineMetadataCandidate>()
                for (i in 0 until results.length()) {
                    val item = results.getJSONObject(i)
                    val title = item.optString("trackName", "").takeIf { it.isNotBlank() } ?: continue
                    val releaseDate = item.optString("releaseDate", "")
                    val year = releaseDate.take(4).toIntOrNull()
                    out.add(
                        OnlineMetadataCandidate(
                            title = title,
                            artist = item.optString("artistName", "Unknown Artist"),
                            album = item.optString("collectionName", "Unknown Album"),
                            genre = item.optString("primaryGenreName", "Unknown Genre"),
                            year = year
                        )
                    )
                }
                Result.success(out)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun submitListenBrainz(token: String, track: TrackMetadata) =
        withContext(Dispatchers.IO) {
            val tok = token.trim()
            if (tok.isEmpty() || track.title.isBlank()) return@withContext
            try {
                val nowSecs = System.currentTimeMillis() / 1000L
                val payload = JSONObject().apply {
                    put("listen_type", "single")
                    put(
                        "payload",
                        JSONArray().put(
                            JSONObject().apply {
                                put("listened_at", nowSecs)
                                put(
                                    "track_metadata",
                                    JSONObject().apply {
                                        put("artist_name", track.artist)
                                        put("track_name", track.title)
                                        put("release_name", track.album)
                                        put(
                                            "additional_info",
                                            JSONObject().apply {
                                                put("media_player", "RAMP-Android")
                                                put("media_player_version", "0.1.0")
                                                put("duration_ms", track.durationMs.toLong())
                                            }
                                        )
                                    }
                                )
                            }
                        )
                    )
                }
                val conn = (URL("https://api.listenbrainz.org/1/submit-listens").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 6000
                    readTimeout = 8000
                    setRequestProperty("Authorization", "Token $tok")
                    setRequestProperty("Content-Type", "application/json")
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                conn.responseCode
            } catch (_: Exception) {
            }
        }
}
