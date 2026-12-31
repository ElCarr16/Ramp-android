package com.ramp.audio

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import uniffi.ramp_core.DspSettings
import uniffi.ramp_core.EqPreset
import uniffi.ramp_core.ReplayGainMode
import uniffi.ramp_core.updateDspSettings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

fun formatDateKey(timeMs: Long = System.currentTimeMillis()): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date(timeMs))
}

fun dateKeyDaysAgo(daysAgo: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

@Immutable
data class DailyListeningBucket(
    val dateKey: String,
    val listeningSecs: Long = 0L,
    val trackPlays: Map<String, Int> = emptyMap(),
    val trackSecs: Map<String, Long> = emptyMap()
)

@Immutable
data class UserPlaylist(
    val id: String,
    val name: String,
    val trackUris: List<String>
)

@Immutable
data class UserAppData(
    val favoriteUris: Set<String> = emptySet(),
    val playlists: List<UserPlaylist> = emptyList(),
    val recentUris: List<String> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentTheme: AccentTheme = AccentTheme.CYAN,
    val uiDesignStyle: UiDesignStyle = UiDesignStyle.MINIMALIST,
    val language: AppLanguage = AppLanguage.EN,
    val navigationStyle: NavigationStyle = NavigationStyle.BOTTOM_NAVBAR,
    val nowPlayingNavStyle: NavigationStyle = NavigationStyle.BOTTOM_NAVBAR,
    val listViewMode: LibraryViewMode = LibraryViewMode.DETAIL_LIST,
    val outputConfig: AudioOutputConfig = AudioOutputConfig(),
    val audioFocusMode: AudioFocusMode = AudioFocusMode.PAUSE,
    val bitPerfectMode: Boolean = false,
    val customEqProfiles: List<CustomEqProfile> = emptyList(),
    val playbackSpeed: Float = 1.0f,
    val crossfadeSecs: Float = 0.0f,
    val microFadeIn: Boolean = true,
    val romajiLyricsEnabled: Boolean = true,
    val lyricsDisplayMode: LyricsDisplayMode = LyricsDisplayMode.DUAL_LINE,
    val lyricsTranslateLang: String = "auto",
    val lyricsFontScale: Float = 1.0f,
    val lyricsOffsets: Map<String, Float> = emptyMap(),
    val playCounts: Map<String, Int> = emptyMap(),
    val totalListeningSecs: Long = 0L,
    val dailyStats: Map<String, DailyListeningBucket> = emptyMap(),
    val listenbrainzEnabled: Boolean = false,
    val listenbrainzToken: String = "",
    val metadataOverrides: Map<String, TrackMetadataOverride> = emptyMap(),
    val lastPlayedUri: String? = null,
    val lastPositionMs: Long = 0L
)

object UserDataStore {

    private const val FILE_NAME = "user_data.json"
    private val ioLock = Any()
    private val saveExecutor = Executors.newSingleThreadExecutor()

    fun load(context: Context): UserAppData = synchronized(ioLock) {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return UserAppData()
        return try {
            val root = JSONObject(file.readText())

            val favs = mutableSetOf<String>()
            root.optJSONArray("favoriteUris")?.let { arr ->
                for (i in 0 until arr.length()) favs.add(arr.getString(i))
            }

            val recents = mutableListOf<String>()
            root.optJSONArray("recentUris")?.let { arr ->
                for (i in 0 until arr.length()) recents.add(arr.getString(i))
            }

            val playlists = mutableListOf<UserPlaylist>()
            root.optJSONArray("playlists")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val uris = mutableListOf<String>()
                    obj.optJSONArray("trackUris")?.let { uArr ->
                        for (j in 0 until uArr.length()) uris.add(uArr.getString(j))
                    }
                    playlists.add(
                        UserPlaylist(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            trackUris = uris
                        )
                    )
                }
            }

            val profiles = mutableListOf<CustomEqProfile>()
            root.optJSONArray("customEqProfiles")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val b = mutableListOf<Float>()
                    obj.optJSONArray("bandsDb")?.let { bArr ->
                        for (j in 0 until bArr.length()) b.add(bArr.getDouble(j).toFloat())
                    }
                    while (b.size < 10) b.add(0f)
                    profiles.add(
                        CustomEqProfile(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            bandsDb = b,
                            preampDb = obj.optDouble("preampDb", 0.0).toFloat(),
                            bassDb = obj.optDouble("bassDb", 0.0).toFloat(),
                            trebleDb = obj.optDouble("trebleDb", 0.0).toFloat()
                        )
                    )
                }
            }

            val offsets = mutableMapOf<String, Float>()
            root.optJSONObject("lyricsOffsets")?.let { o ->
                o.keys().forEach { k -> offsets[k] = o.optDouble(k, 0.0).toFloat() }
            }

            val counts = mutableMapOf<String, Int>()
            root.optJSONObject("playCounts")?.let { o ->
                o.keys().forEach { k -> counts[k] = o.optInt(k, 0) }
            }

            val dailyMap = mutableMapOf<String, DailyListeningBucket>()
            root.optJSONObject("dailyStats")?.let { dsObj ->
                dsObj.keys().forEach { dateKey ->
                    val bObj = dsObj.optJSONObject(dateKey) ?: return@forEach
                    val tPlays = mutableMapOf<String, Int>()
                    bObj.optJSONObject("trackPlays")?.let { tp ->
                        tp.keys().forEach { u -> tPlays[u] = tp.optInt(u, 0) }
                    }
                    val tSecs = mutableMapOf<String, Long>()
                    bObj.optJSONObject("trackSecs")?.let { ts ->
                        ts.keys().forEach { u -> tSecs[u] = ts.optLong(u, 0L) }
                    }
                    dailyMap[dateKey] = DailyListeningBucket(
                        dateKey = dateKey,
                        listeningSecs = bObj.optLong("listeningSecs", 0L).coerceAtLeast(0L),
                        trackPlays = tPlays,
                        trackSecs = tSecs
                    )
                }
            }

            val overrides = mutableMapOf<String, TrackMetadataOverride>()
            root.optJSONObject("metadataOverrides")?.let { o ->
                o.keys().forEach { k ->
                    val m = o.getJSONObject(k)
                    overrides[k] = TrackMetadataOverride(
                        title = m.getString("title"),
                        artist = m.getString("artist"),
                        album = m.getString("album"),
                        genre = m.optString("genre", "Unknown Genre"),
                        year = if (m.isNull("year")) null else m.optInt("year")
                    )
                }
            }

            val themeMode = runCatching {
                ThemeMode.valueOf(root.optString("themeMode", ThemeMode.DARK.name))
            }.getOrDefault(ThemeMode.DARK)

            val accentTheme = runCatching {
                AccentTheme.valueOf(root.optString("accentTheme", AccentTheme.CYAN.name))
            }.getOrDefault(AccentTheme.CYAN)

            val language = runCatching {
                AppLanguage.valueOf(root.optString("language", AppLanguage.EN.name))
            }.getOrDefault(AppLanguage.EN)

            val viewMode = runCatching {
                LibraryViewMode.valueOf(root.optString("listViewMode", LibraryViewMode.DETAIL_LIST.name))
            }.getOrDefault(LibraryViewMode.DETAIL_LIST)

            val lyricsDisp = runCatching {
                LyricsDisplayMode.valueOf(root.optString("lyricsDisplayMode", LyricsDisplayMode.DUAL_LINE.name))
            }.getOrDefault(LyricsDisplayMode.DUAL_LINE)

            val outCfg = root.optJSONObject("outputConfig")?.let { o ->
                AudioOutputConfig(
                    encoding = runCatching {
                        OutputEncodingPref.valueOf(o.optString("encoding", OutputEncodingPref.AUTO.name))
                    }.getOrDefault(OutputEncodingPref.AUTO),
                    sampleRate = runCatching {
                        SampleRatePref.valueOf(o.optString("sampleRate", SampleRatePref.NATIVE.name))
                    }.getOrDefault(SampleRatePref.NATIVE),
                    performance = runCatching {
                        BufferPerfPref.valueOf(o.optString("performance", BufferPerfPref.STANDARD.name))
                    }.getOrDefault(BufferPerfPref.STANDARD)
                )
            } ?: AudioOutputConfig()

            root.optJSONObject("dsp")?.let { dspObj ->
                val presetName = dspObj.optString("preset", EqPreset.FLAT.name)
                val preset = runCatching { EqPreset.valueOf(presetName) }.getOrDefault(EqPreset.FLAT)
                val rgMode = runCatching {
                    ReplayGainMode.valueOf(dspObj.optString("replayGain", ReplayGainMode.OFF.name))
                }.getOrDefault(ReplayGainMode.OFF)
                val bands = mutableListOf<Float>()
                dspObj.optJSONArray("bandsDb")?.let { bArr ->
                    for (i in 0 until bArr.length()) bands.add(bArr.getDouble(i).toFloat())
                }
                while (bands.size < 10) bands.add(0f)
                updateDspSettings(
                    DspSettings(
                        enabled = dspObj.optBoolean("enabled", false),
                        preset = preset,
                        bandsDb = bands,
                        preampDb = dspObj.optDouble("preampDb", 0.0).toFloat(),
                        balance = dspObj.optDouble("balance", 0.0).toFloat(),
                        bassDb = dspObj.optDouble("bassDb", 0.0).toFloat(),
                        trebleDb = dspObj.optDouble("trebleDb", 0.0).toFloat(),
                        stereoWidth = dspObj.optDouble("stereoWidth", 1.0).toFloat(),
                        crossfeed = dspObj.optDouble("crossfeed", 0.0).toFloat(),
                        replayGain = rgMode,
                        softwareVolume = dspObj.optDouble("softwareVolume", 1.0).toFloat().coerceIn(0f, 1.5f)
                    )
                )
            }

            fun parseNavStyle(raw: String): NavigationStyle = when (raw) {
                "NAVBAR" -> NavigationStyle.BOTTOM_NAVBAR
                "SIDEBAR" -> NavigationStyle.LEFT_SIDEBAR
                else -> runCatching { NavigationStyle.valueOf(raw) }.getOrDefault(NavigationStyle.BOTTOM_NAVBAR)
            }

            UserAppData(
                favoriteUris = favs,
                playlists = playlists,
                recentUris = recents,
                themeMode = themeMode,
                accentTheme = accentTheme,
                uiDesignStyle = runCatching {
                    UiDesignStyle.valueOf(root.optString("uiDesignStyle", UiDesignStyle.MINIMALIST.name))
                }.getOrDefault(UiDesignStyle.MINIMALIST),
                language = language,
                navigationStyle = parseNavStyle(root.optString("navigationStyle", NavigationStyle.BOTTOM_NAVBAR.name)),
                nowPlayingNavStyle = parseNavStyle(root.optString("nowPlayingNavStyle", NavigationStyle.BOTTOM_NAVBAR.name)),
                listViewMode = viewMode,
                outputConfig = outCfg,
                audioFocusMode = runCatching {
                    AudioFocusMode.valueOf(root.optString("audioFocusMode", AudioFocusMode.PAUSE.name))
                }.getOrDefault(AudioFocusMode.PAUSE),
                bitPerfectMode = root.optBoolean("bitPerfectMode", false),
                customEqProfiles = profiles,
                playbackSpeed = root.optDouble("playbackSpeed", 1.0).toFloat().coerceIn(0.5f, 2.0f),
                crossfadeSecs = root.optDouble("crossfadeSecs", 0.0).toFloat().coerceIn(0f, 12f),
                microFadeIn = root.optBoolean("microFadeIn", true),
                romajiLyricsEnabled = root.optBoolean("romajiLyricsEnabled", true),
                lyricsDisplayMode = lyricsDisp,
                lyricsTranslateLang = root.optString("lyricsTranslateLang", "auto"),
                lyricsFontScale = root.optDouble("lyricsFontScale", 1.0).toFloat().coerceIn(0.7f, 2.0f),
                lyricsOffsets = offsets,
                playCounts = counts,
                totalListeningSecs = root.optLong("totalListeningSecs", 0L).coerceAtLeast(0L),
                dailyStats = dailyMap,
                listenbrainzEnabled = root.optBoolean("listenbrainzEnabled", false),
                listenbrainzToken = root.optString("listenbrainzToken", ""),
                metadataOverrides = overrides,
                lastPlayedUri = root.optString("lastPlayedUri", "").takeIf { it.isNotBlank() && it != "null" },
                lastPositionMs = root.optLong("lastPositionMs", 0L).coerceAtLeast(0L)
            )
        } catch (_: Exception) {
            UserAppData()
        }
    }

    fun saveAsync(context: Context, data: UserAppData, dsp: DspSettings? = null) {
        val appCtx = context.applicationContext
        saveExecutor.execute { save(appCtx, data, dsp) }
    }

    fun save(context: Context, data: UserAppData, dsp: DspSettings? = null) = synchronized(ioLock) {
        try {
            val file = File(context.filesDir, FILE_NAME)
            val root = if (file.exists()) {
                runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject())
            } else {
                JSONObject()
            }

            root.put("favoriteUris", JSONArray(data.favoriteUris.toList()))
            root.put("recentUris", JSONArray(data.recentUris.take(100)))
            root.put("themeMode", data.themeMode.name)
            root.put("accentTheme", data.accentTheme.name)
            root.put("uiDesignStyle", data.uiDesignStyle.name)
            root.put("language", data.language.name)
            root.put("navigationStyle", data.navigationStyle.name)
            root.put("nowPlayingNavStyle", data.nowPlayingNavStyle.name)
            root.put("audioFocusMode", data.audioFocusMode.name)
            root.put("bitPerfectMode", data.bitPerfectMode)
            root.put("listViewMode", data.listViewMode.name)
            root.put("playbackSpeed", data.playbackSpeed.toDouble())
            root.put("crossfadeSecs", data.crossfadeSecs.toDouble())
            root.put("microFadeIn", data.microFadeIn)
            root.put("romajiLyricsEnabled", data.romajiLyricsEnabled)
            root.put("lyricsDisplayMode", data.lyricsDisplayMode.name)
            root.put("lyricsTranslateLang", data.lyricsTranslateLang)
            root.put("lyricsFontScale", data.lyricsFontScale.toDouble())
            root.put("totalListeningSecs", data.totalListeningSecs)
            root.put("listenbrainzEnabled", data.listenbrainzEnabled)
            root.put("listenbrainzToken", data.listenbrainzToken)

            if (data.lastPlayedUri != null) {
                root.put("lastPlayedUri", data.lastPlayedUri)
            } else {
                root.remove("lastPlayedUri")
            }
            root.put("lastPositionMs", data.lastPositionMs)

            root.put(
                "outputConfig",
                JSONObject().apply {
                    put("encoding", data.outputConfig.encoding.name)
                    put("sampleRate", data.outputConfig.sampleRate.name)
                    put("performance", data.outputConfig.performance.name)
                }
            )

            root.put("lyricsOffsets", JSONObject().apply {
                data.lyricsOffsets.forEach { (k, v) -> put(k, v.toDouble()) }
            })
            root.put("playCounts", JSONObject().apply {
                data.playCounts.forEach { (k, v) -> put(k, v) }
            })
            root.put("dailyStats", JSONObject().apply {
                data.dailyStats.entries.sortedByDescending { it.key }.take(1100).forEach { (dateKey, bucket) ->
                    put(dateKey, JSONObject().apply {
                        put("listeningSecs", bucket.listeningSecs)
                        put("trackPlays", JSONObject().apply {
                            bucket.trackPlays.forEach { (u, c) -> put(u, c) }
                        })
                        put("trackSecs", JSONObject().apply {
                            bucket.trackSecs.forEach { (u, s) -> put(u, s) }
                        })
                    })
                }
            })
            root.put("metadataOverrides", JSONObject().apply {
                data.metadataOverrides.forEach { (k, m) ->
                    put(k, JSONObject().apply {
                        put("title", m.title)
                        put("artist", m.artist)
                        put("album", m.album)
                        put("genre", m.genre)
                        put("year", m.year)
                    })
                }
            })

            val plArr = JSONArray()
            data.playlists.forEach { pl ->
                plArr.put(
                    JSONObject().apply {
                        put("id", pl.id)
                        put("name", pl.name)
                        put("trackUris", JSONArray(pl.trackUris))
                    }
                )
            }
            root.put("playlists", plArr)

            val profArr = JSONArray()
            data.customEqProfiles.forEach { p ->
                profArr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("bandsDb", JSONArray(p.bandsDb.map { it.toDouble() }))
                        put("preampDb", p.preampDb.toDouble())
                        put("bassDb", p.bassDb.toDouble())
                        put("trebleDb", p.trebleDb.toDouble())
                    }
                )
            }
            root.put("customEqProfiles", profArr)

            dsp?.let { s ->
                root.put(
                    "dsp",
                    JSONObject().apply {
                        put("enabled", s.enabled)
                        put("preset", s.preset.name)
                        put("bandsDb", JSONArray(s.bandsDb.map { it.toDouble() }))
                        put("preampDb", s.preampDb.toDouble())
                        put("balance", s.balance.toDouble())
                        put("bassDb", s.bassDb.toDouble())
                        put("trebleDb", s.trebleDb.toDouble())
                        put("stereoWidth", s.stereoWidth.toDouble())
                        put("crossfeed", s.crossfeed.toDouble())
                        put("replayGain", s.replayGain.name)
                        put("softwareVolume", s.softwareVolume.toDouble())
                    }
                )
            }

            file.writeText(root.toString())
        } catch (_: Exception) {
        }
    }
}
