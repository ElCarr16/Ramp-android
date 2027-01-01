package com.ramp.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.PlaybackParams
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Process
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uniffi.ramp_core.AudioDecoder
import uniffi.ramp_core.EqPreset
import uniffi.ramp_core.OutputEncoding
import uniffi.ramp_core.QualityTier
import uniffi.ramp_core.TrackMetadata
import uniffi.ramp_core.extractCoverArtFromFd
import uniffi.ramp_core.getDspSettings
import uniffi.ramp_core.getEqPresetGains
import uniffi.ramp_core.setActiveTrackReplayGain
import uniffi.ramp_core.updateDspSettings
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * [ID] Mode pengulangan pemutaran antrean trek.
 * [EN] Queue playback repeat mode.
 */
enum class RepeatMode {
    /** [ID] Tidak mengulang setelah akhir antrean. | [EN] Do not repeat after the queue ends. */
    OFF,
    /** [ID] Mengulang seluruh daftar antrean. | [EN] Repeat the entire queue from start. */
    ALL,
    /** [ID] Mengulang satu trek aktif secara terus-menerus. | [EN] Repeat the current track indefinitely. */
    ONE
}

/**
 * [ID] Snapshot state pemutaran audio (immutable) untuk UI Compose via [RampPlaybackService.uiState];
 * posisi berfrekuensi tinggi dipisah ke [RampPlaybackService.positionFlow] untuk hemat rekomposisi.
 * [EN] Immutable playback state snapshot observed by Compose UI via [RampPlaybackService.uiState];
 * high-frequency playback position is separated into [RampPlaybackService.positionFlow].
 */
@Immutable
data class PlaybackUiState(
    val currentTrack: TrackMetadata? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val queue: List<TrackMetadata> = emptyList(),
    val queueSize: Int = 0,
    val currentIndex: Int = -1,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val sleepRemainingMs: Long? = null,
    val outputTelemetry: ActiveOutputTelemetry = ActiveOutputTelemetry(),
    val playbackSpeed: Float = 1.0f,
    val crossfadeSecs: Float = 0.0f,
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null,
    val activeAutoEqLabel: String? = null
)

/**
 * [ID] Foreground Service inti pemutaran audio Hi-Res RAMP pada Android. Mengelola dekoding
 * native Rust (`AudioDecoder`/Symphonia), streaming `AudioTrack`, antrean/shuffle/repeat/crossfade/
 * sleep timer/Bit-Perfect, `MediaSessionCompat`, `AudioFocus`, notifikasi `MediaStyle`, serta
 * deteksi perangkat output aktif (USB DAC, Bluetooth, Wired, Speaker).
 *
 * [EN] Core Android Foreground Service for RAMP Hi-Res audio playback. Manages native Rust
 * decoding (`AudioDecoder`/Symphonia), `AudioTrack` streaming, queue/shuffle/repeat/crossfade/
 * sleep timer/Bit-Perfect controls, `MediaSessionCompat`, `AudioFocus`, `MediaStyle` notifications,
 * and active output device detection (USB DAC, Bluetooth, Wired, Speaker).
 */
class RampPlaybackService : Service() {

    companion object {
        private const val CHANNEL_ID = "ramp_playback_channel"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_PLAY_PAUSE = "com.ramp.audio.ACTION_PLAY_PAUSE"
        private const val ACTION_NEXT = "com.ramp.audio.ACTION_NEXT"
        private const val ACTION_PREV = "com.ramp.audio.ACTION_PREV"

        /** [ID] StateFlow utama status pemutaran UI. | [EN] Primary playback UI StateFlow. */
        private val _uiState = MutableStateFlow(PlaybackUiState())
        val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

        /** [ID] StateFlow posisi pemutaran (ms) yang diperbarui ~80 ms sekali. | [EN] Playback position StateFlow (ms) updated every ~80 ms. */
        private val _positionMs = MutableStateFlow(0L)
        val positionFlow: StateFlow<Long> = _positionMs.asStateFlow()
    }

    /**
     * [ID] Binder lokal agar Activity dapat mengakses instance [RampPlaybackService] secara langsung.
     * [EN] Local Binder allowing bound Activities to access this [RampPlaybackService] instance directly.
     */
    inner class LocalBinder : Binder() {
        /** [ID] Mengembalikan instance service aktif. | [EN] Returns the active service instance. */
        fun getService(): RampPlaybackService = this@RampPlaybackService
    }

    private val binder = LocalBinder()
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null

    private var queue: List<TrackMetadata> = emptyList()
    private var currentIndex: Int = -1
    private var currentCoverBitmap: Bitmap? = null

    // ID: Konfigurasi pemutaran lintas-thread (volatile agar langsung terbaca RAMP-AudioThread) | EN: Cross-thread playback config (volatile for immediate visibility on RAMP-AudioThread)
    private var outputConfig: AudioOutputConfig = AudioOutputConfig()
    @Volatile private var audioFocusMode: AudioFocusMode = AudioFocusMode.PAUSE
    @Volatile private var bitPerfectMode: Boolean = false
    @Volatile private var gaplessPlayback: Boolean = true
    @Volatile private var autoSwitchEqByDevice: Boolean = false
    @Volatile private var deviceEqAssignments: Map<String, String> = emptyMap()
    @Volatile private var customEqProfiles: List<CustomEqProfile> = emptyList()
    @Volatile private var lastAppliedDeviceCategory: AudioDeviceCategory? = null
    @Volatile private var playbackSpeed: Float = 1.0f
    @Volatile private var crossfadeSecs: Float = 0.0f
    @Volatile private var microFadeIn: Boolean = true
    @Volatile private var abLoopStartMs: Long = -1L
    @Volatile private var abLoopEndMs: Long = -1L

    /**
     * [ID] Buffer pra-muat trek berikutnya untuk transisi True Gapless 0 ms.
     * [EN] Pre-loaded next-track bundle enabling zero-gap True Gapless handoff.
     */
    private data class PreloadedTrack(
        val queueIndex: Int,
        val track: TrackMetadata,
        val decoder: AudioDecoder,
        val srcRate: Int,
        val channels: Int,
        val durationMs: Long,
        val coverBitmap: Bitmap?
    )

    private var decoder: AudioDecoder? = null
    private var audioTrack: AudioTrack? = null
    private var playbackThread: Thread? = null
    private var preloadedNext: PreloadedTrack? = null
    private val preloadLock = Any()
    private val isPreloading = AtomicBoolean(false)

    // ID: Primitif sinkronisasi atomik & monitor kunci antara UI dan thread audio | EN: Atomic synchronization flags & monitor lock coordinating UI and audio threads
    private val isPlayingFlag = AtomicBoolean(false)
    private val isStoppedFlag = AtomicBoolean(true)
    private val resumeOnFocusGain = AtomicBoolean(false)
    private val hasAudioFocus = AtomicBoolean(false)
    private val pendingSeekMs = AtomicLong(-1L)
    private val decoderLock = Any()

