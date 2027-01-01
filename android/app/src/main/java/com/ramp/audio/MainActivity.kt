package com.ramp.audio

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ramp_core.QualityTier
import uniffi.ramp_core.TrackMetadata
import uniffi.ramp_core.exportPlaylistM3u8
import uniffi.ramp_core.exportPlaylistRampJson
import uniffi.ramp_core.getCoreInfo
import uniffi.ramp_core.initRustCore
import uniffi.ramp_core.parseAndMatchPlaylist
import java.util.UUID

/**
 * [ID] Aktivitas utama RAMP Android yang menginisialisasi Rust Core, mengikat [RampPlaybackService],
 * serta mengelola state data pengguna dan UI pustaka musik Jetpack Compose.
 * [EN] Main entry activity for RAMP Android that initializes the Rust Core, binds [RampPlaybackService],
 * and hosts user data state along with the Jetpack Compose music library UI.
 */
class MainActivity : ComponentActivity() {

    // ID: Referensi ke service pemutar aktif saat terikat | EN: Reference to the active playback service while bound
    private var playbackService by mutableStateOf<RampPlaybackService?>(null)
    // ID: Menandai apakah koneksi ServiceConnection masih aktif | EN: Tracks whether the ServiceConnection is currently bound
    private var isBound = false
    // ID: State Compose reaktif untuk pengaturan & data pengguna | EN: Reactive Compose state for user settings and app data
    private var userDataState by mutableStateOf<UserAppData?>(null)
    // ID: Salinan non-observable untuk statistik berfrekuensi tinggi (detik putar, posisi resume) agar tidak memicu recomposition penuh setiap detik
    // EN: Non-observable mirror for high-frequency stats (listening seconds, resume position) to avoid full-tree recomposition every second
    private var backingData: UserAppData = UserAppData()

    // ID: Koneksi binding ke RampPlaybackService untuk sinkronisasi awal konfigurasi pengguna | EN: Binding connection to RampPlaybackService for initial user-data sync
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? RampPlaybackService.LocalBinder
            val svc = binder?.getService()
            playbackService = svc
            isBound = true
            svc?.syncFromUserData(backingData)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            playbackService = null
            isBound = false
        }
    }

    /**
     * [ID] Mengonfigurasi tampilan edge-to-edge, refresh rate layar tertinggi, Rust Core, memuat data pengguna,
     * memulai/mengikat service pemutar, dan me-render pohon UI Compose utama.
     * [EN] Configures edge-to-edge rendering, highest display refresh rate, Rust Core, loads user data,
     * starts/binds the playback service, and mounts the root Compose UI tree.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHighestRefreshRate()
        // ID: Inisialisasi modul native Rust (decoder, DSP, tag reader) | EN: Initialize native Rust core modules (decoder, DSP, tag reader)
        initRustCore()

        // ID: Muat preferensi, playlist, dan statistik tersimpan ke mirror dan state UI | EN: Load persisted preferences, playlists, and stats into both mirror and UI state
        val loaded = UserDataStore.load(this)
        backingData = loaded
        userDataState = loaded

        // ID: Jalankan foreground-capable service lalu ikat untuk kontrol langsung | EN: Start the playback service and bind to it for direct control
        val intent = Intent(this, RampPlaybackService::class.java)
        startService(intent)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)

        setContent {
            val currentData = userDataState ?: loaded
            CompositionLocalProvider(LocalAppLang provides currentData.language) {
                RampTheme(
                    themeMode = currentData.themeMode,
                    accentTheme = currentData.accentTheme,
                    designStyle = currentData.uiDesignStyle
                ) {
                    RampLibraryApp(
                        userData = currentData,
                        isServiceReady = playbackService != null,
                        // ID: Pembaruan reaktif (memperbarui UI sekaligus backingData dan opsional simpan ke disk) | EN: Reactive update (updates both UI state and backingData, optionally persisting to disk)
                        onUpdateUserData = { persist, transform ->
                            val updated = transform(backingData)
                            backingData = updated
                            userDataState = updated
                            if (persist) {
                                UserDataStore.saveAsync(this@MainActivity, updated)
                            }
                        },
                        // ID: Pembaruan senyap hanya ke backingData tanpa memicu recomposition UI | EN: Silent update writing only to backingData without triggering UI recomposition
                        onSilentUpdate = { persist, transform ->
                            val updated = transform(backingData)
                            backingData = updated
                            if (persist) {
                                UserDataStore.saveAsync(this@MainActivity, updated)
                            }
                        },
                        onPlayTrack = { list, index -> playbackService?.playQueue(list, index) },
                        onShufflePlay = { list ->
                            playbackService?.let { svc ->
                                if (list.isNotEmpty()) {
                                    if (!RampPlaybackService.uiState.value.shuffleEnabled) {
                                        svc.toggleShuffle()
                                    }
                                    svc.playQueue(list, kotlin.random.Random.nextInt(list.size))
                                }
                            }
                        },
                        onPlayNext = { track -> playbackService?.playNextInQueue(track) },
                        onPlayNextBatch = { list -> playbackService?.playNextBatch(list) },
                        onEnqueueTracks = { list -> playbackService?.enqueueTracks(list) },
                        onJumpToQueueIndex = { idx -> playbackService?.jumpToQueueIndex(idx) },
                        onMoveQueueItem = { from, to -> playbackService?.moveQueueItem(from, to) },
                        onRemoveQueueItem = { idx -> playbackService?.removeQueueItem(idx) },
                        onSetSleepTimer = { mins -> playbackService?.setSleepTimer(mins) },
                        onSetOutputConfig = { cfg -> playbackService?.updateOutputConfig(cfg) },
                        onSetAudioFocusMode = { mode -> playbackService?.setAudioFocusMode(mode) },
                        onSetBitPerfect = { enabled -> playbackService?.setBitPerfectMode(enabled) },
                        onSetGaplessPlayback = { enabled -> playbackService?.setGaplessPlayback(enabled) },
                        onUpdateAutoEq = { enabled, assignments, profiles ->
                            playbackService?.updateAutoEqConfig(enabled, assignments, profiles)
                        },
                        onCycleAbLoop = { playbackService?.cycleAbLoop() },
                        onPrepareRestored = { list, idx, pos -> playbackService?.prepareRestoredTrack(list, idx, pos) },
                        onSetPlaybackSpeed = { spd -> playbackService?.setPlaybackSpeed(spd) },
                        onSetCrossfadeSecs = { secs -> playbackService?.setCrossfadeSecs(secs) },
                        onSetMicroFadeIn = { enabled -> playbackService?.setMicroFadeIn(enabled) },
                        onCoverUpdated = { playbackService?.refreshCurrentTrackCover() },
                        onTogglePlayPause = { playbackService?.togglePlayPause() },
                        onNext = { playbackService?.skipNext() },
                        onPrevious = { playbackService?.skipPrevious() },
                        onToggleShuffle = { playbackService?.toggleShuffle() },
                        onCycleRepeat = { playbackService?.cycleRepeatMode() },
                        onSeek = { posMs -> playbackService?.seekTo(posMs) }
                    )
                }
            }
        }
    }

    /**
     * [ID] Menyimpan data pengguna terakhir secara sinkron dari [backingData] dan melepaskan ikatan service.
     * [EN] Synchronously persists the latest [backingData] to storage and unbinds the playback service.
     */
    override fun onDestroy() {
        UserDataStore.save(this, backingData)
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
        super.onDestroy()
    }

    /**
     * [ID] Meminta mode tampilan dengan refresh rate tertinggi pada resolusi fisik yang sama (Android 11+) agar animasi dan vinyl berputar mulus.
     * [EN] Requests the highest display refresh rate at the current physical resolution (Android 11+) for smooth UI animations and vinyl rotation.
     */
    private fun requestHighestRefreshRate() {
        try {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else null
            val currentMode = activeDisplay?.mode ?: return
            val bestMode = activeDisplay.supportedModes
                .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
                .maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.modeId != currentMode.modeId) {
                val attrs = window.attributes
                attrs.preferredDisplayModeId = bestMode.modeId
                window.attributes = attrs
            }
        } catch (_: Exception) {
        }
    }
}

/**
 * [ID] Opsi filter pustaka berdasarkan tingkatan kualitas audio (Hi-Res, Lossless SQ, HQ, STD, atau semua).
 * [EN] Library filter options based on audio quality tier (Hi-Res, Lossless SQ, HQ, STD, or all).
 */
private enum class QualityFilter(val label: String, val tier: QualityTier?) {
    ALL("All", null),
    HI_RES("HI-RES", QualityTier.HI_RES),
    SQ("SQ", QualityTier.LOSSLESS),
    HQ("HQ", QualityTier.HIGH_QUALITY),
    STD("STD", QualityTier.STANDARD)
}

/**
 * [ID] Kriteria pengurutan daftar lagu dan grup pada pustaka musik.
 * [EN] Sorting criteria for tracks and grouped entries in the music library.
 */
private enum class LibrarySort(val labelId: String, val labelEn: String) {
    TITLE("Judul", "Title"),
    ARTIST("Artis", "Artist"),
    ALBUM("Album", "Album"),
    QUALITY("Kualitas", "Quality"),
    DURATION("Durasi", "Duration")
}

/**
 * [ID] Ringkasan satu entri grup (Artis, Album, Genre, atau Folder) beserta jumlah lagu, total durasi, kualitas terbaik, dan lagu sampel sampul.
 * [EN] Aggregated metadata for a library group (Artist, Album, Genre, or Folder) including track count, total duration, best quality tier, and representative cover track.
 */
private data class GroupEntry(
    val name: String,
    val count: Int,
    val totalDurationMs: Long,
    val bestTierOrdinal: Int,
    val coverTrack: TrackMetadata?
)

/**
 * [ID] Tab navigasi utama pustaka musik beserta label dwibahasa dan ikonnya.
 * [EN] Primary navigation tabs of the music library with bilingual labels and icons.
 */
private enum class LibraryTab(val labelId: String, val labelEn: String, val icon: ImageVector) {
    TRACKS("Lagu", "Tracks", Icons.Rounded.LibraryMusic),
    ARTISTS("Artis", "Artists", Icons.Rounded.Person),
    ALBUMS("Album", "Albums", Icons.Rounded.Album),
    GENRES("Genre", "Genres", Icons.Rounded.Category),
    FOLDERS("Folder", "Folders", Icons.Rounded.Folder),
    HISTORY("Riwayat", "History", Icons.Rounded.History),
    FAVORITES("Favorit", "Favorites", Icons.Rounded.Favorite),
    PLAYLISTS("Playlist", "Playlists", Icons.AutoMirrored.Rounded.QueueMusic),
    STATS("Statistik", "Stats", Icons.Rounded.BarChart)
}

/**
 * [ID] Root Composable aplikasi pustaka musik RAMP yang mengelola izin penyimpanan, pemindaian MediaStore,
 * filter/pengurutan/pengelompokan, statistik harian, manajemen playlist, navigasi 4 arah, mini player,
 * overlay [NowPlayingScreen], serta semua dialog pengaturan audio dan aplikasi.
 * [EN] Root Composable of the RAMP music library app managing storage permissions, MediaStore scanning,
 * filtering/sorting/grouping, daily listening stats, playlist management, 4-direction navigation, mini player,
 * [NowPlayingScreen] overlay, and all audio/app settings dialogs.
 */
