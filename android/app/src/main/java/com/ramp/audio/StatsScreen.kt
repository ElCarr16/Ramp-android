package com.ramp.audio

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uniffi.ramp_core.QualityTier
import uniffi.ramp_core.TrackMetadata
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private enum class StatsPeriod(val labelId: String, val labelEn: String) {
    DAILY("Harian", "Daily"),
    WEEKLY("Mingguan", "Weekly"),
    MONTHLY("Bulanan", "Monthly"),
    YEARLY("Tahunan", "Yearly"),
    ALL_TIME("Semua", "All-Time")
}

private enum class StatsRankTab(val labelId: String, val labelEn: String) {
    SONGS("Top Lagu", "Top Songs"),
    ALBUMS("Top Album", "Top Albums"),
    ARTISTS("Top Artis", "Top Artists")
}

private data class RankedTrackStat(
    val track: TrackMetadata,
    val plays: Int,
    val secs: Long
)

private data class RankedGroupStat(
    val name: String,
    val subtitle: String,
    val plays: Int,
    val secs: Long,
    val tracks: List<TrackMetadata>,
    val coverTrack: TrackMetadata?
)

private data class ChartPoint(
    val label: String,
    val valueSecs: Long,
    val isHighlighted: Boolean = false
)

private data class PeriodStatsSnapshot(
    val subtitle: String,
    val listeningSecs: Long,
    val totalPlays: Int,
    val uniqueTracks: Int,
    val uniqueArtists: Int,
    val activeDays: Int,
    val totalDaysInPeriod: Int,
    val currentStreakDays: Int,
    val vsYesterdayPct: Int?,
    val chartTitleId: String,
    val chartTitleEn: String,
    val chartPoints: List<ChartPoint>,
    val topTracks: List<RankedTrackStat>,
    val topAlbums: List<RankedGroupStat>,
    val topArtists: List<RankedGroupStat>,
    val topGenres: List<Pair<String, Int>>
)

private data class SpotlightOfTheDay(
    val isFromToday: Boolean,
    val song: RankedTrackStat?,
    val album: RankedGroupStat?,
    val artist: RankedGroupStat?
)

