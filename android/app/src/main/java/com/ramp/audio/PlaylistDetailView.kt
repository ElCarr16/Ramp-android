package com.ramp.audio

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import uniffi.ramp_core.TrackMetadata

/**
 * [ID] Layar detail playlist yang menampilkan daftar lagu, pencarian dalam playlist, mode multi-pilih
 * (termasuk seleksi rentang), pengurutan ulang drag-to-reorder multi-item dengan auto-scroll tepi,
 * bilah aksi mengambang, serta dialog ubah nama, tambah batch, info/tag lagu, dan sampul album.
 * [EN] Playlist detail screen displaying track list, in-playlist search, multi-select mode
 * (including range selection), multi-item drag-to-reorder with edge auto-scroll,
 * floating action bar, and dialogs for rename, batch add, track info/tags, and album art.
 */
@Composable
fun PlaylistDetailView(
    playlist: UserPlaylist,
    allTracks: List<TrackMetadata>,
    currentPlayingUri: String?,
    isPlayingNow: Boolean,
    coverRefreshKey: Int,
    allPlaylists: List<UserPlaylist>,
    onBack: () -> Unit,
    onPlayTracks: (List<TrackMetadata>, Int) -> Unit,
    onShufflePlay: (List<TrackMetadata>) -> Unit,
    onEnqueueTracks: (List<TrackMetadata>) -> Unit,
    onPlayNextTracks: (List<TrackMetadata>) -> Unit,
    onReorderPlaylist: (List<String>) -> Unit,
    onRemoveFromPlaylist: (Set<String>) -> Unit,
    onAddSelectedToPlaylist: (String, List<String>) -> Unit,
    onCreatePlaylistWithTracks: (String, List<String>) -> Unit,
    onRenamePlaylist: (String) -> Unit,
    onExportPlaylist: () -> Unit,
    onApplyCustomCover: (List<TrackMetadata>, ByteArray) -> Unit,
    onApplyMetadataOverride: (String, TrackMetadataOverride) -> Unit,
    onStatusBanner: (String) -> Unit
) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // ID: Peta lookup cepat URI -> TrackMetadata dan salinan urutan lokal yang dapat diubah saat drag | EN: Fast URI -> TrackMetadata lookup map and local mutable order updated during drag
    val trackMap = remember(allTracks) { allTracks.associateBy { it.uri } }
    var orderedTracks by remember(playlist.id, playlist.trackUris, trackMap) {
        mutableStateOf(playlist.trackUris.mapNotNull { trackMap[it] })
    }
    val latestOrderedTracks by rememberUpdatedState(orderedTracks)

    // ID: State pencarian dan mode multi-pilih per playlist | EN: Per-playlist search and multi-selection state
    var showSearch by remember(playlist.id) { mutableStateOf(false) }
    var searchQuery by remember(playlist.id) { mutableStateOf("") }
    var selectionMode by remember(playlist.id) { mutableStateOf(false) }
    var selectedUris by remember(playlist.id) { mutableStateOf<Set<String>>(emptySet()) }
    val latestSelectedUris by rememberUpdatedState(selectedUris)

    // ID: State visibilitas dialog aksi playlist dan metadata lagu | EN: Visibility state for playlist and track metadata action dialogs
    var showRenameDialog by remember { mutableStateOf(false) }
    var showAddBatchDialog by remember { mutableStateOf(false) }
    var showInfoTrack by remember { mutableStateOf<TrackMetadata?>(null) }
    var showCoverTargetTracks by remember { mutableStateOf<List<TrackMetadata>?>(null) }

    // ID: Filter daftar lagu berdasarkan kata kunci judul, artis, atau album | EN: Filter track list by title, artist, or album query
    val displayedTracks = remember(orderedTracks, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) orderedTracks
        else orderedTracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }

    val totalDurationMs = remember(orderedTracks) { orderedTracks.sumOf { it.durationMs.toLong() } }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val itemSpacingPx = with(density) { 6.dp.toPx() }

    // ID: State engine drag-to-reorder (item aktif, indeks saat ini, offset Y, tinggi item dalam piksel) | EN: Drag-to-reorder engine state (active item key, current index, Y offset, item height in px)
    var draggedKey by remember { mutableStateOf<String?>(null) }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }
    var draggedItemHeightPx by remember { mutableFloatStateOf(160f) }

    /**
     * [ID] Menukar posisi item yang sedang diseret secara bertahap ketika perpindahan vertikal
     * melewati ambang 55% dari tinggi item + jarak antar item, disertai umpan balik haptik.
     * [EN] Incrementally swaps the dragged item position whenever vertical displacement
     * exceeds 55% of item height + spacing, triggering haptic feedback on each swap.
     */
    fun performSwapIfNeeded() {
        val stepPx = (draggedItemHeightPx + itemSpacingPx).coerceAtLeast(72f)
        var curIdx = draggedIndex
        if (curIdx < 0) return
        var list = latestOrderedTracks
        var changed = false

        while (dragDeltaY > stepPx * 0.55f && curIdx < list.lastIndex) {
            val mut = list.toMutableList()
            mut.add(curIdx + 1, mut.removeAt(curIdx))
            list = mut
            curIdx += 1
            dragDeltaY -= stepPx
            changed = true
        }
        while (dragDeltaY < -stepPx * 0.55f && curIdx > 0) {
            val mut = list.toMutableList()
            mut.add(curIdx - 1, mut.removeAt(curIdx))
            list = mut
            curIdx -= 1
            dragDeltaY += stepPx
            changed = true
        }
        if (changed) {
            draggedIndex = curIdx
            orderedTracks = list
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    /**
     * [ID] Menyelesaikan proses drag, menyatukan seluruh item terpilih pada titik jatuh bila
     * menyeret bagian dari multi-pilihan, mereset state drag, dan menyimpan urutan baru playlist.
     * [EN] Finalizes the drag gesture, groups all selected tracks at the drop index when dragging
     * part of a multi-selection, resets drag state, and persists the updated playlist order.
     */
    fun finishDrag() {
        val key = draggedKey ?: return
        val dropIdx = draggedIndex
        var finalList = latestOrderedTracks
        val sel = latestSelectedUris

        // ID: Jika menyeret salah satu dari beberapa lagu terpilih, kumpulkan seluruh blok terpilih di posisi jatuh | EN: If dragging one of multiple selected tracks, group all selected tracks cleanly at the drop spot
        if (key in sel && sel.size > 1 && dropIdx in finalList.indices) {
            val selectedBlock = finalList.filter { it.uri in sel }
            val unselectedBefore = finalList.take(dropIdx).count { it.uri !in sel }
            val remaining = finalList.filterNot { it.uri in sel }.toMutableList()
            val insertAt = unselectedBefore.coerceIn(0, remaining.size)
            remaining.addAll(insertAt, selectedBlock)
            finalList = remaining
            orderedTracks = finalList
        }

        draggedKey = null
        draggedIndex = -1
        dragDeltaY = 0f
        onReorderPlaylist(finalList.map { it.uri })
    }

    // ID: Auto-scroll tepi yang halus (~60fps) saat item yang diseret berada dalam zona 64px dari tepi atas/bawah | EN: Smooth continuous edge auto-scroll (~60fps) while holding a dragged item within 64px of top/bottom edges
    LaunchedEffect(draggedKey) {
        val activeKey = draggedKey ?: return@LaunchedEffect
        while (isActive && draggedKey == activeKey) {
            val info = listState.layoutInfo.visibleItemsInfo.find { it.key == activeKey }
            if (info != null) {
                val viewportEnd = listState.layoutInfo.viewportEndOffset.toFloat()
                val curTop = info.offset + dragDeltaY
                val curBot = curTop + info.size
                val scrollStep = when {
                    curTop < 64f -> -16f
                    curBot > viewportEnd - 64f -> 16f
                    else -> 0f
                }
                if (scrollStep != 0f) {
                    val consumed = listState.scrollBy(scrollStep)
                    if (consumed != 0f) {
                        dragDeltaY += consumed
                        performSwapIfNeeded()
                    }
                }
            }
            delay(16L)
        }
    }

    // ID: Tombol kembali sistem menutup mode seleksi lebih dulu sebelum keluar dari detail playlist | EN: System back button exits selection mode first before navigating back from playlist detail
    BackHandler {
        if (selectionMode) {
            selectionMode = false
            selectedUris = emptySet()
        } else {
            onBack()
        }
    }

    /**
     * [ID] Mengaktifkan atau membatalkan pilihan satu lagu berdasarkan URI dengan umpan balik haptik.
     * [EN] Toggles selection state for a single track URI with haptic feedback.
     */
    fun toggleUri(uri: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        selectedUris = if (uri in selectedUris) selectedUris - uri else selectedUris + uri
    }

    /**
     * [ID] Memilih seluruh lagu yang sedang tampil atau mengosongkan pilihan jika semua sudah terpilih.
     * [EN] Selects all currently displayed tracks, or clears selection if all are already selected.
     */
    fun selectAllOrClear() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val visibleUris = displayedTracks.map { it.uri }.toSet()
        selectedUris = if (visibleUris.isNotEmpty() && selectedUris.containsAll(visibleUris)) {
            emptySet()
        } else {
            visibleUris
        }
    }

    /**
     * [ID] Memilih seluruh rentang lagu secara inklusif antara indeks terpilih pertama dan terakhir.
     * [EN] Inclusively selects the contiguous track range between the first and last selected indices.
     */
    fun selectRange() {
        val indices = displayedTracks.mapIndexedNotNull { idx, t -> if (t.uri in selectedUris) idx else null }
        if (indices.size < 2) {
            onStatusBanner(trLang(lang, "Pilih minimal 2 lagu untuk rentang", "Select at least 2 tracks for range"))
            return
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val lo = indices.first()
        val hi = indices.last()
        selectedUris = selectedUris + displayedTracks.subList(lo, hi + 1).map { it.uri }
    }

    /**
     * [ID] Mengembalikan daftar lagu yang terpilih sesuai urutan tampilan saat ini.
     * [EN] Returns selected tracks preserving the current displayed order.
     */
    fun getSelectedTracks(): List<TrackMetadata> {
        return displayedTracks.filter { it.uri in selectedUris }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        val hPad = if (isLandscape) 12.dp else 16.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // ID: Header detail playlist bergaya Poweramp (judul, jumlah lagu, durasi total, ubah nama, ekspor) | EN: Poweramp-style Playlist Detail Header (title, track count, total duration, rename, export)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = if (isLandscape) 4.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (selectionMode) {
                                selectionMode = false
                                selectedUris = emptySet()
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            color = colors.textPrimary,
                            fontSize = if (isLandscape) 16.sp else 19.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = if (isLandscape) 1 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "♫ ${orderedTracks.size}  |  ${formatPlaylistDuration(totalDurationMs)}",
                            color = colors.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    IconButton(onClick = { showRenameDialog = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onExportPlaylist, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = "Export", tint = colors.accent, modifier = Modifier.size(20.dp))
                    }
                }

                // ID: 4 tombol aksi cepat bulat/pil (Acak | Putar | Cari | Pilih) | EN: 4 circular/pill quick action buttons matching Poweramp (Shuffle | Play | Search | Select)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PlaylistCircleActionButton(
                        icon = Icons.Rounded.Shuffle,
                        contentDescription = tr("Acak", "Shuffle"),
                        active = false,
                        compact = isLandscape,
                        onClick = {
                            if (displayedTracks.isNotEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onShufflePlay(displayedTracks)
                            }
                        }
                    )
                    PlaylistCircleActionButton(
                        icon = Icons.Rounded.PlayArrow,
                        contentDescription = tr("Putar", "Play"),
                        active = false,
                        compact = isLandscape,
                        onClick = {
                            if (displayedTracks.isNotEmpty()) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlayTracks(displayedTracks, 0)
                            }
                        }
                    )
                    PlaylistCircleActionButton(
                        icon = Icons.Rounded.Search,
                        contentDescription = tr("Cari", "Search"),
                        active = showSearch,
                        compact = isLandscape,
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selectionMode) colors.accent else colors.cardBg)
                            .border(
                                1.dp,
                                if (selectionMode) Color.Transparent else colors.border,
                                RoundedCornerShape(50)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectionMode = !selectionMode
                                if (!selectionMode) selectedUris = emptySet()
                            }
                            .padding(horizontal = 14.dp, vertical = if (isLandscape) 6.dp else 9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            contentDescription = null,
                            tint = if (selectionMode) colors.onAccent else colors.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr("Pilih", "Select"),
                            color = if (selectionMode) colors.onAccent else colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                AnimatedVisibility(visible = showSearch) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = colors.textMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        placeholder = { Text(tr("Cari di playlist ini...", "Search in this playlist..."), color = colors.textMuted, fontSize = 12.sp) },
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
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            HorizontalDivider(color = colors.border.copy(alpha = 0.6f))

            if (displayedTracks.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (orderedTracks.isEmpty()) {
                            tr("Playlist kosong. Tambah lagu dari daftar atau impor.", "Playlist is empty. Add tracks from your library.")
                        } else {
                            tr("Tidak ada lagu cocok di playlist ini.", "No matching tracks in this playlist.")
                        },
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                }
            } else {
                // ID: Reorder hanya aktif saat mode seleksi dan pencarian kosong agar indeks tetap konsisten | EN: Reordering is only enabled in selection mode with an empty search query to keep indices consistent
                val canReorder = selectionMode && searchQuery.isBlank()
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = hPad,
                        end = hPad,
                        top = 6.dp,
                        bottom = if (selectionMode) (if (isLandscape) 86.dp else 170.dp) else 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(displayedTracks, key = { _, t -> t.uri }) { index, track ->
                        val isCurrent = currentPlayingUri == track.uri
                        val isChecked = track.uri in selectedUris
                        val isDraggingThis = draggedKey == track.uri
                        val dragBadgeCount = if (isDraggingThis && isChecked && selectedUris.size > 1) selectedUris.size else null
                        val curUriState by rememberUpdatedState(track.uri)

                        // ID: Item yang diseret diangkat ke zIndex tinggi dengan skala/translasi, selain itu memakai animateItem() | EN: Dragged item is elevated with zIndex/scale/translation; non-dragged items use animateItem()
                        val rowModifier = if (isDraggingThis) {
                            Modifier
                                .zIndex(12f)
                                .graphicsLayer {
                                    translationY = dragDeltaY
                                    scaleX = 1.025f
                                    scaleY = 1.025f
                                }
                        } else {
                            Modifier.animateItem()
                        }

                        PlaylistTrackItemRow(
                            track = track,
                            isCurrent = isCurrent,
                            isPlayingNow = isCurrent && isPlayingNow,
                            selectionMode = selectionMode,
                            isChecked = isChecked,
                            canReorder = canReorder,
                            isDragging = isDraggingThis,
                            dragBadgeCount = dragBadgeCount,
                            coverRefreshKey = coverRefreshKey,
                            modifier = rowModifier,
                            onRowClick = {
                                if (selectionMode) toggleUri(track.uri)
                                else onPlayTracks(displayedTracks, index)
                            },
                            onRowLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (!selectionMode) selectionMode = true
                                selectedUris = selectedUris + track.uri
                            },
                            // ID: Gesture drag vertikal khusus pada pegangan reorder untuk menggeser satu atau banyak item terpilih | EN: Vertical drag gesture attached to the reorder handle to move single or multi-selected items
                            dragHandleModifier = if (canReorder) {
                                Modifier.pointerInput(track.uri) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val startIdx = latestOrderedTracks.indexOfFirst { it.uri == curUriState }
                                            if (startIdx >= 0) {
                                                val info = listState.layoutInfo.visibleItemsInfo.find { it.key == curUriState }
                                                draggedItemHeightPx = (info?.size ?: 160).toFloat()
                                                draggedIndex = startIdx
                                                draggedKey = curUriState
                                                dragDeltaY = 0f
                                            }
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            if (draggedKey == curUriState) {
                                                dragDeltaY += dragAmount
                                                performSwapIfNeeded()
                                            }
                                        },
                                        onDragEnd = { finishDrag() },
                                        onDragCancel = { finishDrag() }
                                    )
                                }
                            } else Modifier
                        )
                    }
                }
            }
        }

        // ID: Bilah aksi multi-pilih mengambang di bagian bawah layar | EN: Poweramp-style floating selection action sheet anchored at bottom
        AnimatedVisibility(
            visible = selectionMode,
            enter = slideInVertically(tween(220)) { it } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = if (isLandscape) 10.dp else 12.dp, vertical = if (isLandscape) 6.dp else 8.dp)
        ) {
            PlaylistSelectionBottomBar(
                selectedCount = selectedUris.size,
                totalCount = displayedTracks.size,
                allSelected = displayedTracks.isNotEmpty() && selectedUris.containsAll(displayedTracks.map { it.uri }),
                isLandscape = isLandscape,
                onToggleAll = { selectAllOrClear() },
                onSelectRange = { selectRange() },
                onCloseSelection = {
                    selectionMode = false
                    selectedUris = emptySet()
                },
                onAddToPlaylist = { showAddBatchDialog = true },
                onEnqueue = {
                    val sel = getSelectedTracks()
                    if (sel.isNotEmpty()) {
                        onEnqueueTracks(sel)
                        onStatusBanner("${sel.size} ${trLang(lang, "lagu ditambahkan ke antrean", "track(s) enqueued")}")
                        selectionMode = false
                        selectedUris = emptySet()
                    }
                },
                onPlayNext = {
                    val sel = getSelectedTracks()
                    if (sel.isNotEmpty()) {
                        onPlayNextTracks(sel)
                        onStatusBanner("${sel.size} ${trLang(lang, "lagu diputar berikutnya", "track(s) queued next")}")
                        selectionMode = false
                        selectedUris = emptySet()
                    }
                },
                onRemove = {
                    if (selectedUris.isNotEmpty()) {
                        val toRemove = selectedUris
                        val count = toRemove.size
                        orderedTracks = orderedTracks.filterNot { it.uri in toRemove }
                        selectedUris = emptySet()
                        onRemoveFromPlaylist(toRemove)
                        onStatusBanner("$count ${trLang(lang, "lagu dihapus dari playlist", "track(s) removed from playlist")}")
                    }
                },
                onShare = {
                    // ID: Bagikan 1 berkas (ACTION_SEND) atau banyak berkas audio (ACTION_SEND_MULTIPLE) lewat chooser sistem | EN: Share single (ACTION_SEND) or multiple audio files (ACTION_SEND_MULTIPLE) via system chooser
                    val sel = getSelectedTracks()
                    if (sel.isNotEmpty()) {
                        val uris = ArrayList<Uri>(sel.map { Uri.parse(it.uri) })
                        val shareIntent = if (uris.size == 1) {
                            Intent(Intent.ACTION_SEND).apply {
                                type = "audio/*"
                                putExtra(Intent.EXTRA_STREAM, uris.first())
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                        } else {
                            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                type = "audio/*"
                                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, trLang(lang, "Bagikan Audio", "Share Audio")))
                        }
                    }
                },
                onInfoTags = {
                    showInfoTrack = getSelectedTracks().firstOrNull()
                },
                onAlbumArt = {
                    val sel = getSelectedTracks()
                    if (sel.isNotEmpty()) showCoverTargetTracks = sel
                }
            )
        }
    }

    // ID: Dialog ubah nama playlist | EN: Rename playlist dialog
    if (showRenameDialog) {
        var nameInput by remember(playlist.name) { mutableStateOf(playlist.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = colors.panelBg,
            title = { Text(tr("Ubah Nama Playlist", "Rename Playlist"), color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    placeholder = { Text(tr("Nama playlist", "Playlist name")) }
                )
            },
            confirmButton = {
                TextButton(enabled = nameInput.isNotBlank(), onClick = {
                    onRenamePlaylist(nameInput.trim())
                    showRenameDialog = false
                }) { Text(tr("Simpan", "Save"), color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text(tr("Batal", "Cancel"), color = colors.textSecondary) }
            }
        )
    }

    // ID: Dialog tambah lagu terpilih ke playlist lain atau buat playlist baru | EN: Dialog to add selected tracks to another playlist or create a new one
    if (showAddBatchDialog) {
        val sel = getSelectedTracks()
        val selUris = sel.map { it.uri }
        BatchAddToPlaylistDialog(
            selectedCount = selUris.size,
            playlists = allPlaylists.filterNot { it.id == playlist.id },
            onDismiss = { showAddBatchDialog = false },
            onSelectPlaylist = { target ->
                onAddSelectedToPlaylist(target.id, selUris)
                showAddBatchDialog = false
                selectionMode = false
                selectedUris = emptySet()
            },
            onCreateAndAdd = { newName ->
                onCreatePlaylistWithTracks(newName, selUris)
                showAddBatchDialog = false
                selectionMode = false
                selectedUris = emptySet()
            }
        )
    }

    // ID: Dialog info teknis & edit tag metadata untuk lagu terpilih pertama | EN: Technical info & metadata tag editor dialog for the first selected track
    showInfoTrack?.let { t ->
        TrackInfoAndTagsDialog(
            track = t,
            onDismiss = { showInfoTrack = null },
            onSaveMetadata = { ov ->
                onApplyMetadataOverride(t.uri, ov)
                showInfoTrack = null
            }
        )
    }

    // ID: Dialog pencarian sampul album online untuk lagu terpilih | EN: Online album cover search dialog for selected tracks
    showCoverTargetTracks?.let { targets ->
        val lead = targets.first()
        OnlineCoverDialog(
            initialQuery = "${lead.artist} ${lead.album}",
            onDismiss = { showCoverTargetTracks = null },
            onSelectCover = { bytes ->
                showCoverTargetTracks = null
                onApplyCustomCover(targets, bytes)
                selectionMode = false
                selectedUris = emptySet()
            }
        )
    }
}

/**
 * [ID] Tombol ikon berbentuk lingkaran pada header detail playlist (Acak, Putar, Cari) dengan dukungan mode ringkas.
 * [EN] Circular icon action button for the playlist detail header (Shuffle, Play, Search) with compact sizing support.
 */
@Composable
private fun PlaylistCircleActionButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalRampColors.current
    val size = if (compact) 36.dp else 44.dp
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (active) colors.accent else colors.cardBg)
            .border(1.dp, if (active) Color.Transparent else colors.border, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) colors.onAccent else colors.textPrimary,
            modifier = Modifier.size(if (compact) 18.dp else 21.dp)
        )
    }
}