@Composable
fun RampLibraryApp(
    userData: UserAppData,
    isServiceReady: Boolean,
    onUpdateUserData: (Boolean, (UserAppData) -> UserAppData) -> Unit,
    onSilentUpdate: (Boolean, (UserAppData) -> UserAppData) -> Unit,
    onPlayTrack: (List<TrackMetadata>, Int) -> Unit,
    onShufflePlay: (List<TrackMetadata>) -> Unit,
    onPlayNext: (TrackMetadata) -> Unit,
    onPlayNextBatch: (List<TrackMetadata>) -> Unit,
    onEnqueueTracks: (List<TrackMetadata>) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onSetOutputConfig: (AudioOutputConfig) -> Unit,
    onSetAudioFocusMode: (AudioFocusMode) -> Unit,
    onSetBitPerfect: (Boolean) -> Unit,
    onSetGaplessPlayback: (Boolean) -> Unit,
    onUpdateAutoEq: (Boolean, Map<String, String>, List<CustomEqProfile>) -> Unit,
    onCycleAbLoop: () -> Unit,
    onPrepareRestored: (List<TrackMetadata>, Int, Long) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetCrossfadeSecs: (Float) -> Unit,
    onSetMicroFadeIn: (Boolean) -> Unit,
    onCoverUpdated: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeek: (Long) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val playbackState by RampPlaybackService.uiState.collectAsState()

    // ID: Pilih izin baca audio sesuai versi Android (API 33+ vs versi sebelumnya) | EN: Select audio read permission based on Android API level (API 33+ vs legacy)
    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    // ID: Terapkan filter folder blacklist, durasi minimum klip pendek, serta metadata override pengguna di atas lagu mentah
    // EN: Apply folder blacklist, short-clip minimum duration filter, and user metadata overrides onto raw tracks
    var rawTracks by remember { mutableStateOf<List<TrackMetadata>>(emptyList()) }
    val tracks = remember(rawTracks, userData.metadataOverrides, userData.excludedFolders, userData.minTrackDurationSecs) {
        val minMs = userData.minTrackDurationSecs * 1000L
        val excluded = userData.excludedFolders
        rawTracks.asSequence()
            .filter { t ->
                (excluded.isEmpty() || t.folderName !in excluded) &&
                    (minMs <= 0L || t.durationMs.toLong() >= minMs)
            }
            .map { t ->
                val ov = userData.metadataOverrides[t.uri]
                if (ov != null) {
                    t.copy(
                        title = ov.title,
                        artist = ov.artist,
                        album = ov.album,
                        genre = ov.genre.ifBlank { t.genre },
                        year = ov.year?.toUInt() ?: t.year
                    )
                } else t
            }
            .toList()
    }

    var isScanning by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableStateOf(ScanProgress(0, 0)) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearchBox by remember { mutableStateOf(false) }
    var showFilterStrip by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(QualityFilter.ALL) }
    var sortBy by remember { mutableStateOf(LibrarySort.ARTIST) }
    var sortAsc by remember { mutableStateOf(true) }
    var historyCustomSort by remember { mutableStateOf(false) }
    var activeLibraryTab by remember { mutableStateOf(LibraryTab.TRACKS) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var libRightDrawerOpen by remember { mutableStateOf(false) }
    var selectedGroupFilter by remember { mutableStateOf<String?>(null) }

    // ID: Tangani tombol kembali agar menutup drawer navigasi terlebih dahulu sebelum keluar | EN: Intercept system Back to close open navigation drawers before exiting
    BackHandler(enabled = libRightDrawerOpen || drawerState.isOpen) {
        if (libRightDrawerOpen) libRightDrawerOpen = false
        else if (drawerState.isOpen) scope.launch { drawerState.close() }
    }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var showFullPlayer by remember { mutableStateOf(false) }
    var requestedPlayerPage by remember { mutableIntStateOf(0) }
    var playerPageToken by remember { mutableIntStateOf(0) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showSoundHubDialog by remember { mutableStateOf(false) }
    var showAudioInfoDialog by remember { mutableStateOf(false) }
    var showOutputDialog by remember { mutableStateOf(false) }
    var showAutoEqDialog by remember { mutableStateOf(false) }
    var showLibraryFilterDialog by remember { mutableStateOf(false) }
    var playlistTargetTrack by remember { mutableStateOf<TrackMetadata?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var exportPending by remember { mutableStateOf<Pair<UserPlaylist, Boolean>?>(null) }
    var exportFormatTarget by remember { mutableStateOf<UserPlaylist?>(null) }
    var restoredOnce by remember { mutableStateOf(false) }
    var coverRefreshKey by remember { mutableIntStateOf(0) }
    var scrobbledUri by remember { mutableStateOf<String?>(null) }

    val latestUserData by rememberUpdatedState(userData)

    /**
     * [ID] Helper lokal untuk memperbarui state data pengguna secara reaktif dan menyimpannya ke disk.
     * [EN] Local helper to reactively update user data state and persist it to disk.
     */
    fun updateUser(persist: Boolean = true, transform: (UserAppData) -> UserAppData) {
        onUpdateUserData(persist, transform)
    }

    /**
     * [ID] Membuka pintasan halaman EQ Pro di NowPlayingScreen jika ada lagu aktif, atau dialog Output Audio jika belum ada lagu diputar.
     * [EN] Opens the EQ Pro page shortcut in NowPlayingScreen when a track is active, or falls back to the Audio Output dialog otherwise.
     */
    fun openEqShortcut() {
        if (playbackState.currentTrack != null) {
            requestedPlayerPage = 4
            playerPageToken++
            showFullPlayer = true
        } else {
            showOutputDialog = true
        }
    }

    // ID: Catat riwayat putar (maks 100), jumlah pemutaran, dan bucket statistik harian saat lagu aktif berganti
    // EN: Record play history (up to 100), play counts, and daily stats buckets whenever the current track changes
    LaunchedEffect(playbackState.currentTrack?.uri) {
        val track = playbackState.currentTrack ?: return@LaunchedEffect
        val uri = track.uri
        val today = formatDateKey()
        updateUser { cur ->
            val updatedHistory = (listOf(uri) + cur.recentUris.filterNot { it == uri }).take(100)
            val nextCounts = cur.playCounts.toMutableMap()
            val nextDaily = cur.dailyStats.toMutableMap()
            if (cur.lastPlayedUri != uri) {
                nextCounts[uri] = (nextCounts[uri] ?: 0) + 1
                val curBucket = nextDaily[today] ?: DailyListeningBucket(dateKey = today)
                val nextDayPlays = curBucket.trackPlays.toMutableMap()
                nextDayPlays[uri] = (nextDayPlays[uri] ?: 0) + 1
                nextDaily[today] = curBucket.copy(trackPlays = nextDayPlays)
            }
            cur.copy(
                recentUris = updatedHistory,
                playCounts = nextCounts,
                dailyStats = nextDaily,
                lastPlayedUri = uri
            )
        }
    }

    // ID: Akumulasi detik mendengarkan harian per detik via onSilentUpdate (persist tiap 5 detik), simpan posisi terakhir, dan kirim scrobble ListenBrainz setelah 20 detik
    // EN: Accumulate per-second daily listening time via onSilentUpdate (persisting every 5s), save resume position, and submit ListenBrainz scrobble after 20s
    LaunchedEffect(playbackState.isPlaying, playbackState.currentTrack?.uri) {
        var secsOnTrack = 0
        while (playbackState.isPlaying) {
            kotlinx.coroutines.delay(1000L)
            secsOnTrack++
            val curTrack = playbackState.currentTrack ?: break
            val curUri = curTrack.uri
            val curPos = RampPlaybackService.positionFlow.value
            val snap = latestUserData
            val today = formatDateKey()

            if (secsOnTrack >= 20 && scrobbledUri != curUri && snap.listenbrainzEnabled && snap.listenbrainzToken.isNotBlank()) {
                scrobbledUri = curUri
                scope.launch { OnlineServices.submitListenBrainz(snap.listenbrainzToken, curTrack) }
            }

            onSilentUpdate(secsOnTrack % 5 == 0) { cur ->
                val nextDaily = cur.dailyStats.toMutableMap()
                val curBucket = nextDaily[today] ?: DailyListeningBucket(dateKey = today)
                val nextDaySecs = curBucket.trackSecs.toMutableMap()
                nextDaySecs[curUri] = (nextDaySecs[curUri] ?: 0L) + 1L
                val nextDayPlays = if ((curBucket.trackPlays[curUri] ?: 0) == 0 && secsOnTrack == 1) {
                    curBucket.trackPlays.toMutableMap().apply { put(curUri, 1) }
                } else {
                    curBucket.trackPlays
                }
                nextDaily[today] = curBucket.copy(
                    listeningSecs = curBucket.listeningSecs + 1L,
                    trackPlays = nextDayPlays,
                    trackSecs = nextDaySecs
                )
                cur.copy(
                    totalListeningSecs = cur.totalListeningSecs + 1L,
                    dailyStats = nextDaily,
                    lastPlayedUri = curUri,
                    lastPositionMs = curPos
                )
            }
        }
        playbackState.currentTrack?.uri?.let { curUri ->
            val curPos = RampPlaybackService.positionFlow.value
            onSilentUpdate(true) { cur -> cur.copy(lastPlayedUri = curUri, lastPositionMs = curPos) }
        }
    }

    // ID: Sinkronkan statistik senyap dari backingData ke state UI Compose saat tab Statistik dibuka dan setiap 5 detik selama pemutaran
    // EN: Flush silent listening stats from backingData into visible Compose state when Stats tab opens and every 5s while playing
    LaunchedEffect(activeLibraryTab, playbackState.isPlaying) {
        if (activeLibraryTab == LibraryTab.STATS) {
            updateUser(persist = false) { it }
            while (playbackState.isPlaying) {
                kotlinx.coroutines.delay(5000L)
                updateUser(persist = false) { it }
            }
        }
    }

    // ID: Launcher SAF untuk ekspor & pemulihan cadangan lengkap RAMP (.ramp-backup.json)
    // EN: SAF launchers to export & restore full RAMP backups (.ramp-backup.json)
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { destUri ->
        if (destUri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                val json = UserDataStore.exportBackupJson(context, latestUserData, uniffi.ramp_core.getDspSettings())
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                statusBanner = trLang(lang, "Backup RAMP berhasil disimpan!", "RAMP backup exported successfully!")
            } catch (_: Exception) {
                statusBanner = trLang(lang, "Gagal menyimpan backup", "Failed to export backup")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { srcUri ->
        if (srcUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                try {
                    val raw = context.contentResolver.openInputStream(srcUri)?.bufferedReader()?.use { it.readText() }
                        ?: return@withContext Result.failure<UserAppData>(IllegalStateException("Empty file"))
                    UserDataStore.importBackupJson(context, raw)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            res.onSuccess { restored ->
                updateUser(persist = false) { restored }
                onSetOutputConfig(restored.outputConfig)
                onSetAudioFocusMode(restored.audioFocusMode)
                onSetBitPerfect(restored.bitPerfectMode)
                onSetGaplessPlayback(restored.gaplessPlayback)
                onUpdateAutoEq(restored.autoSwitchEqByDevice, restored.deviceEqAssignments, restored.customEqProfiles)
                statusBanner = trLang(lang, "Backup RAMP berhasil dipulihkan!", "RAMP backup restored successfully!")
            }.onFailure {
                statusBanner = trLang(lang, "File backup tidak valid", "Invalid RAMP backup file")
            }
        }
    }

    // ID: Launcher SAF untuk mengimpor banyak file playlist sekaligus (.m3u8/.ramp.json) dan mencocokkannya via Rust core
    // EN: SAF launcher to batch-import multiple playlist files (.m3u8/.ramp.json) and match tracks via Rust core
    val multiImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            var importedCount = 0
            var totalMatched = 0
            var totalEntries = 0
            val importedResults = mutableListOf<Pair<String, List<String>>>()

            withContext(Dispatchers.IO) {
                for (uri in uris) {
                    val fileName = queryDisplayName(context, uri) ?: "playlist.m3u8"
                    val raw = try {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    } catch (_: Exception) {
                        null
                    } ?: continue

                    val res = parseAndMatchPlaylist(raw, fileName, tracks)
                    importedCount += 1
                    totalMatched += res.matchedCount.toInt()
                    totalEntries += res.totalEntries.toInt()
                    importedResults.add(res.name to res.matchedUris)
                }
            }

            updateUser { cur ->
                val nextPlaylists = cur.playlists.toMutableList()
                for ((plName, matchedUris) in importedResults) {
                    val existingIdx = nextPlaylists.indexOfFirst { it.name.equals(plName, ignoreCase = true) }
                    if (existingIdx >= 0) {
                        val existing = nextPlaylists[existingIdx]
                        val merged = (existing.trackUris + matchedUris).distinct()
                        nextPlaylists[existingIdx] = existing.copy(trackUris = merged)
                    } else {
                        nextPlaylists.add(
                            UserPlaylist(
                                id = UUID.randomUUID().toString(),
                                name = plName,
                                trackUris = matchedUris
                            )
                        )
                    }
                }
                cur.copy(playlists = nextPlaylists)
            }
            statusBanner = trLang(
                lang,
                "Berhasil impor $importedCount playlist: $totalMatched / $totalEntries lagu cocok",
                "Imported $importedCount playlist(s): $totalMatched / $totalEntries tracks matched"
            )
        }
    }

    // ID: Launcher SAF untuk mengekspor playlist ke format .ramp.json atau .m3u8 via Rust core
    // EN: SAF launcher to export a playlist into .ramp.json or .m3u8 format via Rust core
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destUri ->
        val pending = exportPending ?: return@rememberLauncherForActivityResult
        exportPending = null
        if (destUri == null) return@rememberLauncherForActivityResult

        val (playlist, isRampJson) = pending
        scope.launch(Dispatchers.IO) {
            val trackMap = tracks.associateBy { it.uri }
            val plTracks = playlist.trackUris.mapNotNull { trackMap[it] }
            val content = if (isRampJson) {
                exportPlaylistRampJson(playlist.name, plTracks)
            } else {
                exportPlaylistM3u8(playlist.name, plTracks)
            }
            try {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                statusBanner = trLang(
                    lang,
                    "Berhasil ekspor '${playlist.name}' (${plTracks.size} lagu)",
                    "Exported '${playlist.name}' (${plTracks.size} tracks)"
                )
            } catch (_: Exception) {
                statusBanner = trLang(lang, "Gagal mengekspor playlist", "Failed to export playlist")
            }
        }
    }

    /**
     * [ID] Menambah atau menghapus URI lagu dari daftar favorit pengguna.
     * [EN] Toggles a track URI in or out of the user's favorites set.
     */
    fun toggleFavorite(uri: String) {
        updateUser { cur ->
            val nextFavs = cur.favoriteUris.toMutableSet()
            if (!nextFavs.add(uri)) nextFavs.remove(uri)
            cur.copy(favoriteUris = nextFavs)
        }
    }

    /**
     * [ID] Menambahkan satu URI lagu ke playlist tujuan jika belum ada di dalamnya.
     * [EN] Appends a single track URI to the target playlist if not already present.
     */
    fun addTrackToPlaylist(playlistId: String, uri: String) {
        updateUser { cur ->
            val updatedList = cur.playlists.map { pl ->
                if (pl.id == playlistId && uri !in pl.trackUris) {
                    pl.copy(trackUris = pl.trackUris + uri)
                } else pl
            }
            cur.copy(playlists = updatedList)
        }
    }

    /**
     * [ID] Menambahkan sekumpulan URI lagu ke playlist tujuan tanpa duplikasi.
     * [EN] Appends a batch of track URIs to the target playlist while preventing duplicates.
     */
    fun addTracksToPlaylist(playlistId: String, uris: List<String>) {
        if (uris.isEmpty()) return
        updateUser { cur ->
            val updatedList = cur.playlists.map { pl ->
                if (pl.id == playlistId) {
                    val existing = pl.trackUris.toSet()
                    pl.copy(trackUris = pl.trackUris + uris.filterNot { it in existing })
                } else pl
            }
            cur.copy(playlists = updatedList)
        }
    }

    /**
     * [ID] Membuat playlist baru dengan nama tertentu dan opsional satu lagu awal.
     * [EN] Creates a new playlist with the given name and an optional initial track URI.
     */
    fun createPlaylist(name: String, initialUri: String? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val newPl = UserPlaylist(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            trackUris = initialUri?.let { listOf(it) } ?: emptyList()
        )
        updateUser { cur -> cur.copy(playlists = cur.playlists + newPl) }
    }

    /**
     * [ID] Membuat playlist baru berisi sekumpulan URI lagu unik.
     * [EN] Creates a new playlist populated with a deduplicated list of track URIs.
     */
    fun createPlaylistWithTracks(name: String, uris: List<String>) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val newPl = UserPlaylist(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            trackUris = uris.distinct()
        )
        updateUser { cur -> cur.copy(playlists = cur.playlists + newPl) }
    }

    /**
     * [ID] Memperbarui urutan lagu di dalam playlist sesuai hasil drag/reorder pengguna.
     * [EN] Replaces a playlist's track order after user drag-and-drop reordering.
     */
    fun reorderPlaylist(playlistId: String, newOrder: List<String>) {
        updateUser { cur ->
            val updatedList = cur.playlists.map { pl ->
                if (pl.id == playlistId) pl.copy(trackUris = newOrder) else pl
            }
            cur.copy(playlists = updatedList)
        }
    }

    /**
     * [ID] Menghapus sekumpulan URI lagu terpilih dari suatu playlist.
     * [EN] Removes a selected set of track URIs from the specified playlist.
     */
    fun removeTracksFromPlaylist(playlistId: String, urisToRemove: Set<String>) {
        if (urisToRemove.isEmpty()) return
        updateUser { cur ->
            val updatedList = cur.playlists.map { pl ->
                if (pl.id == playlistId) {
                    pl.copy(trackUris = pl.trackUris.filterNot { it in urisToRemove })
                } else pl
            }
            cur.copy(playlists = updatedList)
        }
    }

    /**
     * [ID] Mengubah nama playlist yang sudah ada.
     * [EN] Renames an existing playlist.
     */
    fun renamePlaylist(playlistId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        updateUser { cur ->
            val updatedList = cur.playlists.map { pl ->
                if (pl.id == playlistId) pl.copy(name = trimmed) else pl
            }
            cur.copy(playlists = updatedList)
        }
    }

    /**
     * [ID] Menghapus playlist dari data pengguna dan menutup tampilan detailnya bila sedang aktif.
     * [EN] Deletes a playlist from user data and exits its detail view if currently selected.
     */
    fun deletePlaylist(playlistId: String) {
        if (selectedPlaylistId == playlistId) selectedPlaylistId = null
        updateUser { cur -> cur.copy(playlists = cur.playlists.filterNot { it.id == playlistId }) }
    }

    /**
     * [ID] Memulai pemindaian pustaka audio MediaStore secara inkremental dan menyimpan hasilnya ke [LibraryCache].
     * [EN] Triggers an incremental MediaStore audio library scan and persists the result to [LibraryCache].
     */
    fun triggerScan() {
        if (isScanning) return
        scope.launch {
            isScanning = true
            scanProgress = ScanProgress(0, 0)
            val scanned = MediaStoreScanner.scanAudioLibraryIncremental(context, rawTracks) { progress ->
                scanProgress = progress
            }
            rawTracks = scanned
            LibraryCache.save(context, scanned)
            isScanning = false
        }
    }

    // ID: Muat cache pustaka saat izin audio tersedia (atau pindai jika kosong) dan minta izin notifikasi pada Android 13+
    // EN: Load cached library once audio permission is granted (or scan if empty) and request notification permission on Android 13+
    LaunchedEffect(hasPermission) {
        if (hasPermission && rawTracks.isEmpty()) {
            val cached = LibraryCache.load(context)
            if (cached.isNotEmpty()) {
                rawTracks = cached
            } else {
                triggerScan()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // ID: Pulihkan lagu dan posisi putar terakhir satu kali saat daftar lagu dan service sudah siap
    // EN: Restore the last played track and seek position once both the library and service are ready
    LaunchedEffect(tracks, userData.lastPlayedUri, isServiceReady) {
        if (isServiceReady && !restoredOnce && tracks.isNotEmpty() && playbackState.currentTrack == null) {
            restoredOnce = true
            val lastUri = userData.lastPlayedUri ?: return@LaunchedEffect
            val idx = tracks.indexOfFirst { it.uri == lastUri }
            if (idx >= 0) {
                onPrepareRestored(tracks, idx, userData.lastPositionMs)
            }
        }
    }

    val activePlaylist = remember(userData.playlists, selectedPlaylistId) {
        userData.playlists.find { it.id == selectedPlaylistId }
    }

    // ID: Filter & urutkan daftar lagu sesuai tab aktif, tier kualitas, grup terpilih, kata kunci pencarian, dan opsi sorting
    // EN: Filter and sort tracks by active tab, quality tier, selected group, search query, and sort criteria
    val filteredTracks = remember(
        tracks,
        searchQuery,
        selectedFilter,
        sortBy,
        sortAsc,
        historyCustomSort,
        activeLibraryTab,
        selectedGroupFilter,
        activePlaylist,
        userData.favoriteUris,
        userData.recentUris
    ) {
        val q = searchQuery.trim().lowercase()
        val trackMap by lazy { tracks.associateBy { it.uri } }
        val baseList = when {
            activeLibraryTab == LibraryTab.FAVORITES -> tracks.filter { it.uri in userData.favoriteUris }
            activeLibraryTab == LibraryTab.HISTORY -> userData.recentUris.mapNotNull { trackMap[it] }
            activeLibraryTab == LibraryTab.PLAYLISTS && activePlaylist != null -> {
                activePlaylist.trackUris.mapNotNull { trackMap[it] }
            }
            else -> tracks
        }

        val filtered = baseList.filter { track ->
            val matchesTier = selectedFilter.tier == null || track.qualityTier == selectedFilter.tier
            val matchesGroup = when {
                selectedGroupFilter == null -> true
                activeLibraryTab == LibraryTab.ARTISTS -> track.artist == selectedGroupFilter
                activeLibraryTab == LibraryTab.ALBUMS -> track.album == selectedGroupFilter
                activeLibraryTab == LibraryTab.GENRES -> track.genre == selectedGroupFilter
                activeLibraryTab == LibraryTab.FOLDERS -> track.folderName == selectedGroupFilter
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                track.title.lowercase().contains(q) ||
                track.artist.lowercase().contains(q) ||
                track.album.lowercase().contains(q) ||
                track.genre.lowercase().contains(q)
            matchesTier && matchesGroup && matchesQuery
        }

        // ID: Pertahankan urutan asli playlist dan riwayat (kecuali pengguna memilih sort kustom di Riwayat)
        // EN: Preserve natural order for playlists and history (unless custom sorting was explicitly chosen in History)
        if ((activeLibraryTab == LibraryTab.PLAYLISTS && activePlaylist != null) ||
            (activeLibraryTab == LibraryTab.HISTORY && !historyCustomSort)
        ) {
            filtered
        } else {
            val comparator = Comparator<TrackMetadata> { a, b ->
                val primary = when (sortBy) {
                    LibrarySort.TITLE -> a.title.compareTo(b.title, ignoreCase = true)
                    LibrarySort.ARTIST -> a.artist.compareTo(b.artist, ignoreCase = true)
                        .let { if (it != 0) it else a.album.compareTo(b.album, ignoreCase = true) }
                        .let { if (it != 0) it else a.title.compareTo(b.title, ignoreCase = true) }
                    LibrarySort.ALBUM -> a.album.compareTo(b.album, ignoreCase = true)
                        .let { if (it != 0) it else a.title.compareTo(b.title, ignoreCase = true) }
                    LibrarySort.QUALITY -> a.qualityTier.ordinal.compareTo(b.qualityTier.ordinal)
                        .let { if (it != 0) it else a.title.compareTo(b.title, ignoreCase = true) }
                    LibrarySort.DURATION -> a.durationMs.compareTo(b.durationMs)
                        .let { if (it != 0) it else a.title.compareTo(b.title, ignoreCase = true) }
                }
                if (sortAsc) primary else -primary
            }
            filtered.sortedWith(comparator)
        }
    }

    /**
     * [ID] Mengelompokkan lagu berdasarkan selector (Artis/Album/Genre/Folder), memfilter kualitas & pencarian, lalu mengurutkan entri grup.
     * [EN] Groups tracks by the provided selector (Artist/Album/Genre/Folder), applies quality and search filters, and sorts the resulting groups.
     */
    fun buildGroups(selector: (TrackMetadata) -> String): List<GroupEntry> {
        val q = searchQuery.trim().lowercase()
        val scoped = tracks.filter { selectedFilter.tier == null || it.qualityTier == selectedFilter.tier }
        val entries = scoped.groupBy(selector).entries
            .filter { (name, _) -> q.isEmpty() || name.lowercase().contains(q) }
            .map { (name, list) ->
                GroupEntry(
                    name = name,
                    count = list.size,
                    totalDurationMs = list.sumOf { it.durationMs.toLong() },
                    bestTierOrdinal = list.minOfOrNull { it.qualityTier.ordinal } ?: QualityTier.STANDARD.ordinal,
                    coverTrack = list.firstOrNull()
                )
            }
        val comp = Comparator<GroupEntry> { a, b ->
            val cmp = when (sortBy) {
                LibrarySort.DURATION -> a.totalDurationMs.compareTo(b.totalDurationMs)
                    .let { if (it != 0) it else a.count.compareTo(b.count) }
                    .let { if (it != 0) it else a.name.compareTo(b.name, ignoreCase = true) }
                LibrarySort.QUALITY -> a.bestTierOrdinal.compareTo(b.bestTierOrdinal)
                    .let { if (it != 0) it else b.count.compareTo(a.count) }
                    .let { if (it != 0) it else a.name.compareTo(b.name, ignoreCase = true) }
                else -> a.name.compareTo(b.name, ignoreCase = true)
            }
            if (sortAsc) cmp else -cmp
        }
        return entries.sortedWith(comp)
    }

    val artistGroups = remember(tracks, searchQuery, selectedFilter, sortBy, sortAsc) {
        buildGroups { it.artist }
    }
    val albumGroups = remember(tracks, searchQuery, selectedFilter, sortBy, sortAsc) {
        buildGroups { it.album }
    }
    val genreGroups = remember(tracks, searchQuery, selectedFilter, sortBy, sortAsc) {
        buildGroups { it.genre }
    }
    val folderGroups = remember(tracks, searchQuery, selectedFilter, sortBy, sortAsc) {
        buildGroups { it.folderName }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        RampStyleBackdrop()
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
        // ID: Deteksi orientasi layar dan preferensi navigasi 4 arah (Atas, Bawah, Sidebar Kiri, Sidebar Kanan)
        // EN: Detect screen orientation/width and resolve 4-direction navigation mode (Top, Bottom, Left Sidebar, Right Sidebar)
        val isLandscape = maxWidth > maxHeight
        val isWide = maxWidth >= 720.dp
        val isTopNavbar = userData.navigationStyle == NavigationStyle.TOP_NAVBAR
        val isBottomNavbar = userData.navigationStyle == NavigationStyle.BOTTOM_NAVBAR
        val isLeftSidebar = userData.navigationStyle == NavigationStyle.LEFT_SIDEBAR
        val isRightSidebar = userData.navigationStyle == NavigationStyle.RIGHT_SIDEBAR
        val isAnySidebar = isLeftSidebar || isRightSidebar
        val isAnyNavbar = isTopNavbar || isBottomNavbar

        if (!hasPermission) {
            PermissionPrompt(onRequest = { permissionLauncher.launch(audioPermission) })
        } else {
            /**
             * [ID] Kolom konten utama pustaka: header, bar pencarian/filter/sub-kategori, konten tab aktif, mini player, dan navbar bawah.
             * [EN] Main library content column: header, search/filter/sub-category bars, active tab content, mini player, and bottom navbar.
             */
            @Composable
            fun LibraryMainColumn(modifier: Modifier, showTopChrome: Boolean) {
                val inPlaylistDetail = activeLibraryTab == LibraryTab.PLAYLISTS && activePlaylist != null
                Column(modifier = modifier) {
                    if (showTopChrome && !inPlaylistDetail) {
                        HeaderBar(
                            sectionTitle = trLang(lang, activeLibraryTab.labelId, activeLibraryTab.labelEn),
                            totalCount = tracks.size,
                            viewMode = userData.listViewMode,
                            showLeftMenu = isLeftSidebar && !isLandscape,
                            showRightMenu = isRightSidebar && !isLandscape,
                            searchActive = showSearchBox || searchQuery.isNotBlank(),
                            filterActive = showFilterStrip || selectedFilter != QualityFilter.ALL,
                            onOpenLeftMenu = { scope.launch { drawerState.open() } },
                            onOpenRightMenu = { libRightDrawerOpen = true },
                            onToggleSearch = {
                                showSearchBox = !showSearchBox
                                if (!showSearchBox) searchQuery = ""
                            },
                            onToggleFilter = { showFilterStrip = !showFilterStrip },
                            onSelectViewMode = { next ->
                                updateUser { cur -> cur.copy(listViewMode = next) }
                            },
                            onOpenSettings = { showSettingsDialog = true }
                        )
                    }

                    if (isTopNavbar && !inPlaylistDetail) {
                        RampBottomNavBar(
                            activeTab = activeLibraryTab,
                            compact = true,
                            isTopBar = true,
                            onSelectTab = { tab ->
                                activeLibraryTab = tab
                                selectedGroupFilter = null
                                selectedPlaylistId = null
                                if (tab == LibraryTab.HISTORY) historyCustomSort = false
                            }
                        )
                    }

                    if (isScanning) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                            val fraction = if (scanProgress.total > 0) {
                                scanProgress.scanned.toFloat() / scanProgress.total.toFloat()
                            } else 0f
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = colors.accent,
                                trackColor = colors.trackInactive
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${tr("Memindai", "Scanning")} ${scanProgress.scanned} / ${scanProgress.total}...",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    // ID: Bar pencarian inline yang dapat disembunyikan demi tampilan minimalis (otomatis tampil di lanskap sidebar)
                    // EN: Toggleable inline search bar (hidden by default for clean minimal UI; shown in landscape sidebar mode)
                    AnimatedVisibility(visible = !inPlaylistDetail && (showSearchBox || (isLandscape && isAnySidebar))) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (isLandscape) 12.dp else 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search", tint = colors.textMuted, modifier = Modifier.size(18.dp)) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = colors.textMuted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                placeholder = { Text(tr("Cari judul, artis, album, genre...", "Search title, artist, album, genre..."), color = colors.textMuted, fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.accent,
                                    unfocusedBorderColor = colors.border,
                                    focusedContainerColor = colors.panelBg,
                                    unfocusedContainerColor = colors.panelBg,
                                    focusedTextColor = colors.textPrimary,
                                    unfocusedTextColor = colors.textPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // ID: Strip sub-kategori saat berada di grup Koleksi (Artis/Album/Genre/Folder) atau Lainnya (Riwayat/Statistik) pada mode Navbar
                    // EN: Sub-category strip when inside Browse (Artists/Albums/Genres/Folders) or Insights (History/Stats) in Navbar mode
                    val inBrowseGroup = activeLibraryTab in listOf(LibraryTab.ARTISTS, LibraryTab.ALBUMS, LibraryTab.GENRES, LibraryTab.FOLDERS)
                    val inInsightsGroup = activeLibraryTab == LibraryTab.HISTORY || activeLibraryTab == LibraryTab.STATS
                    if (isAnyNavbar && !inPlaylistDetail && (inBrowseGroup || inInsightsGroup)) {
                        val subTabs = if (inBrowseGroup) {
                            listOf(LibraryTab.ARTISTS, LibraryTab.ALBUMS, LibraryTab.GENRES, LibraryTab.FOLDERS)
                        } else {
                            listOf(LibraryTab.HISTORY, LibraryTab.STATS)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = if (isLandscape) 12.dp else 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            subTabs.forEach { tab ->
                                val isSel = tab == activeLibraryTab
                                val lbl = trLang(lang, tab.labelId, tab.labelEn)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isSel) colors.accent else colors.cardBg)
                                        .border(1.dp, if (isSel) Color.Transparent else colors.border, RoundedCornerShape(50))
                                        .clickable {
                                            activeLibraryTab = tab
                                            selectedGroupFilter = null
                                            selectedPlaylistId = null
                                            if (tab == LibraryTab.HISTORY) historyCustomSort = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Icon(tab.icon, contentDescription = lbl, tint = if (isSel) colors.onAccent else colors.textSecondary, modifier = Modifier.size(14.dp))
                                    Text(lbl, color = if (isSel) colors.onAccent else colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    val activeChipLabel = if (inPlaylistDetail) null else selectedGroupFilter
                    if (activeChipLabel != null) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = if (isLandscape) 12.dp else 16.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x33F0C258))
                                .clickable {
                                    selectedGroupFilter = null
                                    selectedPlaylistId = null
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear filter", tint = Color(0xFFF0C258), modifier = Modifier.size(14.dp))
                            Text(activeChipLabel, color = Color(0xFFF0C258), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    AnimatedVisibility(visible = activeLibraryTab != LibraryTab.STATS && !inPlaylistDetail && showFilterStrip) {
                        FilterRow(
                            tracks = tracks,
                            selected = selectedFilter,
                            onSelect = { selectedFilter = it },
                            sortBy = sortBy,
                            sortAsc = sortAsc,
                            showSortChip = true,
                            onSelectSort = { chosen ->
                                sortBy = chosen
                                if (activeLibraryTab == LibraryTab.HISTORY) historyCustomSort = true
                            },
                            onToggleSortDir = {
                                sortAsc = !sortAsc
                                if (activeLibraryTab == LibraryTab.HISTORY) historyCustomSort = true
                            }
                        )
                    }

                    statusBanner?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.accentSoftBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (isLandscape) 12.dp else 16.dp, vertical = 3.dp)
                                .clickable { statusBanner = null }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(msg, color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = colors.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = Triple(activeLibraryTab, selectedGroupFilter, selectedPlaylistId),
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 16 })
                                .togetherWith(fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -it / 16 })
                        },
                        modifier = Modifier.weight(1f),
                        label = "libraryContent"
                    ) { (tabState, groupFilterState, playlistIdState) ->
                        val hPad = if (isLandscape) 12.dp else 16.dp
                        when {
                            tabState == LibraryTab.STATS -> {
                                StatsView(
                                    tracks = tracks,
                                    userData = userData,
                                    coverRefreshKey = coverRefreshKey,
                                    isLandscape = isLandscape,
                                    onPlayTrack = onPlayTrack
                                )
                            }
                            tabState == LibraryTab.PLAYLISTS && playlistIdState == null -> {
                                PlaylistsListView(
                                    playlists = userData.playlists,
                                    tracks = tracks,
                                    viewMode = userData.listViewMode,
                                    isLandscape = isLandscape,
                                    isWide = isWide,
                                    searchQuery = searchQuery,
                                    sortBy = sortBy,
                                    sortAsc = sortAsc,
                                    coverRefreshKey = coverRefreshKey,
                                    onOpenPlaylist = { selectedPlaylistId = it.id },
                                    onCreatePlaylist = { createPlaylist(it) },
                                    onImportPlaylists = { multiImportLauncher.launch(arrayOf("*/*")) },
                                    onExportPlaylist = { exportFormatTarget = it },
                                    onDeletePlaylist = { deletePlaylist(it.id) }
                                )
                            }
                            tabState == LibraryTab.PLAYLISTS && playlistIdState != null -> {
                                val targetPlaylist = userData.playlists.find { it.id == playlistIdState }
                                if (targetPlaylist != null) {
                                    PlaylistDetailView(
                                        playlist = targetPlaylist,
                                        allTracks = tracks,
                                        currentPlayingUri = playbackState.currentTrack?.uri,
                                        isPlayingNow = playbackState.isPlaying,
                                        coverRefreshKey = coverRefreshKey,
                                        allPlaylists = userData.playlists,
                                        onBack = { selectedPlaylistId = null },
                                        onPlayTracks = onPlayTrack,
                                        onShufflePlay = onShufflePlay,
                                        onEnqueueTracks = onEnqueueTracks,
                                        onPlayNextTracks = onPlayNextBatch,
                                        onReorderPlaylist = { newOrder -> reorderPlaylist(targetPlaylist.id, newOrder) },
                                        onRemoveFromPlaylist = { uris -> removeTracksFromPlaylist(targetPlaylist.id, uris) },
                                        onAddSelectedToPlaylist = { targetId, uris -> addTracksToPlaylist(targetId, uris) },
                                        onCreatePlaylistWithTracks = { name, uris -> createPlaylistWithTracks(name, uris) },
                                        onRenamePlaylist = { newName -> renamePlaylist(targetPlaylist.id, newName) },
                                        onExportPlaylist = { exportFormatTarget = targetPlaylist },
                                        onApplyCustomCover = { targets, bytes ->
                                            scope.launch {
                                                withContext(Dispatchers.IO) {
                                                    for (t in targets) {
                                                        OnlineServices.saveCustomCover(context, t.uri, bytes)
                                                        CoverArtCache.invalidate(t.uri)
                                                    }
                                                }
                                                coverRefreshKey++
                                                onCoverUpdated()
                                                statusBanner = "${trLang(lang, "Sampul diperbarui untuk", "Cover art updated for")} ${targets.size} ${trLang(lang, "lagu", "track(s)")}"
                                            }
                                        },
                                        onApplyMetadataOverride = { uri, ov ->
                                            updateUser { cur ->
                                                val nextMap = cur.metadataOverrides.toMutableMap()
                                                nextMap[uri] = ov
                                                cur.copy(metadataOverrides = nextMap)
                                            }
                                            statusBanner = trLang(lang, "Tag lagu disimpan", "Track tags saved")
                                        },
                                        onStatusBanner = { msg -> statusBanner = msg }
                                    )
                                }
                            }
                            (tabState == LibraryTab.ARTISTS ||
                                tabState == LibraryTab.ALBUMS ||
                                tabState == LibraryTab.GENRES ||
                                tabState == LibraryTab.FOLDERS) && groupFilterState == null -> {
                                val groups = when (tabState) {
                                    LibraryTab.ARTISTS -> artistGroups
                                    LibraryTab.ALBUMS -> albumGroups
                                    LibraryTab.GENRES -> genreGroups
                                    else -> folderGroups
                                }
                                val fallbackIcon = tabState.icon
                                val isGridMode = userData.listViewMode == LibraryViewMode.SMALL_GRID ||
                                    userData.listViewMode == LibraryViewMode.LARGE_GRID
                                if (groups.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(tr("Tidak ada item di kategori ini.", "No items in this category."), color = colors.textSecondary)
                                    }
                                } else if (isGridMode) {
                                    val cols = when {
                                        isLandscape && userData.listViewMode == LibraryViewMode.SMALL_GRID -> if (isWide) 5 else 4
                                        isLandscape -> if (isWide) 4 else 3
                                        userData.listViewMode == LibraryViewMode.SMALL_GRID -> 3
                                        else -> 2
                                    }
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(cols),
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        gridItemsIndexed(groups, key = { _, g -> g.name }) { _, group ->
                                            GroupGridCard(
                                                group = group,
                                                fallbackIcon = fallbackIcon,
                                                coverRefreshKey = coverRefreshKey,
                                                onClick = { selectedGroupFilter = group.name }
                                            )
                                        }
                                    }
                                } else {
                                    val compactRow = userData.listViewMode == LibraryViewMode.COMPACT_LIST
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(if (compactRow) 5.dp else 8.dp)
                                    ) {
                                        itemsIndexed(groups, key = { _, g -> g.name }) { _, group ->
                                            GroupListRow(
                                                group = group,
                                                compact = compactRow,
                                                fallbackIcon = fallbackIcon,
                                                coverRefreshKey = coverRefreshKey,
                                                onClick = { selectedGroupFilter = group.name },
                                                modifier = Modifier.animateItem()
                                            )
                                        }
                                    }
                                }
                            }
                            !isScanning && filteredTracks.isEmpty() -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (tracks.isEmpty()) tr("Tidak ada lagu di perangkat.", "No audio files found on device.") else tr("Tidak ada lagu di tampilan ini.", "No tracks in this view."),
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            userData.listViewMode == LibraryViewMode.SMALL_GRID ||
                                userData.listViewMode == LibraryViewMode.LARGE_GRID -> {
                                val cols = when {
                                    isLandscape && userData.listViewMode == LibraryViewMode.SMALL_GRID -> if (isWide) 5 else 4
                                    isLandscape -> if (isWide) 4 else 3
                                    userData.listViewMode == LibraryViewMode.SMALL_GRID -> 3
                                    else -> 2
                                }
                                Column(modifier = Modifier.fillMaxSize()) {
                                    QuickPlayShuffleBar(
                                        tracks = filteredTracks,
                                        compact = isLandscape,
                                        sortBy = sortBy,
                                        sortAsc = sortAsc,
                                        onSelectSort = { chosen ->
                                            sortBy = chosen
                                            if (activeLibraryTab == LibraryTab.HISTORY) historyCustomSort = true
                                        },
                                        onToggleSortDir = {
                                            sortAsc = !sortAsc
                                            if (activeLibraryTab == LibraryTab.HISTORY) historyCustomSort = true
                                        },
                                        onPlayAll = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onPlayTrack(filteredTracks, 0)
                                        },
                                        onShuffleAll = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onShufflePlay(filteredTracks)
                                        }
                                    )
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(cols),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = hPad, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        gridItemsIndexed(filteredTracks, key = { _, t -> t.uri }) { index, track ->
                                            val isCurrent = playbackState.currentTrack?.uri == track.uri
                                            TrackGridCard(
                                                track = track,
                                                isCurrent = isCurrent,
                                                isPlayingNow = isCurrent && playbackState.isPlaying,
                                                coverRefreshKey = coverRefreshKey,
                                                onPlayNext = {
                                                    onPlayNext(track)
                                                    statusBanner = "${trLang(lang, "Antrean berikutnya", "Queued next")}: ${track.title}"
                                                },
                                                onClick = { onPlayTrack(filteredTracks, index) }
                                            )
                                        }
                                    }
                                }
                            }
                            else -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    QuickPlayShuffleBar(
                                        tracks = filteredTracks,
                                        compact = isLandscape,
                                        sortBy = sortBy,
                                        sortAsc = sortAsc,
                                        onSelectSort = { chosen ->
                                            sortBy = chosen
                                            if (activeLibraryTab == LibraryTab.HISTORY) historyCustomSort = true
                                        },
                                        onToggleSortDir = {
                                            sortAsc = !sortAsc
                                            if (activeLibraryTab == LibraryTab.HISTORY) historyCustomSort = true
                                        },
                                        onPlayAll = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onPlayTrack(filteredTracks, 0)
                                        },
                                        onShuffleAll = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onShufflePlay(filteredTracks)
                                        }
                                    )
                                    LazyColumn(
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = hPad, vertical = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(if (userData.listViewMode == LibraryViewMode.COMPACT_LIST) 5.dp else 7.dp)
                                    ) {
                                        itemsIndexed(filteredTracks, key = { _, t -> t.uri }) { index, track ->
                                            val isCurrent = playbackState.currentTrack?.uri == track.uri
                                            val isFav = track.uri in userData.favoriteUris
                                            TrackRow(
                                                track = track,
                                                compact = userData.listViewMode == LibraryViewMode.COMPACT_LIST,
                                                isCurrent = isCurrent,
                                                isPlayingNow = isCurrent && playbackState.isPlaying,
                                                isFavorite = isFav,
                                                coverRefreshKey = coverRefreshKey,
                                                onToggleFavorite = { toggleFavorite(track.uri) },
                                                onAddToPlaylist = { playlistTargetTrack = track },
                                                onPlayNext = {
                                                    onPlayNext(track)
                                                    statusBanner = "${trLang(lang, "Antrean berikutnya", "Queued next")}: ${track.title}"
                                                },
                                                onClick = { onPlayTrack(filteredTracks, index) },
                                                modifier = Modifier.animateItem()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = playbackState.currentTrack != null,
                        enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(220)),
                        exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(180))
                    ) {
                        playbackState.currentTrack?.let { current ->
                            val displayTrack = remember(current.uri, tracks) {
                                tracks.find { it.uri == current.uri } ?: current
                            }
                            MiniNowPlayingBar(
                                track = displayTrack,
                                isPlaying = playbackState.isPlaying,
                                durationMs = playbackState.durationMs,
                                coverRefreshKey = coverRefreshKey,
                                compact = isLandscape,
                                onOpenFullPlayer = {
                                    requestedPlayerPage = 0
                                    showFullPlayer = true
                                },
                                onOpenEq = { openEqShortcut() },
                                onTogglePlayPause = onTogglePlayPause,
                                onNext = onNext,
                                onPrevious = onPrevious
                            )
                        }
                    }

                    if (isBottomNavbar && !inPlaylistDetail) {
                        RampBottomNavBar(
                            activeTab = activeLibraryTab,
                            compact = isLandscape,
                            isTopBar = false,
                            onSelectTab = { tab ->
                                activeLibraryTab = tab
                                selectedGroupFilter = null
                                selectedPlaylistId = null
                                if (tab == LibraryTab.HISTORY) historyCustomSort = false
                            }
                        )
                    }
                }
            }

            // ID: Rakit tata letak navigasi 4 arah: rail permanen saat lanskap atau drawer geser kiri/kanan saat potret
            // EN: Assemble 4-direction navigation shell: persistent rail in landscape or left/right slide drawers in portrait
            when {
                isLeftSidebar && isLandscape -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        LandscapeNavRail(
                            railWidth = if (isWide) 192.dp else 160.dp,
                            totalCount = tracks.size,
                            isScanning = isScanning,
                            activeTab = activeLibraryTab,
                            viewMode = userData.listViewMode,
                            onSelectTab = { tab ->
                                activeLibraryTab = tab
                                selectedGroupFilter = null
                                selectedPlaylistId = null
                                if (tab == LibraryTab.HISTORY) historyCustomSort = false
                            },
                            onSelectViewMode = { next ->
                                updateUser { cur -> cur.copy(listViewMode = next) }
                            },
                            onOpenEq = { openEqShortcut() },
                            onOpenOutput = { showOutputDialog = true },
                            onRescan = { triggerScan() },
                            onOpenSettings = { showSettingsDialog = true }
                        )
                        LibraryMainColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            showTopChrome = false
                        )
                    }
                }
                isRightSidebar && isLandscape -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        LibraryMainColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            showTopChrome = false
                        )
                        LandscapeNavRail(
                            railWidth = if (isWide) 192.dp else 160.dp,
                            totalCount = tracks.size,
                            isScanning = isScanning,
                            activeTab = activeLibraryTab,
                            viewMode = userData.listViewMode,
                            onSelectTab = { tab ->
                                activeLibraryTab = tab
                                selectedGroupFilter = null
                                selectedPlaylistId = null
                                if (tab == LibraryTab.HISTORY) historyCustomSort = false
                            },
                            onSelectViewMode = { next ->
                                updateUser { cur -> cur.copy(listViewMode = next) }
                            },
                            onOpenEq = { openEqShortcut() },
                            onOpenOutput = { showOutputDialog = true },
                            onRescan = { triggerScan() },
                            onOpenSettings = { showSettingsDialog = true }
                        )
                    }
                }
                isLeftSidebar -> {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            ModalDrawerSheet(
                                drawerContainerColor = colors.panelBg,
                                modifier = Modifier.width(260.dp)
                            ) {
                                LandscapeNavRail(
                                    railWidth = 260.dp,
                                    totalCount = tracks.size,
                                    isScanning = isScanning,
                                    activeTab = activeLibraryTab,
                                    viewMode = userData.listViewMode,
                                    onSelectTab = { tab ->
                                        activeLibraryTab = tab
                                        selectedGroupFilter = null
                                        selectedPlaylistId = null
                                        if (tab == LibraryTab.HISTORY) historyCustomSort = false
                                        scope.launch { drawerState.close() }
                                    },
                                    onSelectViewMode = { next ->
                                        updateUser { cur -> cur.copy(listViewMode = next) }
                                    },
                                    onOpenEq = {
                                        scope.launch { drawerState.close() }
                                        openEqShortcut()
                                    },
                                    onOpenOutput = {
                                        scope.launch { drawerState.close() }
                                        showOutputDialog = true
                                    },
                                    onRescan = {
                                        scope.launch { drawerState.close() }
                                        triggerScan()
                                    },
                                    onOpenSettings = {
                                        scope.launch { drawerState.close() }
                                        showSettingsDialog = true
                                    }
                                )
                            }
                        }
                    ) {
                        LibraryMainColumn(
                            modifier = Modifier.fillMaxSize(),
                            showTopChrome = true
                        )
                    }
                }
                isRightSidebar -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LibraryMainColumn(
                            modifier = Modifier.fillMaxSize(),
                            showTopChrome = true
                        )
                        AnimatedVisibility(
                            visible = libRightDrawerOpen,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(160))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.52f))
                                    .clickable { libRightDrawerOpen = false }
                            )
                        }
                        AnimatedVisibility(
                            visible = libRightDrawerOpen,
                            enter = slideInHorizontally(tween(240)) { it },
                            exit = slideOutHorizontally(tween(200)) { it },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            Surface(
                                color = colors.panelBg,
                                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                                modifier = Modifier
                                    .width(260.dp)
                                    .fillMaxHeight()
                            ) {
                                LandscapeNavRail(
                                    railWidth = 260.dp,
                                    totalCount = tracks.size,
                                    isScanning = isScanning,
                                    activeTab = activeLibraryTab,
                                    viewMode = userData.listViewMode,
                                    onSelectTab = { tab ->
                                        activeLibraryTab = tab
                                        selectedGroupFilter = null
                                        selectedPlaylistId = null
                                        if (tab == LibraryTab.HISTORY) historyCustomSort = false
                                        libRightDrawerOpen = false
                                    },
                                    onSelectViewMode = { next ->
                                        updateUser { cur -> cur.copy(listViewMode = next) }
                                    },
                                    onOpenEq = {
                                        libRightDrawerOpen = false
                                        openEqShortcut()
                                    },
                                    onOpenOutput = {
                                        libRightDrawerOpen = false
                                        showOutputDialog = true
                                    },
                                    onRescan = {
                                        libRightDrawerOpen = false
                                        triggerScan()
                                    },
                                    onOpenSettings = {
                                        libRightDrawerOpen = false
                                        showSettingsDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
                else -> {
                    LibraryMainColumn(
                        modifier = Modifier.fillMaxSize(),
                        showTopChrome = true
                    )
                }
            }
        }

        // ID: Overlay layar penuh NowPlayingScreen dengan transisi slide-vertikal + skala
        // EN: Full-screen NowPlayingScreen overlay with vertical slide and scale transition
        AnimatedVisibility(
            visible = showFullPlayer && playbackState.currentTrack != null,
            enter = slideInVertically(spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)) { it } +
                scaleIn(tween(240), initialScale = 0.94f) +
                fadeIn(tween(220)),
            exit = slideOutVertically(tween(260)) { it } +
                scaleOut(tween(220), targetScale = 0.95f) +
                fadeOut(tween(180))
        ) {
            playbackState.currentTrack?.let { current ->
                val displayTrack = remember(current.uri, tracks) {
                    tracks.find { it.uri == current.uri } ?: current
                }
                NowPlayingScreen(
                    track = displayTrack,
                    isPlaying = playbackState.isPlaying,
                    durationMs = playbackState.durationMs,
                    queue = playbackState.queue,
                    currentIndex = playbackState.currentIndex,
                    shuffleEnabled = playbackState.shuffleEnabled,
                    repeatMode = playbackState.repeatMode,
                    sleepRemainingMs = playbackState.sleepRemainingMs,
                    outputTelemetry = playbackState.outputTelemetry,
                    playbackSpeed = playbackState.playbackSpeed,
                    crossfadeSecs = playbackState.crossfadeSecs,
                    microFadeIn = userData.microFadeIn,
                    abLoopStartMs = playbackState.abLoopStartMs,
                    abLoopEndMs = playbackState.abLoopEndMs,
                    activeAutoEqLabel = playbackState.activeAutoEqLabel,
                    autoSwitchEqEnabled = userData.autoSwitchEqByDevice,
                    romajiEnabled = userData.romajiLyricsEnabled,
                    lyricsDisplayMode = userData.lyricsDisplayMode,
                    lyricsTranslateLang = userData.lyricsTranslateLang,
                    lyricsFontScale = userData.lyricsFontScale,
                    lyricsOffsetSecs = userData.lyricsOffsets[displayTrack.uri] ?: 0f,
                    customProfiles = userData.customEqProfiles,
                    isFavorite = displayTrack.uri in userData.favoriteUris,
                    nowPlayingNavStyle = userData.nowPlayingNavStyle,
                    requestedPage = requestedPlayerPage,
                    pageRequestToken = playerPageToken,
                    onClose = { showFullPlayer = false },
                    onToggleFavorite = { toggleFavorite(displayTrack.uri) },
                    onAddToPlaylist = { playlistTargetTrack = displayTrack },
                    onTogglePlayPause = onTogglePlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onCycleAbLoop = onCycleAbLoop,
                    onOpenAutoEqSettings = { showAutoEqDialog = true },
                    onSeek = onSeek,
                    onJumpToQueueIndex = onJumpToQueueIndex,
                    onMoveQueueItem = onMoveQueueItem,
                    onRemoveQueueItem = onRemoveQueueItem,
                    onSaveQueueAsPlaylist = { plName, uris ->
                        createPlaylistWithTracks(plName, uris)
                        statusBanner = "${trLang(lang, "Antrean disimpan ke playlist", "Queue saved as playlist")}: $plName"
                    },
                    onSetSleepTimer = onSetSleepTimer,
                    onSetPlaybackSpeed = { spd ->
                        onSetPlaybackSpeed(spd)
                        updateUser { it.copy(playbackSpeed = spd) }
                    },
                    onSetCrossfadeSecs = { secs ->
                        onSetCrossfadeSecs(secs)
                        updateUser { it.copy(crossfadeSecs = secs) }
                    },
                    onToggleMicroFade = { enabled ->
                        onSetMicroFadeIn(enabled)
                        updateUser { it.copy(microFadeIn = enabled) }
                    },
                    onToggleRomaji = {
                        updateUser { it.copy(romajiLyricsEnabled = !it.romajiLyricsEnabled) }
                    },
                    onCycleLyricsDisplayMode = {
                        updateUser { cur ->
                            val nextMode = if (cur.lyricsDisplayMode == LyricsDisplayMode.DUAL_LINE) {
                                LyricsDisplayMode.REPLACE
                            } else {
                                LyricsDisplayMode.DUAL_LINE
                            }
                            cur.copy(lyricsDisplayMode = nextMode)
                        }
                    },
                    onAdjustLyricsOffset = { newOff ->
                        updateUser { cur ->
                            val nextOffsets = cur.lyricsOffsets.toMutableMap()
                            if (kotlin.math.abs(newOff) < 0.05f) nextOffsets.remove(displayTrack.uri)
                            else nextOffsets[displayTrack.uri] = newOff.coerceIn(-15f, 15f)
                            cur.copy(lyricsOffsets = nextOffsets)
                        }
                    },
                    onChangeLyricsFontScale = { scale ->
                        val clamped = scale.coerceIn(0.7f, 2.0f)
                        updateUser { it.copy(lyricsFontScale = clamped) }
                    },
                    onSaveCustomProfile = { prof ->
                        val nextProfs = userData.customEqProfiles + prof
                        updateUser { it.copy(customEqProfiles = nextProfs) }
                        onUpdateAutoEq(userData.autoSwitchEqByDevice, userData.deviceEqAssignments, nextProfs)
                    },
                    onDeleteCustomProfile = { profId ->
                        val nextProfs = userData.customEqProfiles.filterNot { it.id == profId }
                        updateUser { it.copy(customEqProfiles = nextProfs) }
                        onUpdateAutoEq(userData.autoSwitchEqByDevice, userData.deviceEqAssignments, nextProfs)
                    },
                    onCoverUpdated = {
                        coverRefreshKey++
                        onCoverUpdated()
                    },
                    onOpenAudioInfo = { showAudioInfoDialog = true },
                    onOpenOutputSettings = { showOutputDialog = true },
                    onApplyMetadataOverride = { ov ->
                        updateUser { cur ->
                            val nextMap = cur.metadataOverrides.toMutableMap()
                            nextMap[displayTrack.uri] = ov
                            cur.copy(metadataOverrides = nextMap)
                        }
                    },
                    onDspChanged = { dsp -> UserDataStore.saveAsync(context, latestUserData, dsp) }
                )
            }
        }

        // ID: Dialog Pengaturan RAMP utama | EN: Main RAMP Settings dialog
        if (showSettingsDialog) {
            SettingsDialog(
                userData = userData,
                sleepRemainingMs = playbackState.sleepRemainingMs,
                outputTelemetry = playbackState.outputTelemetry,
                onDismiss = { showSettingsDialog = false },
                onToggleTheme = {
                    updateUser { cur ->
                        val nextMode = if (cur.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                        cur.copy(themeMode = nextMode)
                    }
                },
                onSelectAccent = { acc -> updateUser { it.copy(accentTheme = acc) } },
                onSelectDesignStyle = { style -> updateUser { it.copy(uiDesignStyle = style) } },
                onToggleLanguage = {
                    updateUser { cur ->
                        val nextLang = if (cur.language == AppLanguage.EN) AppLanguage.ID else AppLanguage.EN
                        cur.copy(language = nextLang)
                    }
                },
                onSelectNavStyle = { style ->
                    updateUser { it.copy(navigationStyle = style) }
                },
                onSelectNowPlayingNavStyle = { style ->
                    updateUser { it.copy(nowPlayingNavStyle = style) }
                },
                onOpenSoundHub = {
                    showSettingsDialog = false
                    showSoundHubDialog = true
                },
                onOpenAudioInfo = {
                    showSettingsDialog = false
                    showAudioInfoDialog = true
                },
                onToggleMicroFade = { enabled ->
                    onSetMicroFadeIn(enabled)
                    updateUser { it.copy(microFadeIn = enabled) }
                },
                onSelectLyricsLang = { code -> updateUser { it.copy(lyricsTranslateLang = code) } },
                onToggleLyricsDisplay = {
                    updateUser { cur ->
                        val next = if (cur.lyricsDisplayMode == LyricsDisplayMode.DUAL_LINE) {
                            LyricsDisplayMode.REPLACE
                        } else {
                            LyricsDisplayMode.DUAL_LINE
                        }
                        cur.copy(lyricsDisplayMode = next)
                    }
                },
                onUpdateListenBrainz = { enabled, token ->
                    updateUser { it.copy(listenbrainzEnabled = enabled, listenbrainzToken = token) }
                },
                onSetSleepTimer = onSetSleepTimer,
                onOpenAudioOutput = {
                    showSettingsDialog = false
                    showOutputDialog = true
                },
                onOpenLibraryFilter = {
                    showSettingsDialog = false
                    showLibraryFilterDialog = true
                },
                onExportBackup = {
                    showSettingsDialog = false
                    exportBackupLauncher.launch("ramp-backup-${formatDateKey()}.ramp-backup.json")
                },
                onImportBackup = {
                    showSettingsDialog = false
                    importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                },
                onRescan = {
                    showSettingsDialog = false
                    triggerScan()
                }
            )
        }

        // ID: Hub Pengaturan Suara & Mesin Audio (Poweramp-style) | EN: Poweramp-style Audio Engine & Sound Hub dialog
        if (showSoundHubDialog) {
            SoundSettingsHubDialog(
                userData = userData,
                telemetry = playbackState.outputTelemetry,
                onDismiss = { showSoundHubDialog = false },
                onOpenAudioInfo = { showAudioInfoDialog = true },
                onOpenOutputEngine = { showOutputDialog = true },
                onOpenEqualizer = { openEqShortcut() },
                onOpenAutoEq = { showAutoEqDialog = true },
                onUpdateCrossfade = { secs ->
                    onSetCrossfadeSecs(secs)
                    updateUser { it.copy(crossfadeSecs = secs) }
                },
                onToggleMicroFade = { enabled ->
                    onSetMicroFadeIn(enabled)
                    updateUser { it.copy(microFadeIn = enabled) }
                },
                onToggleGapless = { enabled ->
                    onSetGaplessPlayback(enabled)
                    updateUser { it.copy(gaplessPlayback = enabled) }
                },
                onSelectAudioFocus = { mode ->
                    onSetAudioFocusMode(mode)
                    updateUser { it.copy(audioFocusMode = mode) }
                },
                onSelectSampleRate = { sr ->
                    val nextCfg = userData.outputConfig.copy(sampleRate = sr)
                    updateUser { it.copy(outputConfig = nextCfg) }
                    onSetOutputConfig(nextCfg)
                },
                onToggleBitPerfect = { enabled ->
                    onSetBitPerfect(enabled)
                    updateUser { it.copy(bitPerfectMode = enabled) }
                },
                onDspChanged = { dsp -> UserDataStore.saveAsync(context, latestUserData, dsp) }
            )
        }

        // ID: Dialog Auto-Switch EQ per Perangkat Output (USB DAC / Bluetooth / Wired / Speaker) | EN: Per-Device Auto-Switch EQ configuration dialog
        if (showAutoEqDialog) {
            DeviceAutoEqDialog(
                enabled = userData.autoSwitchEqByDevice,
                assignments = userData.deviceEqAssignments,
                customProfiles = userData.customEqProfiles,
                telemetry = playbackState.outputTelemetry,
                onDismiss = { showAutoEqDialog = false },
                onToggleEnabled = { enabled ->
                    updateUser { it.copy(autoSwitchEqByDevice = enabled) }
                    onUpdateAutoEq(enabled, userData.deviceEqAssignments, userData.customEqProfiles)
                },
                onAssignDevice = { category, key ->
                    val nextMap = userData.deviceEqAssignments.toMutableMap()
                    if (key.isNullOrBlank()) nextMap.remove(category.name) else nextMap[category.name] = key
                    updateUser { it.copy(deviceEqAssignments = nextMap) }
                    onUpdateAutoEq(userData.autoSwitchEqByDevice, nextMap, userData.customEqProfiles)
                }
            )
        }

        // ID: Dialog Alur Sinyal Audio (Decoder -> DSP -> Output) | EN: Audio Signal Chain info dialog (Decoder -> DSP -> Output)
        if (showAudioInfoDialog) {
            val activeTrack = playbackState.currentTrack?.let { cur ->
                tracks.find { it.uri == cur.uri } ?: cur
            }
            AudioInfoFlowDialog(
                track = activeTrack,
                telemetry = playbackState.outputTelemetry,
                userData = userData,
                onDismiss = { showAudioInfoDialog = false },
                onOpenOutputEngine = { showOutputDialog = true }
            )
        }

        // ID: Dialog konfigurasi mesin output audio (Encoding, Sample Rate, Buffer) | EN: Audio Output Engine configuration dialog (Encoding, Sample Rate, Buffer)
        if (showOutputDialog) {
            AudioOutputDialog(
                config = userData.outputConfig,
                telemetry = playbackState.outputTelemetry,
                onDismiss = { showOutputDialog = false },
                onUpdateConfig = { nextCfg ->
                    updateUser { it.copy(outputConfig = nextCfg) }
                    onSetOutputConfig(nextCfg)
                }
            )
        }

        // ID: Dialog Filter Folder Pustaka & Durasi Klip Pendek | EN: Library Folder Blacklist & Short-Clip Filter dialog
        if (showLibraryFilterDialog) {
            LibraryFilterDialog(
                rawTracks = rawTracks,
                excludedFolders = userData.excludedFolders,
                minDurationSecs = userData.minTrackDurationSecs,
                onDismiss = { showLibraryFilterDialog = false },
                onToggleFolder = { folder ->
                    updateUser { cur ->
                        val next = cur.excludedFolders.toMutableSet()
                        if (!next.add(folder)) next.remove(folder)
                        cur.copy(excludedFolders = next)
                    }
                },
                onSelectMinDuration = { secs ->
                    updateUser { it.copy(minTrackDurationSecs = secs) }
                },
                onResetFilters = {
                    updateUser { it.copy(excludedFolders = emptySet(), minTrackDurationSecs = 0) }
                }
            )
        }

        // ID: Dialog pemilihan format ekspor playlist (.ramp.json vs .m3u8) | EN: Export format picker dialog (.ramp.json vs .m3u8)
        exportFormatTarget?.let { pl ->
            AlertDialog(
                onDismissRequest = { exportFormatTarget = null },
                containerColor = colors.panelBg,
                title = { Text("${tr("Ekspor", "Export")} '${pl.name}'", color = colors.textPrimary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Pilih format ekspor:", "Choose export format:"), color = colors.textSecondary, fontSize = 13.sp)
                        Button(
                            onClick = {
                                exportFormatTarget = null
                                exportPending = pl to true
                                exportLauncher.launch("${pl.name}.ramp.json")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("RAMP Portable (.ramp.json)", color = colors.onAccent, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                exportFormatTarget = null
                                exportPending = pl to false
                                exportLauncher.launch("${pl.name}.m3u8")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.cardSelectedBg),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Standard M3U8 (.m3u8)", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { exportFormatTarget = null }) { Text(tr("Batal", "Cancel"), color = colors.textSecondary) }
                }
            )
        }

        // ID: Dialog tambah lagu ke playlist yang ada atau buat playlist baru | EN: Add-to-playlist picker/creator dialog
        playlistTargetTrack?.let { target ->
            AddToPlaylistDialog(
                track = target,
                playlists = userData.playlists,
                onDismiss = { playlistTargetTrack = null },
                onSelectPlaylist = { pl ->
                    addTrackToPlaylist(pl.id, target.uri)
                    playlistTargetTrack = null
                },
                onCreateAndAdd = { name ->
                    createPlaylist(name, target.uri)
                    playlistTargetTrack = null
                }
            )
        }
        }
    }
}

/**
 * [ID] Dialog pengaturan utama RAMP: pintasan Sound Hub & Info Audio, bahasa aplikasi,
 * gaya navigasi 4 arah terpisah untuk Pustaka & Now Playing, mode gelap/terang, 7 gaya UI,
 * 10 tema aksen, timer tidur, Micro Fade-In, pengaturan terjemahan lirik, ListenBrainz scrobble, dan pindai ulang pustaka.
 * [EN] Main RAMP settings dialog: Sound Hub & Audio Info shortcuts, app language,
 * independent 4-direction navigation styles for Library & Now Playing, dark/light mode, 7 UI design styles,
 * 10 accent color themes, sleep timer, Micro Fade-In, lyrics translation settings, ListenBrainz scrobbling, and library rescan.
 */
@Composable
private fun SettingsDialog(
    userData: UserAppData,
    sleepRemainingMs: Long?,
    outputTelemetry: ActiveOutputTelemetry,
    onDismiss: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectAccent: (AccentTheme) -> Unit,
    onSelectDesignStyle: (UiDesignStyle) -> Unit,
    onToggleLanguage: () -> Unit,
    onSelectNavStyle: (NavigationStyle) -> Unit,
    onSelectNowPlayingNavStyle: (NavigationStyle) -> Unit,
    onOpenSoundHub: () -> Unit,
    onOpenAudioInfo: () -> Unit,
    onToggleMicroFade: (Boolean) -> Unit,
    onSelectLyricsLang: (String) -> Unit,
    onToggleLyricsDisplay: () -> Unit,
    onUpdateListenBrainz: (Boolean, String) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onOpenAudioOutput: () -> Unit,
    onOpenLibraryFilter: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRescan: () -> Unit
) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    val coreInfo = remember { getCoreInfo() }
    var lbToken by remember(userData.listenbrainzToken) { mutableStateOf(userData.listenbrainzToken) }

    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val dialogMaxH = (screenHeightDp * 0.58f).dp.coerceIn(160.dp, 460.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = { Text(tr("Pengaturan RAMP", "RAMP Settings"), color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogMaxH)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardSelectedBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable { onOpenSoundHub() }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(tr("Suara & Mesin Audio (Poweramp Hub)", "Audio Engine & Sound Hub"), color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(tr("Info Audio, Resampler, ReplayGain, Fokus Suara, Bit-Perfect, Output", "Audio Info, Resampler, ReplayGain, Focus, Bit-Perfect, Output"), color = colors.textSecondary, fontSize = 11.sp)
                        if (outputTelemetry.sampleRateHz > 0) {
                            Text("Active: ${outputTelemetry.deviceName} • ${outputTelemetry.encodingLabel} @ ${outputTelemetry.sampleRateHz} Hz", color = colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.cardBg,
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .clickable { onOpenAudioInfo() }
                    ) {
                        Text(
                            text = tr("Info Audio", "Audio Info"),
                            color = colors.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.cardBg,
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .clickable { onOpenAudioOutput() }
                    ) {
                        Text(
                            text = tr("Output Audio", "Audio Output"),
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                // ID: Pilihan bahasa antarmuka (Indonesia / Inggris) | EN: Application UI language toggle (Indonesian / English)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr("Bahasa", "Language"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    Button(onClick = onToggleLanguage, colors = ButtonDefaults.buttonColors(containerColor = colors.cardSelectedBg)) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(userData.language.label, color = colors.textPrimary, fontSize = 12.sp)
                    }
                }

                // ID: Gaya navigasi 4 arah terpisah untuk Pustaka & Now Playing (grid 2x2) | EN: Independent 4-direction navigation styles for Library & Now Playing (2x2 grid)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Navigasi Pustaka", "Library Navigation"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    NavigationStyle.entries.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { style ->
                                val sel = userData.navigationStyle == style
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) colors.accent else colors.cardBg)
                                        .border(1.dp, if (sel) Color.Transparent else colors.border, RoundedCornerShape(10.dp))
                                        .clickable { onSelectNavStyle(style) }
                                        .padding(vertical = 8.dp, horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = trLang(lang, style.labelId, style.labelEn),
                                        color = if (sel) colors.onAccent else colors.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Navigasi Now Playing", "Now Playing Navigation"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    NavigationStyle.entries.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { style ->
                                val sel = userData.nowPlayingNavStyle == style
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) colors.accent else colors.cardBg)
                                        .border(1.dp, if (sel) Color.Transparent else colors.border, RoundedCornerShape(10.dp))
                                        .clickable { onSelectNowPlayingNavStyle(style) }
                                        .padding(vertical = 8.dp, horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = trLang(lang, style.labelId, style.labelEn),
                                        color = if (sel) colors.onAccent else colors.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // ID: Pengalih mode tema Gelap / Terang | EN: Dark / Light color mode toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr("Mode Warna", "Color Mode"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    Button(onClick = onToggleTheme, colors = ButtonDefaults.buttonColors(containerColor = colors.cardSelectedBg)) {
                        Icon(
                            imageVector = if (userData.themeMode == ThemeMode.DARK) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (userData.themeMode == ThemeMode.DARK) tr("Gelap", "Dark") else tr("Terang", "Light"), color = colors.textPrimary, fontSize = 12.sp)
                    }
                }

                // ID: Pilihan 7 gaya desain UI (Minimalist, Glassmorphism, Neo-Brutalism, Neumorphism, Claymorphism, Editorial, Retro-Futuristic)
                // EN: 7 UI design style presets (Minimalist default, Glassmorphism, Neo-Brutalism, Neumorphism, Claymorphism, Editorial, Retro-Futuristic)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Tema Gaya UI", "UI Design Theme"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        UiDesignStyle.entries.forEach { st ->
                            val sel = userData.uiDesignStyle == st
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) colors.accentSoftBg else colors.cardBg)
                                    .border(1.dp, if (sel) colors.accent else colors.border, RoundedCornerShape(10.dp))
                                    .clickable { onSelectDesignStyle(st) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = trLang(lang, st.labelId, st.labelEn),
                                        color = if (sel) colors.accent else colors.textPrimary,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = trLang(lang, st.descId, st.descEn),
                                        color = colors.textMuted,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (sel) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent)
                                    )
                                }
                            }
                        }
                    }
                }

                // ID: Pilihan 10 tema warna aksen (2 baris x 5 swatch) | EN: 10 accent color theme swatches (2 rows of 5)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Warna Aksen", "Accent Color"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                        Text(userData.accentTheme.label, color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    AccentTheme.entries.chunked(5).forEach { rowAccents ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            rowAccents.forEach { acc ->
                                val selected = userData.accentTheme == acc
                                val swatch = if (colors.isDark) acc.primaryDark else acc.primaryLight
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(swatch, acc.secondaryOrb.copy(alpha = 0.85f))
                                            )
                                        )
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) colors.textPrimary else colors.border,
                                            shape = CircleShape
                                        )
                                        .clickable { onSelectAccent(acc) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = acc.label,
                                            tint = if (acc == AccentTheme.MONOCHROME && colors.isDark) Color(0xFF0F172A) else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ID: Pengaturan Timer Tidur cepat (Mati, 15m, 30m, 60m) | EN: Quick Sleep Timer preset selector (Off, 15m, 30m, 60m)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val timerLabel = if (sleepRemainingMs != null) {
                        val rm = sleepRemainingMs / 60_000L
                        val rs = (sleepRemainingMs % 60_000L) / 1000L
                        "${tr("Timer Tidur", "Sleep Timer")} (%d:%02d)".format(rm, rs)
                    } else tr("Timer Tidur", "Sleep Timer")
                    Text(timerLabel, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to tr("Mati", "Off"), 15 to "15m", 30 to "30m", 60 to "60m").forEach { (m, l) ->
                            val isSel = (m == 0 && sleepRemainingMs == null) ||
                                (m > 0 && sleepRemainingMs != null && kotlin.math.abs((sleepRemainingMs / 60_000.0) - m) < 1.0)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSel) colors.accentSoftBg else colors.cardBg)
                                    .border(1.dp, if (isSel) colors.accent else colors.border, RoundedCornerShape(8.dp))
                                    .clickable { onSetSleepTimer(m) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(l, color = if (isSel) colors.accent else colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // ID: Sakelar Micro Fade-In anti-pop saat mulai/lanjut putar | EN: Anti-pop Micro Fade-In toggle on play/resume
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr("Micro Fade-In (Anti-Pop)", "Micro Fade-In (Anti-Pop)"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Switch(
                        checked = userData.microFadeIn,
                        onCheckedChange = onToggleMicroFade,
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                    )
                }

                // ID: Target bahasa terjemahan lirik dan mode tampilan (Dual-Line vs Ganti) | EN: Lyrics translation target language and display mode (Dual-Line vs Replace)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Bahasa Terjemahan Lirik", "Lyrics Translation Language"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("auto" to "Auto", "id" to "Indonesia", "en" to "English").forEach { (code, lbl) ->
                            val sel = userData.lyricsTranslateLang == code
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) colors.accent else colors.cardBg)
                                    .border(1.dp, if (sel) Color.Transparent else colors.border, RoundedCornerShape(8.dp))
                                    .clickable { onSelectLyricsLang(code) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(lbl, color = if (sel) colors.onAccent else colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.cardSelectedBg)
                                .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                .clickable { onToggleLyricsDisplay() }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = trLang(lang, userData.lyricsDisplayMode.labelId, userData.lyricsDisplayMode.labelEn),
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // ID: Konfigurasi ListenBrainz Scrobble (sakelar aktif & token pengguna) | EN: ListenBrainz scrobbling configuration (enable switch & user token)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("ListenBrainz Scrobble", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Switch(
                            checked = userData.listenbrainzEnabled,
                            onCheckedChange = { onUpdateListenBrainz(it, lbToken) },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                        )
                    }
                    if (userData.listenbrainzEnabled) {
                        OutlinedTextField(
                            value = lbToken,
                            onValueChange = {
                                lbToken = it
                                onUpdateListenBrainz(true, it)
                            },
                            placeholder = { Text("ListenBrainz User Token") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // ID: Filter Folder Pustaka & Abaikan Klip Pendek | EN: Library Folder Blacklist & Short-Clip Filter
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.cardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .clickable { onOpenLibraryFilter() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("Filter Folder & Klip Pendek", "Library Folders & Short Clips"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            val fSummary = buildString {
                                if (userData.excludedFolders.isNotEmpty()) append("${userData.excludedFolders.size} ${trLang(lang, "folder disembunyikan", "folders hidden")}")
                                if (userData.minTrackDurationSecs > 0) {
                                    if (isNotEmpty()) append(" • ")
                                    append(">= ${userData.minTrackDurationSecs}s")
                                }
                                if (isEmpty()) append(trLang(lang, "Semua folder & durasi ditampilkan", "Showing all folders & durations"))
                            }
                            Text(fSummary, color = colors.accent, fontSize = 11.sp)
                        }
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                    }
                }

                // ID: Backup & Restore Lengkap 1 File (.ramp-backup.json) | EN: Full 1-File Backup & Restore (.ramp-backup.json)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Backup & Restore Data RAMP", "RAMP Backup & Restore"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onExportBackup,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentSoftBg),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(tr("Ekspor", "Export"), color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onImportBackup,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.cardSelectedBg),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(tr("Pulihkan", "Restore"), color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Text(
                    text = "RAMP Android v0.1.1 • Rust Core v${coreInfo.version} (${coreInfo.targetArch})",
                    color = colors.textMuted,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onRescan) { Text(tr("Pindai Ulang", "Rescan Library"), color = colors.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Tutup", "Close"), color = colors.textSecondary) }
        }
    )
}