@Composable
fun StatsView(
    tracks: List<TrackMetadata>,
    userData: UserAppData,
    coverRefreshKey: Int,
    isLandscape: Boolean,
    onPlayTrack: (List<TrackMetadata>, Int) -> Unit
) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    var selectedPeriod by remember { mutableStateOf(StatsPeriod.DAILY) }
    var selectedRankTab by remember { mutableStateOf(StatsRankTab.SONGS) }

    val trackMap = remember(tracks) { tracks.associateBy { it.uri } }

    val spotlight = remember(tracks, userData.dailyStats, userData.playCounts, userData.recentUris, lang) {
        computeSpotlightOfTheDay(tracks, trackMap, userData)
    }

    val snapshot = remember(selectedPeriod, tracks, userData.dailyStats, userData.playCounts, userData.totalListeningSecs, lang) {
        computePeriodSnapshot(selectedPeriod, tracks, trackMap, userData, lang)
    }

    val hiResCount = remember(tracks) { tracks.count { it.qualityTier == QualityTier.HI_RES } }
    val sqCount = remember(tracks) { tracks.count { it.qualityTier == QualityTier.LOSSLESS } }
    val hqCount = remember(tracks) { tracks.count { it.qualityTier == QualityTier.HIGH_QUALITY } }
    val stdCount = remember(tracks) { tracks.count { it.qualityTier == QualityTier.STANDARD } }

    val hPad = if (isLandscape) 12.dp else 16.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = hPad, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Period Switcher (Daily / Weekly / Monthly / Yearly / All-Time)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    StatsPeriod.entries.forEach { period ->
                        val active = period == selectedPeriod
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) colors.accent else colors.cardBg)
                                .border(1.dp, if (active) Color.Transparent else colors.border, RoundedCornerShape(50))
                                .clickable { selectedPeriod = period }
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = trLang(lang, period.labelId, period.labelEn),
                                color = if (active) colors.onAccent else colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                        Text(snapshot.subtitle, color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (snapshot.currentStreakDays > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x29FF8A3D))
                                .border(1.dp, Color(0x66FF8A3D), RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = Color(0xFFFF8A3D), modifier = Modifier.size(13.dp))
                            Text(
                                text = "${snapshot.currentStreakDays} ${tr("hari beruntun", "day streak")}",
                                color = Color(0xFFFF8A3D),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 2. Spotlight: Song of the Day, Album of the Day, Artist of the Day
        item {
            SpotlightOfTheDaySection(
                spotlight = spotlight,
                coverRefreshKey = coverRefreshKey,
                isLandscape = isLandscape,
                onPlayTracks = onPlayTrack
            )
        }

        // 3. Period KPI Summary Cards (2x2 or 4-across in landscape)
        item {
            val avgSecs = if (snapshot.activeDays > 0) snapshot.listeningSecs / snapshot.activeDays else 0L
            val kpiItems = listOf(
                Triple(
                    tr("Waktu Dengar", "Listening Time"),
                    formatListeningDuration(snapshot.listeningSecs),
                    Icons.Rounded.Schedule
                ),
                Triple(
                    tr("Total Putar", "Total Plays"),
                    "${snapshot.totalPlays}×",
                    Icons.Rounded.BarChart
                ),
                Triple(
                    tr("Lagu / Artis Unik", "Unique Tracks / Artists"),
                    "${snapshot.uniqueTracks} / ${snapshot.uniqueArtists}",
                    Icons.Rounded.MusicNote
                ),
                Triple(
                    if (selectedPeriod == StatsPeriod.DAILY) tr("Tren vs Kemarin", "vs Yesterday")
                    else tr("Rata-rata / Hari Aktif", "Avg / Active Day"),
                    if (selectedPeriod == StatsPeriod.DAILY) {
                        snapshot.vsYesterdayPct?.let { pct ->
                            if (pct >= 0) "+$pct%" else "$pct%"
                        } ?: tr("Hari Pertama", "First Day")
                    } else {
                        "${formatListeningDuration(avgSecs)} (${snapshot.activeDays}/${snapshot.totalDaysInPeriod}d)"
                    },
                    Icons.Rounded.TrendingUp
                )
            )
            if (isLandscape) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    kpiItems.forEach { (title, value, icon) ->
                        AnalyticsKpiCard(title = title, value = value, icon = icon, modifier = Modifier.weight(1f))
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnalyticsKpiCard(title = kpiItems[0].first, value = kpiItems[0].second, icon = kpiItems[0].third, modifier = Modifier.weight(1f))
                        AnalyticsKpiCard(title = kpiItems[1].first, value = kpiItems[1].second, icon = kpiItems[1].third, modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnalyticsKpiCard(title = kpiItems[2].first, value = kpiItems[2].second, icon = kpiItems[2].third, modifier = Modifier.weight(1f))
                        AnalyticsKpiCard(title = kpiItems[3].first, value = kpiItems[3].second, icon = kpiItems[3].third, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // 4. Activity Trend Chart (Daily progress / Weekly 7d / Monthly 4w / Yearly 12m / All-Time 6m)
        item {
            ActivityTrendCard(
                title = trLang(lang, snapshot.chartTitleId, snapshot.chartTitleEn),
                points = snapshot.chartPoints,
                dailyGoalMode = selectedPeriod == StatsPeriod.DAILY,
                todaySecs = snapshot.listeningSecs
            )
        }

        // 5. Top Genres Pill Breakdown (when available)
        if (snapshot.topGenres.isNotEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .rampStyledCard(baseCorner = 16.dp, elevated = true)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr("Genre Teratas (${trLang(lang, selectedPeriod.labelId, selectedPeriod.labelEn)})", "Top Genres (${selectedPeriod.labelEn})"),
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        val maxGenre = snapshot.topGenres.first().second.coerceAtLeast(1)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            snapshot.topGenres.forEachIndexed { idx, (genre, plays) ->
                                val pct = ((plays.toFloat() / maxGenre.toFloat()) * 100f).roundToInt()
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (idx == 0) colors.accentSoftBg else colors.cardSelectedBg.copy(alpha = 0.7f))
                                        .border(1.dp, if (idx == 0) colors.accent.copy(alpha = 0.65f) else colors.border, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(genre, color = if (idx == 0) colors.accent else colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text("$plays× • $pct%", color = colors.textSecondary, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Top Rankings Switcher (Top Songs / Top Albums / Top Artists for selected period)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatsRankTab.entries.forEach { tab ->
                    val active = tab == selectedRankTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) colors.accentSoftBg else colors.cardBg)
                            .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(12.dp))
                            .clickable { selectedRankTab = tab }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = trLang(lang, tab.labelId, tab.labelEn),
                            color = if (active) colors.accent else colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 7. Ranked List Items
        when (selectedRankTab) {
            StatsRankTab.SONGS -> {
                if (snapshot.topTracks.isEmpty()) {
                    item { EmptyPeriodMessage(period = selectedPeriod) }
                } else {
                    val topList = snapshot.topTracks.map { it.track }
                    val maxScore = snapshot.topTracks.first().let { max(it.plays.toLong() * 60L, it.secs) }.coerceAtLeast(1L)
                    itemsIndexed(snapshot.topTracks, key = { _, s -> "song_${selectedPeriod}_${s.track.uri}" }) { idx, stat ->
                        val frac = (max(stat.plays.toLong() * 60L, stat.secs).toFloat() / maxScore.toFloat()).coerceIn(0.08f, 1f)
                        RankedStatRow(
                            rank = idx + 1,
                            title = stat.track.title,
                            subtitle = "${stat.track.artist} • ${stat.track.album}",
                            plays = stat.plays,
                            secs = stat.secs,
                            progressFraction = frac,
                            coverTrack = stat.track,
                            fallbackIcon = Icons.Rounded.MusicNote,
                            coverRefreshKey = coverRefreshKey,
                            onClick = { onPlayTrack(topList, idx) }
                        )
                    }
                }
            }

            StatsRankTab.ALBUMS -> {
                if (snapshot.topAlbums.isEmpty()) {
                    item { EmptyPeriodMessage(period = selectedPeriod) }
                } else {
                    val maxScore = snapshot.topAlbums.first().let { max(it.plays.toLong() * 60L, it.secs) }.coerceAtLeast(1L)
                    itemsIndexed(snapshot.topAlbums, key = { _, a -> "alb_${selectedPeriod}_${a.name}" }) { idx, stat ->
                        val frac = (max(stat.plays.toLong() * 60L, stat.secs).toFloat() / maxScore.toFloat()).coerceIn(0.08f, 1f)
                        RankedStatRow(
                            rank = idx + 1,
                            title = stat.name,
                            subtitle = "${stat.subtitle} • ${stat.tracks.size} ${tr("lagu", "tracks")}",
                            plays = stat.plays,
                            secs = stat.secs,
                            progressFraction = frac,
                            coverTrack = stat.coverTrack,
                            fallbackIcon = Icons.Rounded.Album,
                            coverRefreshKey = coverRefreshKey,
                            onClick = {
                                if (stat.tracks.isNotEmpty()) onPlayTrack(stat.tracks, 0)
                            }
                        )
                    }
                }
            }

            StatsRankTab.ARTISTS -> {
                if (snapshot.topArtists.isEmpty()) {
                    item { EmptyPeriodMessage(period = selectedPeriod) }
                } else {
                    val maxScore = snapshot.topArtists.first().let { max(it.plays.toLong() * 60L, it.secs) }.coerceAtLeast(1L)
                    itemsIndexed(snapshot.topArtists, key = { _, a -> "art_${selectedPeriod}_${a.name}" }) { idx, stat ->
                        val frac = (max(stat.plays.toLong() * 60L, stat.secs).toFloat() / maxScore.toFloat()).coerceIn(0.08f, 1f)
                        RankedStatRow(
                            rank = idx + 1,
                            title = stat.name,
                            subtitle = "${stat.tracks.size} ${tr("lagu di pustaka", "tracks in library")}",
                            plays = stat.plays,
                            secs = stat.secs,
                            progressFraction = frac,
                            coverTrack = stat.coverTrack,
                            fallbackIcon = Icons.Rounded.Person,
                            coverRefreshKey = coverRefreshKey,
                            onClick = {
                                if (stat.tracks.isNotEmpty()) onPlayTrack(stat.tracks, 0)
                            }
                        )
                    }
                }
            }
        }

        // 8. Audio Quality Distribution of Library
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .rampStyledCard(baseCorner = 16.dp, elevated = true)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Distribusi Kualitas Pustaka", "Library Audio Quality"),
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "${tracks.size} ${tr("lagu", "tracks")}",
                            color = colors.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    QualityDistBar("HI-RES", hiResCount, tracks.size, Color(0xFFF0C258))
                    QualityDistBar("SQ (Lossless)", sqCount, tracks.size, Color(0xFF00B8F5))
                    QualityDistBar("HQ", hqCount, tracks.size, Color(0xFF1AC688))
                    QualityDistBar("STD", stdCount, tracks.size, Color(0xFF7D8FA6))
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun SpotlightOfTheDaySection(
    spotlight: SpotlightOfTheDay,
    coverRefreshKey: Int,
    isLandscape: Boolean,
    onPlayTracks: (List<TrackMetadata>, Int) -> Unit
) {
    val colors = LocalRampColors.current
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                Text(
                    text = tr("Sorotan Hari Ini", "Today's Spotlight"),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
            Text(
                text = if (spotlight.isFromToday) {
                    tr("Berdasarkan putaran hari ini", "Based on today's plays")
                } else {
                    tr("Belum ada putaran hari ini • Teratas", "No plays today yet • Top pick")
                },
                color = colors.textMuted,
                fontSize = 10.sp
            )
        }

        // Song of the Day Hero Card
        spotlight.song?.let { songStat ->
            val track = songStat.track
            var thumb by remember(track.uri, coverRefreshKey) { mutableStateOf(CoverArtCache.peek(track.uri)) }
            LaunchedEffect(track.uri, coverRefreshKey) {
                if (thumb == null || coverRefreshKey > 0) {
                    thumb = CoverArtCache.getThumbnail(context, track.uri, track.fileName)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .rampStyledCard(baseCorner = 18.dp, selected = true, elevated = true)
                    .clickable { onPlayTracks(listOf(track), 0) }
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.14f),
                                    Color.Transparent,
                                    colors.secondaryOrb.copy(alpha = if (colors.isDark) 0.18f else 0.10f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardSelectedBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumb != null) {
                            Image(bitmap = thumb!!, contentDescription = track.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = colors.accent, modifier = Modifier.size(28.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "SONG OF THE DAY",
                                color = colors.accent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            )
                            QualityBadge(tier = track.qualityTier)
                        }
                        Text(
                            text = track.title,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.artist} • ${track.album}",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val statLine = if (songStat.secs > 0L) {
                            "${songStat.plays}× ${tr("putar", "plays")} • ${formatListeningDuration(songStat.secs)}"
                        } else {
                            "${songStat.plays}× ${tr("putar", "plays")}"
                        }
                        Text(statLine, color = colors.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = colors.onAccent, modifier = Modifier.size(22.dp))
                    }
                }
            }
        } ?: Box(
            modifier = Modifier
                .fillMaxWidth()
                .rampStyledCard(baseCorner = 16.dp)
                .padding(14.dp)
        ) {
            Text(
                text = tr(
                    "Putar lagu favoritmu untuk memunculkan Song, Album & Artist of the Day!",
                    "Play your favorite tracks to unlock Song, Album & Artist of the Day!"
                ),
                color = colors.textSecondary,
                fontSize = 12.sp
            )
        }

        // Album of the Day + Artist of the Day side-by-side
        if (spotlight.album != null || spotlight.artist != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                spotlight.album?.let { alb ->
                    MiniSpotlightCard(
                        badge = "ALBUM OF THE DAY",
                        title = alb.name,
                        subtitle = alb.subtitle,
                        metric = if (alb.secs > 0L) "${alb.plays}× • ${formatListeningDuration(alb.secs)}" else "${alb.plays}× ${tr("putar", "plays")}",
                        coverTrack = alb.coverTrack,
                        fallbackIcon = Icons.Rounded.Album,
                        circularThumb = false,
                        coverRefreshKey = coverRefreshKey,
                        compact = isLandscape,
                        onClick = { if (alb.tracks.isNotEmpty()) onPlayTracks(alb.tracks, 0) },
                        modifier = Modifier.weight(1f)
                    )
                }
                spotlight.artist?.let { art ->
                    MiniSpotlightCard(
                        badge = "ARTIST OF THE DAY",
                        title = art.name,
                        subtitle = "${art.tracks.size} ${tr("lagu", "tracks")}",
                        metric = if (art.secs > 0L) "${art.plays}× • ${formatListeningDuration(art.secs)}" else "${art.plays}× ${tr("putar", "plays")}",
                        coverTrack = art.coverTrack,
                        fallbackIcon = Icons.Rounded.Person,
                        circularThumb = true,
                        coverRefreshKey = coverRefreshKey,
                        compact = isLandscape,
                        onClick = { if (art.tracks.isNotEmpty()) onPlayTracks(art.tracks, 0) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniSpotlightCard(
    badge: String,
    title: String,
    subtitle: String,
    metric: String,
    coverTrack: TrackMetadata?,
    fallbackIcon: ImageVector,
    circularThumb: Boolean,
    coverRefreshKey: Int,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalRampColors.current
    val context = LocalContext.current
    var thumb by remember(coverTrack?.uri, coverRefreshKey) {
        mutableStateOf(coverTrack?.let { CoverArtCache.peek(it.uri) })
    }
    LaunchedEffect(coverTrack?.uri, coverRefreshKey) {
        if (coverTrack != null && (thumb == null || coverRefreshKey > 0)) {
            thumb = CoverArtCache.getThumbnail(context, coverTrack.uri, coverTrack.fileName)
        }
    }

    Box(
        modifier = modifier
            .rampStyledCard(baseCorner = 16.dp, elevated = true)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = badge,
                color = colors.accent,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.7.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 42.dp else 48.dp)
                        .clip(if (circularThumb) CircleShape else RoundedCornerShape(11.dp))
                        .background(colors.cardSelectedBg),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumb != null) {
                        Image(bitmap = thumb!!, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(fallbackIcon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        color = colors.textSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = metric,
                        color = colors.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalyticsKpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val colors = LocalRampColors.current
    Box(
        modifier = modifier.rampStyledCard(baseCorner = 15.dp, elevated = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                Text(title, color = colors.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                text = value,
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActivityTrendCard(
    title: String,
    points: List<ChartPoint>,
    dailyGoalMode: Boolean,
    todaySecs: Long
) {
    val colors = LocalRampColors.current
    val maxSecs = remember(points) { (points.maxOfOrNull { it.valueSecs } ?: 0L).coerceAtLeast(60L) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .rampStyledCard(baseCorner = 16.dp, elevated = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                val peakMins = (maxSecs / 60L).coerceAtLeast(1L)
                Text(
                    text = "${tr("Puncak", "Peak")}: ${formatListeningDuration(maxSecs)}",
                    color = colors.textMuted,
                    fontSize = 10.sp
                )
            }

            if (dailyGoalMode) {
                val goalSecs = 3600L // 60 min daily audiophile session benchmark
                val rawFrac = (todaySecs.toFloat() / goalSecs.toFloat()).coerceIn(0f, 1f)
                val animFrac by animateFloatAsState(
                    targetValue = rawFrac,
                    animationSpec = tween(420, easing = FastOutSlowInEasing),
                    label = "dailyGoal"
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = tr("Sesi Harian (Target 60m)", "Daily Session (60m Goal)"),
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "${(rawFrac * 100f).roundToInt()}%",
                            color = colors.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animFrac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = colors.accent,
                        trackColor = colors.trackInactive
                    )
                }
            }

            if (points.isNotEmpty()) {
                val barAccent = colors.accent
                val barSecondary = colors.secondaryOrb
                val trackInactive = colors.trackInactive
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                ) {
                    val count = points.size
                    val gap = if (count > 10) 4.dp.toPx() else 8.dp.toPx()
                    val barW = ((size.width - gap * (count - 1)) / count.toFloat()).coerceAtLeast(4.dp.toPx())
                    val radius = CornerRadius(barW * 0.42f, barW * 0.42f)

                    // Subtle baseline
                    drawLine(
                        color = trackInactive.copy(alpha = 0.55f),
                        start = Offset(0f, size.height - 1f),
                        end = Offset(size.width, size.height - 1f),
                        strokeWidth = 1.dp.toPx()
                    )

                    points.forEachIndexed { idx, pt ->
                        val x = idx * (barW + gap)
                        val frac = (pt.valueSecs.toFloat() / maxSecs.toFloat()).coerceIn(0f, 1f)
                        val minH = if (pt.valueSecs > 0L) 6.dp.toPx() else 3.dp.toPx()
                        val h = (size.height * 0.92f * frac).coerceAtLeast(minH)
                        val topY = size.height - h
                        val brush = if (pt.isHighlighted) {
                            Brush.verticalGradient(listOf(barAccent, barSecondary.copy(alpha = 0.85f)))
                        } else if (pt.valueSecs > 0L) {
                            Brush.verticalGradient(listOf(barAccent.copy(alpha = 0.65f), barAccent.copy(alpha = 0.28f)))
                        } else {
                            Brush.verticalGradient(listOf(trackInactive.copy(alpha = 0.45f), trackInactive.copy(alpha = 0.22f)))
                        }
                        drawRoundRect(
                            brush = brush,
                            topLeft = Offset(x, topY),
                            size = Size(barW, h),
                            cornerRadius = radius
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    points.forEach { pt ->
                        Text(
                            text = pt.label,
                            color = if (pt.isHighlighted) colors.accent else colors.textMuted,
                            fontSize = if (points.size > 10) 8.5.sp else 10.sp,
                            fontWeight = if (pt.isHighlighted) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankedStatRow(
    rank: Int,
    title: String,
    subtitle: String,
    plays: Int,
    secs: Long,
    progressFraction: Float,
    coverTrack: TrackMetadata?,
    fallbackIcon: ImageVector,
    coverRefreshKey: Int,
    onClick: () -> Unit
) {
    val colors = LocalRampColors.current
    val context = LocalContext.current
    var thumb by remember(coverTrack?.uri, coverRefreshKey) {
        mutableStateOf(coverTrack?.let { CoverArtCache.peek(it.uri) })
    }
    LaunchedEffect(coverTrack?.uri, coverRefreshKey) {
        if (coverTrack != null && (thumb == null || coverRefreshKey > 0)) {
            thumb = CoverArtCache.getThumbnail(context, coverTrack.uri, coverTrack.fileName)
        }
    }

    val rankColor = when (rank) {
        1 -> Color(0xFFF4B942)
        2 -> Color(0xFFC0C9D6)
        3 -> Color(0xFFD98A4E)
        else -> colors.textMuted
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .rampStyledCard(baseCorner = 14.dp, selected = rank == 1)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "#$rank",
                color = rankColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                modifier = Modifier.width(26.dp),
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.cardSelectedBg),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(bitmap = thumb!!, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(fallbackIcon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (rank == 1) rankColor else colors.accent,
                    trackColor = colors.trackInactive.copy(alpha = 0.5f)
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("$plays×", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                if (secs > 0L) {
                    Text(formatListeningDuration(secs), color = colors.textMuted, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun EmptyPeriodMessage(period: StatsPeriod) {
    val colors = LocalRampColors.current
    val lang = LocalAppLang.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .rampStyledCard(baseCorner = 14.dp)
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = tr(
                "Belum ada aktivitas mendengarkan pada periode ${trLang(lang, period.labelId, period.labelEn)}.",
                "No listening activity recorded for the ${period.labelEn} period yet."
            ),
            color = colors.textSecondary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun QualityDistBar(label: String, count: Int, total: Int, barColor: Color) {
    val colors = LocalRampColors.current
    val frac = if (total > 0) count.toFloat() / total.toFloat() else 0f
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = colors.textSecondary, fontSize = 11.sp)
            Text("$count", color = colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(
            progress = { frac },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = barColor,
            trackColor = colors.trackInactive
        )
    }
}

private fun formatListeningDuration(totalSecs: Long): String {
    val s = totalSecs.coerceAtLeast(0L)
    val hrs = s / 3600L
    val mins = (s % 3600L) / 60L
    val remSecs = s % 60L
    return when {
        hrs > 0L -> "${hrs}h ${mins}m"
        mins > 0L -> "${mins}m"
        else -> "${remSecs}s"
    }
}

private fun computeStreakDays(dailyStats: Map<String, DailyListeningBucket>): Int {
    var streak = 0
    val todayBucket = dailyStats[dateKeyDaysAgo(0)]
    val startOffset = if (todayBucket != null && (todayBucket.listeningSecs > 0L || todayBucket.trackPlays.isNotEmpty())) 0 else 1
    for (i in startOffset until 366) {
        val b = dailyStats[dateKeyDaysAgo(i)]
        if (b != null && (b.listeningSecs > 0L || b.trackPlays.isNotEmpty())) {
            streak++
        } else {
            break
        }
    }
    return streak
}

private fun computeSpotlightOfTheDay(
    tracks: List<TrackMetadata>,
    trackMap: Map<String, TrackMetadata>,
    userData: UserAppData
): SpotlightOfTheDay {
    val todayKey = formatDateKey()
    val todayBucket = userData.dailyStats[todayKey]
    val hasTodayActivity = todayBucket != null && (todayBucket.trackPlays.isNotEmpty() || todayBucket.trackSecs.isNotEmpty())

    if (hasTodayActivity && todayBucket != null) {
        val uris = (todayBucket.trackPlays.keys + todayBucket.trackSecs.keys).distinct()
        val rankedSongs = uris.mapNotNull { u ->
            val t = trackMap[u] ?: return@mapNotNull null
            RankedTrackStat(
                track = t,
                plays = (todayBucket.trackPlays[u] ?: 0).coerceAtLeast(if ((todayBucket.trackSecs[u] ?: 0L) > 0L) 1 else 0),
                secs = todayBucket.trackSecs[u] ?: 0L
            )
        }.sortedWith(compareByDescending<RankedTrackStat> { it.plays }.thenByDescending { it.secs })

        val topAlbums = aggregateGroupStats(rankedSongs, tracks, groupByAlbum = true)
        val topArtists = aggregateGroupStats(rankedSongs, tracks, groupByAlbum = false)

        if (rankedSongs.isNotEmpty()) {
            return SpotlightOfTheDay(
                isFromToday = true,
                song = rankedSongs.firstOrNull(),
                album = topAlbums.firstOrNull(),
                artist = topArtists.firstOrNull()
            )
        }
    }

    // Fallback: All-time top or most recently played so cards stay informative before first play today
    val fallbackSongs = userData.playCounts.entries
        .sortedByDescending { it.value }
        .mapNotNull { (u, c) -> trackMap[u]?.let { RankedTrackStat(it, c, 0L) } }
        .ifEmpty {
            userData.recentUris.mapNotNull { u -> trackMap[u]?.let { RankedTrackStat(it, 1, 0L) } }
        }

    val fallbackAlbums = aggregateGroupStats(fallbackSongs, tracks, groupByAlbum = true)
    val fallbackArtists = aggregateGroupStats(fallbackSongs, tracks, groupByAlbum = false)

    return SpotlightOfTheDay(
        isFromToday = false,
        song = fallbackSongs.firstOrNull(),
        album = fallbackAlbums.firstOrNull(),
        artist = fallbackArtists.firstOrNull()
    )
}

private fun aggregateGroupStats(
    rankedSongs: List<RankedTrackStat>,
    allTracks: List<TrackMetadata>,
    groupByAlbum: Boolean
): List<RankedGroupStat> {
    if (rankedSongs.isEmpty()) return emptyList()
    val grouped = rankedSongs.groupBy { if (groupByAlbum) it.track.album else it.track.artist }
    return grouped.entries.map { (groupName, list) ->
        val totalPlays = list.sumOf { it.plays }
        val totalSecs = list.sumOf { it.secs }
        val matchingLibraryTracks = allTracks.filter {
            if (groupByAlbum) it.album == groupName else it.artist == groupName
        }.ifEmpty { list.map { it.track } }
        val bestTrack = list.maxWithOrNull(compareBy<RankedTrackStat> { it.plays }.thenBy { it.secs })?.track
            ?: matchingLibraryTracks.firstOrNull()
        val sub = if (groupByAlbum) (bestTrack?.artist ?: "") else "${matchingLibraryTracks.size}"
        RankedGroupStat(
            name = groupName,
            subtitle = sub,
            plays = totalPlays,
            secs = totalSecs,
            tracks = matchingLibraryTracks,
            coverTrack = bestTrack
        )
    }.sortedWith(compareByDescending<RankedGroupStat> { it.plays }.thenByDescending { it.secs })
}

private fun computePeriodSnapshot(
    period: StatsPeriod,
    tracks: List<TrackMetadata>,
    trackMap: Map<String, TrackMetadata>,
    userData: UserAppData,
    lang: AppLanguage
): PeriodStatsSnapshot {
    val locale = if (lang == AppLanguage.ID) Locale("in", "ID") else Locale.US
    val todayCal = Calendar.getInstance()
    val todayKey = formatDateKey()
    val streak = computeStreakDays(userData.dailyStats)

    val periodBuckets: List<DailyListeningBucket>
    val totalDays: Int
    val subtitle: String
    val chartTitleId: String
    val chartTitleEn: String
    val chartPoints: List<ChartPoint>
    var vsYesterdayPct: Int? = null

    when (period) {
        StatsPeriod.DAILY -> {
            val todayB = userData.dailyStats[todayKey]
            val yesterdayB = userData.dailyStats[dateKeyDaysAgo(1)]
            periodBuckets = listOfNotNull(todayB)
            totalDays = 1
            subtitle = SimpleDateFormat("EEEE, d MMM yyyy", locale).format(todayCal.time)
            chartTitleId = "Aktivitas 7 Hari Terakhir (Sorotan Hari Ini)"
            chartTitleEn = "Last 7 Days Activity (Today Highlighted)"

            val ySecs = yesterdayB?.listeningSecs ?: 0L
            val tSecs = todayB?.listeningSecs ?: 0L
            if (ySecs > 0L) {
                vsYesterdayPct = (((tSecs - ySecs).toFloat() / ySecs.toFloat()) * 100f).roundToInt()
            } else if (tSecs > 0L) {
                vsYesterdayPct = 100
            }

            val dayFmt = SimpleDateFormat("EEE", locale)
            chartPoints = (6 downTo 0).map { offset ->
                val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
                val key = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
                ChartPoint(
                    label = dayFmt.format(c.time).take(3),
                    valueSecs = userData.dailyStats[key]?.listeningSecs ?: 0L,
                    isHighlighted = offset == 0
                )
            }
        }

        StatsPeriod.WEEKLY -> {
            val keys = (6 downTo 0).map { dateKeyDaysAgo(it) }
            periodBuckets = keys.mapNotNull { userData.dailyStats[it] }
            totalDays = 7
            val startCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }
            val rangeFmt = SimpleDateFormat("d MMM", locale)
            subtitle = "${rangeFmt.format(startCal.time)} – ${rangeFmt.format(todayCal.time)}"
            chartTitleId = "Grafik Mendengarkan Mingguan (7 Hari)"
            chartTitleEn = "Weekly Listening Chart (7 Days)"

            val dayFmt = SimpleDateFormat("EEE", locale)
            chartPoints = (6 downTo 0).map { offset ->
                val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
                val key = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
                ChartPoint(
                    label = dayFmt.format(c.time).take(3),
                    valueSecs = userData.dailyStats[key]?.listeningSecs ?: 0L,
                    isHighlighted = offset == 0
                )
            }
        }

        StatsPeriod.MONTHLY -> {
            val yearMonthPrefix = SimpleDateFormat("yyyy-MM", Locale.US).format(todayCal.time)
            val daysInMonth = todayCal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val currentDay = todayCal.get(Calendar.DAY_OF_MONTH)
            periodBuckets = userData.dailyStats.values.filter { it.dateKey.startsWith(yearMonthPrefix) }
            totalDays = currentDay
            subtitle = SimpleDateFormat("MMMM yyyy", locale).format(todayCal.time)
            chartTitleId = "Tren Mendengarkan Bulanan (Per Minggu)"
            chartTitleEn = "Monthly Listening Trend (By Week)"

            // Group month days into 4-5 weekly blocks (W1..W5)
            val weekSums = LongArray(5)
            periodBuckets.forEach { b ->
                val day = b.dateKey.substringAfterLast("-").toIntOrNull() ?: 1
                val wIdx = ((day - 1) / 7).coerceIn(0, 4)
                weekSums[wIdx] += b.listeningSecs
            }
            val currentWeekIdx = ((currentDay - 1) / 7).coerceIn(0, 4)
            val weekCount = if (daysInMonth > 28) 5 else 4
            chartPoints = (0 until weekCount).map { w ->
                val startD = w * 7 + 1
                val endD = (startD + 6).coerceAtMost(daysInMonth)
                ChartPoint(
                    label = "$startD-$endD",
                    valueSecs = weekSums[w],
                    isHighlighted = w == currentWeekIdx
                )
            }
        }

        StatsPeriod.YEARLY -> {
            val yearPrefix = SimpleDateFormat("yyyy", Locale.US).format(todayCal.time)
            val currentMonthIdx = todayCal.get(Calendar.MONTH)
            periodBuckets = userData.dailyStats.values.filter { it.dateKey.startsWith(yearPrefix) }
            totalDays = todayCal.get(Calendar.DAY_OF_YEAR)
            subtitle = "${trLang(lang, "Tahun", "Year")} $yearPrefix"
            chartTitleId = "Grafik Mendengarkan Tahunan (Jan – Des)"
            chartTitleEn = "Yearly Listening Chart (Jan – Dec)"

            val monthSums = LongArray(12)
            periodBuckets.forEach { b ->
                val m = b.dateKey.split("-").getOrNull(1)?.toIntOrNull() ?: 1
                monthSums[(m - 1).coerceIn(0, 11)] += b.listeningSecs
            }
            val monthNames = if (lang == AppLanguage.ID) {
                listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
            } else {
                listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            }
            chartPoints = (0 until 12).map { m ->
                ChartPoint(
                    label = monthNames[m],
                    valueSecs = monthSums[m],
                    isHighlighted = m == currentMonthIdx
                )
            }
        }

        StatsPeriod.ALL_TIME -> {
            periodBuckets = userData.dailyStats.values.toList()
            totalDays = periodBuckets.size.coerceAtLeast(1)
            subtitle = trLang(lang, "Sepanjang Waktu", "All-Time History")
            chartTitleId = "Aktivitas 6 Bulan Terakhir"
            chartTitleEn = "Last 6 Months Activity"

            val monthFmt = SimpleDateFormat("MMM", locale)
            chartPoints = (5 downTo 0).map { offset ->
                val c = Calendar.getInstance().apply { add(Calendar.MONTH, -offset) }
                val ym = SimpleDateFormat("yyyy-MM", Locale.US).format(c.time)
                val sum = userData.dailyStats.values
                    .filter { it.dateKey.startsWith(ym) }
                    .sumOf { it.listeningSecs }
                ChartPoint(
                    label = monthFmt.format(c.time),
                    valueSecs = sum,
                    isHighlighted = offset == 0
                )
            }
        }
    }

    val mergedPlays = mutableMapOf<String, Int>()
    val mergedSecs = mutableMapOf<String, Long>()
    var bucketSecsSum = 0L
    var activeDays = 0

    periodBuckets.forEach { b ->
        bucketSecsSum += b.listeningSecs
        if (b.listeningSecs > 0L || b.trackPlays.isNotEmpty()) activeDays++
        b.trackPlays.forEach { (u, c) -> mergedPlays[u] = (mergedPlays[u] ?: 0) + c }
        b.trackSecs.forEach { (u, s) -> mergedSecs[u] = (mergedSecs[u] ?: 0L) + s }
    }

    // For ALL_TIME, blend legacy playCounts & totalListeningSecs so prior history is never lost
    val finalListeningSecs = if (period == StatsPeriod.ALL_TIME) {
        max(bucketSecsSum, userData.totalListeningSecs)
    } else {
        bucketSecsSum
    }

    if (period == StatsPeriod.ALL_TIME) {
        userData.playCounts.forEach { (u, c) ->
            val cur = mergedPlays[u] ?: 0
            if (c > cur) mergedPlays[u] = c
        }
    }

    val allUris = (mergedPlays.keys + mergedSecs.keys).distinct()
    val rankedTracks = allUris.mapNotNull { u ->
        val t = trackMap[u] ?: return@mapNotNull null
        val plays = (mergedPlays[u] ?: 0).coerceAtLeast(if ((mergedSecs[u] ?: 0L) > 0L) 1 else 0)
        val secs = mergedSecs[u] ?: 0L
        RankedTrackStat(track = t, plays = plays, secs = secs)
    }.sortedWith(compareByDescending<RankedTrackStat> { it.plays }.thenByDescending { it.secs })

    val topAlbums = aggregateGroupStats(rankedTracks, tracks, groupByAlbum = true).take(15)
    val topArtists = aggregateGroupStats(rankedTracks, tracks, groupByAlbum = false).take(15)

    val genreCounts = mutableMapOf<String, Int>()
    rankedTracks.forEach { st ->
        val g = st.track.genre.ifBlank { "Unknown" }
        genreCounts[g] = (genreCounts[g] ?: 0) + st.plays
    }
    val topGenres = genreCounts.entries.sortedByDescending { it.value }.map { it.key to it.value }.take(6)

    val totalPlays = mergedPlays.values.sum()
    val uniqueArtists = rankedTracks.map { it.track.artist }.distinct().size

    return PeriodStatsSnapshot(
        subtitle = subtitle,
        listeningSecs = finalListeningSecs,
        totalPlays = totalPlays,
        uniqueTracks = rankedTracks.size,
        uniqueArtists = uniqueArtists,
        activeDays = activeDays,
        totalDaysInPeriod = totalDays,
        currentStreakDays = streak,
        vsYesterdayPct = vsYesterdayPct,
        chartTitleId = chartTitleId,
        chartTitleEn = chartTitleEn,
        chartPoints = chartPoints,
        topTracks = rankedTracks.take(15),
        topAlbums = topAlbums,
        topArtists = topArtists,
        topGenres = topGenres
    )
}
