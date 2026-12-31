package com.ramp.audio

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.ramp_core.LyricsData
import uniffi.ramp_core.QualityTier
import uniffi.ramp_core.TrackMetadata
import uniffi.ramp_core.extractMetadataFromFd
import uniffi.ramp_core.parseLyricsText

/**
 * [ID] Progres pemindaian pustaka audio untuk indikator UI.
 * [EN] Audio library scan progress model for UI indicators.
 *
 * @property scanned [ID] Jumlah berkas yang telah diproses. / [EN] Number of processed files.
 * @property total [ID] Total kandidat berkas audio di MediaStore. / [EN] Total candidate audio files in MediaStore.
 */
data class ScanProgress(
    val scanned: Int,
    val total: Int
)

/**
 * [ID] Pemindai pustaka audio berbasis Android [MediaStore] dengan dukungan scan inkremental dan pencarian berkas lirik `.lrc`.
 * [EN] Android [MediaStore] audio library scanner supporting incremental scans and sidecar `.lrc` lyrics discovery.
 */
object MediaStoreScanner {

    // ID: Ekstensi berkas audio yang didukung decoder native RAMP | EN: Audio file extensions supported by the native RAMP decoder
    private val supportedExtensions = setOf("mp3", "flac", "wav", "ogg", "m4a", "aac", "aiff", "opus")

    /**
     * [ID] Data mentah satu baris query [MediaStore.Audio.Media] sebelum ekstraksi tag native.
     * [EN] Raw row data from [MediaStore.Audio.Media] prior to native tag extraction.
     */
    private data class RawEntry(
        val uri: android.net.Uri,
        val displayName: String,
        val folderName: String,
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long,
        val size: Long
    )

    /**
     * [ID] Memindai berkas musik di [MediaStore] secara inkremental terhadap [existingCache].
     *      Entri dengan URI, ukuran berkas, dan folder identik dipakai ulang; berkas baru/berubah diekstrak melalui Rust FFI.
     * [EN] Incrementally scans music files in [MediaStore] against [existingCache].
     *      Entries matching URI, file size, and folder name are reused; new or modified files are probed via Rust FFI.
     *
     * @param context [ID] Konteks Android untuk akses `ContentResolver`. / [EN] Android context for `ContentResolver`.
     * @param existingCache [ID] Daftar metadata dari [LibraryCache]. / [EN] Previously cached metadata from [LibraryCache].
     * @param onProgress [ID] Callback berkala progres pemindaian. / [EN] Periodic scan progress callback.
     */
    suspend fun scanAudioLibraryIncremental(
        context: Context,
        existingCache: List<TrackMetadata>,
        onProgress: (ScanProgress) -> Unit = {}
    ): List<TrackMetadata> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        // ID: Indeks cache lama per URI untuk lookup O(1) | EN: Index existing cache by URI for O(1) lookups
        val cachedByUri = existingCache.associateBy { it.uri }