/**
 * [ID] Baris item lagu dalam playlist dengan checkbox multi-pilih, thumbnail sampul asinkron, indikator equalizer
 * saat diputar, badge jumlah item drag multi-pilihan, serta drag handle atau badge kualitas audio.
 * [EN] Playlist track row card with multi-select checkbox, async cover thumbnail, playing equalizer overlay,
 * multi-item drag count badge, and reorder drag handle or audio quality badge.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistTrackItemRow(
    track: TrackMetadata,
    isCurrent: Boolean,
    isPlayingNow: Boolean,
    selectionMode: Boolean,
    isChecked: Boolean,
    canReorder: Boolean,
    isDragging: Boolean,
    dragBadgeCount: Int? = null,
    coverRefreshKey: Int,
    modifier: Modifier = Modifier,
    onRowClick: () -> Unit,
    onRowLongClick: () -> Unit,
    dragHandleModifier: Modifier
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
        modifier = modifier
            .fillMaxWidth()
            .rampStyledCard(
                baseCorner = 14.dp,
                selected = isDragging || isChecked || isCurrent,
                elevated = isDragging
            )
            .combinedClickable(onClick = onRowClick, onLongClick = onRowLongClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(visible = selectionMode) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isChecked) colors.accent else Color.Transparent)
                            .border(
                                width = 1.8.dp,
                                color = if (isChecked) colors.accent else colors.textMuted,
                                shape = RoundedCornerShape(6.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isChecked) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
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

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = if (isCurrent) colors.accent else colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} • ${track.album}",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "♫ ${formatDuration(track.durationMs.toLong())} | ${track.formatAudio}",
                    color = colors.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (dragBadgeCount != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.accent)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Item: $dragBadgeCount",
                        color = colors.onAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            if (canReorder) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .then(dragHandleModifier),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "Reorder",
                        tint = if (isDragging) colors.accent else colors.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                QualityBadge(tier = track.qualityTier)
            }
        }
    }
}

/**
 * [ID] Bilah aksi mengambang untuk mode multi-pilih (Pilih Semua, Rentang, penghitung, dan aksi batch)
 * yang menyesuaikan tata letak antara baris gulir horizontal (lanskap) dan grid 2 baris (potret).
 * [EN] Floating multi-selection bottom bar (Select All, Range, counter, and batch actions)
 * adapting between a horizontal scrollable row (landscape) and a 2-row action grid (portrait).
 */
