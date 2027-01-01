package com.ramp.audio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DiscFull
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GTranslate
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ramp_core.DspSettings
import uniffi.ramp_core.EqPreset
import uniffi.ramp_core.LyricsData
import uniffi.ramp_core.ReplayGainMode
import uniffi.ramp_core.TrackMetadata
import uniffi.ramp_core.computeEqCurve
import uniffi.ramp_core.extractCoverArtFromFd
import uniffi.ramp_core.extractEmbeddedLyricsFromFd
import uniffi.ramp_core.getDspSettings
import uniffi.ramp_core.getEqPresetGains
import uniffi.ramp_core.kanaToRomaji
import uniffi.ramp_core.parseAutoeqTxt
import uniffi.ramp_core.updateDspSettings
import java.util.UUID
import kotlin.math.absoluteValue
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * [ID] Daftar 5 stage (halaman) pada layar Now Playing: Sampul, Vinyl, Visualizer, Lirik, dan EQ Pro.
 * [EN] The 5 stages (pages) available inside the Now Playing screen: Cover, Vinyl, Visualizer, Lyrics, and EQ Pro.
 */
private enum class NowPlayingTab(val labelId: String, val labelEn: String, val icon: ImageVector) {
    COVER("Sampul", "Cover", Icons.Rounded.Album),
    VINYL("Vinyl", "Vinyl", Icons.Rounded.DiscFull),
    VISUALIZER("VU / Spek", "VU / Spec", Icons.Rounded.GraphicEq),
    LYRICS("Lirik", "Lyrics", Icons.Rounded.Lyrics),
    EQ("EQ Pro", "EQ Pro", Icons.Rounded.Equalizer)
}

// ID: Label 10 band frekuensi equalizer grafis (31 Hz hingga 16 kHz) | EN: Frequency labels for the 10-band graphic equalizer (31 Hz to 16 kHz)
private val EQ_BAND_LABELS = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

// ID: Daftar preset EQ bawaan Rust beserta label tampilan UI | EN: Built-in Rust EQ presets paired with UI display labels
private val EQ_PRESETS = listOf(
    EqPreset.FLAT to "Flat",
    EqPreset.HI_RES_BASS to "Hi-Res Bass",
    EqPreset.VOCAL to "Vocal",
    EqPreset.ACOUSTIC to "Acoustic",
    EqPreset.JAZZ to "Jazz",
    EqPreset.CLASSICAL to "Classical",
    EqPreset.POP to "Pop",
    EqPreset.ROCK to "Rock",
    EqPreset.ELECTRONIC to "Electronic"
)

/**
 * [ID] Layar pemutar penuh (Now Playing) dengan latar belakang ambient blur & ekstraksi warna dominan,
 * 5 stage interaktif (Cover, Vinyl, Visualizer, Lyrics, EQ Pro), navigasi 4 arah responsif potret/lanskap,
 * gesture drag-to-dismiss, kontrol transport, serta dialog antrean, timer tidur, dan pencarian online.
 * [EN] Full-screen Now Playing view featuring ambient blurred artwork and dominant color aura,
 * 5 interactive stages (Cover, Vinyl, Visualizer, Lyrics, EQ Pro), responsive 4-direction navigation for portrait/landscape,
 * drag-to-dismiss gesture, transport controls, plus queue, sleep timer, and online lookup dialogs.
 */
