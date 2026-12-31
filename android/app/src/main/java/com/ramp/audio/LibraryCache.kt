package com.ramp.audio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import uniffi.ramp_core.QualityTier
import uniffi.ramp_core.TrackMetadata
import java.io.File

object LibraryCache {

    private const val CACHE_FILE_NAME = "library_cache.json"

    suspend fun load(context: Context): List<TrackMetadata> = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, CACHE_FILE_NAME)
        if (!file.exists()) return@withContext emptyList()

        try {
            val raw = file.readText()
            val arr = JSONArray(raw)
            val list = ArrayList<TrackMetadata>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val tierName = obj.optString("qualityTier", "STANDARD")
                val tier = runCatching { QualityTier.valueOf(tierName) }
                    .getOrDefault(QualityTier.STANDARD)

                list.add(
                    TrackMetadata(
                        uri = obj.getString("uri"),
                        fileName = obj.getString("fileName"),
                        folderName = obj.optString("folderName", "Music"),
                        title = obj.getString("title"),
                        artist = obj.getString("artist"),
                        album = obj.getString("album"),
                        genre = obj.optString("genre", "Unknown Genre"),
                        year = if (obj.isNull("year")) null else obj.getInt("year").toUInt(),
                        trackNumber = if (obj.isNull("trackNumber")) null else obj.getInt("trackNumber").toUInt(),
                        durationMs = obj.optLong("durationMs", 0L).toULong(),
                        formatAudio = obj.optString("formatAudio", "AUDIO"),
                        sampleRate = if (obj.isNull("sampleRate")) null else obj.getInt("sampleRate").toUInt(),
                        bitDepth = if (obj.isNull("bitDepth")) null else obj.getInt("bitDepth").toUByte(),
                        bitrate = if (obj.isNull("bitrate")) null else obj.getInt("bitrate").toUInt(),
                        channels = if (obj.isNull("channels")) null else obj.getInt("channels").toUByte(),
                        fileSize = obj.optLong("fileSize", 0L).toULong(),
                        qualityTier = tier,
                        rgTrackGainDb = if (obj.isNull("rgTrackGainDb")) null else obj.getDouble("rgTrackGainDb").toFloat(),
                        rgAlbumGainDb = if (obj.isNull("rgAlbumGainDb")) null else obj.getDouble("rgAlbumGainDb").toFloat()
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun save(context: Context, tracks: List<TrackMetadata>) = withContext(Dispatchers.IO) {
        try {
            val arr = JSONArray()
            tracks.forEach { t ->
                val obj = JSONObject().apply {
                    put("uri", t.uri)
                    put("fileName", t.fileName)
                    put("folderName", t.folderName)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                    put("genre", t.genre)
                    put("year", t.year?.toInt())
                    put("trackNumber", t.trackNumber?.toInt())
                    put("durationMs", t.durationMs.toLong())
                    put("formatAudio", t.formatAudio)
                    put("sampleRate", t.sampleRate?.toInt())
                    put("bitDepth", t.bitDepth?.toInt())
                    put("bitrate", t.bitrate?.toInt())
                    put("channels", t.channels?.toInt())
                    put("fileSize", t.fileSize.toLong())
                    put("qualityTier", t.qualityTier.name)
                    put("rgTrackGainDb", t.rgTrackGainDb?.toDouble())
                    put("rgAlbumGainDb", t.rgAlbumGainDb?.toDouble())
                }
                arr.put(obj)
            }
            File(context.filesDir, CACHE_FILE_NAME).writeText(arr.toString())
        } catch (_: Exception) {
        }
    }
}
