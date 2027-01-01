package com.ramp.audio

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import uniffi.ramp_core.QualityTier
import uniffi.ramp_core.TrackMetadata

/**
 * [ID] Provider Widget Layar Utama RAMP ukuran ringkas (4×1) dengan sampul, judul/artis,
 * lencana kualitas audio, dan kontrol Previous / Play-Pause / Next.
 * [EN] Compact 4×1 RAMP Home Screen Widget provider with cover art, title/artist, quality badge,
 * and Previous / Play-Pause / Next transport controls.
 */
class RampCompactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        RampWidgetUpdater.updateAll(context)
    }
}

/**
 * [ID] Provider Widget Layar Utama RAMP ukuran besar (4×2) dengan sampul album 96 dp,
 * spesifikasi audio, judul/artis, dan kontrol transport penuh.
 * [EN] Large 4×2 RAMP Home Screen Widget provider with 96 dp album art, audio specs,
 * title/artist, and full transport controls.
 */
class RampLargeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        RampWidgetUpdater.updateAll(context)
    }
}

/**
 * [ID] Utilitas pembaruan sinkron untuk seluruh instance Widget Layar Utama RAMP (4×1 & 4×2)
 * setiap kali trek, status putar/jeda, atau sampul berubah pada [RampPlaybackService].
 * [EN] Synchronized updater for all RAMP Home Screen Widget instances (4×1 & 4×2) whenever
 * the active track, play/pause state, or cover art updates in [RampPlaybackService].
 */
object RampWidgetUpdater {

    private const val ACTION_PLAY_PAUSE = "com.ramp.audio.ACTION_PLAY_PAUSE"
    private const val ACTION_NEXT = "com.ramp.audio.ACTION_NEXT"
    private const val ACTION_PREV = "com.ramp.audio.ACTION_PREV"

    /**
     * [ID] Memperbarui semua widget Compact (4×1) dan Large (4×2) yang terpasang di layar utama.
     * [EN] Updates every pinned Compact (4×1) and Large (4×2) widget on the user's home screen.
     */
    fun updateAll(
        context: Context,
        track: TrackMetadata? = RampPlaybackService.uiState.value.currentTrack,
        isPlaying: Boolean = RampPlaybackService.uiState.value.isPlaying,
        coverBitmap: Bitmap? = null,
        specText: String? = null
    ) {
        val manager = AppWidgetManager.getInstance(context)
        val compactIds = manager.getAppWidgetIds(ComponentName(context, RampCompactWidgetProvider::class.java))
        val largeIds = manager.getAppWidgetIds(ComponentName(context, RampLargeWidgetProvider::class.java))
        if (compactIds.isEmpty() && largeIds.isEmpty()) return

        if (compactIds.isNotEmpty()) {
            val views = buildViews(context, R.layout.widget_ramp_compact, track, isPlaying, coverBitmap, specText, isLarge = false)
            compactIds.forEach { manager.updateAppWidget(it, views) }
        }
        if (largeIds.isNotEmpty()) {
            val views = buildViews(context, R.layout.widget_ramp_large, track, isPlaying, coverBitmap, specText, isLarge = true)
            largeIds.forEach { manager.updateAppWidget(it, views) }
        }
    }

    /**
     * [ID] Membangun [RemoteViews] untuk tata letak widget tertentu lengkap dengan `PendingIntent` kontrol.
     * [EN] Builds [RemoteViews] for a given widget layout wired with transport & launch `PendingIntent`s.
     */
    private fun buildViews(
        context: Context,
        layoutId: Int,
        track: TrackMetadata?,
        isPlaying: Boolean,
        coverBitmap: Bitmap?,
        specText: String?,
        isLarge: Boolean
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutId)
        val title = track?.title ?: "RAMP Audiophile"
        val artist = track?.let { "${it.artist} • ${it.album}" } ?: "Tap to open library"
        val badge = when (track?.qualityTier) {
            QualityTier.HI_RES -> "HI-RES"
            QualityTier.LOSSLESS -> "SQ"
            QualityTier.HIGH_QUALITY -> "HQ"
            QualityTier.STANDARD -> "STD"
            null -> "RAMP"
        }

        views.setTextViewText(R.id.widget_title, title)
        views.setTextViewText(R.id.widget_artist, artist)
        views.setTextViewText(R.id.widget_badge, badge)
        if (isLarge) {
            views.setTextViewText(
                R.id.widget_spec,
                specText ?: track?.formatAudio ?: "Rust Hi-Res Audio"
            )
        }

        if (coverBitmap != null) {
            views.setImageViewBitmap(R.id.widget_cover, coverBitmap)
        } else {
            views.setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher)
        }

        val playIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        views.setImageViewResource(R.id.widget_play_pause, playIcon)

        // ID: Ketuk root/sampul membuka MainActivity; tombol transport memicu RampPlaybackService | EN: Root/cover tap opens MainActivity; transport buttons trigger RampPlaybackService
        val openApp = PendingIntent.getActivity(
            context,
            200,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        views.setOnClickPendingIntent(R.id.widget_root, openApp)
        views.setOnClickPendingIntent(R.id.widget_cover, openApp)
        views.setOnClickPendingIntent(R.id.widget_prev, serviceAction(context, ACTION_PREV, 201))
        views.setOnClickPendingIntent(R.id.widget_play_pause, serviceAction(context, ACTION_PLAY_PAUSE, 202))
        views.setOnClickPendingIntent(R.id.widget_next, serviceAction(context, ACTION_NEXT, 203))
        return views
    }

    /** [ID] Membuat `PendingIntent` menuju [RampPlaybackService] untuk tombol widget. | [EN] Creates a service `PendingIntent` for widget control buttons. */
    private fun serviceAction(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, RampPlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
