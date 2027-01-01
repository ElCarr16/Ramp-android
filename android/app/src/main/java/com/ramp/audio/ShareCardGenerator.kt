package com.ramp.audio

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.ramp_core.QualityTier
import uniffi.ramp_core.TrackMetadata
import uniffi.ramp_core.extractCoverArtFromFd
import java.io.File
import java.io.FileOutputStream

/**
 * [ID] Generator kartu gambar poster PNG resolusi tinggi (`1080 × 1350`) untuk berbagi
 * **Lyric Card** dan **Song of the Day Spotlight Card** mengikuti palet tema RAMP aktif,
 * lalu membukanya melalui Android Share Sheet (`FileProvider`).
 *
 * [EN] High-resolution (`1080 × 1350`) PNG poster card generator for sharing **Lyric Cards**
 * and **Song of the Day Spotlight Cards** styled with the active RAMP theme palette, then
 * dispatching them via the Android Share Sheet (`FileProvider`).
 */
object ShareCardGenerator {

    private const val CARD_W = 1080
    private const val CARD_H = 1350

    /**
     * [ID] Merender kartu lirik PNG (1–5 baris pilihan) dan membuka dialog berbagi Android.
     * [EN] Renders a PNG Lyric Card (1–5 selected lines) and launches the Android Share Sheet.
     */
    suspend fun shareLyricCard(
        context: Context,
        track: TrackMetadata,
        lyricLines: List<String>,
        colors: RampColors
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val cover = decodeTrackBitmap(context, track)
            val bmp = renderPosterBitmap(
                badgeText = "LYRICS • ${tierLabel(track.qualityTier)}",
                headlineLines = lyricLines.take(6),
                track = track,
                metricFooter = null,
                cover = cover,
                colors = colors
            )
            val file = writeCardPng(context, bmp, "ramp_lyrics_${System.currentTimeMillis()}.png")
            bmp.recycle()
            cover?.recycle()
            launchShareIntent(context, file, "${track.title} — ${track.artist}")
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * [ID] Merender kartu poster **Song of the Day** PNG dan membuka dialog berbagi Android.
     * [EN] Renders a PNG **Song of the Day** Spotlight poster card and launches the Android Share Sheet.
     */
    suspend fun shareSpotlightCard(
        context: Context,
        track: TrackMetadata,
        playsText: String,
        dateLabel: String,
        colors: RampColors
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val cover = decodeTrackBitmap(context, track)
            val bmp = renderPosterBitmap(
                badgeText = "SONG OF THE DAY • $dateLabel",
                headlineLines = listOf(track.title, track.artist),
                track = track,
                metricFooter = playsText,
                cover = cover,
                colors = colors,
                spotlightHero = true
            )
            val file = writeCardPng(context, bmp, "ramp_spotlight_${System.currentTimeMillis()}.png")
            bmp.recycle()
            cover?.recycle()
            launchShareIntent(context, file, "Song of the Day: ${track.title} — ${track.artist}")
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * [ID] Merender komposisi poster 1080×1350 dengan latar belakang gradien, aura warna aksen,
     * kartu kaca, sampul berujung bulat, teks lirik/sorotan, dan watermark RAMP.
     * [EN] Composes a 1080×1350 poster with vertical gradient backdrop, accent glow orbs,
     * frosted panel, rounded album artwork, lyric/spotlight typography, and RAMP watermark.
     */
    private fun renderPosterBitmap(
        badgeText: String,
        headlineLines: List<String>,
        track: TrackMetadata,
        metricFooter: String?,
        cover: Bitmap?,
        colors: RampColors,
        spotlightHero: Boolean = false
    ): Bitmap {
        val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgTop = colors.bgTop.toArgb()
        val bgBot = colors.bgBottom.toArgb()
        val accent = colors.accent.toArgb()
        val orb2 = colors.secondaryOrb.toArgb()
        val primaryTxt = colors.textPrimary.toArgb()
        val secondaryTxt = colors.textSecondary.toArgb()

        // ID: 1. Latar gradien dasar | EN: 1. Base vertical gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(), bgTop, bgBot, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(), bgPaint)

        // ID: 2. Dua orb pendar ambient warna aksen & sekunder | EN: 2. Dual ambient accent & secondary glow orbs
        val orb1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                CARD_W * 0.18f, CARD_H * 0.18f, CARD_W * 0.78f,
                intArrayOf(withAlpha(accent, 110), 0x00000000),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(), orb1Paint)

        val orb2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                CARD_W * 0.86f, CARD_H * 0.82f, CARD_W * 0.75f,
                intArrayOf(withAlpha(orb2, 95), 0x00000000),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(), orb2Paint)

        // ID: 3. Panel kartu utama semi-transparan dengan tepi berkilau | EN: 3. Translucent main card container with luminous border
        val cardRect = RectF(72f, 84f, CARD_W - 72f, CARD_H - 84f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(colors.panelBg.toArgb(), if (colors.isDark) 210 else 232)
        }
        canvas.drawRoundRect(cardRect, 52f, 52f, cardPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = withAlpha(accent, 120)
        }
        canvas.drawRoundRect(cardRect, 52f, 52f, borderPaint)

        // ID: 4. Lencana bagian atas (LYRICS / SONG OF THE DAY) | EN: 4. Top header pill badge
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText(badgeText.uppercase(), 126f, 174f, badgePaint)

        if (spotlightHero) {
            // ID: Tata letak Spotlight: sampul album besar di tengah + judul/artis + metrik hari ini | EN: Spotlight hero layout: centered large cover + title/artist + daily metrics
            val artSize = 520f
            val artLeft = (CARD_W - artSize) / 2f
            val artTop = 232f
            drawRoundedArtwork(canvas, cover, RectF(artLeft, artTop, artLeft + artSize, artTop + artSize), 42f, accent)

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryTxt
                textSize = 54f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            drawWrappedText(canvas, track.title, titlePaint, 126f, 810f, CARD_W - 252, Layout.Alignment.ALIGN_CENTER, maxLines = 2)

            val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryTxt
                textSize = 34f
            }
            drawWrappedText(canvas, "${track.artist} • ${track.album}", artistPaint, 126f, 955f, CARD_W - 252, Layout.Alignment.ALIGN_CENTER, maxLines = 2)

            if (!metricFooter.isNullOrBlank()) {
                val pillRect = RectF(220f, 1060f, CARD_W - 220f, 1138f)
                val pillFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 42) }
                canvas.drawRoundRect(pillRect, 40f, 40f, pillFill)
                canvas.drawRoundRect(pillRect, 40f, 40f, borderPaint)
                val metricPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accent
                    textSize = 32f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(metricFooter, CARD_W / 2f, 1111f, metricPaint)
            }
        } else {
            // ID: Tata letak Lyric Card: header sampul + judul lagu + kutipan lirik besar | EN: Lyric Card layout: compact artwork header + large wrapped lyric quotation
            val artRect = RectF(126f, 215f, 266f, 355f)
            drawRoundedArtwork(canvas, cover, artRect, 24f, accent)

            val tPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryTxt
                textSize = 38f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            drawWrappedText(canvas, track.title, tPaint, 294f, 232f, CARD_W - 420, Layout.Alignment.ALIGN_NORMAL, maxLines = 2)

            val aPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryTxt
                textSize = 27f
            }
            drawWrappedText(canvas, "${track.artist} • ${track.album}", aPaint, 294f, 316f, CARD_W - 420, Layout.Alignment.ALIGN_NORMAL, maxLines = 1)

            val bodyText = headlineLines.joinToString("\n\n")
            val fontSize = when {
                bodyText.length > 260 -> 38f
                bodyText.length > 160 -> 46f
                else -> 54f
            }
            val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryTxt
                textSize = fontSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            drawWrappedText(canvas, bodyText, lyricPaint, 126f, 430f, CARD_W - 252, Layout.Alignment.ALIGN_NORMAL, maxLines = 11)
        }

        // ID: 5. Footer watermark RAMP Audiophile + info format audio | EN: 5. Footer RAMP Audiophile watermark & audio format tag
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(secondaryTxt, 65)
            strokeWidth = 2f
        }
        canvas.drawLine(126f, CARD_H - 178f, CARD_W - 126f, CARD_H - 178f, divPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("RAMP AUDIOPHILE", 126f, CARD_H - 124f, brandPaint)

        val fmtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryTxt
            textSize = 24f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("${track.formatAudio} • ${tierLabel(track.qualityTier)}", CARD_W - 126f, CARD_H - 126f, fmtPaint)

        return bmp
    }

    /** [ID] Menggambar sampul album dengan sudut membulat (atau placeholder warna aksen). | [EN] Draws rounded-corner album artwork (or an accent placeholder). */
    private fun drawRoundedArtwork(canvas: Canvas, cover: Bitmap?, rect: RectF, radius: Float, accent: Int) {
        val save = canvas.save()
        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        if (cover != null) {
            val scale = maxOf(rect.width() / cover.width, rect.height() / cover.height)
            val drawW = cover.width * scale
            val drawH = cover.height * scale
            val left = rect.centerX() - drawW / 2f
            val top = rect.centerY() - drawH / 2f
            canvas.drawBitmap(cover, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 45) }
            canvas.drawRect(rect, ph)
            val note = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = rect.width() * 0.36f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            canvas.drawText("♫", rect.centerX(), rect.centerY() + rect.height() * 0.12f, note)
        }
        canvas.restoreToCount(save)
    }

    /** [ID] Menggambar teks multi-baris otomatis memakai `StaticLayout`. | [EN] Draws auto-wrapped multi-line text using `StaticLayout`. */
    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        align: Layout.Alignment,
        maxLines: Int
    ) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(100))
            .setAlignment(align)
            .setLineSpacing(10f, 1.1f)
            .setMaxLines(maxLines)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    /** [ID] Mendekode bitmap cover art trek dari cache kustom atau tag tersemat Rust. | [EN] Decodes track cover art bitmap from custom cache or embedded Rust tags. */
    private fun decodeTrackBitmap(context: Context, track: TrackMetadata): Bitmap? {
        return try {
            val customBytes = OnlineServices.loadCustomCoverBytes(context, track.uri)
            val raw = customBytes ?: context.contentResolver.openFileDescriptor(Uri.parse(track.uri), "r")?.use { pfd ->
                extractCoverArtFromFd(pfd.detachFd(), track.fileName)
            } ?: return null
            BitmapFactory.decodeByteArray(raw, 0, raw.size)
        } catch (_: Exception) {
            null
        }
    }

    /** [ID] Menyimpan bitmap ke direktori cache `shared_cards/` dan membersihkan file lama (> 6 file). | [EN] Saves bitmap into `shared_cards/` cache directory and prunes older files (> 6 files). */
    private fun writeCardPng(context: Context, bmp: Bitmap, fileName: String): File {
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        return outFile
    }

    /** [ID] Membuka chooser berbagi Android dengan URI `FileProvider` aman. | [EN] Opens the Android share chooser with a secure `FileProvider` content URI. */
    private fun launchShareIntent(context: Context, file: File, caption: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share RAMP Card").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun tierLabel(tier: QualityTier): String = when (tier) {
        QualityTier.HI_RES -> "HI-RES"
        QualityTier.LOSSLESS -> "SQ"
        QualityTier.HIGH_QUALITY -> "HQ"
        QualityTier.STANDARD -> "STD"
    }

    private fun withAlpha(argb: Int, alpha: Int): Int {
        return (alpha.coerceIn(0, 255) shl 24) or (argb and 0x00FFFFFF)
    }
}