@Composable
private fun PlaylistSelectionBottomBar(
    selectedCount: Int,
    totalCount: Int,
    allSelected: Boolean,
    isLandscape: Boolean,
    onToggleAll: () -> Unit,
    onSelectRange: () -> Unit,
    onCloseSelection: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEnqueue: () -> Unit,
    onPlayNext: () -> Unit,
    onRemove: () -> Unit,
    onShare: () -> Unit,
    onInfoTags: () -> Unit,
    onAlbumArt: () -> Unit
) {
    val colors = LocalRampColors.current
    val hasSelection = selectedCount > 0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .rampStyledCard(baseCorner = 20.dp, selected = true, elevated = true, fillOverride = colors.barBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (isLandscape) 6.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleAll() }
                            .padding(horizontal = 4.dp, vertical = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (allSelected) colors.accent else Color.Transparent)
                                .border(1.5.dp, if (allSelected) colors.accent else colors.textMuted, RoundedCornerShape(5.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (allSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(13.dp))
                            }
                        }
                        Text(tr("Semua", "All"), color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.cardBg)
                            .clickable { onSelectRange() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = colors.accent, modifier = Modifier.size(15.dp))
                        Text(tr("Rentang", "Range"), color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Text(
                        text = "$selectedCount / $totalCount",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(onClick = onCloseSelection, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Selection", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                }
            }

            HorizontalDivider(color = colors.border.copy(alpha = 0.5f))

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SelectionActionCell(Icons.AutoMirrored.Rounded.PlaylistAdd, tr("Daftar Putar", "Playlist"), hasSelection, onAddToPlaylist)
                    SelectionActionCell(Icons.AutoMirrored.Rounded.QueueMusic, tr("Antrian", "Queue"), hasSelection, onEnqueue)
                    SelectionActionCell(Icons.AutoMirrored.Rounded.PlaylistPlay, tr("Putar Nanti", "Play Next"), hasSelection, onPlayNext)
                    SelectionActionCell(Icons.Rounded.DeleteOutline, tr("Hapus", "Remove"), hasSelection, onRemove, Color(0xFFFF5A79))
                    SelectionActionCell(Icons.Rounded.Share, tr("Bagikan", "Share"), hasSelection, onShare)
                    SelectionActionCell(Icons.Rounded.Info, tr("Info / Label", "Info / Tags"), hasSelection, onInfoTags)
                    SelectionActionCell(Icons.Rounded.ImageSearch, tr("Sampul Album", "Album Art"), hasSelection, onAlbumArt)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        SelectionActionCell(Icons.AutoMirrored.Rounded.PlaylistAdd, tr("Daftar Putar", "Playlist"), hasSelection, onAddToPlaylist, modifier = Modifier.weight(1f))
                        SelectionActionCell(Icons.AutoMirrored.Rounded.QueueMusic, tr("Antrian", "Queue"), hasSelection, onEnqueue, modifier = Modifier.weight(1f))
                        SelectionActionCell(Icons.AutoMirrored.Rounded.PlaylistPlay, tr("Putar Nanti", "Play Next"), hasSelection, onPlayNext, modifier = Modifier.weight(1f))
                        SelectionActionCell(Icons.Rounded.DeleteOutline, tr("Hapus", "Remove"), hasSelection, onRemove, Color(0xFFFF5A79), modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        SelectionActionCell(Icons.Rounded.Share, tr("Bagikan", "Share"), hasSelection, onShare, modifier = Modifier.weight(1f))
                        SelectionActionCell(Icons.Rounded.Info, tr("Info / Label", "Info / Tags"), hasSelection, onInfoTags, modifier = Modifier.weight(1f))
                        SelectionActionCell(Icons.Rounded.ImageSearch, tr("Sampul Album", "Album Art"), hasSelection, onAlbumArt, modifier = Modifier.weight(1f))
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * [ID] Sel tombol ikon + label pada bilah aksi seleksi dengan opasitas redup saat tidak aktif.
 * [EN] Reusable icon + label action cell inside the selection bar with dimmed opacity when disabled.
 */
@Composable
private fun SelectionActionCell(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tintOverride: Color? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalRampColors.current
    val tint = tintOverride ?: colors.textPrimary
    Column(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.36f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * [ID] Dialog batch untuk menambahkan sekumpulan lagu terpilih ke playlist lain atau membuat playlist baru.
 * [EN] Batch dialog for adding selected tracks to another existing playlist or creating a new playlist.
 */
@Composable
private fun BatchAddToPlaylistDialog(
    selectedCount: Int,
    playlists: List<UserPlaylist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (UserPlaylist) -> Unit,
    onCreateAndAdd: (String) -> Unit
) {
    val colors = LocalRampColors.current
    var newName by remember { mutableStateOf("") }
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.55f).dp.coerceIn(140.dp, 380.dp)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = { Text(tr("Tambah $selectedCount Lagu", "Add $selectedCount Track(s)"), color = colors.textPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogMaxH)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text(tr("Atau buat playlist baru...", "Or create new playlist...")) },
                    singleLine = true
                )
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
 * [ID] Dialog informasi teknis audio (format, sample rate, bit depth, bitrate) dan editor tag metadata
 * (judul, artis, album, genre) beserta opsi pencarian tag online via iTunes.
 * [EN] Audio technical info (format, sample rate, bit depth, bitrate) and metadata tag editor dialog
 * (title, artist, album, genre) with optional online iTunes tag lookup.
 */
@Composable
private fun TrackInfoAndTagsDialog(
    track: TrackMetadata,
    onDismiss: () -> Unit,
    onSaveMetadata: (TrackMetadataOverride) -> Unit
) {
    val colors = LocalRampColors.current
    var title by remember(track.uri) { mutableStateOf(track.title) }
    var artist by remember(track.uri) { mutableStateOf(track.artist) }
    var album by remember(track.uri) { mutableStateOf(track.album) }
    var genre by remember(track.uri) { mutableStateOf(track.genre) }
    var showOnlineLookup by remember { mutableStateOf(false) }
    val dialogMaxH = (LocalConfiguration.current.screenHeightDp * 0.58f).dp.coerceIn(150.dp, 420.dp)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelBg,
        title = { Text(tr("Info & Label Lagu", "Track Info & Tags"), color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogMaxH)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(shape = RoundedCornerShape(10.dp), color = colors.accentSoftBg, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${track.formatAudio} • ${track.sampleRate?.let { "${it / 1000u} kHz" } ?: "-"} • ${track.bitDepth?.let { "${it}-bit" } ?: "-"} • ${track.bitrate?.let { "${it} kbps" } ?: "-"}",
                            color = colors.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(track.fileName, color = colors.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(tr("Judul", "Title")) }, singleLine = true)
                OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text(tr("Artis", "Artist")) }, singleLine = true)
                OutlinedTextField(value = album, onValueChange = { album = it }, label = { Text("Album") }, singleLine = true)
                OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, singleLine = true)
                TextButton(onClick = { showOnlineLookup = true }) {
                    Text(tr("Cari Tag Online (iTunes)", "Lookup Tags Online (iTunes)"), color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                onSaveMetadata(
                    TrackMetadataOverride(
                        title = title.trim(),
                        artist = artist.trim(),
                        album = album.trim(),
                        genre = genre.trim(),
                        year = track.year?.toInt()
                    )
                )
            }) { Text(tr("Simpan", "Save"), color = colors.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Batal", "Cancel"), color = colors.textSecondary) }
        }
    )

    if (showOnlineLookup) {
        OnlineMetadataDialog(
            initialQuery = "${track.artist} ${track.title}",
            onDismiss = { showOnlineLookup = false },
            onSelectMetadata = { meta ->
                title = meta.title
                artist = meta.artist
                album = meta.album
                if (meta.genre.isNotBlank()) genre = meta.genre
                showOnlineLookup = false
            }
        )
    }
}

/**
 * [ID] Memformat total durasi playlist dari milidetik ke format `J:MM:DD` atau `M:DD`.
 * [EN] Formats total playlist duration from milliseconds into `H:MM:SS` or `M:SS`.
 */
private fun formatPlaylistDuration(ms: Long): String {
    val totalSecs = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSecs / 3600L
    val mins = (totalSecs % 3600L) / 60L
    val secs = totalSecs % 60L
    return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%d:%02d".format(mins, secs)
}
