package com.ramp.audio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * [ID] Bilah pencari (seek bar) interaktif bergaya gelombang sinus animasi. Saat memutar dan
 * tidak diseret, segmen aktif merender gelombang berjalan pada tahap draw (`DrawScope`) tanpa
 * rekomposisi berlebih, dilengkapi gestur tap/drag haptik dan scrub bubble pratinjau waktu.
 *
 * [EN] Interactive animated sine-wave seek bar. While playing and not dragging, the active
 * segment renders a traveling wave inside the draw pass (`DrawScope`) to avoid extra recompositions,
 * supporting tap/drag gestures with haptics and a floating time-preview scrub bubble.
 *
 * @param progress [ID] Posisi pemutaran saat ini (`0f..1f`). | [EN] Current playback position (`0f..1f`).
 * @param isPlaying [ID] Status pemutaran aktif (mengendalikan amplitudo gelombang). | [EN] Active playback state (controls wave amplitude).
 * @param onSeek [ID] Callback saat ketukan atau seretan selesai. | [EN] Callback invoked when a tap or drag seek finishes.
 * @param modifier [ID] Modifier tata letak opsional. | [EN] Optional layout modifier.
 * @param durationMs [ID] Total durasi trek (ms) untuk pratinjau scrub bubble. | [EN] Total track duration (ms) for the scrub bubble preview.
 * @param activeColor [ID] Warna gelombang aktif, efek pendar, dan thumb. | [EN] Active wave, glow, and thumb color.
 * @param trackColor [ID] Warna lintasan tidak aktif. | [EN] Inactive track color.
 */