@Composable
fun NowPlayingScreen(
    track: TrackMetadata,
    isPlaying: Boolean,
    durationMs: Long,
    queue: List<TrackMetadata>,
    currentIndex: Int,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    sleepRemainingMs: Long?,
    outputTelemetry: ActiveOutputTelemetry,
    playbackSpeed: Float,
    crossfadeSecs: Float,
    microFadeIn: Boolean,
    abLoopStartMs: Long? = null,
    abLoopEndMs: Long? = null,
    activeAutoEqLabel: String? = null,
    autoSwitchEqEnabled: Boolean = false,
    romajiEnabled: Boolean,
    lyricsDisplayMode: LyricsDisplayMode,
    lyricsTranslateLang: String,
    lyricsFontScale: Float = 1.0f,
    lyricsOffsetSecs: Float,
    customProfiles: List<CustomEqProfile>,
    isFavorite: Boolean,
    nowPlayingNavStyle: NavigationStyle = NavigationStyle.BOTTOM_NAVBAR,
    requestedPage: Int = 0,
    pageRequestToken: Int = 0,
    onClose: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onCycleAbLoop: () -> Unit = {},
    onOpenAutoEqSettings: () -> Unit = {},
    onSeek: (Long) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRemoveQueueItem: (Int) -> Unit = {},
    onSaveQueueAsPlaylist: (String, List<String>) -> Unit = { _, _ -> },
    onSetSleepTimer: (Int) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetCrossfadeSecs: (Float) -> Unit,
    onToggleMicroFade: (Boolean) -> Unit,
    onToggleRomaji: () -> Unit,
    onCycleLyricsDisplayMode: () -> Unit,
    onAdjustLyricsOffset: (Float) -> Unit,
    onChangeLyricsFontScale: (Float) -> Unit = {},
    onSaveCustomProfile: (CustomEqProfile) -> Unit,
    onDeleteCustomProfile: (String) -> Unit,
    onCoverUpdated: () -> Unit,
    onOpenAudioInfo: () -> Unit = {},
    onOpenOutputSettings: () -> Unit = {},
    onApplyMetadataOverride: (TrackMetadataOverride) -> Unit,
    onDspChanged: (DspSettings) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val tabs = remember { NowPlayingTab.entries }
    var activeTabIndex by remember { mutableIntStateOf(requestedPage.coerceIn(0, tabs.lastIndex)) }
    val npDrawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var npRightDrawerOpen by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    // ID: Prioritaskan penutupan drawer navigasi sebelum menutup layar Now Playing saat tombol kembali ditekan
    // EN: Prioritize closing open navigation drawers before dismissing the Now Playing screen on Back press
    BackHandler {
        when {
            npRightDrawerOpen -> npRightDrawerOpen = false
            npDrawerState.isOpen -> scope.launch { npDrawerState.close() }
            else -> onClose()
        }
    }

    // ID: Lompat ke halaman stage tertentu saat diminta lewat shortcut eksternal (mis. pintasan EQ)
    // EN: Jump to a requested stage page when triggered by an external shortcut (e.g., EQ button)
    LaunchedEffect(pageRequestToken) {
        if (pageRequestToken > 0) {
            activeTabIndex = requestedPage.coerceIn(0, tabs.lastIndex)
        }
    }

    var coverVersion by remember { mutableIntStateOf(0) }
    var coverBitmap by remember(track.uri) { mutableStateOf(CoverArtCache.peek(track.uri)) }
    var blurredBackdrop by remember(track.uri) { mutableStateOf<ImageBitmap?>(null) }
    var dominantColor by remember(track.uri) { mutableStateOf<Color?>(null) }
    var lyricsData by remember(track.uri) { mutableStateOf(LyricsData(emptyList(), false, "")) }
    var translatedLines by remember(track.uri) { mutableStateOf<List<String>>(emptyList()) }
    var isTranslating by remember { mutableStateOf(false) }

    var showQueueDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showOnlineLyricsDialog by remember { mutableStateOf(false) }
    var showOnlineCoverDialog by remember { mutableStateOf(false) }
    var showOnlineMetadataDialog by remember { mutableStateOf(false) }
    var showShareLyricCardDialog by remember { mutableStateOf(false) }

    // ID: Launcher SAF untuk memuat file lirik .lrc lokal dan menyimpannya ke cache lirik lagu aktif
    // EN: SAF launcher to load a local .lrc file and cache it for the current track
    val lrcFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
            }
            if (!raw.isNullOrBlank()) {
                lyricsData = OnlineLyricsLookup.saveCachedLyrics(context, track.uri, raw)
                translatedLines = emptyList()
            }
        }
    }

    // ID: Muat sampul (kustom/tertanam via Rust FD), ekstrak warna dominan & ambient blur, serta cari lirik berjenjang (cache -> sidecar .lrc -> embedded)
    // EN: Load artwork (custom/embedded via Rust FD), extract dominant color & ambient blur, and resolve lyrics hierarchically (cache -> sidecar .lrc -> embedded)
    LaunchedEffect(track.uri, coverVersion) {
        withContext(Dispatchers.IO) {
            var extractedDom: Color? = null
            val customBytes = OnlineServices.loadCustomCoverBytes(context, track.uri)
            val rawCover = customBytes ?: try {
                context.contentResolver.openFileDescriptor(Uri.parse(track.uri), "r")?.use { pfd ->
                    extractCoverArtFromFd(pfd.detachFd(), track.fileName)
                }
            } catch (_: Exception) {
                null
            }
            var loadedBlur: ImageBitmap? = null
            val loadedCover = rawCover?.let {
                val bmp = BitmapFactory.decodeByteArray(it, 0, it.size)
                if (bmp != null) {
                    extractedDom = extractDominantColor(bmp)
                    loadedBlur = createAmbientBlurredBitmap(bmp)?.asImageBitmap()
                    bmp.asImageBitmap()
                } else null
            }
            coverBitmap = loadedCover
            blurredBackdrop = loadedBlur
            dominantColor = extractedDom

            if (coverVersion == 0) {
                translatedLines = emptyList()
                val cached = OnlineLyricsLookup.loadCachedLyrics(context, track.uri)
                if (cached != null && cached.lines.isNotEmpty()) {
                    lyricsData = cached
                } else {
                    val sidecar = MediaStoreScanner.findSidecarLrc(context, track)
                    if (sidecar != null && sidecar.lines.isNotEmpty()) {
                        lyricsData = sidecar
                    } else {
                        val embedded = try {
                            context.contentResolver.openFileDescriptor(Uri.parse(track.uri), "r")?.use { pfd ->
                                extractEmbeddedLyricsFromFd(pfd.detachFd(), track.fileName)
                            } ?: LyricsData(emptyList(), false, "")
                        } catch (_: Exception) {
                            LyricsData(emptyList(), false, "")
                        }
                        lyricsData = embedded
                    }
                }
            }
        }
    }

    // ID: Animasi warna aura latar, offset drag-to-dismiss vertikal, dan efek pegas tombol favorit & play
    // EN: Animated background aura color, vertical drag-to-dismiss offset, and spring scales for favorite & play buttons
    val animatedAuraColor by animateColorAsState(
        targetValue = dominantColor ?: colors.accent,
        animationSpec = tween(durationMillis = 650),
        label = "auraColor"
    )

    val dragOffsetY = remember { Animatable(0f) }
    val favScale by animateFloatAsState(
        targetValue = if (isFavorite) 1.22f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "favPop"
    )
    val playBtnScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "playScale"
    )

    // ID: Kontainer utama NowPlayingScreen dengan transformasi offset/skala/sudut saat ditarik turun untuk ditutup
    // EN: Root NowPlayingScreen container applying offset, scale, alpha, and corner radius during pull-down dismiss
    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
            .graphicsLayer {
                val p = (dragOffsetY.value / 700f).coerceIn(0f, 0.35f)
                alpha = 1f - p
                val s = 1f - (dragOffsetY.value / 2800f).coerceIn(0f, 0.08f)
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape((dragOffsetY.value / 14f).coerceIn(0f, 28f).dp))
            .safeDrawingPadding()
    ) {
        RampStyleBackdrop()

        // ID: Lapisan backdrop sampul blur dengan opasitas adaptif sesuai gaya UI aktif
        // EN: Ambient blurred cover art backdrop layer with adaptive alpha per active UI design style
        Crossfade(
            targetState = blurredBackdrop,
            animationSpec = tween(durationMillis = 550),
            label = "ambientBackdrop"
        ) { blurBmp ->
            if (blurBmp != null) {
                val style = LocalRampStyle.current
                val blurAlpha = when (style) {
                    UiDesignStyle.GLASSMORPHISM -> if (colors.isDark) 0.48f else 0.30f
                    UiDesignStyle.NEO_BRUTALISM, UiDesignStyle.NEUMORPHISM, UiDesignStyle.EDITORIAL -> 0.08f
                    else -> if (colors.isDark) 0.32f else 0.16f
                }
                Image(
                    bitmap = blurBmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = blurAlpha,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.bgTop.copy(alpha = 0.38f),
                            colors.bgBottom.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        // ID: Orb gradien radial berdasarkan warna dominan sampul & warna aksen sekunder
        // EN: Radial gradient aura orbs driven by dominant artwork color and secondary theme orb
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedAuraColor.copy(alpha = if (colors.isDark) 0.28f else 0.18f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.28f),
                    radius = size.width * 0.88f
                ),
                center = Offset(size.width * 0.5f, size.height * 0.28f),
                radius = size.width * 0.88f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.secondaryOrb.copy(alpha = if (colors.isDark) 0.14f else 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.82f),
                    radius = size.width * 0.65f
                ),
                center = Offset(size.width * 0.85f, size.height * 0.82f),
                radius = size.width * 0.65f
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            // ID: Resolusi orientasi dan preferensi navigasi 4 arah khusus layar Now Playing
            // EN: Resolve orientation and 4-direction navigation layout preference for the Now Playing screen
            val isLandscape = maxWidth > maxHeight
            val isTopNavNp = nowPlayingNavStyle == NavigationStyle.TOP_NAVBAR
            val isBottomNavNp = nowPlayingNavStyle == NavigationStyle.BOTTOM_NAVBAR
            val isLeftSidebarNp = nowPlayingNavStyle == NavigationStyle.LEFT_SIDEBAR
            val isRightSidebarNp = nowPlayingNavStyle == NavigationStyle.RIGHT_SIDEBAR

            /**
             * [ID] Header ringkas bagian atas: tombol tutup, menu sidebar, pil telemetri kualitas/sample rate/timer tidur, favorit, antrean, dan menu opsi lanjutan.
             * [EN] Compact top header bar: dismiss button, sidebar menu triggers, quality/sample-rate/sleep-timer pill, favorite, queue, and overflow options menu.
             */
            @Composable
            fun CompactTopHeader(showLeftMenu: Boolean, showRightMenu: Boolean) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                ) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Back",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                        if (showLeftMenu) {
                            IconButton(
                                onClick = { scope.launch { npDrawerState.open() } },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = "Stages Menu",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(50))
                            .background(colors.panelBg.copy(alpha = 0.78f))
                            .border(1.dp, colors.border, RoundedCornerShape(50))
                            .clickable { onOpenAudioInfo() }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        QualityBadge(tier = track.qualityTier)
                        if (outputTelemetry.sampleRateHz > 0) {
                            val khzText = if (outputTelemetry.sampleRateHz % 1000 == 0) {
                                "${outputTelemetry.sampleRateHz / 1000}k"
                            } else {
                                "${outputTelemetry.sampleRateHz / 1000f}k"
                            }
                            Text(
                                text = khzText,
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (sleepRemainingMs != null) {
                            val mins = sleepRemainingMs / 60_000L
                            val secs = (sleepRemainingMs % 60_000L) / 1000L
                            Text(
                                text = "• %d:%02d".format(mins, secs),
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleFavorite()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) Color(0xFFFF5A79) else colors.textSecondary,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        scaleX = favScale
                                        scaleY = favScale
                                    }
                            )
                        }
                        if (!showRightMenu) {
                            IconButton(onClick = { showQueueDialog = true }, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = "Queue",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More Options",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                containerColor = colors.panelBg
                            ) {
                                if (showRightMenu) {
                                    DropdownMenuItem(
                                        text = { Text(tr("Antrean Putar", "Play Queue"), color = colors.textPrimary) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = colors.accent) },
                                        onClick = { showMoreMenu = false; showQueueDialog = true }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(tr("Info Audio (Alur Sinyal)", "Audio Info (Signal Chain)"), color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.accent) },
                                    onClick = { showMoreMenu = false; onOpenAudioInfo() }
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Output Audio", "Audio Output Engine"), color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, tint = colors.accent) },
                                    onClick = { showMoreMenu = false; onOpenOutputSettings() }
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Cari Cover Online", "Search Cover Art"), color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.ImageSearch, contentDescription = null, tint = colors.textSecondary) },
                                    onClick = { showMoreMenu = false; showOnlineCoverDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Edit Tag Online", "Online Tag Lookup"), color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, tint = colors.textSecondary) },
                                    onClick = { showMoreMenu = false; showOnlineMetadataDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Timer Tidur", "Sleep Timer"), color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = if (sleepRemainingMs != null) colors.accent else colors.textSecondary) },
                                    onClick = { showMoreMenu = false; showSleepDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Tambah ke Playlist", "Add to Playlist"), color = colors.textPrimary) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = colors.textSecondary) },
                                    onClick = { showMoreMenu = false; onAddToPlaylist() }
                                )
                            }
                        }
                        if (showRightMenu) {
                            IconButton(
                                onClick = { npRightDrawerOpen = true },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = "Stages Menu",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }
            }

            /**
             * [ID] Bar navigasi horizontal 5 stage (Cover, Vinyl, Visualizer, Lyrics, EQ) yang dipakai untuk posisi Top maupun Bottom Navbar.
             * [EN] Horizontal 5-stage navigation bar (Cover, Vinyl, Visualizer, Lyrics, EQ) shared between Top and Bottom Navbar modes.
             */
            @Composable
            fun NowPlayingBottomNavBar(compactBar: Boolean) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .rampStyledCard(baseCorner = 20.dp, elevated = true, fillOverride = colors.panelBg.copy(alpha = 0.82f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = if (compactBar) 3.dp else 5.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val selected = activeTabIndex == index
                            val lbl = trLang(lang, tab.labelId, tab.labelEn)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (activeTabIndex != index) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            activeTabIndex = index
                                        }
                                    }
                                    .padding(vertical = if (compactBar) 2.dp else 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(if (compactBar) 36.dp else 44.dp)
                                        .height(if (compactBar) 20.dp else 24.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) colors.accentSoftBg else Color.Transparent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = lbl,
                                        tint = if (selected) colors.accent else colors.textMuted,
                                        modifier = Modifier.size(if (compactBar) 15.dp else 18.dp)
                                    )
                                }
                                Text(
                                    text = lbl,
                                    color = if (selected) colors.accent else colors.textMuted,
                                    fontSize = 9.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            /**
             * [ID] Daftar stage vertikal untuk mode Left/Right Sidebar (sebagai rail di lanskap atau konten drawer di potret) beserta pintasan Info & Output Audio.
             * [EN] Vertical stage list for Left/Right Sidebar modes (as a landscape rail or portrait drawer content) with Audio Info & Output shortcuts.
             */
            @Composable
            fun NowPlayingSidebarList(compactRail: Boolean, onAfterSelect: () -> Unit) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Now Playing",
                            color = colors.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compactRail) 13.sp else 16.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        tabs.forEachIndexed { index, tab ->
                            val selected = activeTabIndex == index
                            val lbl = trLang(lang, tab.labelId, tab.labelEn)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) colors.accentSoftBg else Color.Transparent)
                                    .border(1.dp, if (selected) colors.accent.copy(alpha = 0.7f) else Color.Transparent, RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        activeTabIndex = index
                                        onAfterSelect()
                                    }
                                    .padding(horizontal = 10.dp, vertical = if (compactRail) 7.dp else 10.dp)
                            ) {
                                Icon(tab.icon, contentDescription = lbl, tint = if (selected) colors.accent else colors.textSecondary, modifier = Modifier.size(18.dp))
                                Text(lbl, color = if (selected) colors.accent else colors.textPrimary, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                    if (!compactRail) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HorizontalDivider(color = colors.border)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onAfterSelect(); onOpenAudioInfo() }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                Text(tr("Info Audio", "Audio Info"), color = colors.textPrimary, fontSize = 13.sp)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onAfterSelect(); onOpenOutputSettings() }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                Text(tr("Output Audio", "Audio Output"), color = colors.textPrimary, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            /**
             * [ID] Kontainer transisi beranimasi (`AnimatedContent`) yang beralih antar 5 stage Now Playing sesuai `activeTabIndex`.
             * [EN] Animated stage switcher (`AnimatedContent`) transitioning between the 5 Now Playing stages based on `activeTabIndex`.
             */
            @Composable
            fun StagePager(pagerModifier: Modifier) {
                AnimatedContent(
                    targetState = activeTabIndex,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { w -> dir * w / 5 } + fadeIn(tween(220)))
                            .togetherWith(slideOutHorizontally(tween(180)) { w -> -dir * w / 6 } + fadeOut(tween(160)))
                    },
                    modifier = pagerModifier,
                    label = "stageSwitch"
                ) { page ->
                    when (tabs[page]) {
                        NowPlayingTab.COVER -> CoverStage(
                            track = track,
                            coverBitmap = coverBitmap,
                            isPlaying = isPlaying,
                            outputTelemetry = outputTelemetry,
                            onSwipeNext = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            },
                            onSwipePrevious = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevious()
                            },
                            onSheetDragDelta = { dy ->
                                scope.launch {
                                    dragOffsetY.snapTo((dragOffsetY.value + dy).coerceAtLeast(0f))
                                }
                            },
                            onSheetDragEnd = {
                                scope.launch {
                                    if (dragOffsetY.value > 180f) {
                                        onClose()
                                        dragOffsetY.snapTo(0f)
                                    } else {
                                        dragOffsetY.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
                                        )
                                    }
                                }
                            },
                            onOpenOutputSettings = onOpenOutputSettings,
                            onDoubleTapSeek = { deltaMs ->
                                val curPos = RampPlaybackService.positionFlow.value
                                onSeek((curPos + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(0L)))
                            }
                        )
                        NowPlayingTab.VINYL -> VinylStage(
                            coverBitmap = coverBitmap,
                            isPlaying = isPlaying,
                            formatLabel = track.formatAudio,
                            onTogglePlayPause = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTogglePlayPause()
                            },
                            onSwipeNext = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            },
                            onSwipePrevious = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevious()
                            }
                        )
                        NowPlayingTab.VISUALIZER -> VisualizerStage(isPlaying = isPlaying)
                        NowPlayingTab.LYRICS -> LyricsStage(
                            lyricsData = lyricsData,
                            translatedLines = translatedLines,
                            isTranslating = isTranslating,
                            lyricsOffsetSecs = lyricsOffsetSecs,
                            lyricsFontScale = lyricsFontScale,
                            romajiEnabled = romajiEnabled,
                            displayMode = lyricsDisplayMode,
                            onToggleRomaji = onToggleRomaji,
                            onCycleDisplayMode = onCycleLyricsDisplayMode,
                            onAdjustOffset = onAdjustLyricsOffset,
                            onChangeFontScale = onChangeLyricsFontScale,
                            onTranslate = {
                                if (lyricsData.lines.isEmpty() || isTranslating) return@LyricsStage
                                if (translatedLines.isNotEmpty()) {
                                    translatedLines = emptyList()
                                } else {
                                    isTranslating = true
                                    val targetCode = when (lyricsTranslateLang) {
                                        "id", "en" -> lyricsTranslateLang
                                        else -> if (lang == AppLanguage.ID) "id" else "en"
                                    }
                                    scope.launch {
                                        val res = OnlineServices.translateLyricsLines(
                                            context,
                                            track.uri,
                                            lyricsData.lines.map { it.text },
                                            targetCode
                                        )
                                        isTranslating = false
                                        res.onSuccess { translatedLines = it }
                                    }
                                }
                            },
                            onSeek = onSeek,
                            onLoadLrcFile = { lrcFileLauncher.launch(arrayOf("*/*")) },
                            onSearchOnline = { showOnlineLyricsDialog = true },
                            onOpenShareCard = { showShareLyricCardDialog = true }
                        )
                        NowPlayingTab.EQ -> EqualizerStage(
                            sampleRateHz = outputTelemetry.sampleRateHz.takeIf { it > 0 } ?: 48_000,
                            playbackSpeed = playbackSpeed,
                            crossfadeSecs = crossfadeSecs,
                            microFadeIn = microFadeIn,
                            customProfiles = customProfiles,
                            activeAutoEqLabel = activeAutoEqLabel,
                            autoSwitchEqEnabled = autoSwitchEqEnabled,
                            activeDeviceName = outputTelemetry.deviceName,
                            onOpenAutoEqSettings = onOpenAutoEqSettings,
                            onSetPlaybackSpeed = onSetPlaybackSpeed,
                            onSetCrossfadeSecs = onSetCrossfadeSecs,
                            onToggleMicroFade = onToggleMicroFade,
                            onSaveCustomProfile = onSaveCustomProfile,
                            onDeleteCustomProfile = onDeleteCustomProfile,
                            onDspChanged = onDspChanged
                        )
                    }
                }
            }

            /**
             * [ID] Bagian seekbar bergelombang (`WavySeekBar`), label waktu & telemetri output, serta 5 tombol kontrol transport (Shuffle, Prev, Play/Pause, Next, Repeat).
             * [EN] Section containing the wavy seekbar (`WavySeekBar`), timestamps & output telemetry, and the 5 transport controls (Shuffle, Prev, Play/Pause, Next, Repeat).
             */
            @Composable
            fun SeekAndTransportSection(compactControls: Boolean) {
                // ID: Koleksi positionFlow diisolasi di sini agar pembaruan progress tidak me-recompose seluruh layar
                // EN: Collecting positionFlow is isolated here so seek progress updates do not recompose the entire screen
                val positionMs by RampPlaybackService.positionFlow.collectAsState()
                val safeDuration = durationMs.coerceAtLeast(1L)
                val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                val playBtnDiameter = if (compactControls) 54.dp else 64.dp

                val loopAFrac = abLoopStartMs?.let { (it.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f) }
                val loopBFrac = abLoopEndMs?.let { (it.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f) }

                WavySeekBar(
                    progress = progress,
                    isPlaying = isPlaying,
                    durationMs = durationMs,
                    loopStartFraction = loopAFrac,
                    loopEndFraction = loopBFrac,
                    onSeek = { ratio -> onSeek((ratio * safeDuration).toLong()) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(formatDuration(positionMs), color = colors.textMuted, fontSize = 11.sp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${outputTelemetry.encodingLabel} • ${outputTelemetry.sampleRateHz / 1000f}k",
                            color = colors.accent.copy(alpha = 0.9f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onOpenAudioInfo() }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                        // ID: Pil kontrol A–B Loop interaktif (Mati -> Titik A -> Titik A–B aktif -> Reset) | EN: Interactive A–B Loop control pill (Off -> Point A -> Active A–B -> Reset)
                        val loopGold = Color(0xFFF4B942)
                        val abLabel = when {
                            abLoopStartMs != null && abLoopEndMs != null ->
                                "A–B ${formatDuration(abLoopStartMs)}–${formatDuration(abLoopEndMs)} ✕"
                            abLoopStartMs != null ->
                                "A ${formatDuration(abLoopStartMs)} → B?"
                            else -> "A-B"
                        }
                        val abActive = abLoopStartMs != null
                        Text(
                            text = abLabel,
                            color = if (abActive) loopGold else colors.textMuted,
                            fontSize = 10.sp,
                            fontWeight = if (abActive) FontWeight.Bold else FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (abActive) loopGold.copy(alpha = 0.18f) else colors.cardBg.copy(alpha = 0.7f))
                                .border(1.dp, if (abActive) loopGold.copy(alpha = 0.75f) else colors.border, RoundedCornerShape(50))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCycleAbLoop()
                                }
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(formatDuration(durationMs), color = colors.textMuted, fontSize = 11.sp)
                }

                Spacer(modifier = Modifier.height(if (compactControls) 4.dp else 8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (compactControls) 2.dp else 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleShuffle()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (shuffleEnabled) colors.accent else colors.textMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrevious()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(if (compactControls) 30.dp else 34.dp)
                        )
                    }
                    Box(contentAlignment = Alignment.Center) {
                        if (isPlaying) {
                            Box(
                                modifier = Modifier
                                    .size(playBtnDiameter + 14.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(colors.accent.copy(alpha = 0.34f), Color.Transparent)
                                        )
                                    )
                            )
                        }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTogglePlayPause()
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                            modifier = Modifier
                                .size(playBtnDiameter)
                                .graphicsLayer {
                                    scaleX = playBtnScale
                                    scaleY = playBtnScale
                                },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = colors.onAccent,
                                modifier = Modifier.size(if (compactControls) 30.dp else 34.dp)
                            )
                        }
                    }
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNext()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(if (compactControls) 30.dp else 34.dp)
                        )
                    }
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycleRepeat()
                    }) {
                        val (repIcon, repColor) = when (repeatMode) {
                            RepeatMode.OFF -> Icons.Rounded.Repeat to colors.textMuted
                            RepeatMode.ALL -> Icons.Rounded.Repeat to colors.accent
                            RepeatMode.ONE -> Icons.Rounded.RepeatOne to Color(0xFFF0C258)
                        }
                        Icon(
                            imageVector = repIcon,
                            contentDescription = "Repeat",
                            tint = repColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // ID: Gesture tarik ke bawah pada area header untuk menutup layar (ambang > 220px, selain itu memantul kembali)
            // EN: Vertical drag-to-dismiss gesture on the header area (dismisses past 220px threshold, springs back otherwise)
            val dragDismissModifier = Modifier.pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        scope.launch {
                            dragOffsetY.snapTo((dragOffsetY.value + dragAmount).coerceAtLeast(0f))
                        }
                    },
                    onDragEnd = {
                        scope.launch {
                            if (dragOffsetY.value > 220f) {
                                onClose()
                                dragOffsetY.snapTo(0f)
                            } else {
                                dragOffsetY.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium)
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch { dragOffsetY.animateTo(0f, spring()) }
                    }
                )
            }

            // ID: Tata letak responsif 2 kolom untuk lanskap vs tumpukan vertikal dengan dukungan 4 arah navigasi untuk potret
            // EN: Responsive 2-column layout for landscape vs vertical stack with 4-direction navigation support for portrait
            if (isLandscape) {
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isLeftSidebarNp) {
                        Box(
                            modifier = Modifier
                                .width(138.dp)
                                .fillMaxHeight()
                                .rampStyledCard(baseCorner = 16.dp, elevated = true, fillOverride = colors.panelBg.copy(alpha = 0.78f))
                        ) {
                            NowPlayingSidebarList(compactRail = true, onAfterSelect = {})
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Box(modifier = Modifier.fillMaxWidth().then(dragDismissModifier)) {
                            CompactTopHeader(showLeftMenu = false, showRightMenu = false)
                        }
                        if (isTopNavNp) {
                            Spacer(modifier = Modifier.height(4.dp))
                            NowPlayingBottomNavBar(compactBar = true)
                            Spacer(modifier = Modifier.height(4.dp))
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            StagePager(
                                pagerModifier = Modifier
                                    .weight(0.46f)
                                    .fillMaxHeight()
                            )

                            Column(
                                modifier = Modifier
                                    .weight(0.54f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.panelBg,
                                    modifier = Modifier
                                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                        .clickable { onOpenAudioInfo() }
                                ) {
                                    Text(
                                        text = "${track.formatAudio} • ${outputTelemetry.encodingLabel} • ${outputTelemetry.deviceName}",
                                        color = colors.accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }

                                Crossfade(
                                    targetState = track.uri,
                                    animationSpec = tween(260),
                                    label = "trackTextLandscape"
                                ) { _ ->
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = track.title,
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${track.artist} • ${track.album}",
                                            color = colors.textSecondary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    SeekAndTransportSection(compactControls = true)
                                }
                            }
                        }

                        if (isBottomNavNp) {
                            Spacer(modifier = Modifier.height(4.dp))
                            NowPlayingBottomNavBar(compactBar = true)
                        }
                    }

                    if (isRightSidebarNp) {
                        Box(
                            modifier = Modifier
                                .width(138.dp)
                                .fillMaxHeight()
                                .rampStyledCard(baseCorner = 16.dp, elevated = true, fillOverride = colors.panelBg.copy(alpha = 0.78f))
                        ) {
                            NowPlayingSidebarList(compactRail = true, onAfterSelect = {})
                        }
                    }
                }
            } else {
                /**
                 * [ID] Kerangka isi utama mode potret: gagang tarik, header atas, nav atas opsional, stage pager, judul lagu, kontrol transport, dan nav bawah opsional.
                 * [EN] Portrait body skeleton: drag handle, top header, optional top nav, stage pager, track metadata, transport controls, and optional bottom nav.
                 */
                @Composable
                fun PortraitBody() {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(dragDismissModifier),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp, bottom = 2.dp)
                                    .width(40.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.textMuted.copy(alpha = 0.45f))
                            )
                            CompactTopHeader(showLeftMenu = isLeftSidebarNp, showRightMenu = isRightSidebarNp)
                        }

                        if (isTopNavNp) {
                            Spacer(modifier = Modifier.height(4.dp))
                            NowPlayingBottomNavBar(compactBar = true)
                        }

                        StagePager(
                            pagerModifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        )

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Crossfade(
                                targetState = track.uri,
                                animationSpec = tween(260),
                                label = "trackText"
                            ) { _ ->
                                Column {
                                    Text(
                                        text = track.title,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${track.artist} • ${track.album}",
                                        color = colors.textSecondary,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            SeekAndTransportSection(compactControls = false)
                            if (isBottomNavNp) {
                                NowPlayingBottomNavBar(compactBar = false)
                            }
                        }
                    }
                }

                // ID: Bungkus PortraitBody dengan drawer kiri, overlay drawer kanan, atau tampilkan langsung untuk mode Top/Bottom Navbar
                // EN: Wrap PortraitBody in a left drawer, right overlay drawer, or render directly for Top/Bottom Navbar modes
                when {
                    isLeftSidebarNp -> {
                        ModalNavigationDrawer(
                            drawerState = npDrawerState,
                            drawerContent = {
                                ModalDrawerSheet(
                                    drawerContainerColor = colors.panelBg,
                                    modifier = Modifier.width(240.dp)
                                ) {
                                    NowPlayingSidebarList(
                                        compactRail = false,
                                        onAfterSelect = { scope.launch { npDrawerState.close() } }
                                    )
                                }
                            }
                        ) {
                            PortraitBody()
                        }
                    }
                    isRightSidebarNp -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            PortraitBody()
                            AnimatedVisibility(
                                visible = npRightDrawerOpen,
                                enter = fadeIn(tween(180)),
                                exit = fadeOut(tween(160))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.52f))
                                        .clickable { npRightDrawerOpen = false }
                                )
                            }
                            AnimatedVisibility(
                                visible = npRightDrawerOpen,
                                enter = slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it },
                                exit = slideOutHorizontally(tween(200)) { it },
                                modifier = Modifier.align(Alignment.CenterEnd)
                            ) {
                                Surface(
                                    color = colors.panelBg,
                                    shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                                    modifier = Modifier
                                        .width(244.dp)
                                        .fillMaxHeight()
                                        .border(1.dp, colors.border, RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp))
                                ) {
                                    NowPlayingSidebarList(
                                        compactRail = false,
                                        onAfterSelect = { npRightDrawerOpen = false }
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        PortraitBody()
                    }
                }
            }
        }
    }

    // ID: Dialog modal Now Playing (Antrean, Timer Tidur, Lirik LRCLIB, Cover Online, Metadata Online)
    // EN: Now Playing modal dialogs (Play Queue, Sleep Timer, LRCLIB Online Lyrics, Online Cover Art, Online Tag Lookup)
    if (showQueueDialog) {
        QueueDialog(
            queue = queue,
            currentIndex = currentIndex,
            onDismiss = { showQueueDialog = false },
            onSelectIndex = { idx ->
                onJumpToQueueIndex(idx)
                showQueueDialog = false
            },
            onMoveItem = onMoveQueueItem,
            onRemoveItem = onRemoveQueueItem,
            onSaveAsPlaylist = { plName ->
                onSaveQueueAsPlaylist(plName, queue.map { it.uri })
            }
        )
    }

    if (showShareLyricCardDialog && lyricsData.lines.isNotEmpty()) {
        ShareLyricCardDialog(
            track = track,
            lines = lyricsData.lines.map { it.text }.filter { it.isNotBlank() },
            onDismiss = { showShareLyricCardDialog = false },
            onShare = { selectedLines ->
                showShareLyricCardDialog = false
                scope.launch {
                    ShareCardGenerator.shareLyricCard(
                        context = context,
                        track = track,
                        lyricLines = selectedLines,
                        colors = colors
                    )
                }
            }
        )
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            onDismiss = { showSleepDialog = false },
            onSelectMinutes = { mins ->
                onSetSleepTimer(mins)
                showSleepDialog = false
            }
        )
    }

    if (showOnlineLyricsDialog) {
        OnlineLyricsDialog(
            initialQuery = "${track.artist} ${track.title}",
            onDismiss = { showOnlineLyricsDialog = false },
            onSelectCandidate = { cand ->
                showOnlineLyricsDialog = false
                scope.launch {
                    lyricsData = OnlineLyricsLookup.saveCachedLyrics(context, track.uri, cand.rawLrc)
                    translatedLines = emptyList()
                }
            }
        )
    }

    if (showOnlineCoverDialog) {
        OnlineCoverDialog(
            initialQuery = "${track.artist} ${track.album}",
            onDismiss = { showOnlineCoverDialog = false },
            onSelectCover = { bytes ->
                showOnlineCoverDialog = false
                scope.launch {
                    OnlineServices.saveCustomCover(context, track.uri, bytes)
                    coverVersion++
                    onCoverUpdated()
                }
            }
        )
    }

    if (showOnlineMetadataDialog) {
        OnlineMetadataDialog(
            initialQuery = "${track.artist} ${track.title}",
            onDismiss = { showOnlineMetadataDialog = false },
            onSelectMetadata = { meta ->
                showOnlineMetadataDialog = false
                onApplyMetadataOverride(
                    TrackMetadataOverride(
                        title = meta.title,
                        artist = meta.artist,
                        album = meta.album,
                        genre = meta.genre,
                        year = meta.year
                    )
                )
            }
        )
    }
}

