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
import uniffi.ramp_core.OutputEncoding
import uniffi.ramp_core.QualityTier
import uniffi.ramp_core.TrackMetadata
import uniffi.ramp_core.extractCoverArtFromFd
import uniffi.ramp_core.getDspSettings
import uniffi.ramp_core.setActiveTrackReplayGain
import uniffi.ramp_core.updateDspSettings
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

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
    val crossfadeSecs: Float = 0.0f
)

class RampPlaybackService : Service() {

    companion object {
        private const val CHANNEL_ID = "ramp_playback_channel"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_PLAY_PAUSE = "com.ramp.audio.ACTION_PLAY_PAUSE"
        private const val ACTION_NEXT = "com.ramp.audio.ACTION_NEXT"
        private const val ACTION_PREV = "com.ramp.audio.ACTION_PREV"

        private val _uiState = MutableStateFlow(PlaybackUiState())
        val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

        private val _positionMs = MutableStateFlow(0L)
        val positionFlow: StateFlow<Long> = _positionMs.asStateFlow()
    }

    inner class LocalBinder : Binder() {
        fun getService(): RampPlaybackService = this@RampPlaybackService
    }

    private val binder = LocalBinder()
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null

    private var queue: List<TrackMetadata> = emptyList()
    private var currentIndex: Int = -1
    private var currentCoverBitmap: Bitmap? = null

    private var outputConfig: AudioOutputConfig = AudioOutputConfig()
    @Volatile private var audioFocusMode: AudioFocusMode = AudioFocusMode.PAUSE
    @Volatile private var bitPerfectMode: Boolean = false
    @Volatile private var playbackSpeed: Float = 1.0f
    @Volatile private var crossfadeSecs: Float = 0.0f
    @Volatile private var microFadeIn: Boolean = true

    private var decoder: AudioDecoder? = null
    private var audioTrack: AudioTrack? = null
    private var playbackThread: Thread? = null