/**
 * [ID] Dialog filter pustaka: sembunyikan folder tertentu (mis. WhatsApp Audio / Recordings) dan
 * filter durasi minimum untuk menyembunyikan klip audio pendek secara instan.
 * [EN] Library filter dialog: exclude specific folders (e.g., WhatsApp Audio / Recordings) and
 * enforce a minimum duration threshold to hide short audio clips instantaneously.
 */
@Composable
private fun LibraryFilterDialog(
    rawTracks: List<TrackMetadata>,
    excludedFolders: Set<String>,
    minDurationSecs: Int,
    onDismiss: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onSelectMinDuration: (Int) -> Unit,
    onResetFilters: () -> Unit
) {
    val colors = LocalRampColors.current
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.62f).dp.coerceIn(200.dp, 480.dp)
    val folderStats = remember(rawTracks) {
        rawTracks.groupBy { it.folderName }
            .entries
            .map { it.key to it.value.size }
            .sortedBy { it.first.lowercase() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = { Text(tr("Filter Folder & Klip Pendek", "Library Folders & Short Clips"), color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogMaxH)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Abaikan Audio Lebih Pendek Dari", "Hide Clips Shorter Than"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to tr("Mati", "Off"), 15 to "15s", 30 to "30s", 60 to "60s").forEach { (secs, lbl) ->
                            val sel = minDurationSecs == secs
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) colors.accent else colors.cardBg)
                                    .border(1.dp, if (sel) Color.Transparent else colors.border, RoundedCornerShape(8.dp))
                                    .clickable { onSelectMinDuration(secs) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(lbl, color = if (sel) colors.onAccent else colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                HorizontalDivider(color = colors.border)

                Text(
                    text = tr("Folder Musik Aktif (centang untuk tampilkan)", "Active Music Folders (checked = visible)"),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                if (folderStats.isEmpty()) {
                    Text(tr("Belum ada folder terdeteksi.", "No folders detected yet."), color = colors.textSecondary, fontSize = 12.sp)
                } else {
                    folderStats.forEach { (folder, count) ->
                        val included = folder !in excludedFolders
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (included) colors.cardBg else colors.cardBg.copy(alpha = 0.45f))
                                .border(1.dp, if (included) colors.border else Color(0x55FF5A79), RoundedCornerShape(10.dp))
                                .clickable { onToggleFolder(folder) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = if (included) colors.accent else colors.textMuted, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(folder, color = if (included) colors.textPrimary else colors.textMuted, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("$count ${tr("lagu", "tracks")}", color = colors.textMuted, fontSize = 10.sp)
                                }
                            }
                            Switch(
                                checked = included,
                                onCheckedChange = { onToggleFolder(folder) },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Selesai", "Done"), color = colors.accent) }
        },
        dismissButton = {
            TextButton(onClick = onResetFilters) { Text("Reset", color = colors.textSecondary) }
        }
    )
}

/**
 * [ID] Dialog konfigurasi Mesin Output Audio (telemetri stream aktif, format sampel/encoding, sample rate, dan mode buffer/latensi).
 * [EN] Audio Output Engine configuration dialog displaying active stream telemetry, sample format/encoding, sample rate, and buffer/latency mode.
 */
@Composable
private fun AudioOutputDialog(
    config: AudioOutputConfig,
    telemetry: ActiveOutputTelemetry,
    onDismiss: () -> Unit,
    onUpdateConfig: (AudioOutputConfig) -> Unit
) {
    val colors = LocalRampColors.current
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.58f).dp.coerceIn(160.dp, 460.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = { Text(tr("Mesin Output Audio", "Audio Output Engine"), color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogMaxH)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(shape = RoundedCornerShape(10.dp), color = colors.accentSoftBg, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (telemetry.sampleRateHz > 0) {
                            "Active Stream: ${telemetry.encodingLabel} • ${telemetry.sampleRateHz} Hz • ${telemetry.channels}ch"
                        } else {
                            tr("Belum ada audio diputar", "No active audio stream yet")
                        },
                        color = colors.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text(tr("Format Sampel / Encoding", "Sample Format / Encoding"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutputEncodingPref.entries.forEach { enc ->
                        val sel = config.encoding == enc
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) colors.accentSoftBg else colors.cardBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (sel) colors.accent else colors.border, RoundedCornerShape(10.dp))
                                .clickable { onUpdateConfig(config.copy(encoding = enc)) }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                Text(enc.label, color = if (sel) colors.accent else colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Text(enc.subtitle, color = colors.textMuted, fontSize = 10.sp)
                            }
                        }
                    }
                }

                Text("Sample Rate", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SampleRatePref.entries.forEach { sr ->
                        val sel = config.sampleRate == sr
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) colors.accent else colors.cardBg)
                                .border(1.dp, if (sel) Color.Transparent else colors.border, RoundedCornerShape(8.dp))
                                .clickable { onUpdateConfig(config.copy(sampleRate = sr)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(sr.label, color = if (sel) colors.onAccent else colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Text(tr("Mode Buffer / Latensi", "Buffer / Latency Mode"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BufferPerfPref.entries.forEach { perf ->
                        val sel = config.performance == perf
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) colors.accent else colors.cardBg)
                                .border(1.dp, if (sel) Color.Transparent else colors.border, RoundedCornerShape(8.dp))
                                .clickable { onUpdateConfig(config.copy(performance = perf)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(perf.label, color = if (sel) colors.onAccent else colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Selesai", "Done"), color = colors.accent) }
        }
    )
}

/**
 * [ID] Tampilan daftar playlist pengguna dalam mode Grid maupun List beserta aksi buat baru, impor massal, ekspor, dan hapus.
 * [EN] User playlists view supporting Grid and List layouts with create, batch import, export, and delete actions.
 */
@Composable
private fun PlaylistsListView(
    playlists: List<UserPlaylist>,
    tracks: List<TrackMetadata>,
    viewMode: LibraryViewMode,
    isLandscape: Boolean,
    isWide: Boolean,
    searchQuery: String,
    sortBy: LibrarySort,
    sortAsc: Boolean,
    coverRefreshKey: Int,
    onOpenPlaylist: (UserPlaylist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onImportPlaylists: () -> Unit,
    onExportPlaylist: (UserPlaylist) -> Unit,
    onDeletePlaylist: (UserPlaylist) -> Unit
) {
    val colors = LocalRampColors.current
    val context = LocalContext.current
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    val trackMap = remember(tracks) { tracks.associateBy { it.uri } }
    val displayPlaylists = remember(playlists, searchQuery, sortBy, sortAsc) {
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) playlists else playlists.filter { it.name.lowercase().contains(q) }
        val comp = Comparator<UserPlaylist> { a, b ->
            val cmp = when (sortBy) {
                LibrarySort.DURATION, LibrarySort.QUALITY -> a.trackUris.size.compareTo(b.trackUris.size)
                    .let { if (it != 0) it else a.name.compareTo(b.name, ignoreCase = true) }
                else -> a.name.compareTo(b.name, ignoreCase = true)
            }
            if (sortAsc) cmp else -cmp
        }
        filtered.sortedWith(comp)
    }

    val isGridMode = viewMode == LibraryViewMode.SMALL_GRID || viewMode == LibraryViewMode.LARGE_GRID
    val compactRow = viewMode == LibraryViewMode.COMPACT_LIST

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isLandscape) 12.dp else 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { showCreate = true },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.onAccent)
                Spacer(modifier = Modifier.width(6.dp))
                Text(tr("Playlist Baru", "New Playlist"), color = colors.onAccent, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onImportPlaylists,
                colors = ButtonDefaults.buttonColors(containerColor = colors.cardSelectedBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = colors.accent)
                Spacer(modifier = Modifier.width(6.dp))
                Text(tr("Impor (Banyak)", "Import (Multi)"), color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
            }
        }

        if (displayPlaylists.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(tr("Belum ada playlist.", "No playlists yet."), color = colors.textSecondary)
            }
        } else if (isGridMode) {
            val cols = when {
                isLandscape && viewMode == LibraryViewMode.SMALL_GRID -> if (isWide) 5 else 4
                isLandscape -> if (isWide) 4 else 3
                viewMode == LibraryViewMode.SMALL_GRID -> 3
                else -> 2
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                gridItemsIndexed(displayPlaylists, key = { _, p -> p.id }) { _, pl ->
                    val firstTrack = pl.trackUris.firstNotNullOfOrNull { trackMap[it] }
                    var thumb by remember(firstTrack?.uri, coverRefreshKey) {
                        mutableStateOf(firstTrack?.let { CoverArtCache.peek(it.uri) })
                    }
                    LaunchedEffect(firstTrack?.uri, coverRefreshKey) {
                        if (firstTrack != null && (thumb == null || coverRefreshKey > 0)) {
                            thumb = CoverArtCache.getThumbnail(context, firstTrack.uri, firstTrack.fileName)
                        }
                    }
                    var menuOpen by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .rampStyledCard(baseCorner = 14.dp)
                            .clickable { onOpenPlaylist(pl) }
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.cardSelectedBg),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumb != null) {
                                    Image(bitmap = thumb!!, contentDescription = pl.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = colors.accent, modifier = Modifier.size(32.dp))
                                }
                                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = colors.panelBg) {
                                        DropdownMenuItem(
                                            text = { Text(tr("Ekspor", "Export"), color = colors.textPrimary) },
                                            leadingIcon = { Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = colors.accent) },
                                            onClick = { menuOpen = false; onExportPlaylist(pl) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(tr("Hapus", "Delete"), color = Color(0xFFFF5A79)) },
                                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFFF5A79)) },
                                            onClick = { menuOpen = false; onDeletePlaylist(pl) }
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(pl.name, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${pl.trackUris.size} ${tr("lagu", "tracks")}", color = colors.accent, fontSize = 10.sp)
                        }
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (compactRow) 5.dp else 8.dp)) {
                itemsIndexed(displayPlaylists, key = { _, p -> p.id }) { _, pl ->
                    val firstTrack = if (!compactRow) pl.trackUris.firstNotNullOfOrNull { trackMap[it] } else null
                    var thumb by remember(firstTrack?.uri, coverRefreshKey) {
                        mutableStateOf(firstTrack?.let { CoverArtCache.peek(it.uri) })
                    }
                    if (!compactRow && firstTrack != null) {
                        LaunchedEffect(firstTrack.uri, coverRefreshKey) {
                            if (thumb == null || coverRefreshKey > 0) {
                                thumb = CoverArtCache.getThumbnail(context, firstTrack.uri, firstTrack.fileName)
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .rampStyledCard(baseCorner = 14.dp)
                            .clickable { onOpenPlaylist(pl) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = if (compactRow) 6.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!compactRow) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.cardSelectedBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (thumb != null) {
                                        Image(bitmap = thumb!!, contentDescription = pl.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = if (compactRow) 13.sp else 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pl.trackUris.size} ${tr("lagu", "tracks")}", color = colors.accent, fontSize = 11.sp)
                            }
                            IconButton(onClick = { onExportPlaylist(pl) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = "Export Playlist", tint = colors.accent, modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { onDeletePlaylist(pl) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Playlist", tint = colors.textSecondary, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = colors.panelBg,
            title = { Text(tr("Playlist Baru", "New Playlist"), color = colors.textPrimary) },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, placeholder = { Text(tr("Nama playlist", "Playlist name")) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    onCreatePlaylist(newName)
                    newName = ""
                    showCreate = false
                }) { Text(tr("Buat", "Create"), color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text(tr("Batal", "Cancel"), color = colors.textSecondary) }
            }
        )
    }
}

/**
 * [ID] Kartu grid untuk satu entri grup pustaka (Artis/Album/Genre/Folder) dengan thumbnail sampul dan lencana jumlah lagu.
 * [EN] Grid card representing a library group entry (Artist/Album/Genre/Folder) with cover thumbnail and track count badge.
 */
@Composable
private fun GroupGridCard(
    group: GroupEntry,
    fallbackIcon: ImageVector,
    coverRefreshKey: Int,
    onClick: () -> Unit
) {
    val colors = LocalRampColors.current
    val context = LocalContext.current
    val coverTrack = group.coverTrack
    var thumb by remember(coverTrack?.uri, coverRefreshKey) {
        mutableStateOf(coverTrack?.let { CoverArtCache.peek(it.uri) })
    }
    LaunchedEffect(coverTrack?.uri, coverRefreshKey) {
        if (coverTrack != null && (thumb == null || coverRefreshKey > 0)) {
            thumb = CoverArtCache.getThumbnail(context, coverTrack.uri, coverTrack.fileName)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .rampStyledCard(baseCorner = 14.dp)
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.cardSelectedBg),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(bitmap = thumb!!, contentDescription = group.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(fallbackIcon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(30.dp))
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xBB070A10))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("${group.count}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(group.name, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${group.count} ${tr("lagu", "tracks")}", color = colors.textSecondary, fontSize = 10.sp, maxLines = 1)
        }
    }
}

/**
 * [ID] Baris daftar (standar atau ringkas) untuk satu entri grup pustaka lengkap dengan jumlah lagu dan total durasi.
 * [EN] List row (standard or compact) for a library group entry showing track count and cumulative duration.
 */
@Composable
private fun GroupListRow(
    group: GroupEntry,
    compact: Boolean,
    fallbackIcon: ImageVector,
    coverRefreshKey: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalRampColors.current
    val context = LocalContext.current
    val coverTrack = if (!compact) group.coverTrack else null
    var thumb by remember(coverTrack?.uri, coverRefreshKey) {
        mutableStateOf(coverTrack?.let { CoverArtCache.peek(it.uri) })
    }
    if (!compact && coverTrack != null) {
        LaunchedEffect(coverTrack.uri, coverRefreshKey) {
            if (thumb == null || coverRefreshKey > 0) {
                thumb = CoverArtCache.getThumbnail(context, coverTrack.uri, coverTrack.fileName)
            }
        }
    }
    val totalMins = group.totalDurationMs / 60_000L
    Box(
        modifier = modifier
            .fillMaxWidth()
            .rampStyledCard(baseCorner = 14.dp)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (compact) 9.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!compact) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.cardSelectedBg),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumb != null) {
                        Image(bitmap = thumb!!, contentDescription = group.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(fallbackIcon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (compact) 13.sp else 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    Text(
                        text = "${group.count} ${tr("lagu", "tracks")} • ${totalMins}m",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            if (compact) {
                Text("${group.count}", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * [ID] Dialog pemilih playlist untuk menambahkan satu lagu ke playlist yang sudah ada atau langsung membuat playlist baru.
 * [EN] Dialog allowing the user to add a track to an existing playlist or create a new playlist on the fly.
 */
@Composable
private fun AddToPlaylistDialog(
    track: TrackMetadata,
    playlists: List<UserPlaylist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (UserPlaylist) -> Unit,
    onCreateAndAdd: (String) -> Unit
) {
    val colors = LocalRampColors.current
    var newName by remember { mutableStateOf("") }
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.55f).dp.coerceIn(150.dp, 420.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = { Text(tr("Tambah ke Playlist", "Add to Playlist"), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogMaxH)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(track.title, color = colors.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                playlists.forEach { pl ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.cardSelectedBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPlaylist(pl) }
                    ) {
                        Text("${pl.name} (${pl.trackUris.size})", color = colors.textPrimary, modifier = Modifier.padding(12.dp))
                    }
                }
                OutlinedTextField(value = newName, onValueChange = { newName = it }, placeholder = { Text(tr("Atau buat playlist baru...", "Or create new playlist...")) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(enabled = newName.isNotBlank(), onClick = { onCreateAndAdd(newName) }) {
                Text(tr("Buat & Tambah", "Create & Add"), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Tutup", "Close"), color = colors.textSecondary) }
        }
    )
}

/**
 * [ID] Bar aksi cepat di atas daftar lagu berisi tombol Putar Semua, Acak Semua, pemilih kriteria & arah pengurutan, serta ringkasan jumlah dan durasi.
 * [EN] Quick action strip above track lists providing Play All, Shuffle All, sort field & direction controls, and total track count/duration summary.
 */
@Composable
private fun QuickPlayShuffleBar(
    tracks: List<TrackMetadata>,
    compact: Boolean,
    sortBy: LibrarySort,
    sortAsc: Boolean,
    onSelectSort: (LibrarySort) -> Unit,
    onToggleSortDir: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit
) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    var sortMenuOpen by remember { mutableStateOf(false) }
    val totalMs = remember(tracks) { tracks.sumOf { it.durationMs.toLong() } }
    val totalMins = (totalMs / 60_000L)
    val summaryText = if (totalMins >= 60) {
        "${tracks.size} • ${totalMins / 60}h${totalMins % 60}m"
    } else {
        "${tracks.size} • ${totalMins}m"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.accentSoftBg)
                    .border(1.dp, colors.accent.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .clickable { onPlayAll() }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                Text(tr("Putar", "Play"), color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.cardBg)
                    .border(1.dp, colors.border, RoundedCornerShape(50))
                    .clickable { onShuffleAll() }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(13.dp))
                Text(tr("Acak", "Shuffle"), color = colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.cardBg)
                        .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(50))
                        .clickable { sortMenuOpen = true }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(trLang(lang, sortBy.labelId, sortBy.labelEn), color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Sort", tint = colors.accent, modifier = Modifier.size(14.dp))
                }
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false },
                    containerColor = colors.panelBg
                ) {
                    LibrarySort.entries.forEach { option ->
                        val active = option == sortBy
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = trLang(lang, option.labelId, option.labelEn),
                                    color = if (active) colors.accent else colors.textPrimary,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            trailingIcon = {
                                if (active) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                            },
                            onClick = {
                                sortMenuOpen = false
                                onSelectSort(option)
                            }
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.cardBg)
                    .border(1.dp, colors.accent.copy(alpha = 0.35f), CircleShape)
                    .clickable { onToggleSortDir() }
                    .padding(5.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (sortAsc) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                    contentDescription = "Sort Direction",
                    tint = colors.accent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Text(summaryText, color = colors.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/**
 * [ID] Garis progress pemutaran tipis pada mini player; mengisolasi koleksi `positionFlow` agar hanya strip ini yang ter-recompose.
 * [EN] Thin playback progress bar for the mini player; isolates `positionFlow` collection so only this strip recomposes.
 */
@Composable
private fun MiniProgressStrip(durationMs: Long) {
    val colors = LocalRampColors.current
    val posMs by RampPlaybackService.positionFlow.collectAsState()
    val safeDuration = durationMs.coerceAtLeast(1L)
    val rawProgress = (posMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing),
        label = "miniProgress"
    )
    LinearProgressIndicator(
        progress = { animatedProgress },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp)
            .height(2.5.dp)
            .clip(RoundedCornerShape(50)),
        color = colors.accent,
        trackColor = colors.trackInactive.copy(alpha = 0.55f)
    )
}

/**
 * [ID] Bilah Mini Player melayang di bagian bawah pustaka dengan sampul, kualitas audio, tombol EQ/Prev/Play-Pause/Next,
 * progress bar, gesture geser ke atas untuk membuka layar penuh, dan geser horizontal kiri/kanan untuk ganti lagu.
 * [EN] Floating Mini Player bar at the bottom of the library showing cover art, quality badge, EQ/Prev/Play-Pause/Next controls,
 * progress strip, swipe-up gesture to expand full player, and horizontal swipe left/right to skip tracks.
 */
@Composable
private fun MiniNowPlayingBar(
    track: TrackMetadata,
    isPlaying: Boolean,
    durationMs: Long,
    coverRefreshKey: Int,
    compact: Boolean = false,
    onOpenFullPlayer: () -> Unit,
    onOpenEq: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit
) {
    val colors = LocalRampColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var thumb by remember(track.uri, coverRefreshKey) { mutableStateOf(CoverArtCache.peek(track.uri)) }
    LaunchedEffect(track.uri, coverRefreshKey) {
        if (thumb == null || coverRefreshKey > 0) {
            thumb = CoverArtCache.getThumbnail(context, track.uri, track.fileName)
        }
    }

    val swipeX = remember { Animatable(0f) }
    var dragAccumY by remember { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 4.dp else 5.dp)
            .offset { IntOffset(swipeX.value.roundToInt(), 0) }
            .graphicsLayer {
                val p = (kotlin.math.abs(swipeX.value) / 360f).coerceIn(0f, 0.35f)
                alpha = 1f - p
            }
            .rampStyledCard(baseCorner = if (compact) 14.dp else 20.dp, selected = true, elevated = true, fillOverride = colors.barBg)
            // ID: Gesture tarik ke atas untuk membuka NowPlayingScreen layar penuh | EN: Vertical swipe-up gesture to expand full-screen NowPlayingScreen
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragAccumY = 0f },
                    onVerticalDrag = { _, dragAmount -> dragAccumY += dragAmount },
                    onDragEnd = {
                        if (dragAccumY < -55f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenFullPlayer()
                        }
                    }
                )
            }
            // ID: Gesture geser horizontal kiri/kanan untuk lompat lagu berikutnya/sebelumnya dengan animasi spring | EN: Horizontal swipe left/right gesture to skip next/previous track with spring snap-back
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            swipeX.snapTo((swipeX.value + dragAmount).coerceIn(-220f, 220f))
                        }
                    },
                    onDragEnd = {
                        scope.launch {
                            when {
                                swipeX.value < -85f -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNext()
                                }
                                swipeX.value > 85f -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPrevious()
                                }
                            }
                            swipeX.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium))
                        }
                    },
                    onDragCancel = {
                        scope.launch { swipeX.animateTo(0f, spring()) }
                    }
                )
            }
            .clickable { onOpenFullPlayer() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (compact) 10.dp else 12.dp, end = if (compact) 8.dp else 10.dp, top = if (compact) 6.dp else 8.dp, bottom = if (compact) 4.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 36.dp else 44.dp)
                        .clip(RoundedCornerShape(if (compact) 8.dp else 11.dp))
                        .background(colors.cardSelectedBg),
                    contentAlignment = Alignment.Center
                ) {
                    Crossfade(targetState = thumb, animationSpec = tween(220), label = "miniCover") { bmp ->
                        if (bmp != null) {
                            Image(bitmap = bmp, contentDescription = track.album, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.accent, modifier = Modifier.size(if (compact) 18.dp else 22.dp))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Crossfade(targetState = track.uri, animationSpec = tween(200), modifier = Modifier.weight(1f), label = "miniText") { _ ->
                    Column {
                        Text(track.title, color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = if (compact) 13.sp else 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QualityBadge(tier = track.qualityTier)
                            Text(track.artist, color = colors.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                IconButton(onClick = onOpenEq, modifier = Modifier.size(if (compact) 32.dp else 36.dp)) {
                    Icon(Icons.Rounded.Equalizer, contentDescription = "EQ", tint = colors.accent, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrevious()
                    },
                    modifier = Modifier.size(if (compact) 32.dp else 36.dp)
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = colors.textPrimary)
                }
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlayPause()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    modifier = Modifier.size(if (compact) 36.dp else 40.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = colors.onAccent)
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNext()
                    },
                    modifier = Modifier.size(if (compact) 32.dp else 36.dp)
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = colors.textPrimary)
                }
            }
            MiniProgressStrip(durationMs = durationMs)
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

/**
 * [ID] Layar permintaan izin baca penyimpanan audio sebelum pemindaian pustaka musik dapat dilakukan.
 * [EN] Permission prompt screen requesting audio storage access before scanning the music library.
 */
@Composable
private fun PermissionPrompt(onRequest: () -> Unit) {
    val colors = LocalRampColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.panelBg,
            modifier = Modifier.border(1.dp, colors.border, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("RAMP Library Access", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.accent)
                Text(
                    text = tr("Izinkan akses audio agar RAMP dapat memindai musik dan membaca metadata Hi-Res dengan Rust (lofty).", "Allow audio access so RAMP can scan your music and read Hi-Res metadata via Rust (lofty)."),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = onRequest, colors = ButtonDefaults.buttonColors(containerColor = colors.accent)) {
                    Text(tr("Izinkan Akses Musik", "Allow Music Access"), color = colors.onAccent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * [ID] Bilah header utama pustaka menampilkan judul tab aktif, total lagu, tombol menu drawer kiri/kanan,
 * tombol pencarian, filter, pemilih mode tampilan (List/Compact/Grid), dan pengaturan.
 * [EN] Main library header bar displaying the active section title, total track count, optional left/right drawer triggers,
 * search & filter toggles, view mode menu (List/Compact/Grid), and settings button.
 */
@Composable
private fun HeaderBar(
    sectionTitle: String,
    totalCount: Int,
    viewMode: LibraryViewMode,
    showLeftMenu: Boolean,
    showRightMenu: Boolean,
    searchActive: Boolean,
    filterActive: Boolean,
    onOpenLeftMenu: () -> Unit,
    onOpenRightMenu: () -> Unit,
    onToggleSearch: () -> Unit,
    onToggleFilter: () -> Unit,
    onSelectViewMode: (LibraryViewMode) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    var viewMenuOpen by remember { mutableStateOf(false) }
    val isGrid = viewMode == LibraryViewMode.SMALL_GRID || viewMode == LibraryViewMode.LARGE_GRID
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showLeftMenu) {
                IconButton(onClick = onOpenLeftMenu, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Menu", tint = colors.textPrimary)
                }
            }
            Column(modifier = Modifier.padding(start = if (showLeftMenu) 0.dp else 2.dp)) {
                Text(
                    text = sectionTitle,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "RAMP • $totalCount ${tr("lagu", "tracks")}",
                    fontSize = 11.sp,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(
                onClick = onToggleSearch,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (searchActive) colors.accentSoftBg else Color.Transparent)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = "Search", tint = if (searchActive) colors.accent else colors.textSecondary, modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = onToggleFilter,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (filterActive) colors.accentSoftBg else Color.Transparent)
            ) {
                Icon(Icons.Rounded.FilterList, contentDescription = "Filter & Sort", tint = if (filterActive) colors.accent else colors.textSecondary, modifier = Modifier.size(20.dp))
            }
            Box {
                IconButton(
                    onClick = { viewMenuOpen = true },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isGrid) colors.accentSoftBg else Color.Transparent)
                ) {
                    Icon(
                        imageVector = if (isGrid) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                        contentDescription = "View Mode",
                        tint = if (isGrid) colors.accent else colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = viewMenuOpen,
                    onDismissRequest = { viewMenuOpen = false },
                    containerColor = colors.panelBg
                ) {
                    LibraryViewMode.entries.forEach { vm ->
                        val active = vm == viewMode
                        val vmIsGrid = vm == LibraryViewMode.SMALL_GRID || vm == LibraryViewMode.LARGE_GRID
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = trLang(lang, vm.labelId, vm.labelEn),
                                    color = if (active) colors.accent else colors.textPrimary,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (vmIsGrid) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                                    contentDescription = null,
                                    tint = if (active) colors.accent else colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (active) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                            },
                            onClick = {
                                viewMenuOpen = false
                                onSelectViewMode(vm)
                            }
                        )
                    }
                }
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
            }
            if (showRightMenu) {
                IconButton(onClick = onOpenRightMenu, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Menu", tint = colors.textPrimary, modifier = Modifier.size(21.dp))
                }
            }
        }
    }
}