        // ID: Android Q+ memakai RELATIVE_PATH (Scoped Storage), versi lama memakai DATA | EN: Android Q+ uses RELATIVE_PATH (Scoped Storage), older APIs use DATA
        val folderColName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            MediaStore.Audio.Media.DATA
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            folderColName,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.IS_MUSIC
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.ARTIST} ASC, ${MediaStore.Audio.Media.ALBUM} ASC"

        val rawEntries = mutableListOf<RawEntry>()

        // ID: Tahap 1 query seluruh entri musik & saring ekstensi yang didukung | EN: Phase 1 queries music entries and filters by supported extensions
        resolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val folderCol = cursor.getColumnIndex(folderColName)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val displayName = cursor.getString(nameCol) ?: "unknown.audio"
                val ext = displayName.substringAfterLast('.', "").lowercase()
                if (ext !in supportedExtensions) continue

                val rawFolder = if (folderCol >= 0) cursor.getString(folderCol) ?: "" else ""
                val folderName = extractFolderName(rawFolder)

                val uri = ContentUris.withAppendedId(collection, id)
                rawEntries.add(
                    RawEntry(
                        uri = uri,
                        displayName = displayName,
                        folderName = folderName,
                        title = cursor.getString(titleCol) ?: displayName.substringBeforeLast('.'),
                        artist = cursor.getString(artistCol) ?: "Unknown Artist",
                        album = cursor.getString(albumCol) ?: "Unknown Album",
                        durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                        size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    )
                )
            }
        }

        val total = rawEntries.size
        val results = ArrayList<TrackMetadata>(total)

        // ID: Tahap 2 scan inkremental: pakai cache bila ukuran & folder sama, selain itu ekstrak via FFI | EN: Phase 2 incremental scan: reuse cache when size & folder match, otherwise probe via FFI
        rawEntries.forEachIndexed { index, entry ->
            val uriStr = entry.uri.toString()
            val cached = cachedByUri[uriStr]
            val track = if (
                cached != null &&
                entry.size > 0L &&
                cached.fileSize.toLong() == entry.size &&
                cached.folderName == entry.folderName
            ) {
                cached
            } else {
                try {
                    val pfd = resolver.openFileDescriptor(entry.uri, "r")
                    if (pfd != null) {
                        // ID: Lepas kepemilikan FD agar dikelola dan ditutup oleh Rust | EN: Detach FD ownership so native Rust reads and closes it
                        val fd = pfd.detachFd()
                        extractMetadataFromFd(fd, entry.displayName, entry.folderName, uriStr)
                    } else {
                        fallbackTrack(entry)
                    }
                } catch (_: Exception) {
                    fallbackTrack(entry)
                }
            }
            results.add(track)
            // ID: Throttle pembaruan progres tiap 15 lagu dan item terakhir | EN: Throttle progress callbacks to every 15 tracks and the final item
            if (index % 15 == 0 || index == total - 1) {
                onProgress(ScanProgress(scanned = index + 1, total = total))
            }
        }

        results
    }

    /**
     * [ID] Mencari berkas lirik sidecar `.lrc` di [MediaStore.Files] dengan nama dasar (stem) yang sama dengan [track].
     * [EN] Searches [MediaStore.Files] for a sidecar `.lrc` file matching the stem name of [track].
     *
     * @param context [ID] Konteks Android untuk akses `ContentResolver`. / [EN] Android context for `ContentResolver`.
     * @param track [ID] Metadata lagu target. / [EN] Target track metadata.
     */
    suspend fun findSidecarLrc(context: Context, track: TrackMetadata): LyricsData? =
        withContext(Dispatchers.IO) {
            val stem = track.fileName.substringBeforeLast('.', track.fileName)
            if (stem.isBlank()) return@withContext null
            val targetName = "$stem.lrc"
            val resolver = context.contentResolver
            val filesUri = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DISPLAY_NAME
            )
            val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} = ?"
            try {
                // ID: Ambil hasil pertama yang cocok DISPLAY_NAME lalu parse via core Rust | EN: Read the first matching DISPLAY_NAME and parse via the Rust core
                resolver.query(filesUri, projection, selection, arrayOf(targetName), null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID))
                        val lrcUri = ContentUris.withAppendedId(filesUri, id)
                        val raw = resolver.openInputStream(lrcUri)?.bufferedReader()?.use { it.readText() }
                        if (!raw.isNullOrBlank()) {
                            return@withContext parseLyricsText(raw, "Sidecar .LRC")
                        }
                    }
                }
            } catch (_: Exception) {
            }
            null
        }

    /**
     * [ID] Mengekstrak nama folder induk dari path mentah MediaStore (`RELATIVE_PATH` atau `DATA`), mengabaikan segmen nama berkas berekstensi.
     * [EN] Extracts the parent folder name from a raw MediaStore path (`RELATIVE_PATH` or `DATA`), stripping a trailing filename segment if present.
     */
    private fun extractFolderName(raw: String): String {
        val cleaned = raw.replace('\\', '/').trim().trimEnd('/')
        if (cleaned.isEmpty()) return "Music"
        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) return "Music"
        return if (parts.last().contains('.')) {
            parts.dropLast(1).lastOrNull() ?: "Music"
        } else {
            parts.last()
        }
    }

    /**
     * [ID] Membentuk [TrackMetadata] minimal dari kolom MediaStore sebagai fallback jika ekstraksi FFI gagal.
     * [EN] Builds a minimal [TrackMetadata] from MediaStore columns as a fallback when FFI extraction fails.
     */
    private fun fallbackTrack(entry: RawEntry): TrackMetadata {
        val ext = entry.displayName.substringAfterLast('.', "AUDIO").uppercase()
        return TrackMetadata(
            uri = entry.uri.toString(),
            fileName = entry.displayName,
            folderName = entry.folderName,
            title = entry.title,
            artist = entry.artist,
            album = entry.album,
            genre = "Unknown Genre",
            year = null,
            trackNumber = null,
            durationMs = entry.durationMs.toULong(),
            formatAudio = ext,
            sampleRate = null,
            bitDepth = null,
            bitrate = null,
            channels = null,
            fileSize = entry.size.toULong(),
            qualityTier = QualityTier.STANDARD,
            rgTrackGainDb = null,
            rgAlbumGainDb = null
        )
    }
}