@Composable
fun WavySeekBar(
    progress: Float,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Long = 0L,
    loopStartFraction: Float? = null,
    loopEndFraction: Float? = null,
    activeColor: Color = LocalRampColors.current.accent,
    trackColor: Color = LocalRampColors.current.trackInactive
) {
    val colors = LocalRampColors.current
    val haptic = LocalHapticFeedback.current
    // ID: State scrub lokal agar thumb responsif sebelum seek diterapkan | EN: Local scrub state so the thumb responds immediately before seeking
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(progress) }
    var lastHapticSec by remember { mutableLongStateOf(-1L) }
    val shownProgress = (if (isDragging) dragProgress else progress).coerceIn(0f, 1f)

    // ID: Transisi amplitudo gelombang (mengembang saat putar, melurus saat jeda/drag) | EN: Wave amplitude transition (active while playing, flat when paused/dragging)
    val amplitudeFactor = animateFloatAsState(
        targetValue = if (isPlaying && !isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "waveAmplitude"
    )

    // ID: Pergeseran fase kontinu 0..2π (1050 ms/siklus) untuk gelombang berjalan | EN: Continuous 0..2π phase shift (1050 ms/cycle) for traveling wave motion
    val infiniteTransition = rememberInfiniteTransition(label = "wavePhase")
    val phaseState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val totalWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                // ID: Gestur ketuk tunggal untuk melompat langsung ke rasio posisi X | EN: Single-tap gesture to jump directly to horizontal ratio X
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSeek(ratio)
                    }
                }
                // ID: Gestur seret horizontal untuk scrubbing halus & pratinjau real-time | EN: Horizontal drag gesture for smooth scrubbing & live time preview
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragProgress = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val next = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            dragProgress = next
                            if (durationMs > 0L) {
                                val sec = ((next * durationMs) / 1000L).toLong()
                                if (sec != lastHapticSec) {
                                    lastHapticSec = sec
                                }
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSeek(dragProgress)
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                }
        ) {
            val centerY = size.height / 2f
            val width = size.width
            val activeX = width * shownProgress
            val strokePx = if (isDragging) 5.dp.toPx() else 3.8.dp.toPx()

            // ID: Lintasan tidak aktif (garis lurus dari thumb ke ujung kanan) | EN: Inactive track (straight line from thumb to right edge)
            if (activeX < width) {
                drawLine(
                    color = trackColor,
                    start = Offset(activeX, centerY),
                    end = Offset(width, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }

            // ID: Sorotan rentang & penanda pin A–B Loop bila aktif | EN: A–B Loop segment highlight & vertical pin markers when active
            if (loopStartFraction != null) {
                val loopColor = Color(0xFFF4B942)
                val xA = (width * loopStartFraction.coerceIn(0f, 1f))
                if (loopEndFraction != null) {
                    val xB = (width * loopEndFraction.coerceIn(0f, 1f))
                    val leftX = minOf(xA, xB)
                    val rightX = maxOf(xA, xB)
                    drawLine(
                        color = loopColor.copy(alpha = 0.38f),
                        start = Offset(leftX, centerY),
                        end = Offset(rightX, centerY),
                        strokeWidth = strokePx + 6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = loopColor,
                        start = Offset(xB, centerY - 9.dp.toPx()),
                        end = Offset(xB, centerY + 9.dp.toPx()),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                drawLine(
                    color = loopColor,
                    start = Offset(xA, centerY - 9.dp.toPx()),
                    end = Offset(xA, centerY + 9.dp.toPx()),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // ID: Gelombang sinus aktif y(x) = centerY + A*sin((x/λ)*2π - φ); fase dibaca di draw pass | EN: Active sine wave y(x) = centerY + A*sin((x/λ)*2π - φ); phase read only in draw pass
            if (activeX > 1f) {
                val amp = 3.6.dp.toPx() * amplitudeFactor.value
                val phase = phaseState.value
                val wavelength = 24.dp.toPx()
                val path = Path()
                val step = 3.5f
                var x = 0f
                while (x <= activeX) {
                    val y = centerY + amp * sin((x / wavelength) * (2.0 * PI).toFloat() - phase)
                    if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                    x += step
                }
                val endY = centerY + amp * sin((activeX / wavelength) * (2.0 * PI).toFloat() - phase)
                path.lineTo(activeX, endY)

                // ID: Lapisan outer glow lembut di belakang gelombang | EN: Soft outer glow layer behind the main wave
                drawPath(
                    path = path,
                    color = activeColor.copy(alpha = 0.28f),
                    style = Stroke(width = strokePx + 4.dp.toPx(), cap = StrokeCap.Round)
                )
                // ID: Garis inti gelombang aktif | EN: Primary active wave stroke
                drawPath(
                    path = path,
                    color = activeColor,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // ID: Efek pendar & handle thumb (membesar saat diseret) | EN: Thumb halo glow & handle (expands while dragging)
            if (isDragging) {
                drawCircle(
                    color = activeColor.copy(alpha = 0.28f),
                    radius = 13.dp.toPx(),
                    center = Offset(activeX, centerY)
                )
            }
            drawCircle(
                color = Color.White,
                radius = if (isDragging) 8.5.dp.toPx() else 6.dp.toPx(),
                center = Offset(activeX, centerY)
            )
            drawCircle(
                color = activeColor,
                radius = if (isDragging) 5.dp.toPx() else 3.5.dp.toPx(),
                center = Offset(activeX, centerY)
            )
        }

        // ID: Gelembung pratinjau waktu (scrub bubble) melayang di atas thumb saat drag | EN: Floating time-preview scrub bubble shown above the thumb while dragging
        AnimatedVisibility(
            visible = isDragging && durationMs > 0L,
            enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.85f),
            exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset {
                    // ID: Batasi offset X agar gelembung tidak terpotong di tepi layar | EN: Clamp horizontal offset so the bubble stays within screen bounds
                    val thumbX = (totalWidthPx * shownProgress).roundToInt()
                    val clampedX = (thumbX - 42).coerceIn(0, (totalWidthPx - 96).roundToInt().coerceAtLeast(0))
                    IntOffset(clampedX, -64)
                }
        ) {
            val previewMs = (shownProgress * durationMs).toLong()
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.barBg)
                    .border(1.dp, activeColor.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = formatDuration(previewMs),
                    color = activeColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