/**
 * [ID] Bilah navigasi 5 item utama pustaka (Lagu, Koleksi, Playlist, Favorit, Lainnya) yang mendukung penempatan di bawah maupun di atas layar (`isTopBar`).
 * [EN] 5-item primary library navigation bar (Tracks, Browse, Playlists, Favorites, More) supporting both bottom and top bar placement (`isTopBar`).
 */
@Composable
private fun RampBottomNavBar(
    activeTab: LibraryTab,
    compact: Boolean,
    isTopBar: Boolean = false,
    onSelectTab: (LibraryTab) -> Unit
) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    val items = listOf(
        Triple(LibraryTab.TRACKS, trLang(lang, "Lagu", "Tracks"), Icons.Rounded.LibraryMusic),
        Triple(LibraryTab.ALBUMS, trLang(lang, "Koleksi", "Browse"), Icons.Rounded.Album),
        Triple(LibraryTab.PLAYLISTS, trLang(lang, "Playlist", "Playlists"), Icons.AutoMirrored.Rounded.QueueMusic),
        Triple(LibraryTab.FAVORITES, trLang(lang, "Favorit", "Favorites"), Icons.Rounded.Favorite),
        Triple(LibraryTab.HISTORY, trLang(lang, "Lainnya", "More"), Icons.Rounded.BarChart)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.barBg.copy(alpha = 0.96f))
    ) {
        if (!isTopBar) {
            HorizontalDivider(color = colors.border.copy(alpha = 0.55f), thickness = 0.8.dp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (compact) 4.dp else 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (tab, label, icon) ->
                val selected = when (tab) {
                    LibraryTab.ALBUMS -> activeTab in listOf(LibraryTab.ARTISTS, LibraryTab.ALBUMS, LibraryTab.GENRES, LibraryTab.FOLDERS)
                    LibraryTab.HISTORY -> activeTab == LibraryTab.HISTORY || activeTab == LibraryTab.STATS
                    else -> activeTab == tab
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = if (compact) 2.dp else 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(if (compact) 40.dp else 48.dp)
                            .height(if (compact) 22.dp else 28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) colors.accentSoftBg else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) colors.accent else colors.textMuted,
                            modifier = Modifier.size(if (compact) 17.dp else 20.dp)
                        )
                    }
                    Text(
                        text = label,
                        color = if (selected) colors.accent else colors.textMuted,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
        if (isTopBar) {
            HorizontalDivider(color = colors.border.copy(alpha = 0.55f), thickness = 0.8.dp)
        }
    }
}