/**
 * [ID] Stage sampul album interaktif dengan efek skala play/pause, swipe horizontal ganti lagu,
 * tarik vertikal untuk menutup layar, ketuk ganda kiri/kanan (-10s/+10s), serta kartu spesifikasi teknis & telemetri output.
 * [EN] Interactive album cover stage featuring play/pause spring scaling, horizontal swipe track skipping,
 * vertical drag-to-dismiss, left/right double-tap seek (-10s/+10s), and a technical spec & output telemetry card.
 */
@Composable
private fun CoverStage(
    track: TrackMetadata,
    coverBitmap: ImageBitmap?,
    isPlaying: Boolean,
    outputTelemetry: ActiveOutputTelemetry,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    onSheetDragDelta: (Float) -> Unit,
    onSheetDragEnd: () -> Unit,
    onOpenOutputSettings: () -> Unit,
    onDoubleTapSeek: (Long) -> Unit
) {
    val colors = LocalRampColors.current
    val scope = rememberCoroutineScope()
    val swipeX = remember { Animatable(0f) }
    val coverScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.92f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "coverScale"
    )
    var seekFlash by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(seekFlash) {
        if (seekFlash != null) {
            delay(650L)
            seekFlash = null
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compact = maxHeight < 290.dp || maxWidth < 260.dp
        val specReserve = if (compact) 42.dp else 86.dp
        val artSize = minOf(maxWidth * 0.88f, (maxHeight - specReserve).coerceAtLeast(100.dp))

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(if (compact) 18.dp else 24.dp),
                color = colors.cardBg,
                tonalElevation = 10.dp,
                shadowElevation = 16.dp,
                modifier = Modifier
                    .size(artSize)
                    .graphicsLayer {
                        scaleX = coverScale
                        scaleY = coverScale
                        translationX = swipeX.value
                        rotationZ = (swipeX.value / 32f).coerceIn(-8f, 8f)
                        alpha = (1f - (swipeX.value.absoluteValue / 600f)).coerceIn(0.45f, 1f)
                    }
                    .border(1.dp, colors.border, RoundedCornerShape(if (compact) 18.dp else 24.dp))
                    .pointerInput(Unit) {
                        // ID: Kunci sumbu gestur: 0 = belum ditentukan, 1 = geser horizontal ganti lagu, 2 = tarik vertikal tutup layar
                        // EN: Gesture axis lock: 0 = undecided, 1 = horizontal track skip, 2 = vertical sheet dismiss
                        var axis = 0
                        detectDragGestures(
                            onDragStart = { axis = 0 },
                            onDrag = { change, dragAmount ->
                                if (axis == 0) {
                                    if (dragAmount.x.absoluteValue > 6f || dragAmount.y.absoluteValue > 6f) {
                                        axis = if (dragAmount.x.absoluteValue >= dragAmount.y.absoluteValue) 1 else 2
                                    }
                                }
                                if (axis == 1) {
                                    change.consume()
                                    scope.launch {
                                        swipeX.snapTo((swipeX.value + dragAmount.x).coerceIn(-340f, 340f))
                                    }
                                } else if (axis == 2) {
                                    change.consume()
                                    onSheetDragDelta(dragAmount.y)
                                }
                            },
                            onDragEnd = {
                                if (axis == 1) {
                                    scope.launch {
                                        when {
                                            swipeX.value < -105f -> onSwipeNext()
                                            swipeX.value > 105f -> onSwipePrevious()
                                        }
                                        swipeX.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium))
                                    }
                                } else if (axis == 2) {
                                    onSheetDragEnd()
                                }
                                axis = 0
                            },
                            onDragCancel = {
                                if (axis == 1) {
                                    scope.launch { swipeX.animateTo(0f, spring()) }
                                } else if (axis == 2) {
                                    onSheetDragEnd()
                                }
                                axis = 0
                            }
                        )
                    }
                    // ID: Ketuk ganda sisi kiri untuk mundur 10 detik atau sisi kanan untuk maju 10 detik
                    // EN: Double-tap left half to rewind 10 seconds or right half to seek forward 10 seconds
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                if (offset.x < size.width / 2f) {
                                    onDoubleTapSeek(-10_000L)
                                    seekFlash = "-10s"
                                } else {
                                    onDoubleTapSeek(10_000L)
                                    seekFlash = "+10s"
                                }
                            }
                        )
                    }
            ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Crossfade(
                    targetState = coverBitmap,
                    animationSpec = tween(350, easing = FastOutSlowInEasing),
                    label = "coverCrossfade"
                ) { bmp ->
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = track.album,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = track.formatAudio,
                                    color = colors.textSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                seekFlash?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = msg, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(if (compact) 8.dp else 14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .rampStyledCard(baseCorner = 14.dp, elevated = true)
                .clickable { onOpenOutputSettings() }
        ) {
            if (compact) {
                val srTxt = track.sampleRate?.let { "${it / 1000u}k" } ?: "-"
                val bdTxt = track.bitDepth?.let { "${it}b" } ?: "-"
                val brTxt = track.bitrate?.let { "${it}k" } ?: "-"
                Text(
                    text = "${track.formatAudio} • $srTxt • $bdTxt • $brTxt",
                    color = colors.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            } else {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SpecCell("Format", track.formatAudio)
                        SpecCell("Sample", track.sampleRate?.let { "${it / 1000u} kHz" } ?: "-")
                        SpecCell("Depth", track.bitDepth?.let { "${it}-bit" } ?: "-")
                        SpecCell("Bitrate", track.bitrate?.let { "${it}k" } ?: "-")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Output: ${outputTelemetry.encodingLabel} • ${outputTelemetry.sampleRateHz} Hz • ${outputTelemetry.channels}ch",
                        color = colors.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        }
    }
}

/**
 * [ID] Stage piringan hitam (Vinyl) dengan rotasi mulus tersinkronisasi frame (`withFrameNanos`),
 * animasi jarum tonearm saat play/pause, ketuk untuk jeda/putar, serta swipe horizontal ganti lagu.
 * [EN] Turntable Vinyl stage with frame-synced smooth rotation (`withFrameNanos`),
 * animated tonearm engagement on play/pause, tap-to-toggle playback, and horizontal swipe track skipping.
 */
@Composable
private fun VinylStage(
    coverBitmap: ImageBitmap?,
    isPlaying: Boolean,
    formatLabel: String,
    onTogglePlayPause: () -> Unit,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit
) {
    val colors = LocalRampColors.current
    val scope = rememberCoroutineScope()
    val angleState = remember { mutableFloatStateOf(0f) }
    val swipeX = remember { Animatable(0f) }
    val spinSpeed by animateFloatAsState(
        targetValue = if (isPlaying) 68f else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "vinylSpinSpeed"
    )

    // ID: Rotasi berbasis delta-time tersinkronisasi frame (60/90/120Hz mulus tanpa memicu recomposition)
    // EN: Frame-synced delta-time rotation (locked to 60/90/120Hz with zero recomposition overhead)
    LaunchedEffect(isPlaying, spinSpeed > 0.5f) {
        var lastNs = 0L
        while (isActive && (isPlaying || spinSpeed > 0.5f)) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dt = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    angleState.floatValue = (angleState.floatValue + spinSpeed * dt) % 360f
                }
                lastNs = frameNs
            }
        }
    }

    val tonearmDeg by animateFloatAsState(
        targetValue = if (isPlaying) 24f else 4f,
        animationSpec = tween(durationMillis = 450, easing = LinearEasing),
        label = "tonearm"
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val discSize = (minOf(maxWidth, maxHeight) * 0.88f).coerceAtLeast(110.dp)
        Box(
            modifier = Modifier
                .size(discSize)
                .graphicsLayer {
                    translationX = swipeX.value
                    alpha = (1f - (swipeX.value.absoluteValue / 600f)).coerceIn(0.45f, 1f)
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                swipeX.snapTo((swipeX.value + dragAmount).coerceIn(-340f, 340f))
                            }
                        },
                        onDragEnd = {
                            scope.launch {
                                when {
                                    swipeX.value < -110f -> onSwipeNext()
                                    swipeX.value > 110f -> onSwipePrevious()
                                }
                                swipeX.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium))
                            }
                        },
                        onDragCancel = {
                            scope.launch { swipeX.animateTo(0f, spring()) }
                        }
                    )
                }
                .clickable { onTogglePlayPause() },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = angleState.floatValue },
                contentAlignment = Alignment.Center
            ) {
                // ID: Gambar piringan vinyl gelap beserta alur melingkar dan kilauan cahaya | EN: Render dark vinyl disc with concentric grooves and specular highlight arc
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    drawCircle(color = Color(0xFF121418), radius = r)
                    for (step in 1..6) {
                        drawCircle(
                            color = Color(0x18FFFFFF),
                            radius = r * (0.44f + step * 0.085f),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                    drawArc(
                        color = Color(0x1CFFFFFF),
                        startAngle = -55f,
                        sweepAngle = 45f,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize(0.42f)
                        .clip(CircleShape)
                        .background(colors.panelBg)
                        .border(2.dp, colors.accent.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (coverBitmap != null) {
                        Image(
                            bitmap = coverBitmap,
                            contentDescription = "Vinyl label",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(text = formatLabel, color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A0C10))
                            .border(1.5.dp, Color(0xFFD6BE8A), CircleShape)
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = tonearmDeg
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.92f, 0.08f)
                    }
            ) {
                val pivot = Offset(size.width * 0.92f, size.height * 0.08f)
                val elbow = Offset(size.width * 0.80f, size.height * 0.44f)
                val head = Offset(size.width * 0.71f, size.height * 0.54f)
                drawLine(color = Color(0xFFC8D2E0), start = pivot, end = elbow, strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
                drawLine(color = Color(0xFFE0A830), start = elbow, end = head, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(color = Color(0xFF475569), radius = 10.dp.toPx(), center = pivot)
            }
        }
    }
}

/**
 * [ID] Sel label-nilai ringkas untuk satu metrik spesifikasi audio (Format, Sample, Depth, Bitrate) pada [CoverStage].
 * [EN] Compact label-value cell displaying a single audio spec metric (Format, Sample, Depth, Bitrate) in [CoverStage].
 */
@Composable
private fun SpecCell(label: String, value: String) {
    val colors = LocalRampColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = colors.textMuted, fontSize = 10.sp)
        Text(value, color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * [ID] Indikator 3 titik berdenyut berurutan yang tampil selama jeda intro instrumental sebelum baris lirik tersinkronisasi pertama muncul.
 * [EN] Sequential 3-dot pulsing indicator shown during an instrumental intro before the first synced lyric timestamp arrives.
 */
@Composable
private fun IntroDotsIndicator(color: Color) {
    val trans = rememberInfiniteTransition(label = "introDots")
    val phase by trans.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), AnimRepeatMode.Restart),
        label = "dotPhase"
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 8.dp)
    ) {
        repeat(3) { i ->
            val active = phase.toInt() == i
            Box(
                modifier = Modifier
                    .size(if (active) 10.dp else 7.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = if (active) 1f else 0.35f))
            )
        }
    }
}

