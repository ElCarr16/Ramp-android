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

data class ScanProgress(
    val scanned: Int,
    val total: Int
)

object MediaStoreScanner {

    private val supportedExtensions = setOf("mp3", "flac", "wav", "ogg", "m4a", "aac", "aiff", "opus")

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

    suspend fun scanAudioLibraryIncremental(
        context: Context,
        existingCache: List<TrackMetadata>,
        onProgress: (ScanProgress) -> Unit = {}
    ): List<TrackMetadata> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val cachedByUri = existingCache.associateBy { it.uri }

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
            if (index % 15 == 0 || index == total - 1) {
                onProgress(ScanProgress(scanned = index + 1, total = total))
            }
        }

        results
    }

    /**
     * Searches MediaStore.Files for a sidecar `.lrc` matching the track's stem name.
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