/**
 * [ID] Panel sidebar/rail navigasi vertikal berisi seluruh 9 tab pustaka dan tombol pintasan bawah (EQ, Output, Mode Tampilan, Pindai Ulang, Pengaturan).
 * [EN] Vertical navigation rail/sidebar listing all 9 library tabs plus footer quick actions (EQ, Output, View Mode, Rescan, Settings).
 */
@Composable
private fun LandscapeNavRail(
    railWidth: androidx.compose.ui.unit.Dp,
    totalCount: Int,
    isScanning: Boolean,
    activeTab: LibraryTab,
    viewMode: LibraryViewMode,
    onSelectTab: (LibraryTab) -> Unit,
    onSelectViewMode: (LibraryViewMode) -> Unit,
    onOpenEq: () -> Unit,
    onOpenOutput: () -> Unit,
    onRescan: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    var viewMenuOpen by remember { mutableStateOf(false) }
    val isGrid = viewMode == LibraryViewMode.SMALL_GRID || viewMode == LibraryViewMode.LARGE_GRID
    Column(
        modifier = Modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(colors.panelBg.copy(alpha = 0.78f))
            .border(1.dp, colors.border)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("RAMP", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                Text("$totalCount", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LibraryTab.entries.forEach { tab ->
                    val isSel = tab == activeTab
                    val lbl = trLang(lang, tab.labelId, tab.labelEn)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSel) colors.accentSoftBg else Color.Transparent)
                            .border(1.dp, if (isSel) colors.accent.copy(alpha = 0.7f) else Color.Transparent, RoundedCornerShape(10.dp))
                            .clickable { onSelectTab(tab) }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Icon(tab.icon, contentDescription = lbl, tint = if (isSel) colors.accent else colors.textSecondary, modifier = Modifier.size(16.dp))
                        Text(
                            text = lbl,
                            color = if (isSel) colors.accent else colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onOpenEq, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Equalizer, contentDescription = "EQ", tint = colors.accent, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onOpenOutput, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Tune, contentDescription = "Output", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
            Box {
                IconButton(onClick = { viewMenuOpen = true }, modifier = Modifier.size(30.dp)) {
                    Icon(if (isGrid) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList, contentDescription = "View", tint = colors.accent, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(
                    expanded = viewMenuOpen,
                    onDismissRequest = { viewMenuOpen = false },
                    containerColor = colors.panelBg
                ) {
                    LibraryViewMode.entries.forEach { vm ->
                        val active = vm == viewMode
                        DropdownMenuItem(
                            text = { Text(trLang(lang, vm.labelId, vm.labelEn), color = if (active) colors.accent else colors.textPrimary, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal) },
                            trailingIcon = { if (active) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp)) },
                            onClick = {
                                viewMenuOpen = false
                                onSelectViewMode(vm)
                            }
                        )
                    }
                }
            }
            IconButton(onClick = onRescan, enabled = !isScanning, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = colors.accent, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * [ID] Strip filter horizontal berisi pemilih kriteria & arah pengurutan serta chip filter kualitas audio (All, HI-RES, SQ, HQ, STD) beserta jumlah lagunya.
 * [EN] Horizontal filter strip containing sort field/direction controls and audio quality tier chips (All, HI-RES, SQ, HQ, STD) with track counts.
 */
@Composable
private fun FilterRow(
    tracks: List<TrackMetadata>,
    selected: QualityFilter,
    onSelect: (QualityFilter) -> Unit,
    sortBy: LibrarySort,
    sortAsc: Boolean,
    showSortChip: Boolean = true,
    onSelectSort: (LibrarySort) -> Unit,
    onToggleSortDir: () -> Unit
) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    var sortMenuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = if (showSortChip) 16.dp else 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showSortChip) {
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.accentSoftBg)
                        .border(1.dp, colors.accent.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .clickable { sortMenuOpen = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.SwapVert, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                    Text(
                        text = trLang(lang, sortBy.labelId, sortBy.labelEn),
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                }
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false },
                    containerColor = colors.panelBg
                ) {
                    LibrarySort.entries.forEach { option ->
                        val active = option == sortBy
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = trLang(lang, option.labelId, option.labelEn),
                                    color = if (active) colors.accent else colors.textPrimary,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            trailingIcon = {
                                if (active) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                            },
                            onClick = {
                                sortMenuOpen = false
                                onSelectSort(option)
                            }
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.cardBg)
                    .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .clickable { onToggleSortDir() }
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = if (sortAsc) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                    contentDescription = "Sort direction",
                    tint = colors.accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (sortAsc) "A-Z" else "Z-A",
                    color = colors.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        QualityFilter.entries.forEach { filter ->
            val count = if (filter.tier == null) tracks.size else tracks.count { it.qualityTier == filter.tier }
            val isSelected = filter == selected
            val bg = if (isSelected) colors.accent else colors.cardBg
            val fg = if (isSelected) colors.onAccent else colors.textPrimary
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .border(1.dp, if (isSelected) Color.Transparent else colors.border, RoundedCornerShape(50))
                    .clickable { onSelect(filter) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("${filter.label} ($count)", color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * [ID] Kartu grid untuk satu lagu dengan sampul persegi, indikator equalizer aktif saat diputar, lencana kualitas, klik untuk putar, dan tekan lama untuk Putar Berikutnya.
 * [EN] Grid card for a single track displaying square artwork, animated equalizer overlay when playing, quality badge, tap-to-play, and long-press to Play Next.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackGridCard(
    track: TrackMetadata,
    isCurrent: Boolean,
    isPlayingNow: Boolean,
    coverRefreshKey: Int,
    onPlayNext: () -> Unit,
    onClick: () -> Unit
) {
    val colors = LocalRampColors.current
    val context = LocalContext.current
    var thumb by remember(track.uri, coverRefreshKey) { mutableStateOf(CoverArtCache.peek(track.uri)) }
    LaunchedEffect(track.uri, coverRefreshKey) {
        if (thumb == null || coverRefreshKey > 0) {
            thumb = CoverArtCache.getThumbnail(context, track.uri, track.fileName)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .rampStyledCard(baseCorner = 14.dp, selected = isCurrent)
            .combinedClickable(onClick = onClick, onLongClick = onPlayNext)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.cardSelectedBg),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(bitmap = thumb!!, contentDescription = track.album, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(32.dp))
                }
                if (isPlayingNow) {
                    Box(modifier = Modifier.fillMaxSize().background(Color(0x88070A10)), contentAlignment = Alignment.Center) {
                        MiniEqualizerBars(color = colors.accent)
                    }
                }
                Box(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                    QualityBadge(tier = track.qualityTier)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(track.title, color = if (isCurrent) colors.accent else colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = colors.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * [ID] Baris daftar lagu (mode penuh atau ringkas) menampilkan sampul, judul, artis/album, spesifikasi teknis, durasi, ikon favorit, dan menu opsi (Favorit, Putar Berikutnya, Tambah ke Playlist).
 * [EN] Track list row (standard or compact) showing artwork, title, artist/album, technical audio spec, duration, favorite indicator, and overflow actions (Favorite, Play Next, Add to Playlist).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackRow(
    track: TrackMetadata,
    compact: Boolean,
    isCurrent: Boolean,
    isPlayingNow: Boolean,
    isFavorite: Boolean,
    coverRefreshKey: Int,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onPlayNext: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalRampColors.current
    val context = LocalContext.current
    var thumb by remember(track.uri, coverRefreshKey) { mutableStateOf(CoverArtCache.peek(track.uri)) }
    if (!compact) {
        LaunchedEffect(track.uri, coverRefreshKey) {
            if (thumb == null || coverRefreshKey > 0) {
                thumb = CoverArtCache.getThumbnail(context, track.uri, track.fileName)
            }
        }
    }

    val techSpec = remember(track.uri, track.formatAudio, track.sampleRate, track.bitDepth, track.bitrate) {
        formatTechSpec(track)
    }
    val durationLabel = remember(track.durationMs) { formatDuration(track.durationMs.toLong()) }
    var showMenu by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .rampStyledCard(baseCorner = 14.dp, selected = isCurrent)
            .combinedClickable(onClick = onClick, onLongClick = onPlayNext)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = if (compact) 6.dp else 8.dp, bottom = if (compact) 6.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!compact) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.cardSelectedBg),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumb != null) {
                        Image(bitmap = thumb!!, contentDescription = track.album, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(22.dp))
                    }
                    if (isPlayingNow) {
                        Box(modifier = Modifier.fillMaxSize().background(Color(0x88070A10)), contentAlignment = Alignment.Center) {
                            MiniEqualizerBars(color = colors.accent)
                        }
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = if (isCurrent) colors.accent else colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (compact) 13.sp else 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${track.artist} • ${track.album}",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QualityBadge(tier = track.qualityTier)
                        Text(techSpec, color = colors.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (compact) {
                    QualityBadge(tier = track.qualityTier)
                } else {
                    Text(durationLabel, color = colors.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    if (isFavorite) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color(0xFFFF5A79), modifier = Modifier.size(13.dp))
                    }
                }
            }
            Box {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Track Options", tint = colors.textMuted, modifier = Modifier.size(19.dp))
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = colors.panelBg
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isFavorite) tr("Hapus dari Favorit", "Remove Favorite") else tr("Tambah ke Favorit", "Add to Favorites"), color = colors.textPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isFavorite) Color(0xFFFF5A79) else colors.textSecondary
                            )
                        },
                        onClick = { showMenu = false; onToggleFavorite() }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("Putar Berikutnya", "Play Next"), color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null, tint = colors.accent) },
                        onClick = { showMenu = false; onPlayNext() }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("Tambah ke Playlist", "Add to Playlist"), color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = colors.textSecondary) },
                        onClick = { showMenu = false; onAddToPlaylist() }
                    )
                }
            }
        }
    }
}

