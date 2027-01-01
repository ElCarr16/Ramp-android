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

/**
 * [ID] Memformat epoch milidetik menjadi kunci tanggal `yyyy-MM-dd`.
 * [EN] Formats an epoch millisecond timestamp into a `yyyy-MM-dd` date key.
 */
fun formatDateKey(timeMs: Long = System.currentTimeMillis()): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date(timeMs))
}

/**
 * [ID] Menghasilkan kunci tanggal `yyyy-MM-dd` untuk [daysAgo] hari sebelum hari ini.
 * [EN] Returns the `yyyy-MM-dd` date key for [daysAgo] days before today.
 */
fun dateKeyDaysAgo(daysAgo: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

/**
 * [ID] Agregasi statistik mendengarkan harian (total detik, jumlah putar per lagu, dan durasi per lagu).
 * [EN] Daily listening statistics bucket (total seconds, per-track play counts, and per-track seconds).
 */
@Immutable
data class DailyListeningBucket(
    val dateKey: String,
    val listeningSecs: Long = 0L,
    val trackPlays: Map<String, Int> = emptyMap(),
    val trackSecs: Map<String, Long> = emptyMap()
)

/**
 * [ID] Daftar putar (playlist) buatan pengguna.
 * [EN] User-created playlist model.
 */
@Immutable
data class UserPlaylist(
    val id: String,
    val name: String,
    val trackUris: List<String>
)

/**
 * [ID] Snapshot lengkap preferensi, koleksi, statistik mendengarkan, dan sesi terakhir pengguna yang disimpan di `user_data.json`.
 * [EN] Complete immutable snapshot of user preferences, collections, listening stats, and last playback session persisted in `user_data.json`.
 */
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
    val excludedFolders: Set<String> = emptySet(),
    val minTrackDurationSecs: Int = 0,
    val outputConfig: AudioOutputConfig = AudioOutputConfig(),
    val audioFocusMode: AudioFocusMode = AudioFocusMode.PAUSE,
    val bitPerfectMode: Boolean = false,
    val gaplessPlayback: Boolean = true,
    val autoSwitchEqByDevice: Boolean = false,
    val deviceEqAssignments: Map<String, String> = emptyMap(),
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

/**
 * [ID] Penyimpanan persisten thread-safe berbasis JSON untuk [UserAppData] dan [DspSettings].
 *      Menggunakan [ioLock] untuk sinkronisasi I/O serta [saveExecutor] single-thread agar penulisan berurutan.
 * [EN] Thread-safe JSON persistence store for [UserAppData] and [DspSettings].
 *      Synchronizes file I/O with [ioLock] and serializes async writes via a single-thread [saveExecutor].
 */
object UserDataStore {

    private const val FILE_NAME = "user_data.json"
    // ID: Kunci monitor bersama untuk sinkronisasi baca/tulis JSON | EN: Shared monitor lock synchronizing JSON read/write access
    private val ioLock = Any()
    // ID: Single-thread executor agar antrean saveAsync berurutan tanpa race condition | EN: Single-thread executor to serialize saveAsync calls in FIFO order
    private val saveExecutor = Executors.newSingleThreadExecutor()

    /**
     * [ID] Memuat [UserAppData] dari `user_data.json` secara thread-safe, memulihkan DSP ke Rust (`updateDspSettings`), dan memigrasi nilai enum lama.
     * [EN] Loads [UserAppData] from `user_data.json` thread-safely, hydrates Rust DSP settings (`updateDspSettings`), and migrates legacy enum values.
     *
     * @param context [ID] Konteks Android untuk akses `filesDir`. / [EN] Android context for `filesDir` access.
     */
    fun load(context: Context): UserAppData = synchronized(ioLock) {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return UserAppData()
        return try {
            val root = JSONObject(file.readText())

            // ID: Muat daftar favorit, riwayat putar, dan playlist | EN: Parse favorites, recent history, and playlists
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

            // ID: Muat profil EQ kustom dengan padding minimal 10 band | EN: Parse custom EQ profiles and pad bandsDb to at least 10 bands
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

            // ID: Muat offset lirik, playCounts, dailyStats, dan metadataOverrides | EN: Parse lyrics offsets, play counts, daily stats, and metadata overrides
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

            // ID: Parsing enum secara aman dengan fallback default | EN: Safe enum parsing with default fallbacks for backward compatibility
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

            // ID: Hidrasi konfigurasi DSP tersimpan langsung ke engine native Rust | EN: Hydrate persisted DSP configuration directly into the native Rust engine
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

            // ID: Migrasi nilai legacy ("NAVBAR"/"SIDEBAR") ke NavigationStyle terbaru | EN: Migrate legacy ("NAVBAR"/"SIDEBAR") values to the current NavigationStyle enum
            fun parseNavStyle(raw: String): NavigationStyle = when (raw) {
                "NAVBAR" -> NavigationStyle.BOTTOM_NAVBAR
                "SIDEBAR" -> NavigationStyle.LEFT_SIDEBAR
                else -> runCatching { NavigationStyle.valueOf(raw) }.getOrDefault(NavigationStyle.BOTTOM_NAVBAR)
            }

            val deviceEqMap = mutableMapOf<String, String>()
            root.optJSONObject("deviceEqAssignments")?.let { o ->
                o.keys().forEach { k ->
                    val v = o.optString(k, "")
                    if (v.isNotBlank()) deviceEqMap[k] = v
                }
            }

            val excludedFolders = mutableSetOf<String>()
            root.optJSONArray("excludedFolders")?.let { arr ->
                for (i in 0 until arr.length()) excludedFolders.add(arr.getString(i))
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
                excludedFolders = excludedFolders,
                minTrackDurationSecs = root.optInt("minTrackDurationSecs", 0).coerceIn(0, 600),
                outputConfig = outCfg,
                audioFocusMode = runCatching {
                    AudioFocusMode.valueOf(root.optString("audioFocusMode", AudioFocusMode.PAUSE.name))
                }.getOrDefault(AudioFocusMode.PAUSE),
                bitPerfectMode = root.optBoolean("bitPerfectMode", false),
                gaplessPlayback = root.optBoolean("gaplessPlayback", true),
                autoSwitchEqByDevice = root.optBoolean("autoSwitchEqByDevice", false),
                deviceEqAssignments = deviceEqMap,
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

    /**
     * [ID] Menjadwalkan penyimpanan [UserAppData] (dan opsional [DspSettings]) secara asinkron di [saveExecutor].
     * [EN] Enqueues an asynchronous write of [UserAppData] (and optional [DspSettings]) on [saveExecutor].
     */
    fun saveAsync(context: Context, data: UserAppData, dsp: DspSettings? = null) {
        // ID: Gunakan applicationContext agar tidak menahan referensi Activity | EN: Use applicationContext to avoid leaking an Activity reference
        val appCtx = context.applicationContext
        saveExecutor.execute { save(appCtx, data, dsp) }
    }

    /**
     * [ID] Menyimpan [UserAppData] (dan opsional [DspSettings]) ke `user_data.json` secara sinkron dan thread-safe; blok `"dsp"` lama dipertahankan bila [dsp] `null`.
     * [EN] Synchronously and thread-safely persists [UserAppData] (and optional [DspSettings]) to `user_data.json`, preserving existing `"dsp"` data when [dsp] is `null`.
     */
    fun save(context: Context, data: UserAppData, dsp: DspSettings? = null) = synchronized(ioLock) {
        try {
            val file = File(context.filesDir, FILE_NAME)
            // ID: Muat root JSON lama agar field yang tidak dikirim ulang (seperti "dsp") tetap utuh | EN: Load existing root JSON so omitted sections (such as "dsp") are preserved
            val root = if (file.exists()) {
                runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject())
            } else {
                JSONObject()
            }

            // ID: Batasi recentUris hingga 100 entri terbaru | EN: Cap recentUris at the 100 most recent entries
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
            root.put("gaplessPlayback", data.gaplessPlayback)
            root.put("autoSwitchEqByDevice", data.autoSwitchEqByDevice)
            root.put("deviceEqAssignments", JSONObject().apply {
                data.deviceEqAssignments.forEach { (k, v) -> put(k, v) }
            })
            root.put("listViewMode", data.listViewMode.name)
            root.put("excludedFolders", JSONArray(data.excludedFolders.toList()))
            root.put("minTrackDurationSecs", data.minTrackDurationSecs)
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
            // ID: Simpan maksimal 1100 hari (~3 tahun) statistik harian terbaru | EN: Retain at most the 1100 most recent daily stat buckets (~3 years)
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

            // ID: Perbarui blok "dsp" hanya jika snapshot DspSettings disertakan | EN: Update the "dsp" block only when a DspSettings snapshot is provided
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

    /**
     * [ID] Mengekspor seluruh cadangan data RAMP (playlist, favorit, profil EQ, Auto-EQ perangkat,
     * statistik harian–tahunan, pengaturan, dan DSP) ke format JSON `.ramp-backup.json`.
     * [EN] Exports a complete RAMP data backup (playlists, favorites, EQ profiles, device Auto-EQ,
     * daily–yearly stats, settings, and DSP) as a `.ramp-backup.json` string.
     */
    fun exportBackupJson(context: Context, currentData: UserAppData, dsp: DspSettings? = null): String = synchronized(ioLock) {
        save(context, currentData, dsp)
        val file = File(context.filesDir, FILE_NAME)
        val payload = if (file.exists()) {
            runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject())
        } else {
            JSONObject()
        }
        JSONObject().apply {
            put("app", "RAMP-Android")
            put("backupVersion", 1)
            put("exportedAtMs", System.currentTimeMillis())
            put("data", payload)
        }.toString(2)
    }

    /**
     * [ID] Memulihkan cadangan `.ramp-backup.json`, menimpa `user_data.json` secara aman,
     * menghidrasi DSP Rust, dan mengembalikan [UserAppData] hasil pemulihan.
     * [EN] Restores a `.ramp-backup.json` file, safely replaces `user_data.json`, hydrates Rust
     * DSP settings, and returns the restored [UserAppData].
     */
    fun importBackupJson(context: Context, rawJson: String): Result<UserAppData> = synchronized(ioLock) {
        return try {
            val outer = JSONObject(rawJson)
            val dataObj = when {
                outer.has("data") && outer.optJSONObject("data") != null -> outer.getJSONObject("data")
                outer.has("playlists") || outer.has("favoriteUris") || outer.has("themeMode") -> outer
                else -> return Result.failure(IllegalArgumentException("Invalid RAMP backup file"))
            }
            val file = File(context.filesDir, FILE_NAME)
            file.writeText(dataObj.toString())
            val restored = load(context)
            Result.success(restored)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
