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

/**
 * [ID] Kandidat sampul album resolusi tinggi hasil pencarian iTunes.
 * [EN] High-resolution album cover candidate returned from iTunes search.
 *
 * @property album [ID] Nama album. / [EN] Album name.
 * @property artist [ID] Nama artis. / [EN] Artist name.
 * @property width [ID] Lebar gambar (px). / [EN] Image width in pixels.
 * @property height [ID] Tinggi gambar (px). / [EN] Image height in pixels.
 * @property bytes [ID] Byte gambar mentah untuk disimpan bila dipilih. / [EN] Raw image bytes for local persistence if selected.
 * @property preview [ID] Pratinjau [ImageBitmap] siap tampil di UI. / [EN] Decoded [ImageBitmap] preview for UI display.
 */
data class OnlineCoverCandidate(
    val album: String,
    val artist: String,
    val width: Int,
    val height: Int,
    val bytes: ByteArray,
    val preview: ImageBitmap
)

/**
 * [ID] Kandidat metadata lagu hasil pencarian daring melalui iTunes Search API.
 * [EN] Online track metadata candidate returned by the iTunes Search API.
 */
data class OnlineMetadataCandidate(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val year: Int?
)

/**
 * [ID] Override metadata lokal yang diterapkan pengguna tanpa mengubah berkas audio asli.
 * [EN] Local metadata override applied by the user without modifying the underlying audio file.
 */
data class TrackMetadataOverride(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val year: Int?
)

/**
 * [ID] Layanan integrasi daring & cache lokal: sampul kustom, terjemahan lirik, pencarian sampul/metadata iTunes, dan scrobbling ListenBrainz.
 * [EN] Online integration and local asset services: custom covers, lyrics translation, iTunes cover/metadata lookup, and ListenBrainz scrobbling.
 */
object OnlineServices {

    /**
     * [ID] Menghasilkan 24 karakter hex pertama SHA-256 atas [uri] sebagai kunci nama berkas yang aman.
     * [EN] Returns the first 24 hex characters of the SHA-256 digest of [uri] as a filesystem-safe key.
     */
    private fun hashUri(uri: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(uri.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)
    }

    /**
     * [ID] Mengembalikan path berkas sampul kustom `.jpg` untuk [trackUri] di direktori `custom_covers`.
     * [EN] Resolves the `.jpg` custom cover file path for [trackUri] inside `custom_covers`.
     */
    private fun customCoverFile(context: Context, trackUri: String): File {
        val dir = File(context.filesDir, "custom_covers")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${hashUri(trackUri)}.jpg")
    }

    /**
     * [ID] Membaca byte sampul kustom lokal untuk [trackUri] secara sinkron, atau `null` jika tidak ada.
     * [EN] Synchronously reads locally saved custom cover bytes for [trackUri], or `null` if absent.
     */
    fun loadCustomCoverBytes(context: Context, trackUri: String): ByteArray? {
        val f = customCoverFile(context, trackUri)
        return if (f.exists()) runCatching { f.readBytes() }.getOrNull() else null
    }

    /**
     * [ID] Menyimpan byte sampul kustom ke disk dan menginvalidasi [CoverArtCache] agar UI langsung memuat sampul baru.
     * [EN] Persists custom cover bytes to disk and invalidates [CoverArtCache] so the UI refreshes immediately.
     */
    suspend fun saveCustomCover(context: Context, trackUri: String, bytes: ByteArray) =
        withContext(Dispatchers.IO) {
            try {
                customCoverFile(context, trackUri).writeBytes(bytes)
                // ID: Invalidasi cache memori agar thumbnail lama segera terganti | EN: Invalidate in-memory cache so the old thumbnail is replaced immediately
                CoverArtCache.invalidate(trackUri)
            } catch (_: Exception) {
            }
        }