/**
 * [ID] Animasi 3 batang equalizer mini berulang tanpa henti sebagai penanda visual lagu yang sedang diputar.
 * [EN] Infinite 3-bar animated mini equalizer indicator visually highlighting the currently playing track.
 */
@Composable
internal fun MiniEqualizerBars(color: Color) {
    val transition = rememberInfiniteTransition(label = "eqBars")
    val bar1 = transition.animateFloat(0.25f, 1.0f, infiniteRepeatable(tween(380), AnimRepeatMode.Reverse), label = "b1")
    val bar2 = transition.animateFloat(0.9f, 0.2f, infiniteRepeatable(tween(460), AnimRepeatMode.Reverse), label = "b2")
    val bar3 = transition.animateFloat(0.35f, 0.95f, infiniteRepeatable(tween(330), AnimRepeatMode.Reverse), label = "b3")

    Canvas(modifier = Modifier.size(width = 15.dp, height = 16.dp)) {
        val barW = 3.dp.toPx()
        val gap = 3.dp.toPx()
        val r = 1.5.dp.toPx()
        val fracs = floatArrayOf(bar1.value, bar2.value, bar3.value)
        for (i in 0..2) {
            val h = (size.height * fracs[i]).coerceAtLeast(3.dp.toPx())
            val x = i * (barW + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(r, r)
            )
        }
    }
}