/**
 * [ID] Stage Lirik tersinkronisasi lengkap dengan kontrol Romaji, terjemahan online & mode tampilan, muat `.LRC`/LRCLIB,
 * pengatur skala font (`A-`/`A+` & gesture pinch-to-zoom 2 jari), pengatur offset sinkronisasi (`±0.5s`),
 * indikator intro, auto-scroll baris aktif, serta ketuk baris lirik untuk melompat (seek) ke timestamp-nya.
 * [EN] Synchronized Lyrics stage featuring Romaji toggle, online translation & display mode switch, `.LRC`/LRCLIB loading,
 * font size scaling (`A-`/`A+` and 2-finger pinch-to-zoom), sync offset controls (`±0.5s`),
 * intro dots, auto-scrolling active line highlight, and tap-to-seek per timestamped line.
 */
@Composable
private fun LyricsStage(
    lyricsData: LyricsData,
    translatedLines: List<String>,
    isTranslating: Boolean,
    lyricsOffsetSecs: Float,
    lyricsFontScale: Float,
    romajiEnabled: Boolean,
    displayMode: LyricsDisplayMode,
    onToggleRomaji: () -> Unit,
    onCycleDisplayMode: () -> Unit,
    onAdjustOffset: (Float) -> Unit,
    onChangeFontScale: (Float) -> Unit,
    onTranslate: () -> Unit,
    onSeek: (Long) -> Unit,
    onLoadLrcFile: () -> Unit,
    onSearchOnline: () -> Unit,
    onOpenShareCard: () -> Unit = {}
) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    val positionMs by RampPlaybackService.positionFlow.collectAsState()
    var liveScale by remember(lyricsFontScale) { mutableFloatStateOf(lyricsFontScale.coerceIn(0.7f, 2.0f)) }
    val clampedScale = liveScale.coerceIn(0.7f, 2.0f)
    Column(modifier = Modifier.fillMaxSize()) {
        // ID: Baris chip aksi lirik ringkas (scrollable horizontal agar tidak terpotong di layar sempit)
        // EN: Compact horizontal-scrollable lyrics action chips (prevents clipping on narrow screens)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (romajiEnabled) colors.accentSoftBg else colors.cardBg)
                    .border(1.dp, if (romajiEnabled) colors.accent.copy(alpha = 0.6f) else colors.border, RoundedCornerShape(50))
                    .clickable { onToggleRomaji() }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Rounded.Translate, contentDescription = null, tint = if (romajiEnabled) colors.accent else colors.textMuted, modifier = Modifier.size(13.dp))
                Text("Romaji", color = if (romajiEnabled) colors.accent else colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (translatedLines.isNotEmpty()) colors.accentSoftBg else colors.cardBg)
                    .border(1.dp, if (translatedLines.isNotEmpty()) colors.accent.copy(alpha = 0.6f) else colors.border, RoundedCornerShape(50))
                    .clickable(enabled = lyricsData.lines.isNotEmpty()) { onTranslate() }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Rounded.GTranslate, contentDescription = null, tint = if (translatedLines.isNotEmpty()) colors.accent else colors.textMuted, modifier = Modifier.size(13.dp))
                Text(if (isTranslating) "..." else tr("Terjemah", "Translate"), color = if (translatedLines.isNotEmpty()) colors.accent else colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            if (translatedLines.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.cardSelectedBg)
                        .border(1.dp, colors.border, RoundedCornerShape(50))
                        .clickable { onCycleDisplayMode() }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(trLang(lang, displayMode.labelId, displayMode.labelEn), color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.cardBg)
                    .border(1.dp, colors.border, RoundedCornerShape(50))
                    .clickable { onLoadLrcFile() }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = colors.accent, modifier = Modifier.size(13.dp))
                Text(".LRC", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.cardBg)
                    .border(1.dp, colors.border, RoundedCornerShape(50))
                    .clickable { onSearchOnline() }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = colors.accent, modifier = Modifier.size(13.dp))
                Text("LRCLIB", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            if (lyricsData.lines.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.accentSoftBg)
                        .border(1.dp, colors.accent.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .clickable { onOpenShareCard() }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = colors.accent, modifier = Modifier.size(13.dp))
                    Text(tr("Kartu", "Card"), color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // ID: Bar kontrol skala huruf (A- / % / A+) dan offset sinkronisasi waktu lirik (-0.5s / Reset / +0.5s)
        // EN: Font scale controls (A- / % / A+) and lyrics sync offset bar (-0.5s / Reset / +0.5s)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "A-",
                    color = colors.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.cardBg)
                        .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                        .clickable {
                            val next = (clampedScale - 0.1f).coerceIn(0.7f, 2.0f)
                            liveScale = next
                            onChangeFontScale(next)
                        }
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
                Text(
                    text = "${(clampedScale * 100f).roundToInt()}%",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        liveScale = 1.0f
                        onChangeFontScale(1.0f)
                    }
                )
                Text(
                    text = "A+",
                    color = colors.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.cardBg)
                        .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                        .clickable {
                            val next = (clampedScale + 0.1f).coerceIn(0.7f, 2.0f)
                            liveScale = next
                            onChangeFontScale(next)
                        }
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }

            Text(
                text = "•",
                color = colors.textMuted,
                fontSize = 10.sp
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "-0.5s",
                    color = colors.accent,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.cardBg)
                        .clickable { onAdjustOffset(lyricsOffsetSecs - 0.5f) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Text(
                    text = String.format("Sync %+.1fs", lyricsOffsetSecs),
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier.clickable { onAdjustOffset(0f) }
                )
                Text(
                    text = "+0.5s",
                    color = colors.accent,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.cardBg)
                        .clickable { onAdjustOffset(lyricsOffsetSecs + 0.5f) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        if (lyricsData.lines.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = tr(
                        "Belum ada lirik tertanam.\nTap '.LRC' atau 'LRCLIB' di atas untuk mencari lirik.",
                        "No embedded lyrics.\nTap '.LRC' or 'LRCLIB' above to load synced lyrics."
                    ),
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp
                )
            }
            return
        }

        // ID: Hitung posisi waktu terkoreksi offset, status intro, dan indeks baris lirik aktif saat ini
        // EN: Compute offset-adjusted playback position, intro phase state, and currently active lyric line index
        val adjustedPosMs = (positionMs + (lyricsOffsetSecs * 1000f).toLong()).coerceAtLeast(0L)
        val firstTs = remember(lyricsData) { lyricsData.lines.firstOrNull { it.timeMs != null }?.timeMs }
        val inIntro = lyricsData.isSynced && firstTs != null && adjustedPosMs.toULong() + 120u < firstTs

        val activeIndex = remember(lyricsData, adjustedPosMs) {
            if (!lyricsData.isSynced) -1
            else {
                var idx = -1
                for (i in lyricsData.lines.indices) {
                    val t = lyricsData.lines[i].timeMs ?: continue
                    if (adjustedPosMs.toULong() + 120u >= t) idx = i else break
                }
                idx
            }
        }

        val listState = rememberLazyListState()
        LaunchedEffect(activeIndex) {
            if (activeIndex >= 0) {
                listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
            }
        }

        if (inIntro) {
            IntroDotsIndicator(color = colors.accent)
        }

        // ID: Deteksi gestur pinch-to-zoom 2 jari untuk mengubah skala huruf lirik secara langsung dan simpan saat jari diangkat
        // EN: Detect 2-finger pinch-to-zoom gestures to scale lyrics font live and persist once pointers lift
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        var didPinch = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed >= 2) {
                                val zoom = event.calculateZoom()
                                if (zoom != 1f) {
                                    didPinch = true
                                    liveScale = (liveScale * zoom).coerceIn(0.7f, 2.0f)
                                    event.changes.forEach { it.consume() }
                                }
                            } else if (pressed == 0) {
                                if (didPinch) {
                                    onChangeFontScale(liveScale.coerceIn(0.7f, 2.0f))
                                }
                                break
                            }
                        }
                    }
                }
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy((12f * clampedScale).coerceIn(8f, 20f).dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
            ) {
                itemsIndexed(lyricsData.lines) { idx, line ->
                    val isActive = idx == activeIndex
                    val lineColor by animateColorAsState(
                        targetValue = if (isActive) colors.accent else colors.textSecondary.copy(alpha = 0.72f),
                        animationSpec = tween(280),
                        label = "lyricColor"
                    )
                    val romaji = remember(line.text, romajiEnabled) {
                        if (romajiEnabled) kanaToRomaji(line.text) else null
                    }
                    val translated = translatedLines.getOrNull(idx)?.takeIf { it.isNotBlank() }

                    val mainSizeSp = ((if (isActive) 19f else 15f) * clampedScale).sp
                    val romajiSizeSp = ((if (isActive) 13f else 11f) * clampedScale).sp
                    val transSizeSp = ((if (isActive) 14f else 12f) * clampedScale).sp

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = line.timeMs != null) {
                                line.timeMs?.let {
                                    val targetMs = (it.toLong() - (lyricsOffsetSecs * 1000f).toLong()).coerceAtLeast(0L)
                                    onSeek(targetMs)
                                }
                            }
                            .padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val mainText = if (translated != null && displayMode == LyricsDisplayMode.REPLACE) {
                            translated
                        } else {
                            line.text
                        }
                        Text(
                            text = mainText,
                            color = lineColor,
                            fontSize = mainSizeSp,
                            lineHeight = mainSizeSp * 1.28f,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                        )
                        if (romaji != null && (translated == null || displayMode == LyricsDisplayMode.DUAL_LINE)) {
                            Text(
                                text = romaji,
                                color = lineColor.copy(alpha = 0.72f),
                                fontSize = romajiSizeSp,
                                lineHeight = romajiSizeSp * 1.25f
                            )
                        }
                        if (translated != null && displayMode == LyricsDisplayMode.DUAL_LINE) {
                            Text(
                                text = translated,
                                color = if (isActive) colors.textPrimary else colors.textMuted,
                                fontSize = transSizeSp,
                                lineHeight = transSizeSp * 1.28f
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * [ID] Stage Equalizer & DSP Pro bergaya Poweramp dengan 2 sub-tab:
 * (0) Equalizer 10-band grafis dengan kurva respon real-time Rust (`computeEqCurve`), preset, impor AutoEq `.txt`, profil kustom, dan Preamp;
 * (1) Nada & DSP mencakup Boost Volume, Bass, Treble, Stereo Width, Crossfeed, Balance, Speed, Crossfade, Micro Fade-In, dan ReplayGain.
 * [EN] Poweramp-style Equalizer & DSP Pro stage split into 2 sub-tabs:
 * (0) 10-band graphic Equalizer with real-time Rust frequency response curve (`computeEqCurve`), presets, AutoEq `.txt` import, custom profiles, and Preamp;
 * (1) Tone & DSP covering Boost Volume, Bass, Treble, Stereo Width, Crossfeed, Balance, Speed, Crossfade, Micro Fade-In, and ReplayGain.
 */
@Composable
private fun EqualizerStage(
    sampleRateHz: Int,
    playbackSpeed: Float,
    crossfadeSecs: Float,
    microFadeIn: Boolean,
    customProfiles: List<CustomEqProfile>,
    activeAutoEqLabel: String? = null,
    autoSwitchEqEnabled: Boolean = false,
    activeDeviceName: String = "Speaker",
    onOpenAutoEqSettings: () -> Unit = {},
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetCrossfadeSecs: (Float) -> Unit,
    onToggleMicroFade: (Boolean) -> Unit,
    onSaveCustomProfile: (CustomEqProfile) -> Unit,
    onDeleteCustomProfile: (String) -> Unit,
    onDspChanged: (DspSettings) -> Unit
) {
    val colors = LocalRampColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf(getDspSettings()) }
    // ID: Segarkan fader EQ otomatis saat Auto-Switch EQ mengganti profil karena perubahan perangkat | EN: Automatically refresh EQ sliders when Auto-Switch EQ swaps profile on device change
    LaunchedEffect(activeAutoEqLabel) {
        settings = getDspSettings()
    }
    var showSaveProfileDialog by remember { mutableStateOf(false) }
    var profileNameInput by remember { mutableStateOf("") }
    var autoeqMessage by remember { mutableStateOf<String?>(null) }
    // ID: Sub-tab aktif EQ Pro: 0 = Equalizer 10-Band, 1 = Nada & DSP | EN: Active EQ Pro sub-tab: 0 = 10-Band Equalizer, 1 = Tone & DSP
    var eqSubTab by remember { mutableIntStateOf(0) }

    // ID: Hitung kurva respons frekuensi EQ (64 titik) dari Rust DSP pada sample rate aktif | EN: Compute 64-point EQ frequency response curve from Rust DSP at active sample rate
    val curveDb = remember(settings, sampleRateHz) {
        computeEqCurve(sampleRateHz.toUInt(), 64u)
    }

    /**
     * [ID] Menerapkan pengaturan DSP terbaru ke state lokal, mesin audio native Rust, dan persistensi pengguna.
     * [EN] Applies updated DSP settings to local state, the native Rust audio engine, and user persistence.
     */
    fun apply(updated: DspSettings) {
        settings = updated
        updateDspSettings(updated)
        onDspChanged(updated)
    }

    // ID: Launcher SAF untuk mengimpor file profil AutoEq (.txt) dan mem-parsing band/preamp via Rust | EN: SAF launcher to import an AutoEq (.txt) profile and parse bands/preamp via Rust
    val autoeqLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
            }
            if (raw != null) {
                val parsed = parseAutoeqTxt(raw)
                if (parsed != null) {
                    apply(
                        settings.copy(
                            enabled = true,
                            preset = EqPreset.CUSTOM,
                            bandsDb = parsed.bandsDb,
                            preampDb = parsed.preampDb ?: settings.preampDb
                        )
                    )
                    autoeqMessage = "AutoEq imported!"
                } else {
                    autoeqMessage = "Unsupported AutoEq format"
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "RAMP 10-Band DSP Pro",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (settings.enabled) "ON" else "OFF",
                    color = if (settings.enabled) colors.accent else colors.textMuted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = settings.enabled,
                    onCheckedChange = { apply(settings.copy(enabled = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                )
            }
        }

        // ID: Bilah status & pintasan cepat Auto-Switch EQ per Perangkat Output | EN: Quick Auto-Switch EQ per Output Device status & shortcut bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (autoSwitchEqEnabled) colors.accentSoftBg else colors.cardBg)
                .border(1.dp, if (autoSwitchEqEnabled) colors.accent.copy(alpha = 0.55f) else colors.border, RoundedCornerShape(10.dp))
                .clickable { onOpenAutoEqSettings() }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = if (autoSwitchEqEnabled) colors.accent else colors.textSecondary, modifier = Modifier.size(16.dp))
                Text(
                    text = activeAutoEqLabel ?: if (autoSwitchEqEnabled) {
                        "${tr("Auto-EQ Aktif", "Auto-EQ Active")} • $activeDeviceName"
                    } else {
                        tr("Auto-Switch EQ per Perangkat ($activeDeviceName)", "Auto-Switch EQ by Device ($activeDeviceName)")
                    },
                    color = if (autoSwitchEqEnabled) colors.accent else colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = tr("Atur", "Setup"),
                color = colors.accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // ID: Pengalih 2 sub-tab bergaya Poweramp: Equalizer 10-Band vs Nada & DSP
        // EN: Poweramp-style 2-tab sub-switcher: 10-Band Equalizer vs Tone & DSP
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.panelBg)
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(tr("Equalizer (10-Band)", "Equalizer (10-Band)"), tr("Nada & DSP", "Tone & DSP")).forEachIndexed { idx, label ->
                val sel = eqSubTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (sel) colors.accent else Color.Transparent)
                        .clickable { eqSubTab = idx }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (sel) colors.onAccent else colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold
                    )
                }
            }
        }

        if (eqSubTab == 0) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.panelBg,
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                val midY = size.height / 2f
                drawLine(
                    color = colors.border,
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 1.dp.toPx()
                )
                if (curveDb.size >= 2) {
                    val path = Path()
                    val stepX = size.width / (curveDb.size - 1)
                    curveDb.forEachIndexed { i, db ->
                        val norm = (db / 18f).coerceIn(-1f, 1f)
                        val x = i * stepX
                        val y = midY - norm * (size.height * 0.44f)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = if (settings.enabled) colors.accent else colors.textMuted,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EQ_PRESETS.forEach { (preset, label) ->
                val selected = settings.preset == preset
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) colors.accent else colors.cardBg)
                        .border(1.dp, if (selected) Color.Transparent else colors.border, RoundedCornerShape(50))
                        .clickable {
                            val gains = getEqPresetGains(preset)
                            apply(settings.copy(enabled = true, preset = preset, bandsDb = gains))
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label,
                        color = if (selected) colors.onAccent else colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // ID: Bar aksi profil kustom dan impor profil AutoEq (.txt)
        // EN: Custom EQ profile chips and AutoEq (.txt) import action bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.accentSoftBg)
                    .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .clickable { autoeqLauncher.launch(arrayOf("text/*", "*/*")) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("AutoEq .txt", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.accentSoftBg)
                    .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .clickable { showSaveProfileDialog = true }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(tr("Simpan", "Save Profile"), color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            customProfiles.forEach { prof ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.cardBg)
                        .border(1.dp, colors.border, RoundedCornerShape(50))
                        .clickable {
                            apply(
                                settings.copy(
                                    enabled = true,
                                    preset = EqPreset.CUSTOM,
                                    bandsDb = prof.bandsDb,
                                    preampDb = prof.preampDb,
                                    bassDb = prof.bassDb,
                                    trebleDb = prof.trebleDb
                                )
                            )
                        }
                        .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
                ) {
                    Text(prof.name, color = colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Delete profile",
                        tint = colors.textMuted,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable { onDeleteCustomProfile(prof.id) }
                    )
                }
            }
        }

        autoeqMessage?.let { msg ->
            Text(msg, color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.panelBg,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
        ) {
            BoxWithConstraints(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                val perBandWidth = (maxWidth / 10f).coerceAtLeast(31.dp)
                val needsScroll = perBandWidth * 10 > maxWidth
                val rowMod = if (needsScroll) {
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                } else {
                    Modifier.fillMaxWidth()
                }
                Row(
                    modifier = rowMod,
                    horizontalArrangement = if (needsScroll) Arrangement.spacedBy(2.dp) else Arrangement.SpaceEvenly
                ) {
                    EQ_BAND_LABELS.forEachIndexed { idx, label ->
                        val db = settings.bandsDb.getOrElse(idx) { 0f }
                        VerticalEqBandFader(
                            label = label,
                            db = db,
                            enabled = settings.enabled,
                            bandWidth = perBandWidth,
                            onChange = { newVal ->
                                val newBands = settings.bandsDb.toMutableList()
                                while (newBands.size < 10) newBands.add(0f)
                                newBands[idx] = newVal
                                apply(
                                    settings.copy(
                                        enabled = true,
                                        preset = EqPreset.CUSTOM,
                                        bandsDb = newBands
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.panelBg,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                DspSliderRow("Preamp", settings.preampDb, -12f..12f, String.format("%+.1f dB", settings.preampDb)) {
                    apply(settings.copy(preampDb = it))
                }
            }
        }
        } else {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.panelBg,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DspSliderRow("Boost Vol", settings.softwareVolume, 0f..1.5f, "${(settings.softwareVolume * 100).toInt()}%") {
                    apply(settings.copy(softwareVolume = it))
                }
                DspSliderRow("Bass", settings.bassDb, -12f..12f, String.format("%+.1f dB", settings.bassDb)) {
                    apply(settings.copy(enabled = true, bassDb = it))
                }
                DspSliderRow("Treble", settings.trebleDb, -12f..12f, String.format("%+.1f dB", settings.trebleDb)) {
                    apply(settings.copy(enabled = true, trebleDb = it))
                }
                DspSliderRow("Width", settings.stereoWidth, 0f..2f, "${(settings.stereoWidth * 100).toInt()}%") {
                    apply(settings.copy(stereoWidth = it))
                }
                DspSliderRow("Crossfeed", settings.crossfeed, 0f..1f, "${(settings.crossfeed * 100).toInt()}%") {
                    apply(settings.copy(crossfeed = it))
                }
                val balLabel = when {
                    settings.balance < -0.05f -> "L ${(-settings.balance * 100).toInt()}%"
                    settings.balance > 0.05f -> "R ${(settings.balance * 100).toInt()}%"
                    else -> "Center"
                }
                DspSliderRow("Balance", settings.balance, -1f..1f, balLabel) {
                    apply(settings.copy(balance = it))
                }
                DspSliderRow("Speed", playbackSpeed, 0.5f..2.0f, String.format("%.2fx", playbackSpeed)) {
                    onSetPlaybackSpeed(it)
                }
                DspSliderRow("Crossfade", crossfadeSecs, 0f..12f, "${crossfadeSecs.toInt()}s") {
                    onSetCrossfadeSecs(it)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr("Micro Fade-In (Anti-Pop)", "Micro Fade-In (Anti-Pop)"), color = colors.textSecondary, fontSize = 12.sp)
                    Switch(
                        checked = microFadeIn,
                        onCheckedChange = onToggleMicroFade,
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("ReplayGain", color = colors.textSecondary, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            ReplayGainMode.OFF to "Off",
                            ReplayGainMode.TRACK to "Track",
                            ReplayGainMode.ALBUM to "Album"
                        ).forEach { (mode, lbl) ->
                            val sel = settings.replayGain == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) colors.accent else colors.cardBg)
                                    .clickable { apply(settings.copy(replayGain = mode)) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (sel) colors.onAccent else colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showSaveProfileDialog) {
        AlertDialog(
            onDismissRequest = { showSaveProfileDialog = false },
            containerColor = colors.panelBg,
            title = { Text(tr("Simpan Profil EQ", "Save EQ Profile"), color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = profileNameInput,
                    onValueChange = { profileNameInput = it },
                    placeholder = { Text("e.g. IEM Reference") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    enabled = profileNameInput.isNotBlank(),
                    onClick = {
                        onSaveCustomProfile(
                            CustomEqProfile(
                                id = UUID.randomUUID().toString(),
                                name = profileNameInput.trim(),
                                bandsDb = settings.bandsDb,
                                preampDb = settings.preampDb,
                                bassDb = settings.bassDb,
                                trebleDb = settings.trebleDb
                            )
                        )
                        profileNameInput = ""
                        showSaveProfileDialog = false
                    }
                ) {
                    Text(tr("Simpan", "Save"), color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveProfileDialog = false }) {
                    Text(tr("Batal", "Cancel"), color = colors.textSecondary)
                }
            }
        )
    }
}

/**
 * [ID] Fader vertikal interaktif untuk 1 band EQ (-12 dB hingga +12 dB, resolusi 0.5 dB)
 * dengan dukungan tap, drag vertikal, dan ketuk ganda untuk reset cepat ke 0 dB.
 * [EN] Interactive vertical fader for a single EQ band (-12 dB to +12 dB in 0.5 dB steps)
 * supporting tap, vertical drag, and double-tap to quickly reset to 0 dB.
 */
@Composable
private fun VerticalEqBandFader(
    label: String,
    db: Float,
    enabled: Boolean,
    bandWidth: androidx.compose.ui.unit.Dp,
    onChange: (Float) -> Unit
) {
    val colors = LocalRampColors.current
    var trackHeightPx by remember { mutableIntStateOf(1) }
    val clamped = db.coerceIn(-12f, 12f)
    val norm = (clamped + 12f) / 24f

    Column(
        modifier = Modifier.width(bandWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = String.format("%+.0f", clamped),
            color = if (enabled && clamped.absoluteValue >= 0.3f) colors.accent else colors.textMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .width(bandWidth)
                .height(142.dp)
                .onSizeChanged { if (it.height > 0) trackHeightPx = it.height }
                .pointerInput(label) {
                    detectTapGestures(
                        onDoubleTap = { onChange(0f) },
                        onTap = { off ->
                            val frac = 1f - (off.y / trackHeightPx.toFloat()).coerceIn(0f, 1f)
                            val targetDb = ((frac * 24f) - 12f).coerceIn(-12f, 12f)
                            onChange((targetDb * 2f).roundToInt() / 2f)
                        }
                    )
                }
                .pointerInput(label) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val frac = 1f - (change.position.y / trackHeightPx.toFloat()).coerceIn(0f, 1f)
                        val targetDb = ((frac * 24f) - 12f).coerceIn(-12f, 12f)
                        onChange((targetDb * 2f).roundToInt() / 2f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // ID: Gambar lintasan fader vertikal, garis tengah 0 dB, segmen boost/cut aktif, dan knob thumb
            // EN: Render vertical fader track, 0 dB center tick, active boost/cut segment, and thumb knob
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val topPad = 8.dp.toPx()
                val usableH = (size.height - topPad * 2f).coerceAtLeast(10f)
                val midY = topPad + usableH / 2f
                val thumbY = topPad + usableH * (1f - norm)
                val trackW = 4.dp.toPx()

                // ID: Latar belakang lintasan fader | EN: Fader track background
                drawLine(
                    color = colors.trackInactive,
                    start = Offset(cx, topPad),
                    end = Offset(cx, topPad + usableH),
                    strokeWidth = trackW,
                    cap = StrokeCap.Round
                )
                // ID: Penanda titik tengah 0 dB | EN: Zero-dB center tick mark
                drawLine(
                    color = colors.border,
                    start = Offset(cx - 7.dp.toPx(), midY),
                    end = Offset(cx + 7.dp.toPx(), midY),
                    strokeWidth = 1.dp.toPx()
                )
                // ID: Segmen aktif boost/cut dari garis tengah 0 dB | EN: Active boost/cut segment extending from 0 dB
                val activeColor = if (enabled) colors.accent else colors.textMuted
                drawLine(
                    color = activeColor,
                    start = Offset(cx, midY),
                    end = Offset(cx, thumbY),
                    strokeWidth = trackW,
                    cap = StrokeCap.Round
                )
                // ID: Knob geser fader | EN: Fader thumb knob
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(cx - 9.dp.toPx(), thumbY - 5.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(18.dp.toPx(), 10.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(cx - 7.dp.toPx(), thumbY - 3.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(14.dp.toPx(), 6.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * [ID] Baris slider parameter DSP standar dengan label kiri, slider di tengah, dan nilai terformat di kanan.
 * [EN] Standard DSP parameter slider row with left label, center slider, and right-aligned formatted value.
 */
@Composable
private fun DspSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    formattedValue: String,
    onValueChange: (Float) -> Unit
) {
    val colors = LocalRampColors.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = colors.textSecondary, fontSize = 11.sp, modifier = Modifier.width(64.dp))
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.trackInactive
            ),
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
        )
        Text(
            text = formattedValue,
            color = colors.textPrimary,
            fontSize = 11.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(52.dp)
        )
    }
}

/**
 * [ID] Membuat bitmap latar belakang ambient yang diburamkan dengan mengecilkan gambar ke 48x48 piksel
 * lalu menerapkan separable box blur (horizontal + vertikal) sebanyak 3 pass secara efisien di CPU.
 * [EN] Generates a softly blurred ambient backdrop bitmap by downscaling to 48x48 pixels
 * and applying 3 passes of separable horizontal/vertical box blur efficiently on CPU.
 */
private fun createAmbientBlurredBitmap(src: Bitmap): Bitmap? {
    return try {
        // ID: Kecilkan resolusi ke 48x48 agar 3-pass box blur radius 5 sangat ringan | EN: Downscale to 48x48 so 3-pass radius-5 box blur runs fast
        val w = 48
        val h = 48
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val n = w * h
        val pix = IntArray(n)
        small.getPixels(pix, 0, w, 0, 0, w, h)
        if (small != src) small.recycle()
        val tmp = IntArray(n)
        val radius = 5
        val div = radius * 2 + 1
        repeat(3) {
            for (y in 0 until h) {
                val rowOff = y * w
                for (x in 0 until w) {
                    var r = 0
                    var g = 0
                    var b = 0
                    for (k in -radius..radius) {
                        val cx = (x + k).coerceIn(0, w - 1)
                        val c = pix[rowOff + cx]
                        r += (c shr 16) and 0xFF
                        g += (c shr 8) and 0xFF
                        b += c and 0xFF
                    }
                    tmp[rowOff + x] = (0xFF shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
                }
            }
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var r = 0
                    var g = 0
                    var b = 0
                    for (k in -radius..radius) {
                        val cy = (y + k).coerceIn(0, h - 1)
                        val c = tmp[cy * w + x]
                        r += (c shr 16) and 0xFF
                        g += (c shr 8) and 0xFF
                        b += c and 0xFF
                    }
                    pix[y * w + x] = (0xFF shl 24) or ((r / div) shl 16) or ((g / div) shl 8) or (b / div)
                }
            }
        }
        Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    } catch (_: Exception) {
        null
    }
}

/**
 * [ID] Mengekstrak warna aksen dominan dari bitmap sampul melalui sampling grid 16x16
 * dengan menyaring piksel yang terlalu gelap, terlalu putih, atau bersaturasi rendah.
 * [EN] Extracts a dominant accent color from cover art via 16x16 grid sampling,
 * filtering out overly dark, near-white, and low-saturation pixels.
 */
private fun extractDominantColor(bitmap: Bitmap): Color? {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return null
    val stepX = (w / 16).coerceAtLeast(1)
    val stepY = (h / 16).coerceAtLeast(1)
    var sumR = 0L
    var sumG = 0L
    var sumB = 0L
    var count = 0L

    var y = 0
    while (y < h) {
        var x = 0
        while (x < w) {
            val pixel = bitmap.getPixel(x, y)
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val sat = if (maxC == 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()
            if (maxC > 36 && minC < 235 && sat > 0.18f) {
                sumR += r
                sumG += g
                sumB += b
                count++
            }
            x += stepX
        }
        y += stepY
    }
    if (count == 0L) return null
    return Color(
        red = (sumR / count).toInt().coerceIn(0, 255),
        green = (sumG / count).toInt().coerceIn(0, 255),
        blue = (sumB / count).toInt().coerceIn(0, 255)
    )
}

/**
 * [ID] Dialog pencarian sampul album online via iTunes API untuk mengganti artwork lagu secara kustom.
 * [EN] Online cover art search dialog powered by iTunes API for applying custom artwork to tracks.
 */
@Composable
internal fun OnlineCoverDialog(
    initialQuery: String,
    onDismiss: () -> Unit,
    onSelectCover: (ByteArray) -> Unit
) {
    val colors = LocalRampColors.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialQuery) }
    var isLoading by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<OnlineCoverCandidate>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.45f).dp.coerceIn(130.dp, 260.dp)

    fun search() {
        isLoading = true
        errorMsg = null
        scope.launch {
            val res = OnlineServices.searchItunesCovers(query)
            isLoading = false
            res.onSuccess { results = it }.onFailure { errorMsg = it.message }
        }
    }
    LaunchedEffect(Unit) { search() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = { Text(tr("Cari Cover Online", "Search Cover Art"), color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = { search() }, colors = ButtonDefaults.buttonColors(containerColor = colors.accent)) {
                        Text("Go", color = colors.onAccent)
                    }
                }
                when {
                    isLoading -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                    errorMsg != null -> Text(errorMsg!!, color = Color(0xFFFF5A79), fontSize = 12.sp)
                    else -> LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.heightIn(max = dialogMaxH),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(results) { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.cardBg,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clickable { onSelectCover(item.bytes) }
                            ) {
                                Image(
                                    bitmap = item.preview,
                                    contentDescription = item.album,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Tutup", "Close"), color = colors.textSecondary) }
        }
    )
}

/**
 * [ID] Dialog pencarian metadata lagu online via iTunes API untuk memperbarui tag judul, artis, album, genre, dan tahun.
 * [EN] Online track metadata lookup dialog via iTunes API to override title, artist, album, genre, and release year tags.
 */
@Composable
internal fun OnlineMetadataDialog(
    initialQuery: String,
    onDismiss: () -> Unit,
    onSelectMetadata: (OnlineMetadataCandidate) -> Unit
) {
    val colors = LocalRampColors.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialQuery) }
    var isLoading by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<OnlineMetadataCandidate>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.45f).dp.coerceIn(120.dp, 240.dp)

    fun search() {
        isLoading = true
        errorMsg = null
        scope.launch {
            val res = OnlineServices.searchItunesMetadata(query)
            isLoading = false
            res.onSuccess { results = it }.onFailure { errorMsg = it.message }
        }
    }
    LaunchedEffect(Unit) { search() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = { Text(tr("Cari Metadata Online", "Online Tag Lookup"), color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = { search() }, colors = ButtonDefaults.buttonColors(containerColor = colors.accent)) {
                        Text("Go", color = colors.onAccent)
                    }
                }
                when {
                    isLoading -> Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                    errorMsg != null -> Text(errorMsg!!, color = Color(0xFFFF5A79), fontSize = 12.sp)
                    else -> LazyColumn(modifier = Modifier.heightIn(max = dialogMaxH), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(results) { _, m ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.cardBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectMetadata(m) }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(m.title, color = colors.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${m.artist} • ${m.album}", color = colors.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${m.genre} ${m.year ?: ""}", color = colors.textMuted, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Tutup", "Close"), color = colors.textSecondary) }
        }
    )
}

/**
 * [ID] Dialog pengelola antrean putar interaktif (Up Next): mendukung lompat lagu, ubah urutan
 * naik/turun, hapus item dari antrean, dan menyimpan antrean aktif menjadi playlist baru.
 * [EN] Interactive Play Queue manager dialog (Up Next): supports jumping to tracks, moving items
 * up/down, removing tracks, and saving the current queue as a new playlist.
 */
@Composable
private fun QueueDialog(
    queue: List<TrackMetadata>,
    currentIndex: Int,
    onDismiss: () -> Unit,
    onSelectIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onSaveAsPlaylist: (String) -> Unit
) {
    val colors = LocalRampColors.current
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.55f).dp.coerceIn(150.dp, 360.dp)
    var showSavePrompt by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${tr("Antrean", "Up Next")} (${queue.size})", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                if (queue.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.accentSoftBg)
                            .border(1.dp, colors.accent.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .clickable { showSavePrompt = true }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                        Text(tr("Simpan", "Save"), color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showSavePrompt) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = playlistName,
                            onValueChange = { playlistName = it },
                            placeholder = { Text(tr("Nama playlist baru...", "New playlist name..."), fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            enabled = playlistName.isNotBlank(),
                            onClick = {
                                onSaveAsPlaylist(playlistName.trim())
                                playlistName = ""
                                showSavePrompt = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                        ) {
                            Text("OK", color = colors.onAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.heightIn(max = dialogMaxH),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(queue) { idx, t ->
                        val isCur = idx == currentIndex
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isCur) colors.accentSoftBg else colors.cardBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (isCur) colors.accent.copy(alpha = 0.6f) else colors.border, RoundedCornerShape(10.dp))
                                .clickable { onSelectIndex(idx) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}. ${t.title}",
                                        color = if (isCur) colors.accent else colors.textPrimary,
                                        fontWeight = if (isCur) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = t.artist,
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveItem(idx, idx - 1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", tint = if (idx > 0) colors.textSecondary else colors.textMuted.copy(alpha = 0.3f), modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onMoveItem(idx, idx + 1) },
                                    enabled = idx < queue.lastIndex,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", tint = if (idx < queue.lastIndex) colors.textSecondary else colors.textMuted.copy(alpha = 0.3f), modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onRemoveItem(idx) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color(0xFFFF5A79), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Tutup", "Close"), color = colors.accent) }
        }
    )
}

/**
 * [ID] Dialog pemilih 1–5 baris lirik untuk diekspor menjadi kartu poster PNG estetik.
 * [EN] Picker dialog selecting 1–5 lyric lines to export as an aesthetic PNG poster card.
 */
@Composable
private fun ShareLyricCardDialog(
    track: TrackMetadata,
    lines: List<String>,
    onDismiss: () -> Unit,
    onShare: (List<String>) -> Unit
) {
    val colors = LocalRampColors.current
    var selectedIndices by remember(lines) {
        mutableStateOf(lines.indices.take(3).toSet())
    }
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.52f).dp.coerceIn(160.dp, 360.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = {
            Column {
                Text(tr("Bagikan Kartu Lirik (PNG)", "Share Lyric Card (PNG)"), color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("${track.title} • ${selectedIndices.size}/5 ${tr("baris dipilih", "lines selected")}", color = colors.accent, fontSize = 11.sp)
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = dialogMaxH),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                itemsIndexed(lines) { idx, txt ->
                    val isSel = idx in selectedIndices
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSel) colors.accentSoftBg else colors.cardBg)
                            .border(1.dp, if (isSel) colors.accent else colors.border, RoundedCornerShape(10.dp))
                            .clickable {
                                selectedIndices = if (isSel) {
                                    selectedIndices - idx
                                } else if (selectedIndices.size < 5) {
                                    selectedIndices + idx
                                } else selectedIndices
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (isSel) colors.accent else Color.Transparent)
                                .border(1.dp, if (isSel) colors.accent else colors.textMuted, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSel) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(12.dp))
                        }
                        Text(txt, color = if (isSel) colors.textPrimary else colors.textSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedIndices.isNotEmpty(),
                onClick = {
                    val ordered = selectedIndices.sorted().mapNotNull { lines.getOrNull(it) }
                    onShare(ordered)
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(tr("Bagikan PNG", "Share PNG"), color = colors.onAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Batal", "Cancel"), color = colors.textSecondary) }
        }
    )
}

/**
 * [ID] Dialog pemilih durasi Timer Tidur (Mati, 15m, 30m, 45m, 60m).
 * [EN] Sleep Timer duration picker dialog (Off, 15m, 30m, 45m, 60m).
 */
@Composable
private fun SleepTimerDialog(
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit
) {
    val colors = LocalRampColors.current
    val options = listOf(0 to tr("Mati", "Off"), 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m")
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.55f).dp.coerceIn(140.dp, 300.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = { Text(tr("Timer Tidur", "Sleep Timer"), color = colors.textPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogMaxH)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (mins, label) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.cardBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectMinutes(mins) }
                    ) {
                        Text(
                            text = label,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(12.dp),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Batal", "Cancel"), color = colors.textSecondary) }
        }
    )
}

/**
 * [ID] Dialog pencarian lirik tersinkronisasi/polos online melalui layanan LRCLIB.
 * [EN] Online synced/plain lyrics search dialog querying LRCLIB.
 */
@Composable
private fun OnlineLyricsDialog(
    initialQuery: String,
    onDismiss: () -> Unit,
    onSelectCandidate: (OnlineLrcCandidate) -> Unit
) {
    val colors = LocalRampColors.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialQuery) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<OnlineLrcCandidate>>(emptyList()) }
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.45f).dp.coerceIn(120.dp, 240.dp)

    fun doSearch() {
        isLoading = true
        errorMsg = null
        scope.launch {
            val res = OnlineLyricsLookup.searchLrclib(query)
            isLoading = false
            res.onSuccess { results = it }.onFailure { errorMsg = it.message ?: "Search failed" }
        }
    }

    LaunchedEffect(Unit) { doSearch() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = { Text("LRCLIB Online Lyrics", color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { doSearch() },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                    ) {
                        Text("Go", color = colors.onAccent)
                    }
                }
                when {
                    isLoading -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                    errorMsg != null -> Text(errorMsg!!, color = Color(0xFFFF5A79), fontSize = 12.sp)
                    results.isEmpty() -> Text("No lyrics found on LRCLIB.", color = colors.textSecondary, fontSize = 12.sp)
                    else -> LazyColumn(
                        modifier = Modifier.heightIn(max = dialogMaxH),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(results) { _, cand ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.cardBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectCandidate(cand) }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "${cand.trackName} (${if (cand.isSynced) "Synced" else "Plain"})",
                                        color = if (cand.isSynced) colors.accent else colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${cand.artistName} • ${cand.albumName}",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Tutup", "Close"), color = colors.textSecondary) }
        }
    )
}