    private val isPlayingFlag = AtomicBoolean(false)
    private val isStoppedFlag = AtomicBoolean(true)
    private val pendingSeekMs = AtomicLong(-1L)
    private val decoderLock = Any()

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

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                pause()
            }
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        if (audioFocusMode == AudioFocusMode.IGNORE) return@OnAudioFocusChangeListener
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> pause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (audioFocusMode == AudioFocusMode.DUCK) {
                    synchronized(decoderLock) { audioTrack?.setVolume(0.25f) }
                } else {
                    pause()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (audioFocusMode == AudioFocusMode.PAUSE) {
                    pause()
                } else {
                    synchronized(decoderLock) { audioTrack?.setVolume(0.25f) }
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                synchronized(decoderLock) { audioTrack?.setVolume(1.0f) }
                if (!isPlayingFlag.get()) resume()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        createNotificationChannel()

        val saved = UserDataStore.load(this)
        outputConfig = saved.outputConfig
        audioFocusMode = saved.audioFocusMode
        bitPerfectMode = saved.bitPerfectMode
        playbackSpeed = saved.playbackSpeed
        crossfadeSecs = saved.crossfadeSecs
        microFadeIn = saved.microFadeIn
        _uiState.value = _uiState.value.copy(
            playbackSpeed = playbackSpeed,
            crossfadeSecs = crossfadeSecs
        )

        mediaSession = MediaSessionCompat(this, "RAMP_MEDIA_SESSION").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = resume()
                override fun onPause() = pause()
                override fun onSkipToNext() = skipNext()
                override fun onSkipToPrevious() = skipPrevious()
                override fun onSeekTo(pos: Long) = seekTo(pos)
                override fun onStop() = stopPlayback()
            })
            isActive = true
        }

        registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        MediaButtonReceiver.handleIntent(mediaSession, intent)
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> togglePlayPause()
            ACTION_NEXT -> skipNext()
            ACTION_PREV -> skipPrevious()
        }
        return START_NOT_STICKY
    }

    fun syncFromUserData(data: UserAppData) {
        outputConfig = data.outputConfig
        audioFocusMode = data.audioFocusMode
        bitPerfectMode = data.bitPerfectMode
        playbackSpeed = data.playbackSpeed
        crossfadeSecs = data.crossfadeSecs
        microFadeIn = data.microFadeIn
        _uiState.value = _uiState.value.copy(
            playbackSpeed = playbackSpeed,
            crossfadeSecs = crossfadeSecs
        )
    }

    fun setAudioFocusMode(mode: AudioFocusMode) {
        audioFocusMode = mode
    }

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

    fun updateOutputConfig(config: AudioOutputConfig) {
        val changed = config != outputConfig
        outputConfig = config
        if (changed && _uiState.value.currentTrack != null && currentIndex in queue.indices) {
            val pos = _positionMs.value
            val wasPlaying = isPlayingFlag.get()
            startTrackAt(currentIndex, initialSeekMs = pos, autoPlay = wasPlaying)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        playbackSpeed = clamped
        _uiState.value = _uiState.value.copy(playbackSpeed = clamped)
        synchronized(decoderLock) {
            audioTrack?.let { applyPlaybackSpeed(it, clamped) }
        }
        updateMediaSessionPlaybackState()
    }

    fun setCrossfadeSecs(secs: Float) {
        val clamped = secs.coerceIn(0f, 12f)
        crossfadeSecs = clamped
        _uiState.value = _uiState.value.copy(crossfadeSecs = clamped)
    }

    fun setMicroFadeIn(enabled: Boolean) {
        microFadeIn = enabled
    }

    fun refreshCurrentTrackCover() {
        val track = _uiState.value.currentTrack ?: return
        currentCoverBitmap = loadNotificationCoverBitmap(track)
        updateMediaSessionMetadata(track, _uiState.value.durationMs, currentCoverBitmap)
        updateSessionAndNotification()
    }

    fun playQueue(tracks: List<TrackMetadata>, startIndex: Int) {
        if (tracks.isEmpty() || startIndex !in tracks.indices) return
        queue = tracks.toList()
        currentIndex = startIndex
        startTrackAt(currentIndex, initialSeekMs = 0L, autoPlay = true)
    }

    fun prepareRestoredTrack(tracks: List<TrackMetadata>, startIndex: Int, positionMs: Long) {
        if (tracks.isEmpty() || startIndex !in tracks.indices) return
        if (_uiState.value.currentTrack != null) return
        queue = tracks.toList()
        currentIndex = startIndex
        startTrackAt(currentIndex, initialSeekMs = positionMs, autoPlay = false)
    }

    fun jumpToQueueIndex(index: Int) {
        if (index !in queue.indices) return
        currentIndex = index
        startTrackAt(index, initialSeekMs = 0L, autoPlay = true)
    }

    fun playNextInQueue(track: TrackMetadata) {
        playNextBatch(listOf(track))
    }

    fun playNextBatch(tracks: List<TrackMetadata>) {
        if (tracks.isEmpty()) return
        if (queue.isEmpty() || currentIndex !in queue.indices) {
            playQueue(tracks, 0)
            return
        }
        val mutable = queue.toMutableList()
        val insertPos = (currentIndex + 1).coerceAtMost(mutable.size)
        mutable.addAll(insertPos, tracks)
        queue = mutable
        _uiState.value = _uiState.value.copy(queue = queue, queueSize = queue.size)
    }

    fun enqueueTracks(tracks: List<TrackMetadata>) {
        if (tracks.isEmpty()) return
        if (queue.isEmpty() || currentIndex !in queue.indices) {
            playQueue(tracks, 0)
            return
        }
        val mutable = queue.toMutableList()
        mutable.addAll(tracks)
        queue = mutable
        _uiState.value = _uiState.value.copy(queue = queue, queueSize = queue.size)
    }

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

    fun togglePlayPause() {
        if (isPlayingFlag.get()) pause() else resume()
    }

    fun resume() {
        if (decoder == null) return
        if (!requestAudioFocus()) return
        isPlayingFlag.set(true)
        synchronized(decoderLock) {
            decoder?.triggerMicroFade(microFadeIn)
            audioTrack?.play()
        }
        _uiState.value.currentTrack?.let { track ->
            startForeground(NOTIFICATION_ID, buildNotification(track, true))
        }
        updateSessionAndNotification()
    }

    fun pause() {
        isPlayingFlag.set(false)
        synchronized(decoderLock) {
            try {
                audioTrack?.pause()
            } catch (_: IllegalStateException) {
            }
        }
        updateSessionAndNotification()
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        _uiState.value = _uiState.value.copy(shuffleEnabled = next)
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _uiState.value = _uiState.value.copy(repeatMode = next)
    }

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

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(0L))
        pendingSeekMs.set(clamped)
        _positionMs.value = clamped
        _uiState.value = _uiState.value.copy(positionMs = clamped)
        updateMediaSessionPlaybackState()
    }

    fun stopPlayback() {
        stopAudioEngine()
        isPlayingFlag.set(false)
        _positionMs.value = 0L
        _uiState.value = PlaybackUiState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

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

    private fun androidEncodingConst(enc: OutputEncoding): Int = when (enc) {
        OutputEncoding.PCM16 -> AudioFormat.ENCODING_PCM_16BIT
        OutputEncoding.PCM24_PACKED ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) AudioFormat.ENCODING_PCM_24BIT_PACKED
            else AudioFormat.ENCODING_PCM_FLOAT
        OutputEncoding.PCM_FLOAT32 -> AudioFormat.ENCODING_PCM_FLOAT
    }

    private fun encodingDisplayName(enc: OutputEncoding): String = when (enc) {
        OutputEncoding.PCM16 -> "16-bit PCM"
        OutputEncoding.PCM24_PACKED -> "24-bit Packed"
        OutputEncoding.PCM_FLOAT32 -> "32-bit Float"
    }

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

        // Guaranteed fallback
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

    private fun startTrackAt(index: Int, initialSeekMs: Long, autoPlay: Boolean) {
        val track = queue.getOrNull(index) ?: return
        stopAudioEngine()

        if (autoPlay && !requestAudioFocus()) return

        setActiveTrackReplayGain(track.rgTrackGainDb, track.rgAlbumGainDb)

        val pfd = try {
            contentResolver.openFileDescriptor(Uri.parse(track.uri), "r")
        } catch (_: Exception) {
            null
        } ?: return

        val openedDecoder = try {
            AudioDecoder.openFd(pfd.detachFd(), track.fileName)
        } catch (_: Exception) {
            return
        }

        if (initialSeekMs > 0L) {
            openedDecoder.seekMs(initialSeekMs.toULong())
        }

        val srcRate = openedDecoder.sampleRate().toInt().coerceAtLeast(8_000)
        val channels = openedDecoder.channels().toInt().coerceIn(1, 2)
        val durationMs = openedDecoder.durationMs().toLong().coerceAtLeast(track.durationMs.toLong())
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

        applyPlaybackSpeed(newTrack, if (bitPerfectMode) 1.0f else playbackSpeed)

        // Decode cover art for lockscreen / notification
        currentCoverBitmap = loadNotificationCoverBitmap(track)

        synchronized(decoderLock) {
            decoder = openedDecoder
            audioTrack = newTrack
        }

        isStoppedFlag.set(false)
        isPlayingFlag.set(autoPlay)
        pendingSeekMs.set(-1L)

        val bytesPerFrame = channels * when (activeEncoding) {
            OutputEncoding.PCM16 -> 2
            OutputEncoding.PCM24_PACKED -> 3
            OutputEncoding.PCM_FLOAT32 -> 4
        }
        val bufFrames = newTrack.bufferSizeInFrames.coerceAtLeast(1)
        val latencyMs = ((bufFrames * 1000L) / activeSampleRate.coerceAtLeast(8_000)).toInt()
        val (devName, devType) = detectActiveOutputDevice(newTrack)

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
            bitPerfectActive = bitPerfectMode && activeSampleRate == srcRate && !getDspSettings().enabled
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
            outputTelemetry = telemetry
        )

        if (autoPlay) {
            newTrack.play()
            startForeground(NOTIFICATION_ID, buildNotification(track, true))
        }
        updateMediaSessionMetadata(track, durationMs, currentCoverBitmap)
        updateMediaSessionPlaybackState()

        val resampleParam = if (activeSampleRate == srcRate) 0u else activeSampleRate.toUInt()

        playbackThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            var lastUiUpdate = 0L
            var lastSessionSync = 0L
            var floatScratch = FloatArray(0)
            var crossfadeTriggered = false

            while (!isStoppedFlag.get()) {
                val seekTarget = pendingSeekMs.getAndSet(-1L)
                if (seekTarget >= 0L) {
                    synchronized(decoderLock) {
                        decoder?.seekMs(seekTarget.toULong())
                        audioTrack?.flush()
                        audioTrack?.setVolume(1.0f)
                    }
                    crossfadeTriggered = false
                }

                if (!isPlayingFlag.get()) {
                    try {
                        Thread.sleep(25)
                    } catch (_: InterruptedException) {
                        break
                    }
                    continue
                }

                val pcmBytes: ByteArray
                val posMs: Long
                val isEof: Boolean
                synchronized(decoderLock) {
                    val dec = decoder ?: return@Thread
                    pcmBytes = dec.readPcmEncoded(1024u, activeEncoding, resampleParam, microFadeIn)
                    posMs = dec.positionMs().toLong()
                    isEof = dec.isEof()
                }

                // Smooth crossfade volume ramp if configured
                val cfMs = (crossfadeSecs * 1000f).toLong()
                if (cfMs > 0L && durationMs > cfMs * 2) {
                    val trackOut = audioTrack
                    if (posMs < cfMs) {
                        val vol = (posMs.toFloat() / cfMs.toFloat()).coerceIn(0.05f, 1.0f)
                        trackOut?.setVolume(vol)
                    } else if (durationMs - posMs <= cfMs) {
                        val rem = (durationMs - posMs).coerceAtLeast(0L)
                        val vol = (rem.toFloat() / cfMs.toFloat()).coerceIn(0.05f, 1.0f)
                        trackOut?.setVolume(vol)
                        if (!crossfadeTriggered && rem <= 300L) {
                            crossfadeTriggered = true
                        }
                    } else {
                        trackOut?.setVolume(1.0f)
                    }
                }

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

                val now = System.currentTimeMillis()
                if (now - lastUiUpdate >= 80L) {
                    lastUiUpdate = now
                    _positionMs.value = posMs
                    if (now - lastSessionSync >= 5_000L) {
                        lastSessionSync = now
                        updateMediaSessionPlaybackState()
                    }
                }

                if (isEof && pcmBytes.isEmpty()) {
                    mainHandler.post { handleTrackEnded() }
                    break
                }
            }
        }, "RAMP-AudioThread").apply { start() }
    }

    private fun detectActiveOutputDevice(track: AudioTrack?): Pair<String, String> {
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
            if (candidate == null) return "Android Audio Output" to "Speaker"
            val typeLabel = when (candidate.type) {
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB DAC"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Audio"
                AudioDeviceInfo.TYPE_HDMI,
                AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI"
                else -> "Speaker"
            }
            val name = candidate.productName?.toString()?.takeIf { it.isNotBlank() } ?: typeLabel
            name to typeLabel
        } catch (_: Exception) {
            "Android Audio Output" to "Speaker"
        }
    }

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

    private fun loadNotificationCoverBitmap(track: TrackMetadata): Bitmap? {
        return try {
            val customBytes = OnlineServices.loadCustomCoverBytes(this, track.uri)
            val bytes = customBytes ?: contentResolver.openFileDescriptor(Uri.parse(track.uri), "r")?.use { pfd ->
                extractCoverArtFromFd(pfd.detachFd(), track.fileName)
            } ?: return null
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

    private fun stopAudioEngine() {
        isStoppedFlag.set(true)
        isPlayingFlag.set(false)
        playbackThread?.join(400)
        playbackThread = null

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

    private fun requestAudioFocus(): Boolean {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        focusRequest = req
        return audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun updateSessionAndNotification() {
        val track = _uiState.value.currentTrack ?: return
        val playing = isPlayingFlag.get()
        _uiState.value = _uiState.value.copy(isPlaying = playing)
        updateMediaSessionPlaybackState()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(track, playing))
    }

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

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, RampPlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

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

    override fun onDestroy() {
        mainHandler.removeCallbacks(sleepTicker)
        stopAudioEngine()
        unregisterReceiver(noisyReceiver)
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        mediaSession.release()
        super.onDestroy()
    }
}