/**
 * [ID] Lencana pil berwarna untuk menampilkan tingkatan kualitas audio lagu (`HI-RES`, `SQ`, `HQ`, atau `STD`).
 * [EN] Color-coded pill badge indicating a track's audio quality tier (`HI-RES`, `SQ`, `HQ`, or `STD`).
 */
@Composable
fun QualityBadge(tier: QualityTier) {
    val (label, color) = when (tier) {
        QualityTier.HI_RES -> "HI-RES" to Color(0xFFF0C258)
        QualityTier.LOSSLESS -> "SQ" to Color(0xFF00B8F5)
        QualityTier.HIGH_QUALITY -> "HQ" to Color(0xFF1AC688)
        QualityTier.STANDARD -> "STD" to Color(0xFF7D8FA6)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(label, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * [ID] Memformat spesifikasi teknis audio lagu menjadi string ringkas (format, sample rate kHz, bit depth, bitrate).
 * [EN] Formats a track's technical audio properties into a concise summary string (codec format, sample rate kHz, bit depth, bitrate).
 */
private fun formatTechSpec(track: TrackMetadata): String {
    val parts = mutableListOf(track.formatAudio)
    track.sampleRate?.let { sr ->
        val khz = if (sr % 1000u == 0u) "${sr / 1000u} kHz" else String.format("%.1f kHz", sr.toFloat() / 1000f)
        parts.add(khz)
    }
    track.bitDepth?.let { bd -> parts.add("${bd}-bit") }
    track.bitrate?.let { br -> parts.add("${br} kbps") }
    return parts.joinToString(" • ")
}

/**
 * [ID] Memformat durasi milidetik menjadi string waktu `m:ss`.
 * [EN] Formats a duration in milliseconds into an `m:ss` timestamp string.
 */
fun formatDuration(ms: Long): String {
    val totalSecs = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSecs / 60L
    val secs = totalSecs % 60L
    return "%d:%02d".format(mins, secs)
}

/**
 * [ID] Mengambil nama file asli (`DISPLAY_NAME`) dari `content://` URI melalui `ContentResolver`.
 * [EN] Queries the original display file name (`DISPLAY_NAME`) of a `content://` URI via `ContentResolver`.
 */
private fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }
}