    // ID: Pendengar perubahan perangkat output (USB DAC, Bluetooth, Wired, Speaker) untuk Auto-Switch EQ | EN: Hardware output device change callback (USB DAC, Bluetooth, Wired, Speaker) for Auto-Switch EQ
    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshOutputDeviceAndAutoEq(forceEq = false)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshOutputDeviceAndAutoEq(forceEq = false)
        }
    }

    // ID: Penjadwal hitungan mundur sleep timer (tick 1 detik di Main Looper) | EN: Sleep-timer countdown ticker (1-second interval on Main Looper)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var sleepEndAtMs: Long = 0L
    private val sleepTicker = object : Runnable {
        override fun run() {
            if (sleepEndAtMs <= 0L) return
            val rem = sleepEndAtMs - System.currentTimeMillis()
            if (rem <= 0L) {
                sleepEndAtMs = 0L
                _uiState.value = _uiState.value.copy(sleepRemainingMs = null)
                pause()
            } else {
                _uiState.value = _uiState.value.copy(sleepRemainingMs = rem)
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    // ID: BroadcastReceiver untuk jeda otomatis saat headset/DAC/Bluetooth terputus | EN: BroadcastReceiver pausing playback automatically when headset/DAC/BT disconnects
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                pause()
            }
        }
    }

    // ID: Pendengar perubahan AudioFocus sistem sesuai [AudioFocusMode]; hanya lanjut putar bila sebelumnya benar-benar sedang bermain | EN: System AudioFocus change listener honoring [AudioFocusMode]; only resumes if playback was actively running prior to transient interruption
    private val focusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        if (audioFocusMode == AudioFocusMode.IGNORE) return@OnAudioFocusChangeListener
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                // ID: Kehilangan fokus permanen; batalkan niat auto-resume dan lepas fokus | EN: Permanent focus loss; clear auto-resume intent and abandon focus
                resumeOnFocusGain.set(false)
                pauseInternal(abandonFocus = true)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // ID: Interupsi sementara (telepon/alarm); jangan tandai auto-resume jika sedang terjeda | EN: Transient interruption (phone call/alarm); never arm auto-resume if already paused
                if (!isPlayingFlag.get()) {
                    resumeOnFocusGain.set(false)
                    return@OnAudioFocusChangeListener
                }
                if (audioFocusMode == AudioFocusMode.DUCK) {
                    synchronized(decoderLock) { audioTrack?.setVolume(0.25f) }
                } else {
                    resumeOnFocusGain.set(true)
                    pauseInternal(abandonFocus = false)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (!isPlayingFlag.get()) {
                    resumeOnFocusGain.set(false)
                    return@OnAudioFocusChangeListener
                }
                if (audioFocusMode == AudioFocusMode.PAUSE) {
                    resumeOnFocusGain.set(true)
                    pauseInternal(abandonFocus = false)
                } else {
                    synchronized(decoderLock) { audioTrack?.setVolume(0.25f) }
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                // ID: Pulihkan volume penuh; HANYA lanjutkan putar jika sebelumnya dijeda akibat interupsi transient | EN: Restore full volume; ONLY resume playback if paused due to a transient focus loss
                synchronized(decoderLock) { audioTrack?.setVolume(1.0f) }
                if (resumeOnFocusGain.compareAndSet(true, false) &&
                    decoder != null &&
                    !isStoppedFlag.get() &&
                    !isPlayingFlag.get()
                ) {
                    resume()
                }
            }
        }
    }

    /**
     * [ID] Menginisialisasi `AudioManager`, kanal notifikasi, preferensi tersimpan,
     * `MediaSessionCompat` (kontrol lockscreen/Bluetooth), dan `noisyReceiver`.
     * [EN] Initializes `AudioManager`, notification channel, persisted user preferences,
     * `MediaSessionCompat` (lockscreen/Bluetooth controls), and `noisyReceiver`.
     */
    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        createNotificationChannel()

        // ID: Muat preferensi tersimpan agar konfigurasi engine langsung sinkron | EN: Load saved preferences so engine configuration matches on startup
        val saved = UserDataStore.load(this)
        outputConfig = saved.outputConfig
        audioFocusMode = saved.audioFocusMode
        bitPerfectMode = saved.bitPerfectMode
        gaplessPlayback = saved.gaplessPlayback
        autoSwitchEqByDevice = saved.autoSwitchEqByDevice
        deviceEqAssignments = saved.deviceEqAssignments
        customEqProfiles = saved.customEqProfiles
        playbackSpeed = saved.playbackSpeed
        crossfadeSecs = saved.crossfadeSecs
        microFadeIn = saved.microFadeIn
        _uiState.value = _uiState.value.copy(
            playbackSpeed = playbackSpeed,
            crossfadeSecs = crossfadeSecs
        )

        // ID: Daftarkan MediaSessionCompat untuk kontrol lockscreen, Bluetooth AVRCP & sistem | EN: Register MediaSessionCompat for lockscreen, Bluetooth AVRCP & system media controls
        mediaSession = MediaSessionCompat(this, "RAMP_MEDIA_SESSION").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = resume()
                override fun onPause() = pause()
                override fun onSkipToNext() = skipNext()
                override fun onSkipToPrevious() = skipPrevious()
                override fun onSeekTo(pos: Long) = seekTo(pos)
                override fun onStop() = stopPlayback()
            })
            // ID: Jangan aktifkan MediaSession sebelum pengguna benar-benar memutar audio | EN: Keep MediaSession inactive until playback actually starts
            isActive = false
        }

        registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
        refreshOutputDeviceAndAutoEq(forceEq = true)
    }

    /** [ID] Mengembalikan [LocalBinder] ke klien terikat. | [EN] Returns [LocalBinder] to bound clients. */
    override fun onBind(intent: Intent?): IBinder = binder

    /**
     * [ID] Menangani aksi kontrol media dari notifikasi dan `MediaButtonReceiver`.
     * [EN] Handles media control actions from notification buttons and `MediaButtonReceiver`.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        MediaButtonReceiver.handleIntent(mediaSession, intent)
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> togglePlayPause()
            ACTION_NEXT -> skipNext()
            ACTION_PREV -> skipPrevious()
        }
        return START_NOT_STICKY
    }

    /**
     * [ID] Menghentikan service secara bersih ketika pengguna menutup aplikasi dari Recent Apps
     * dalam keadaan tidak sedang memutar musik, sehingga tidak terbangun oleh event sistem.
     * [EN] Cleanly shuts down the service when the user swipes the app away from Recents while
     * playback is paused/idle, preventing unintended background wake-ups from system events.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!isPlayingFlag.get()) {
            stopPlayback()
        }
        super.onTaskRemoved(rootIntent)
    }

    /** [ID] Menyinkronkan seluruh parameter engine dari [UserAppData]. | [EN] Syncs all playback engine parameters from [UserAppData]. */
    fun syncFromUserData(data: UserAppData) {
        outputConfig = data.outputConfig
        audioFocusMode = data.audioFocusMode
        bitPerfectMode = data.bitPerfectMode
        gaplessPlayback = data.gaplessPlayback
        autoSwitchEqByDevice = data.autoSwitchEqByDevice
        deviceEqAssignments = data.deviceEqAssignments
        customEqProfiles = data.customEqProfiles
        playbackSpeed = data.playbackSpeed
        crossfadeSecs = data.crossfadeSecs
        microFadeIn = data.microFadeIn
        _uiState.value = _uiState.value.copy(
            playbackSpeed = playbackSpeed,
            crossfadeSecs = crossfadeSecs
        )
        refreshOutputDeviceAndAutoEq(forceEq = false)
    }

    /** [ID] Mengaktifkan/menonaktifkan True Gapless Playback (pra-muat trek berikutnya). | [EN] Enables or disables True Gapless Playback (next-track preloading). */
    fun setGaplessPlayback(enabled: Boolean) {
        gaplessPlayback = enabled
        if (!enabled) clearPreloadedNext()
    }

    /**
     * [ID] Memperbarui konfigurasi Auto-Switch EQ per perangkat output dan langsung menerapkan
     * profil untuk perangkat aktif saat ini.
     * [EN] Updates per-device Auto-Switch EQ configuration and immediately applies the matching
     * profile for the currently connected output device.
     */
    fun updateAutoEqConfig(
        enabled: Boolean,
        assignments: Map<String, String>,
        profiles: List<CustomEqProfile>
    ) {
        autoSwitchEqByDevice = enabled
        deviceEqAssignments = assignments
        customEqProfiles = profiles
        refreshOutputDeviceAndAutoEq(forceEq = true)
    }

    /**
     * [ID] Siklus tombol A–B Loop: Mati -> Tetapkan Titik A -> Tetapkan Titik B (aktif) -> Reset.
     * [EN] Cycles A–B Loop state: Off -> Set Point A -> Set Point B (active) -> Reset.
     */
    fun cycleAbLoop() {
        val dur = _uiState.value.durationMs
        if (decoder == null || dur <= 1_000L) return
        val curPos = _positionMs.value.coerceIn(0L, dur)
        when {
            abLoopStartMs < 0L -> {
                abLoopStartMs = curPos
                abLoopEndMs = -1L
            }
            abLoopEndMs < 0L -> {
                var a = abLoopStartMs
                var b = curPos
                if (b < a) {
                    val tmp = a
                    a = b
                    b = tmp
                }
                if (b - a < 500L) {
                    b = (a + 1_000L).coerceAtMost(dur)
                }
                abLoopStartMs = a
                abLoopEndMs = b
                // ID: Jika posisi melampaui B, langsung kembali ke A agar loop terasa instan | EN: If position already passed B, jump to A immediately
                if (curPos >= b) {
                    seekTo(a)
                }
            }
            else -> {
                abLoopStartMs = -1L
                abLoopEndMs = -1L
            }
        }
        syncAbLoopUiState()
    }

    /** [ID] Menghapus/mematikan A–B Loop aktif. | [EN] Clears and disables the active A–B Loop. */
    fun clearAbLoop() {
        abLoopStartMs = -1L
        abLoopEndMs = -1L
        syncAbLoopUiState()
    }

    /** [ID] Menyinkronkan titik A–B Loop ke [PlaybackUiState]. | [EN] Syncs A–B Loop markers into [PlaybackUiState]. */
    private fun syncAbLoopUiState() {
        _uiState.value = _uiState.value.copy(
            abLoopStartMs = abLoopStartMs.takeIf { it >= 0L },
            abLoopEndMs = abLoopEndMs.takeIf { it >= 0L }
        )
    }

    /** [ID] Mengatur kebijakan respons kehilangan AudioFocus. | [EN] Updates the AudioFocus loss handling policy. */
    fun setAudioFocusMode(mode: AudioFocusMode) {
        audioFocusMode = mode
    }

    /**
     * [ID] Mengaktifkan/menonaktifkan mode Bit-Perfect; saat aktif, DSP/EQ di-bypass dan
     * `AudioTrack` dibuka ulang pada posisi saat ini dengan sample rate native.
     * [EN] Toggles Bit-Perfect mode; when enabled, disables DSP/EQ and reopens `AudioTrack`
     * at the current position locked to the track's native sample rate.
     */
    fun setBitPerfectMode(enabled: Boolean) {
        val changed = bitPerfectMode != enabled
        bitPerfectMode = enabled
        if (enabled) {
            val curDsp = getDspSettings()
            if (curDsp.enabled) {
                updateDspSettings(curDsp.copy(enabled = false))
            }
        }
        if (changed && _uiState.value.currentTrack != null && currentIndex in queue.indices) {
            val pos = _positionMs.value
            val wasPlaying = isPlayingFlag.get()
            startTrackAt(currentIndex, initialSeekMs = pos, autoPlay = wasPlaying)
        }
    }

    /**
     * [ID] Memperbarui konfigurasi output audio; membuka ulang engine di posisi terakhir bila berubah.
     * [EN] Updates audio output configuration and rebuilds the active engine at the current position if changed.
     */
    fun updateOutputConfig(config: AudioOutputConfig) {
        val changed = config != outputConfig
        outputConfig = config
        if (changed && _uiState.value.currentTrack != null && currentIndex in queue.indices) {
            val pos = _positionMs.value
            val wasPlaying = isPlayingFlag.get()
            startTrackAt(currentIndex, initialSeekMs = pos, autoPlay = wasPlaying)
        }
    }

    /** [ID] Mengatur kecepatan pemutaran (`0.5x..2.0x`) pada `AudioTrack`. | [EN] Sets playback speed (`0.5x..2.0x`) on `AudioTrack`. */
    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        playbackSpeed = clamped
        _uiState.value = _uiState.value.copy(playbackSpeed = clamped)
        synchronized(decoderLock) {
            audioTrack?.let { applyPlaybackSpeed(it, clamped) }
        }
        updateMediaSessionPlaybackState()
    }

    /** [ID] Mengatur durasi pudarsilang/crossfade (`0..12` detik). | [EN] Sets crossfade duration (`0..12` seconds). */
    fun setCrossfadeSecs(secs: Float) {
        val clamped = secs.coerceIn(0f, 12f)
        crossfadeSecs = clamped
        _uiState.value = _uiState.value.copy(crossfadeSecs = clamped)
    }

    /** [ID] Mengaktifkan/menonaktifkan micro fade-in anti-pop. | [EN] Enables or disables anti-pop micro fade-in. */
    fun setMicroFadeIn(enabled: Boolean) {
        microFadeIn = enabled
    }

    /** [ID] Memuat ulang cover art trek aktif ke MediaSession dan notifikasi. | [EN] Reloads current track cover art into MediaSession and notification. */
    fun refreshCurrentTrackCover() {
        val track = _uiState.value.currentTrack ?: return
        currentCoverBitmap = loadNotificationCoverBitmap(track)
        updateMediaSessionMetadata(track, _uiState.value.durationMs, currentCoverBitmap)
        updateSessionAndNotification()
    }

    /** [ID] Mengganti antrean dengan [tracks] dan langsung memutar dari [startIndex]. | [EN] Replaces the queue with [tracks] and starts playback at [startIndex]. */
    fun playQueue(tracks: List<TrackMetadata>, startIndex: Int) {
        if (tracks.isEmpty() || startIndex !in tracks.indices) return
        clearPreloadedNext()
        queue = tracks.toList()
        currentIndex = startIndex
        startTrackAt(currentIndex, initialSeekMs = 0L, autoPlay = true)
    }

    /**
     * [ID] Memulihkan sesi pemutaran terakhir pada [positionMs] dalam keadaan terjeda jika belum ada trek aktif.
     * [EN] Restores a previous playback session at [positionMs] in paused state if no track is currently loaded.
     */
    fun prepareRestoredTrack(tracks: List<TrackMetadata>, startIndex: Int, positionMs: Long) {
        if (tracks.isEmpty() || startIndex !in tracks.indices) return
        if (_uiState.value.currentTrack != null) return
        clearPreloadedNext()
        queue = tracks.toList()
        currentIndex = startIndex
        startTrackAt(currentIndex, initialSeekMs = positionMs, autoPlay = false)
    }

    /** [ID] Melompat dan memutar trek pada indeks [index] di antrean aktif. | [EN] Jumps to and plays the track at queue [index]. */
    fun jumpToQueueIndex(index: Int) {
        if (index !in queue.indices) return
        clearPreloadedNext()
        currentIndex = index
        startTrackAt(index, initialSeekMs = 0L, autoPlay = true)
    }

    /** [ID] Menyisipkan satu [track] tepat setelah trek aktif. | [EN] Inserts a single [track] immediately after the current track. */
    fun playNextInQueue(track: TrackMetadata) {
        playNextBatch(listOf(track))
    }

    /** [ID] Menyisipkan daftar [tracks] tepat setelah trek aktif (atau memulai antrean jika kosong). | [EN] Inserts [tracks] right after the current track (or starts a new queue if empty). */
    fun playNextBatch(tracks: List<TrackMetadata>) {
        if (tracks.isEmpty()) return
        if (queue.isEmpty() || currentIndex !in queue.indices) {
            playQueue(tracks, 0)
            return
        }
        clearPreloadedNext()
        val mutable = queue.toMutableList()
        val insertPos = (currentIndex + 1).coerceAtMost(mutable.size)
        mutable.addAll(insertPos, tracks)
        queue = mutable
        _uiState.value = _uiState.value.copy(queue = queue, queueSize = queue.size)
    }

    /** [ID] Menambahkan daftar [tracks] ke akhir antrean aktif. | [EN] Appends [tracks] to the end of the active queue. */
    fun enqueueTracks(tracks: List<TrackMetadata>) {
        if (tracks.isEmpty()) return
        if (queue.isEmpty() || currentIndex !in queue.indices) {
            playQueue(tracks, 0)
            return
        }
        clearPreloadedNext()
        val mutable = queue.toMutableList()
        mutable.addAll(tracks)
        queue = mutable
        _uiState.value = _uiState.value.copy(queue = queue, queueSize = queue.size)
    }

    /**
     * [ID] Memindahkan item antrean dari indeks [fromIndex] ke [toIndex] sembari menjaga [currentIndex]
     * tetap menunjuk trek yang sedang aktif.
     * [EN] Moves a queued track from [fromIndex] to [toIndex] while keeping [currentIndex] accurately
     * anchored to the active track.
     */
    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in queue.indices || toIndex !in queue.indices || fromIndex == toIndex) return
        clearPreloadedNext()
        val mutable = queue.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        currentIndex = when {
            currentIndex == fromIndex -> toIndex
            fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex - 1
            fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }
        queue = mutable
        _uiState.value = _uiState.value.copy(
            queue = queue,
            queueSize = queue.size,
            currentIndex = currentIndex
        )
    }

    /**
     * [ID] Menghapus item pada [index] dari antrean; jika item yang dihapus sedang diputar,
     * otomatis melanjutkan ke trek berikutnya atau berhenti bila antrean menjadi kosong.
     * [EN] Removes the track at [index] from the queue; if it is the currently playing track,
     * smoothly advances to the next track or stops if the queue becomes empty.
     */
    fun removeQueueItem(index: Int) {
        if (index !in queue.indices) return
        clearPreloadedNext()
        val mutable = queue.toMutableList()
        mutable.removeAt(index)
        if (mutable.isEmpty()) {
            queue = emptyList()
            currentIndex = -1
            stopPlayback()
            return
        }
        queue = mutable
        when {
            index < currentIndex -> {
                currentIndex -= 1
                _uiState.value = _uiState.value.copy(queue = queue, queueSize = queue.size, currentIndex = currentIndex)
            }
            index == currentIndex -> {
                val nextIdx = index.coerceAtMost(queue.lastIndex)
                currentIndex = nextIdx
                startTrackAt(nextIdx, initialSeekMs = 0L, autoPlay = isPlayingFlag.get())
            }
            else -> {
                _uiState.value = _uiState.value.copy(queue = queue, queueSize = queue.size)
            }
        }
    }

    /** [ID] Menyetel sleep timer selama [minutes] menit (`<= 0` membatalkan timer). | [EN] Configures sleep timer for [minutes] (`<= 0` cancels). */
    fun setSleepTimer(minutes: Int) {
        mainHandler.removeCallbacks(sleepTicker)
        if (minutes <= 0) {
            sleepEndAtMs = 0L
            _uiState.value = _uiState.value.copy(sleepRemainingMs = null)
        } else {
            val durMs = minutes * 60_000L
            sleepEndAtMs = System.currentTimeMillis() + durMs
            _uiState.value = _uiState.value.copy(sleepRemainingMs = durMs)
            mainHandler.postDelayed(sleepTicker, 1000L)
        }
    }

    /** [ID] Mengubah status antara putar dan jeda. | [EN] Toggles between play and pause states. */
    fun togglePlayPause() {
        if (isPlayingFlag.get()) pause() else resume()
    }

    /**
     * [ID] Melanjutkan pemutaran setelah memperoleh AudioFocus, memicu micro fade-in,
     * menjalankan `AudioTrack`, dan masuk ke mode Foreground Service dengan notifikasi aktif.
     * [EN] Resumes playback after acquiring AudioFocus, triggering micro fade-in, starting
     * `AudioTrack`, and promoting the service to foreground with an active media notification.
     */
    fun resume() {
        if (decoder == null || isStoppedFlag.get()) return
        if (!requestAudioFocus()) return
        resumeOnFocusGain.set(false)
        mediaSession.isActive = true
        isPlayingFlag.set(true)
        synchronized(decoderLock) {
            audioTrack?.setVolume(1.0f)
            decoder?.triggerMicroFade(microFadeIn)
            audioTrack?.play()
        }
        _uiState.value.currentTrack?.let { track ->
            startForeground(NOTIFICATION_ID, buildNotification(track, true))
        }
        updateSessionAndNotification()
    }

    /**
     * [ID] Menjeda pemutaran secara eksplisit oleh pengguna/sistem (membatalkan niat auto-resume
     * dan melepas AudioFocus agar tidak terpicu telepon/alarm di kemudian hari).
     * [EN] Explicitly pauses playback (clears auto-resume intent and abandons AudioFocus so later
     * phone calls or alarms cannot spuriously restart playback).
     */
    fun pause() {
        resumeOnFocusGain.set(false)
        pauseInternal(abandonFocus = true)
    }

    /**
     * [ID] Implementasi jeda internal yang menghentikan `AudioTrack`, opsional melepas AudioFocus,
     * melepaskan status foreground agar notifikasi dapat ditutup, dan menyinkronkan MediaSession.
     * [EN] Internal pause helper that pauses `AudioTrack`, optionally abandons AudioFocus, detaches
     * foreground status so the notification becomes dismissible, and updates MediaSession.
     */
    private fun pauseInternal(abandonFocus: Boolean) {
        isPlayingFlag.set(false)
        synchronized(decoderLock) {
            try {
                audioTrack?.pause()
            } catch (_: IllegalStateException) {
            }
        }
        if (abandonFocus) {
            abandonAudioFocus()
            stopForeground(STOP_FOREGROUND_DETACH)
        }
        updateSessionAndNotification()
    }

    /** [ID] Mengaktifkan/menonaktifkan mode acak (shuffle). | [EN] Toggles shuffle mode. */
    fun toggleShuffle() {
        clearPreloadedNext()
        val next = !_uiState.value.shuffleEnabled
        _uiState.value = _uiState.value.copy(shuffleEnabled = next)
    }

    /** [ID] Mengganti mode repeat secara siklik: `OFF -> ALL -> ONE -> OFF`. | [EN] Cycles repeat mode: `OFF -> ALL -> ONE -> OFF`. */
    fun cycleRepeatMode() {
        clearPreloadedNext()
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _uiState.value = _uiState.value.copy(repeatMode = next)
    }

    /** [ID] Pindah ke trek berikutnya (indeks acak unik jika shuffle aktif). | [EN] Skips to the next track (unique random index when shuffle is enabled). */
    fun skipNext() {
        if (queue.isEmpty()) return
        val state = _uiState.value
        val next = if (state.shuffleEnabled && queue.size > 1) {
            var candidate = kotlin.random.Random.nextInt(queue.size)
            while (candidate == currentIndex) {
                candidate = kotlin.random.Random.nextInt(queue.size)
            }
            candidate
        } else {
            (currentIndex + 1) % queue.size
        }
        currentIndex = next
        startTrackAt(next, initialSeekMs = 0L, autoPlay = true)
    }

    /**
     * [ID] Menentukan aksi saat trek mencapai EOF sesuai [RepeatMode], shuffle, dan sisa antrean.
     * [EN] Handles automatic end-of-track (EOF) transitions according to [RepeatMode], shuffle, and queue position.
     */
    private fun handleTrackEnded() {
        if (queue.isEmpty()) return
        val state = _uiState.value
        when {
            state.repeatMode == RepeatMode.ONE -> startTrackAt(currentIndex, 0L, true)
            state.shuffleEnabled -> skipNext()
            currentIndex + 1 < queue.size -> {
                currentIndex += 1
                startTrackAt(currentIndex, 0L, true)
            }
            state.repeatMode == RepeatMode.ALL -> {
                currentIndex = 0
                startTrackAt(0, 0L, true)
            }
            else -> {
                pause()
                seekTo(0L)
            }
        }
    }

    /**
     * [ID] Kembali ke trek sebelumnya, atau ulang dari `0 ms` bila posisi saat ini melewati 3 detik.
     * [EN] Skips to the previous track, or restarts from `0 ms` if current playback position exceeds 3 seconds.
     */
    fun skipPrevious() {
        if (queue.isEmpty()) return
        if (_positionMs.value > 3_000L) {
            seekTo(0L)
            return
        }
        val prev = if (currentIndex - 1 < 0) queue.size - 1 else currentIndex - 1
        currentIndex = prev
        startTrackAt(prev, initialSeekMs = 0L, autoPlay = true)
    }

    /**
     * [ID] Menjadwalkan seek ke [positionMs] secara atomik via [pendingSeekMs] untuk diproses aman di thread audio.
     * [EN] Schedules an asynchronous seek to [positionMs] via [pendingSeekMs] to be executed safely on the audio thread.
     */
    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(0L))
        pendingSeekMs.set(clamped)
        _positionMs.value = clamped
        _uiState.value = _uiState.value.copy(positionMs = clamped)
        updateMediaSessionPlaybackState()
    }

    /** [ID] Menghentikan engine audio, melepas AudioFocus, mereset UI state, memperbarui widget, dan menghentikan Foreground Service. | [EN] Stops the audio engine, abandons AudioFocus, resets UI state, refreshes widgets, and stops the Foreground Service. */
    fun stopPlayback() {
        resumeOnFocusGain.set(false)
        stopAudioEngine()
        abandonAudioFocus()
        isPlayingFlag.set(false)
        mediaSession.isActive = false
        _positionMs.value = 0L
        _uiState.value = PlaybackUiState()
        RampWidgetUpdater.updateAll(this, track = null, isPlaying = false, coverBitmap = null)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * [ID] Menentukan format encoding PCM output berdasarkan preferensi pengguna dan tier kualitas trek
     * (`AUTO`: Hi-Res >= 24-bit/48 kHz memakai `PCM_FLOAT32`; `PCM_24` memakai `PCM24_PACKED` pada Android 12+).
     * [EN] Resolves output PCM encoding from user preference and track quality tier
     * (`AUTO`: Hi-Res >= 24-bit/48 kHz uses `PCM_FLOAT32`; `PCM_24` uses `PCM24_PACKED` on Android 12+).
     */
    private fun resolveOutputEncoding(track: TrackMetadata): OutputEncoding {
        return when (outputConfig.encoding) {
            OutputEncodingPref.AUTO -> {
                val isHiRes = track.qualityTier == QualityTier.HI_RES ||
                    (track.bitDepth?.toInt() ?: 0) >= 24 ||
                    (track.sampleRate?.toInt() ?: 0) >= 48_000
                if (isHiRes) OutputEncoding.PCM_FLOAT32 else OutputEncoding.PCM16
            }
            OutputEncodingPref.PCM_16 -> OutputEncoding.PCM16
            OutputEncodingPref.PCM_24 -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    OutputEncoding.PCM24_PACKED
                } else {
                    OutputEncoding.PCM_FLOAT32
                }
            }
            OutputEncodingPref.PCM_FLOAT_32 -> OutputEncoding.PCM_FLOAT32
        }
    }

    /** [ID] Memetakan [OutputEncoding] Rust ke konstanta `AudioFormat.ENCODING_*` Android. | [EN] Maps Rust [OutputEncoding] to Android `AudioFormat.ENCODING_*` constants. */
    private fun androidEncodingConst(enc: OutputEncoding): Int = when (enc) {
        OutputEncoding.PCM16 -> AudioFormat.ENCODING_PCM_16BIT
        OutputEncoding.PCM24_PACKED ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) AudioFormat.ENCODING_PCM_24BIT_PACKED
            else AudioFormat.ENCODING_PCM_FLOAT
        OutputEncoding.PCM_FLOAT32 -> AudioFormat.ENCODING_PCM_FLOAT
    }

    /** [ID] Mengembalikan label tampilan ringkas untuk encoding aktif. | [EN] Returns a human-readable label for the active encoding. */
    private fun encodingDisplayName(enc: OutputEncoding): String = when (enc) {
        OutputEncoding.PCM16 -> "16-bit PCM"
        OutputEncoding.PCM24_PACKED -> "24-bit Packed"
        OutputEncoding.PCM_FLOAT32 -> "32-bit Float"
    }

    /**
     * [ID] Membuat `AudioTrack` mode streaming dengan fallback berjenjang (pilihan encoding/perf ->
     * tanpa perf khusus -> Float32 -> PCM16 -> PCM16 48 kHz -> jaminan akhir PCM16 44.1 kHz).
     * [EN] Creates a streaming `AudioTrack` with tiered fallback (preferred encoding/perf -> default
     * perf -> Float32 -> PCM16 -> PCM16 48 kHz -> guaranteed PCM16 44.1 kHz fallback).
     */
    private fun createAudioTrackWithFallback(
        sampleRate: Int,
        channels: Int,
        desiredEncoding: OutputEncoding
    ): Triple<AudioTrack, OutputEncoding, Int> {
        val channelConfig = if (channels == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val desiredPerf = when (outputConfig.performance) {
            BufferPerfPref.LOW_LATENCY -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) AudioTrack.PERFORMANCE_MODE_LOW_LATENCY else 0
            BufferPerfPref.POWER_SAVING -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) AudioTrack.PERFORMANCE_MODE_POWER_SAVING else 0
            BufferPerfPref.STANDARD -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) AudioTrack.PERFORMANCE_MODE_NONE else 0
        }
        // ID: Daftar kandidat konfigurasi dari ideal hingga paling kompatibel | EN: Candidate configurations ordered from ideal to most compatible
        val attempts = listOf(
            Triple(desiredEncoding, sampleRate, desiredPerf),
            Triple(desiredEncoding, sampleRate, 0),
            Triple(OutputEncoding.PCM_FLOAT32, sampleRate, 0),
            Triple(OutputEncoding.PCM16, sampleRate, 0),
            Triple(OutputEncoding.PCM16, 48_000, 0)
        ).distinct()

        for ((enc, sr, perfMode) in attempts) {
            try {
                val androidEnc = androidEncodingConst(enc)
                val minBuf = AudioTrack.getMinBufferSize(sr, channelConfig, androidEnc)
                if (minBuf <= 0) continue
                // ID: Pengali ukuran buffer (Low-Latency 1x, Standard 2x, Power-Saving 4x) | EN: Buffer size multiplier (Low-Latency 1x, Standard 2x, Power-Saving 4x)
                val mult = when (outputConfig.performance) {
                    BufferPerfPref.LOW_LATENCY -> 1
                    BufferPerfPref.STANDARD -> 2
                    BufferPerfPref.POWER_SAVING -> 4
                }
                val bufBytes = (minBuf * mult).coerceAtLeast(8_192)
                val builder = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sr)
                            .setChannelMask(channelConfig)
                            .setEncoding(androidEnc)
                            .build()
                    )
                    .setBufferSizeInBytes(bufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    builder.setPerformanceMode(perfMode)
                }

                val track = builder.build()
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    return Triple(track, enc, sr)
                }
                track.release()
            } catch (_: Exception) {
            }
        }

        // ID: Jaminan fallback terakhir (44.1 kHz, 16-bit PCM) bila semua kandidat ditolak HAL | EN: Guaranteed final fallback (44.1 kHz, 16-bit PCM) if all attempts fail
        val minBuf = AudioTrack.getMinBufferSize(44_100, channelConfig, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(16_384)
        val fallback = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(44_100)
                    .setChannelMask(channelConfig)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        return Triple(fallback, OutputEncoding.PCM16, 44_100)
    }

    /** [ID] Menentukan indeks trek berikutnya untuk pra-muat Gapless sesuai RepeatMode & Shuffle. | [EN] Resolves the next queue index for Gapless preloading honoring RepeatMode & Shuffle. */
    private fun resolveNextQueueIndex(): Int {
        if (queue.isEmpty()) return -1
        val state = _uiState.value
        return when {
            state.repeatMode == RepeatMode.ONE -> currentIndex
            state.shuffleEnabled && queue.size > 1 -> {
                var candidate = kotlin.random.Random.nextInt(queue.size)
                while (candidate == currentIndex) {
                    candidate = kotlin.random.Random.nextInt(queue.size)
                }
                candidate
            }
            currentIndex + 1 < queue.size -> currentIndex + 1
            state.repeatMode == RepeatMode.ALL -> 0
            else -> -1
        }
    }

    /** [ID] Menghapus dan membebaskan dekoder pra-muat yang belum dipakai agar bebas kebocoran FD. | [EN] Clears and destroys any unused preloaded decoder to prevent FD leaks. */
    private fun clearPreloadedNext() {
        val old = synchronized(preloadLock) {
            val prev = preloadedNext
            preloadedNext = null
            prev
        }
        try {
            old?.decoder?.destroy()
        } catch (_: Exception) {
        }
    }

    /**
     * [ID] Memicu pra-muat trek berikutnya di thread latar (`RAMP-PreloadThread`) untuk True Gapless.
     * [EN] Launches background preloading of the next track (`RAMP-PreloadThread`) for True Gapless playback.
     */
    private fun triggerPreloadNextIfNeeded() {
        if (!gaplessPlayback || crossfadeSecs > 0.05f) return
        if (synchronized(preloadLock) { preloadedNext != null }) return
        if (!isPreloading.compareAndSet(false, true)) return

        val nextIdx = resolveNextQueueIndex()
        val nextTrack = queue.getOrNull(nextIdx)
        if (nextIdx < 0 || nextTrack == null) {
            isPreloading.set(false)
            return
        }
        val expectedQueueRef = queue

        Thread({
            try {
                if (isStoppedFlag.get() || queue !== expectedQueueRef) return@Thread
                val pfd = try {
                    contentResolver.openFileDescriptor(Uri.parse(nextTrack.uri), "r")
                } catch (_: Exception) {
                    null
                } ?: return@Thread
                val opened = try {
                    AudioDecoder.openFd(pfd.detachFd(), nextTrack.fileName)
                } catch (_: Exception) {
                    return@Thread
                }
                if (isStoppedFlag.get() || queue !== expectedQueueRef) {
                    try { opened.destroy() } catch (_: Exception) {}
                    return@Thread
                }
                val sRate = opened.sampleRate().toInt().coerceAtLeast(8_000)
                val ch = opened.channels().toInt().coerceIn(1, 2)
                val dur = opened.durationMs().toLong().coerceAtLeast(nextTrack.durationMs.toLong())
                val cover = loadNotificationCoverBitmap(nextTrack)
                val bundle = PreloadedTrack(
                    queueIndex = nextIdx,
                    track = nextTrack,
                    decoder = opened,
                    srcRate = sRate,
                    channels = ch,
                    durationMs = dur,
                    coverBitmap = cover
                )
                val discarded = synchronized(preloadLock) {
                    if (isStoppedFlag.get() || queue !== expectedQueueRef || !gaplessPlayback) {
                        bundle
                    } else {
                        val prev = preloadedNext
                        preloadedNext = bundle
                        prev
                    }
                }
                try { discarded?.decoder?.destroy() } catch (_: Exception) {}
            } finally {
                isPreloading.set(false)
            }
        }, "RAMP-PreloadThread").start()
    }

    /**
     * [ID] Memuat trek pada [index], membuka FD ke dekoder Rust (`AudioDecoder.openFd`),
     * membangun `AudioTrack`, menghitung telemetri/perangkat output, dan menjalankan loop pemutaran
     * real-time pada thread `RAMP-AudioThread` berprioritas `THREAD_PRIORITY_AUDIO`.
     * [EN] Loads track at [index], opens its FD in the Rust `AudioDecoder`, initializes `AudioTrack`,
     * computes output telemetry/device info, and launches the real-time `RAMP-AudioThread` loop
     * at `THREAD_PRIORITY_AUDIO`.
     */
    private fun startTrackAt(
        index: Int,
        initialSeekMs: Long,
        autoPlay: Boolean,
        preloaded: PreloadedTrack? = null
    ) {
        val track = preloaded?.track ?: queue.getOrNull(index) ?: return
        resumeOnFocusGain.set(false)
        abLoopStartMs = -1L
        abLoopEndMs = -1L
        stopAudioEngine(keepPreloaded = preloaded != null)

        if (autoPlay) {
            if (!requestAudioFocus()) {
                preloaded?.decoder?.destroy()
                return
            }
            mediaSession.isActive = true
        } else {
            // ID: Jangan pegang AudioFocus saat memuat sesi terjeda (prepareRestoredTrack) | EN: Do not hold AudioFocus when restoring a paused session
            abandonAudioFocus()
        }

        // ID: Terapkan gain normalisasi ReplayGain trek & album ke DSP Rust | EN: Apply per-track & album ReplayGain offsets to Rust DSP
        setActiveTrackReplayGain(track.rgTrackGainDb, track.rgAlbumGainDb)

        // ID: Gunakan dekoder pra-muat bila tersedia (Warm Gapless), atau buka FD baru ke Rust | EN: Reuse preloaded decoder if supplied (Warm Gapless), else open a fresh FD in Rust
        val openedDecoder = preloaded?.decoder ?: run {
            val pfd = try {
                contentResolver.openFileDescriptor(Uri.parse(track.uri), "r")
            } catch (_: Exception) {
                null
            } ?: return
            try {
                AudioDecoder.openFd(pfd.detachFd(), track.fileName)
            } catch (_: Exception) {
                return
            }
        }

        if (initialSeekMs > 0L) {
            openedDecoder.seekMs(initialSeekMs.toULong())
        }

        // ID: Kunci sample rate native saat mode Bit-Perfect atau NATIVE aktif | EN: Lock native sample rate when Bit-Perfect or NATIVE mode is active
        val srcRate = preloaded?.srcRate ?: openedDecoder.sampleRate().toInt().coerceAtLeast(8_000)
        val channels = preloaded?.channels ?: openedDecoder.channels().toInt().coerceIn(1, 2)
        val durationMs = preloaded?.durationMs ?: openedDecoder.durationMs().toLong().coerceAtLeast(track.durationMs.toLong())
        val targetRate = if (bitPerfectMode || outputConfig.sampleRate == SampleRatePref.NATIVE) {
            srcRate
        } else {
            outputConfig.sampleRate.hz
        }

        val desiredEncoding = resolveOutputEncoding(track)
        val (newTrack, activeEncoding, activeSampleRate) = createAudioTrackWithFallback(
            sampleRate = targetRate,
            channels = channels,
            desiredEncoding = desiredEncoding
        )

        // ID: Paksa kecepatan 1.0x saat Bit-Perfect agar bebas time-stretcher | EN: Force 1.0x speed in Bit-Perfect mode to bypass time-stretching
        applyPlaybackSpeed(newTrack, if (bitPerfectMode) 1.0f else playbackSpeed)

        // ID: Gunakan cover pra-muat atau dekode cover art (<= 512px) untuk lockscreen & notifikasi | EN: Reuse preloaded cover or decode cover art (<= 512px) for lockscreen & notification
        currentCoverBitmap = preloaded?.coverBitmap ?: loadNotificationCoverBitmap(track)

        synchronized(decoderLock) {
            decoder = openedDecoder
            audioTrack = newTrack
        }

        isStoppedFlag.set(false)
        isPlayingFlag.set(autoPlay)
        pendingSeekMs.set(-1L)

        // ID: Hitung buffer, estimasi latensi (ms), deteksi perangkat output & Auto-Switch EQ | EN: Compute buffer metrics, estimated latency (ms), active output device & Auto-Switch EQ
        val bytesPerFrame = channels * when (activeEncoding) {
            OutputEncoding.PCM16 -> 2
            OutputEncoding.PCM24_PACKED -> 3
            OutputEncoding.PCM_FLOAT32 -> 4
        }
        val bufFrames = newTrack.bufferSizeInFrames.coerceAtLeast(1)
        val latencyMs = ((bufFrames * 1000L) / activeSampleRate.coerceAtLeast(8_000)).toInt()
        val (devName, devType, devCat) = detectActiveOutputDevice(newTrack)
        applyAutoEqForDevice(devCat, force = false)

        val telemetry = ActiveOutputTelemetry(
            encodingLabel = encodingDisplayName(activeEncoding),
            sampleRateHz = activeSampleRate,
            sourceSampleRateHz = srcRate,
            sourceBitDepth = track.bitDepth?.toInt() ?: 16,
            channels = channels,
            bufferBytes = bufFrames * bytesPerFrame,
            bufferFrames = bufFrames,
            estimatedLatencyMs = latencyMs,
            deviceName = devName,
            deviceTypeLabel = devType,
            deviceCategory = devCat,
            bitPerfectActive = bitPerfectMode && activeSampleRate == srcRate && !getDspSettings().enabled,
            gaplessActive = preloaded != null
        )

        _positionMs.value = initialSeekMs
        _uiState.value = _uiState.value.copy(
            currentTrack = track,
            isPlaying = autoPlay,
            positionMs = initialSeekMs,
            durationMs = durationMs,
            queue = queue,
            queueSize = queue.size,
            currentIndex = index,
            outputTelemetry = telemetry,
            abLoopStartMs = null,
            abLoopEndMs = null
        )

        if (autoPlay) {
            newTrack.play()
            startForeground(NOTIFICATION_ID, buildNotification(track, true))
        }
        updateMediaSessionMetadata(track, durationMs, currentCoverBitmap)
        updateMediaSessionPlaybackState()
        RampWidgetUpdater.updateAll(
            context = this,
            track = track,
            isPlaying = autoPlay,
            coverBitmap = currentCoverBitmap,
            specText = "${telemetry.encodingLabel} • ${activeSampleRate / 1000f}k"
        )

        // ID: Loop pemutaran AudioTrack real-time pada thread prioritas audio | EN: Real-time AudioTrack playback loop on high-priority audio thread
        playbackThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            var lastUiUpdate = 0L
            var lastSessionSync = 0L
            var floatScratch = FloatArray(0)
            var crossfadeTriggered = false
            var activeDurationMs = durationMs
            var activeResampleParam = if (activeSampleRate == srcRate) 0u else activeSampleRate.toUInt()

            while (!isStoppedFlag.get()) {
                // ID: 1. Tangani seek tertunda: seek dekoder & flush buffer AudioTrack | EN: 1. Handle pending seek: reposition decoder & flush AudioTrack
                val seekTarget = pendingSeekMs.getAndSet(-1L)
                if (seekTarget >= 0L) {
                    synchronized(decoderLock) {
                        decoder?.seekMs(seekTarget.toULong())
                        audioTrack?.flush()
                        audioTrack?.setVolume(1.0f)
                    }
                    crossfadeTriggered = false
                }

                // ID: 2. Tidur 25 ms saat dijeda agar hemat CPU namun responsif | EN: 2. Sleep 25 ms while paused to save CPU while staying responsive
                if (!isPlayingFlag.get()) {
                    try {
                        Thread.sleep(25)
                    } catch (_: InterruptedException) {
                        break
                    }
                    continue
                }

                // ID: 3. Baca 1024 frame PCM terenkode dari pipeline DSP/resampler Rust | EN: 3. Read 1024 encoded PCM frames from Rust DSP/resampler pipeline
                val pcmBytes: ByteArray
                var posMs: Long
                val isEof: Boolean
                synchronized(decoderLock) {
                    val dec = decoder ?: return@Thread
                    pcmBytes = dec.readPcmEncoded(1024u, activeEncoding, activeResampleParam, microFadeIn)
                    posMs = dec.positionMs().toLong()
                    isEof = dec.isEof()
                }

                // ID: 3b. Cek batas A–B Loop presisi tinggi (~20 ms) dan lompat mulus kembali ke titik A | EN: 3b. High-precision (~20 ms) A–B Loop boundary check & smooth jump back to point A
                val loopA = abLoopStartMs
                val loopB = abLoopEndMs
                if (loopA >= 0L && loopB > loopA && posMs >= loopB) {
                    synchronized(decoderLock) {
                        decoder?.seekMs(loopA.toULong())
                        decoder?.triggerMicroFade(microFadeIn)
                        audioTrack?.flush()
                    }
                    posMs = loopA
                    _positionMs.value = loopA
                    continue
                }

                // ID: 3c. Picu pra-muat trek berikutnya <= 8 detik sebelum akhir untuk True Gapless | EN: 3c. Trigger next-track preload <= 8 s before EOF for True Gapless playback
                val remainingMs = activeDurationMs - posMs
                if (gaplessPlayback && crossfadeSecs <= 0.05f && loopB < 0L && remainingMs in 1L..8_000L) {
                    triggerPreloadNextIfNeeded()
                }

                // ID: 4. Terapkan amplop volume crossfade (fade-in awal & fade-out akhir) | EN: 4. Apply smooth crossfade volume ramp (intro fade-in & outro fade-out)
                val cfMs = (crossfadeSecs * 1000f).toLong()
                if (cfMs > 0L && activeDurationMs > cfMs * 2) {
                    val trackOut = audioTrack
                    if (posMs < cfMs) {
                        val vol = (posMs.toFloat() / cfMs.toFloat()).coerceIn(0.05f, 1.0f)
                        trackOut?.setVolume(vol)
                    } else if (activeDurationMs - posMs <= cfMs) {
                        val rem = (activeDurationMs - posMs).coerceAtLeast(0L)
                        val vol = (rem.toFloat() / cfMs.toFloat()).coerceIn(0.05f, 1.0f)
                        trackOut?.setVolume(vol)
                        if (!crossfadeTriggered && rem <= 300L) {
                            crossfadeTriggered = true
                        }
                    } else {
                        trackOut?.setVolume(1.0f)
                    }
                }

                // ID: 5. Tulis PCM blocking ke AudioTrack (Float32 Little-Endian vs byte) | EN: 5. Write PCM blocking to AudioTrack (Little-Endian FloatArray vs byte array)
                if (pcmBytes.isNotEmpty()) {
                    val trackOut = audioTrack
                    if (trackOut != null && trackOut.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        if (activeEncoding == OutputEncoding.PCM_FLOAT32) {
                            val floatCount = pcmBytes.size / 4
                            if (floatScratch.size < floatCount) {
                                floatScratch = FloatArray(floatCount)
                            }
                            ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
                                .asFloatBuffer()
                                .get(floatScratch, 0, floatCount)
                            trackOut.write(floatScratch, 0, floatCount, AudioTrack.WRITE_BLOCKING)
                        } else {
                            trackOut.write(pcmBytes, 0, pcmBytes.size, AudioTrack.WRITE_BLOCKING)
                        }
                    }
                }

                // ID: 6. Throttle update posisi UI (>= 80 ms) & sinkronisasi MediaSession (>= 5 dtk) | EN: 6. Throttle UI position updates (>= 80 ms) & MediaSession sync (>= 5 s)
                val now = System.currentTimeMillis()
                if (now - lastUiUpdate >= 80L) {
                    lastUiUpdate = now
                    _positionMs.value = posMs
                    if (now - lastSessionSync >= 5_000L) {
                        lastSessionSync = now
                        updateMediaSessionPlaybackState()
                    }
                }

                // ID: 7. Tangani akhir trek (EOF): A–B Loop -> True Gapless 0 ms -> Warm Gapless -> Fallback | EN: 7. Handle track EOF: A–B Loop -> 0 ms True Gapless -> Warm Gapless -> Fallback
                if (isEof && pcmBytes.isEmpty()) {
                    if (loopA >= 0L && loopB > loopA) {
                        synchronized(decoderLock) {
                            decoder?.seekMs(loopA.toULong())
                            decoder?.triggerMicroFade(microFadeIn)
                        }
                        _positionMs.value = loopA
                        continue
                    }

                    val pre = if (gaplessPlayback) {
                        synchronized(preloadLock) {
                            val p = preloadedNext
                            preloadedNext = null
                            p
                        }
                    } else null

                    if (pre != null && pre.queueIndex in queue.indices && queue[pre.queueIndex].uri == pre.track.uri) {
                        val nextTargetRate = if (bitPerfectMode || outputConfig.sampleRate == SampleRatePref.NATIVE) {
                            pre.srcRate
                        } else {
                            outputConfig.sampleRate.hz
                        }
                        val nextDesiredEnc = resolveOutputEncoding(pre.track)
                        val sameHardwareFormat = pre.channels == channels &&
                            nextTargetRate == activeSampleRate &&
                            nextDesiredEnc == activeEncoding

                        if (sameHardwareFormat) {
                            // ID: TRUE GAPLESS (0 ms): tukar dekoder langsung di AudioTrack yang sama tanpa stop/re-init! | EN: TRUE GAPLESS (0 ms): swap Rust decoder seamlessly on the exact same AudioTrack!
                            synchronized(decoderLock) {
                                decoder?.destroy()
                                decoder = pre.decoder
                            }
                            setActiveTrackReplayGain(pre.track.rgTrackGainDb, pre.track.rgAlbumGainDb)
                            activeDurationMs = pre.durationMs
                            activeResampleParam = if (activeSampleRate == pre.srcRate) 0u else activeSampleRate.toUInt()
                            currentIndex = pre.queueIndex
                            currentCoverBitmap = pre.coverBitmap
                            crossfadeTriggered = false
                            abLoopStartMs = -1L
                            abLoopEndMs = -1L
                            _positionMs.value = 0L

                            mainHandler.post {
                                val prevTel = _uiState.value.outputTelemetry
                                _uiState.value = _uiState.value.copy(
                                    currentTrack = pre.track,
                                    isPlaying = true,
                                    positionMs = 0L,
                                    durationMs = pre.durationMs,
                                    currentIndex = pre.queueIndex,
                                    abLoopStartMs = null,
                                    abLoopEndMs = null,
                                    outputTelemetry = prevTel.copy(
                                        sourceSampleRateHz = pre.srcRate,
                                        sourceBitDepth = pre.track.bitDepth?.toInt() ?: 16,
                                        bitPerfectActive = bitPerfectMode && activeSampleRate == pre.srcRate && !getDspSettings().enabled,
                                        gaplessActive = true
                                    )
                                )
                                updateMediaSessionMetadata(pre.track, pre.durationMs, pre.coverBitmap)
                                updateSessionAndNotification()
                            }
                            continue
                        } else {
                            // ID: WARM GAPLESS: format/sample rate berubah, pakai ulang dekoder pra-muat tanpa probing ulang | EN: WARM GAPLESS: format/sample rate changed, reuse pre-opened decoder without re-probing
                            mainHandler.post {
                                currentIndex = pre.queueIndex
                                startTrackAt(pre.queueIndex, initialSeekMs = 0L, autoPlay = true, preloaded = pre)
                            }
                            break
                        }
                    } else {
                        try { pre?.decoder?.destroy() } catch (_: Exception) {}
                        mainHandler.post { handleTrackEnded() }
                        break
                    }
                }
            }
        }, "RAMP-AudioThread").apply { start() }
    }

    /**
     * [ID] Mendeteksi nama, label jenis, dan [AudioDeviceCategory] perangkat output audio aktif:
     * memprioritaskan `track.routedDevice`, lalu fallback ke daftar perangkat `AudioManager`.
     * [EN] Detects active audio output device name, type label, and [AudioDeviceCategory]:
     * prefers `track.routedDevice`, falling back to `AudioManager` output devices.
     */
    private fun detectActiveOutputDevice(track: AudioTrack?): Triple<String, String, AudioDeviceCategory> {
        return try {
            val routed = track?.routedDevice
            val candidate = routed ?: run {
                val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                outputs.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
                } ?: outputs.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
                } ?: outputs.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
                } ?: outputs.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                }
            }
            if (candidate == null) {
                return Triple("Android Audio Output", "Speaker", AudioDeviceCategory.SPEAKER)
            }
            val (typeLabel, category) = when (candidate.type) {
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB DAC" to AudioDeviceCategory.USB_DAC
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth" to AudioDeviceCategory.BLUETOOTH
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Audio" to AudioDeviceCategory.WIRED
                AudioDeviceInfo.TYPE_HDMI,
                AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI" to AudioDeviceCategory.WIRED
                else -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && candidate.type == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                        "Bluetooth" to AudioDeviceCategory.BLUETOOTH
                    } else {
                        "Speaker" to AudioDeviceCategory.SPEAKER
                    }
                }
            }
            val name = candidate.productName?.toString()?.takeIf { it.isNotBlank() } ?: typeLabel
            Triple(name, typeLabel, category)
        } catch (_: Exception) {
            Triple("Android Audio Output", "Speaker", AudioDeviceCategory.SPEAKER)
        }
    }

    /**
     * [ID] Memperbarui telemetri perangkat output secara real-time saat perangkat dicolok/dicabut
     * dan menerapkan Auto-Switch EQ jika aktif.
     * [EN] Refreshes active output device telemetry when hardware changes and applies Auto-Switch EQ if enabled.
     */
    private fun refreshOutputDeviceAndAutoEq(forceEq: Boolean) {
        val (devName, devType, devCat) = detectActiveOutputDevice(audioTrack)
        val prevTel = _uiState.value.outputTelemetry
        _uiState.value = _uiState.value.copy(
            outputTelemetry = prevTel.copy(
                deviceName = devName,
                deviceTypeLabel = devType,
                deviceCategory = devCat
            )
        )
        applyAutoEqForDevice(devCat, force = forceEq)
    }

    /**
     * [ID] Menerapkan profil/preset EQ yang ditetapkan untuk [category] secara lock-free ke DSP Rust.
     * [EN] Applies the EQ preset/custom profile assigned to [category] lock-free into the Rust DSP.
     */
    private fun applyAutoEqForDevice(category: AudioDeviceCategory, force: Boolean) {
        if (!autoSwitchEqByDevice || bitPerfectMode) {
            if (_uiState.value.activeAutoEqLabel != null) {
                _uiState.value = _uiState.value.copy(activeAutoEqLabel = null)
            }
            return
        }
        if (!force && lastAppliedDeviceCategory == category) return
        lastAppliedDeviceCategory = category

        val assignmentKey = deviceEqAssignments[category.name]
        if (assignmentKey.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(activeAutoEqLabel = null)
            return
        }

        val cur = getDspSettings()
        val appliedLabel: String? = when {
            assignmentKey == "OFF" -> {
                updateDspSettings(cur.copy(enabled = false))
                "${category.labelEn}: EQ Off"
            }
            assignmentKey.startsWith("PRESET:") -> {
                val presetName = assignmentKey.removePrefix("PRESET:")
                val preset = runCatching { EqPreset.valueOf(presetName) }.getOrNull()
                if (preset != null) {
                    val gains = getEqPresetGains(preset)
                    updateDspSettings(cur.copy(enabled = true, preset = preset, bandsDb = gains))
                    "${category.labelEn}: ${preset.name.replace('_', ' ')}"
                } else null
            }
            assignmentKey.startsWith("CUSTOM:") -> {
                val profileId = assignmentKey.removePrefix("CUSTOM:")
                val prof = customEqProfiles.find { it.id == profileId }
                if (prof != null) {
                    updateDspSettings(
                        cur.copy(
                            enabled = true,
                            preset = EqPreset.CUSTOM,
                            bandsDb = prof.bandsDb,
                            preampDb = prof.preampDb,
                            bassDb = prof.bassDb,
                            trebleDb = prof.trebleDb
                        )
                    )
                    "${category.labelEn}: ${prof.name}"
                } else null
            }
            else -> null
        }

        _uiState.value = _uiState.value.copy(activeAutoEqLabel = appliedLabel)
    }

    /**
     * [ID] Menerapkan kecepatan pemutaran [speed] via `PlaybackParams` (menghindari pemanggilan
     * redundan saat kecepatan sudah 1.0x agar jalur audio tetap bersih).
     * [EN] Applies playback [speed] via `PlaybackParams`, skipping redundant `1.0f` updates to
     * keep the output path clean.
     */
    private fun applyPlaybackSpeed(track: AudioTrack, speed: Float) {
        if (kotlin.math.abs(speed - 1.0f) < 0.01f) {
            try {
                if (kotlin.math.abs(track.playbackParams.speed - 1.0f) >= 0.01f) {
                    track.playbackParams = PlaybackParams().setSpeed(1.0f)
                }
            } catch (_: Exception) {
            }
            return
        }
        try {
            track.playbackParams = PlaybackParams().setSpeed(speed)
        } catch (_: Exception) {
        }
    }

    /**
     * [ID] Memuat bitmap sampul album (prioritas sampul kustom -> ekstraksi FD Rust) dengan
     * downsampling `inSampleSize` agar dimensi <= 512 px untuk notifikasi & lockscreen.
     * [EN] Loads album cover bitmap (custom cover first, then Rust FD tag extraction) with
     * power-of-two `inSampleSize` downsampling to <= 512 px for notifications & lockscreen.
     */
    private fun loadNotificationCoverBitmap(track: TrackMetadata): Bitmap? {
        return try {
            val customBytes = OnlineServices.loadCustomCoverBytes(this, track.uri)
            val bytes = customBytes ?: contentResolver.openFileDescriptor(Uri.parse(track.uri), "r")?.use { pfd ->
                extractCoverArtFromFd(pfd.detachFd(), track.fileName)
            } ?: return null
            // ID: Cek dimensi asli dulu lalu hitung faktor inSampleSize pangkat 2 | EN: Probe image bounds first and compute power-of-two inSampleSize
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * [ID] Menghentikan `RAMP-AudioThread` (`join(400)`) serta merilis `AudioTrack` dan dekoder Rust secara aman.
     * [EN] Gracefully stops `RAMP-AudioThread` (`join(400)`) and releases `AudioTrack` and Rust decoder under [decoderLock].
     */
    private fun stopAudioEngine(keepPreloaded: Boolean = false) {
        isStoppedFlag.set(true)
        isPlayingFlag.set(false)
        playbackThread?.join(400)
        playbackThread = null
        if (!keepPreloaded) clearPreloadedNext()

        synchronized(decoderLock) {
            try {
                audioTrack?.pause()
                audioTrack?.flush()
                audioTrack?.release()
            } catch (_: Exception) {
            }
            audioTrack = null
            decoder?.destroy()
            decoder = null
        }
    }

    /**
     * [ID] Meminta `AUDIOFOCUS_GAIN` pemutaran musik ke `AudioManager` tanpa menumpuk request duplikat;
     * mengembalikan `true` jika diberikan.
     * [EN] Requests music `AUDIOFOCUS_GAIN` from `AudioManager` without stacking duplicate requests;
     * returns `true` when granted.
     */
    private fun requestAudioFocus(): Boolean {
        if (hasAudioFocus.get() && focusRequest != null) return true
        // ID: Lepas request lama bila ada sebelum mendaftarkan request baru | EN: Abandon any stale request before registering a fresh one
        abandonAudioFocus()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        val granted = audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (granted) {
            focusRequest = req
            hasAudioFocus.set(true)
        }
        return granted
    }

    /**
     * [ID] Melepas `AudioFocusRequest` aktif ke `AudioManager` agar sistem berhenti mengirim
     * callback `AUDIOFOCUS_GAIN` saat pemutaran tidak aktif.
     * [EN] Abandons the active `AudioFocusRequest` in `AudioManager` so the system stops delivering
     * `AUDIOFOCUS_GAIN` callbacks while playback is inactive.
     */
    private fun abandonAudioFocus() {
        focusRequest?.let { req ->
            try {
                audioManager.abandonAudioFocusRequest(req)
            } catch (_: Exception) {
            }
        }
        focusRequest = null
        hasAudioFocus.set(false)
    }

    /** [ID] Menyelaraskan status putar pada UI state, `MediaSessionCompat`, notifikasi, dan Home Screen Widget. | [EN] Syncs playing state across UI state, `MediaSessionCompat`, notification, and Home Screen Widgets. */
    private fun updateSessionAndNotification() {
        val track = _uiState.value.currentTrack ?: return
        val playing = isPlayingFlag.get()
        _uiState.value = _uiState.value.copy(isPlaying = playing)
        updateMediaSessionPlaybackState()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(track, playing))
        val tel = _uiState.value.outputTelemetry
        val spec = if (tel.sampleRateHz > 0) "${tel.encodingLabel} • ${tel.sampleRateHz / 1000f}k" else track.formatAudio
        RampWidgetUpdater.updateAll(
            context = this,
            track = track,
            isPlaying = playing,
            coverBitmap = currentCoverBitmap,
            specText = spec
        )
    }

    /** [ID] Mempublikasikan metadata trek & sampul ke `MediaSessionCompat`. | [EN] Publishes track metadata and album art to `MediaSessionCompat`. */
    private fun updateMediaSessionMetadata(track: TrackMetadata, durationMs: Long, art: Bitmap?) {
        val builder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track.artist)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, track.album)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs)
        if (art != null) {
            builder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, art)
        }
        mediaSession.setMetadata(builder.build())
    }

    /** [ID] Mempublikasikan status putar/jeda, posisi, kecepatan & aksi yang didukung ke `MediaSessionCompat`. | [EN] Publishes play/pause state, position, speed & supported actions to `MediaSessionCompat`. */
    private fun updateMediaSessionPlaybackState() {
        val stateCode = if (isPlayingFlag.get()) {
            PlaybackStateCompat.STATE_PLAYING
        } else {
            PlaybackStateCompat.STATE_PAUSED
        }
        val state = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                    PlaybackStateCompat.ACTION_PAUSE or
                    PlaybackStateCompat.ACTION_PLAY_PAUSE or
                    PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                    PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackStateCompat.ACTION_SEEK_TO or
                    PlaybackStateCompat.ACTION_STOP
            )
            .setState(stateCode, _positionMs.value, playbackSpeed)
            .build()
        mediaSession.setPlaybackState(state)
    }

    /**
     * [ID] Membangun notifikasi `MediaStyle` terhubung ke `MediaSessionCompat` dengan tombol Previous, Play/Pause, dan Next.
     * [EN] Builds a `MediaStyle` notification linked to `MediaSessionCompat` with Previous, Play/Pause, and Next controls.
     */
    private fun buildNotification(track: TrackMetadata, isPlaying: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val prevIntent = servicePendingIntent(ACTION_PREV, 1)
        val playPauseIntent = servicePendingIntent(ACTION_PLAY_PAUSE, 2)
        val nextIntent = servicePendingIntent(ACTION_NEXT, 3)

        val playPauseIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseLabel = if (isPlaying) "Pause" else "Play"

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(track.title)
            .setContentText("${track.artist} • ${track.album}")
            .setContentIntent(openAppIntent)
            .setOngoing(isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevIntent)
            .addAction(playPauseIcon, playPauseLabel, playPauseIntent)
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        currentCoverBitmap?.let { builder.setLargeIcon(it) }
        return builder.build()
    }

    /** [ID] Membuat `PendingIntent` menuju [RampPlaybackService] untuk tombol notifikasi. | [EN] Creates a service `PendingIntent` for notification action buttons. */
    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, RampPlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    /** [ID] Membuat kanal notifikasi `IMPORTANCE_LOW` untuk Android 8.0+ (API 26). | [EN] Registers a low-importance notification channel on Android 8.0+ (API 26). */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "RAMP Audio Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controls for RAMP Hi-Res Audio Playback"
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    /**
     * [ID] Membersihkan sumber daya saat service dihentikan: batalkan sleep timer, hentikan engine,
     * lepas `noisyReceiver`, lepaskan AudioFocus, dan rilis `MediaSessionCompat`.
     * [EN] Cleans up service resources on destroy: cancels sleep timer, stops audio engine,
     * unregisters `noisyReceiver`, abandons AudioFocus, and releases `MediaSessionCompat`.
     */
    override fun onDestroy() {
        resumeOnFocusGain.set(false)
        mainHandler.removeCallbacks(sleepTicker)
        stopAudioEngine()
        clearPreloadedNext()
        try { audioManager.unregisterAudioDeviceCallback(deviceCallback) } catch (_: Exception) {}
        unregisterReceiver(noisyReceiver)
        abandonAudioFocus()
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }
}