    /**
     * [ID] Menerjemahkan baris lirik [lines] ke [targetLangCode] secara bertahap (18 baris/batch) via Google Translate GTX dengan cache disk lokal.
     * [EN] Translates lyrics [lines] into [targetLangCode] in 18-line chunks via Google Translate GTX with local disk caching.
     *
     * @param context [ID] Konteks Android untuk akses direktori cache. / [EN] Android context for cache directory access.
     * @param trackUri [ID] URI lagu sebagai bagian kunci cache. / [EN] Track URI used in the cache key.
     * @param lines [ID] Daftar baris lirik sumber. / [EN] Source lyrics lines.
     * @param targetLangCode [ID] Kode bahasa tujuan ISO (mis. `"id"`, `"en"`). / [EN] ISO target language code (e.g. `"id"`, `"en"`).
     */
    suspend fun translateLyricsLines(
        context: Context,
        trackUri: String,
        lines: List<String>,
        targetLangCode: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) return@withContext Result.success(emptyList())
        val cacheDir = File(context.filesDir, "lyrics_cache")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        // ID: Kunci cache mencakup bahasa tujuan & jumlah baris agar indeks tetap selaras | EN: Cache key includes target language & line count to keep indices aligned
        val cacheFile = File(cacheDir, "${hashUri(trackUri)}_tr_${targetLangCode}_${lines.size}.json")

        // ID: Gunakan hasil cache disk jika tersedia dan jumlah baris cocok | EN: Return cached translation from disk if present and line count matches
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
            // ID: Bagi permintaan per 18 baris agar payload POST tetap dalam batas aman | EN: Chunk requests into 18-line batches to stay within safe POST payload limits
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
                // ID: Gabungkan segmen terjemahan dari struktur nested JSONArray | EN: Concatenate translated segments from the nested JSONArray response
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
                    // ID: Fallback ke baris asli jika hasil terjemahan lebih pendek | EN: Fall back to original line if translated output has fewer lines
                    out[idx] = translatedChunk.getOrElse(localIdx) { lines[idx] }
                }
            }
            // ID: Simpan hasil terjemahan ke cache disk untuk pemutaran berikutnya | EN: Persist translated lines to disk cache for future playback
            runCatching { cacheFile.writeText(JSONArray(out).toString()) }
            Result.success(out)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * [ID] Mencari kandidat sampul album 1000x1000 melalui iTunes Search API (dideduplikasi, maks 8 kandidat).
     * [EN] Searches for 1000x1000 album cover candidates via the iTunes Search API (deduplicated, up to 8 candidates).
     *
     * @param query [ID] Kata kunci pencarian lagu/album/artis. / [EN] Search query for track/album/artist.
     */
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
                // ID: Deduplikasi URL agar sampul identik tidak diunduh berulang | EN: Deduplicate URLs to avoid downloading identical artwork repeatedly
                val seen = HashSet<String>()
                val out = mutableListOf<OnlineCoverCandidate>()
                for (i in 0 until results.length()) {
                    if (out.size >= 8) break
                    val item = results.getJSONObject(i)
                    val rawUrl = item.optString("artworkUrl100", "").takeIf { it.isNotBlank() } ?: continue
                    // ID: Tingkatkan dimensi URL CDN iTunes dari 100x100 ke 1000x1000 | EN: Upgrade iTunes CDN artwork URL dimensions from 100x100 to 1000x1000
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

    /**
     * [ID] Mencari kandidat metadata lagu (judul, artis, album, genre, tahun) melalui iTunes Search API.
     * [EN] Searches for track metadata candidates (title, artist, album, genre, year) via the iTunes Search API.
     *
     * @param query [ID] Kata kunci pencarian metadata. / [EN] Metadata search query.
     */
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
                    // ID: Ekstrak 4 digit tahun dari timestamp ISO-8601 releaseDate | EN: Extract 4-digit year from ISO-8601 releaseDate timestamp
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

    /**
     * [ID] Mengirimkan scrobble pemutaran tunggal (`listen_type = "single"`) ke API ListenBrainz secara best-effort.
     * [EN] Submits a best-effort single-track scrobble (`listen_type = "single"`) to the ListenBrainz API.
     *
     * @param token [ID] User token ListenBrainz untuk otorisasi. / [EN] ListenBrainz user auth token.
     * @param track [ID] Metadata lagu yang didengarkan. / [EN] Track metadata being scrobbled.
     */
    suspend fun submitListenBrainz(token: String, track: TrackMetadata) =
        withContext(Dispatchers.IO) {
            val tok = token.trim()
            if (tok.isEmpty() || track.title.isBlank()) return@withContext
            try {
                // ID: Susun payload JSON sesuai endpoint /1/submit-listens ListenBrainz | EN: Build JSON payload matching ListenBrainz /1/submit-listens spec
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
                // ID: Akses responseCode agar permintaan HTTP benar-benar terkirim | EN: Read responseCode to force HttpURLConnection to execute the request
                conn.responseCode
            } catch (_: Exception) {
            }
        }
}
