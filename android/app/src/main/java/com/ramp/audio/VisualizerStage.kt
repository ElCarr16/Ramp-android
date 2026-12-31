package com.ramp.audio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import uniffi.ramp_core.MeterSnapshot
import uniffi.ramp_core.getMeterSnapshot
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private enum class SpectrumVisualMode(val label: String) {
    BARS("32-Bar"),
    WAVE("Wave"),
    MIRROR("Mirror")
}

private const val DISPLAY_BANDS = 32

@Composable
fun VisualizerStage(isPlaying: Boolean) {
    val colors = LocalRampColors.current
    val emptySnapshot = remember {
        MeterSnapshot(0f, 0f, -60f, -60f, List(16) { 0f })
    }
    val latestRef = remember { AtomicReference(emptySnapshot) }
    val frameTick = remember { mutableLongStateOf(0L) }
    var displayLeftDb by remember { mutableStateOf(-60f) }
    var displayRightDb by remember { mutableStateOf(-60f) }
    var visualModeIdx by remember { mutableIntStateOf(0) }
    val visualMode = SpectrumVisualMode.entries[visualModeIdx % SpectrumVisualMode.entries.size]

    val targetBands = remember { FloatArray(DISPLAY_BANDS) }
    val smoothBands = remember { FloatArray(DISPLAY_BANDS) }
    val peakHold = remember { FloatArray(DISPLAY_BANDS) }
    val peakHoldTimer = remember { FloatArray(DISPLAY_BANDS) }
    val peakVel = remember { FloatArray(DISPLAY_BANDS) }
    val leftNeedle = remember { mutableFloatStateOf(0f) }
    val rightNeedle = remember { mutableFloatStateOf(0f) }

    // Poll Rust FFI meter strictly off the UI thread (~50 Hz) so UI vsync is never blocked
    LaunchedEffect(isPlaying) {
        if (!isPlaying) {
            latestRef.set(emptySnapshot)
            return@LaunchedEffect
        }
        withContext(Dispatchers.Default) {
            while (isActive) {
                latestRef.set(getMeterSnapshot(true))
                delay(20L)
            }
        }
    }

    // 60/90/120Hz frame-locked fluid physics with Catmull-Rom 16->32 band interpolation
    LaunchedEffect(isPlaying) {
        var lastNs = 0L
        var lastTextSyncNs = 0L
        while (isActive) {
            withFrameNanos { frameNs ->
                val dt = if (lastNs == 0L) 0.016f else ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0.002f, 0.05f)
                lastNs = frameNs

                val snap = if (isPlaying) latestRef.get() else emptySnapshot
                val raw16 = snap.bands

                // Smooth Catmull-Rom interpolation from 16 Rust bands to 32 display bands
                for (i in 0 until DISPLAY_BANDS) {
                    val f = (i.toFloat() / (DISPLAY_BANDS - 1).toFloat()) * 15f
                    val idx = f.toInt().coerceIn(0, 14)
                    val t = (f - idx).coerceIn(0f, 1f)
                    val p0 = raw16.getOrElse((idx - 1).coerceAtLeast(0)) { 0f }
                    val p1 = raw16.getOrElse(idx) { 0f }
                    val p2 = raw16.getOrElse((idx + 1).coerceAtMost(15)) { 0f }
                    val p3 = raw16.getOrElse((idx + 2).coerceAtMost(15)) { 0f }
                    targetBands[i] = catmullRom(p0, p1, p2, p3, t).coerceIn(0f, 1f)
                }

                // Frame-rate-independent exponential attack/decay + gravity peak caps
                val attackAlpha = 1f - exp(-dt * 24f)
                val decayAlpha = 1f - exp(-dt * 7.8f)

                for (i in 0 until DISPLAY_BANDS) {
                    val tgt = targetBands[i]
                    val cur = smoothBands[i]
                    val alpha = if (tgt > cur) attackAlpha else decayAlpha
                    val next = (cur + (tgt - cur) * alpha).coerceIn(0f, 1f)
                    smoothBands[i] = if (next < 0.002f) 0f else next

                    if (next >= peakHold[i]) {
                        peakHold[i] = next
                        peakHoldTimer[i] = 0.22f
                        peakVel[i] = 0f
                    } else if (peakHoldTimer[i] > 0f) {
                        peakHoldTimer[i] -= dt
                    } else {
                        peakVel[i] += dt * 1.9f
                        peakHold[i] = (peakHold[i] - peakVel[i] * dt).coerceAtLeast(next)
                    }
                }

                // Smooth ballistic analog VU needles
                val lTarget = ((snap.leftDb + 45f) / 48f).coerceIn(0f, 1f)
                val rTarget = ((snap.rightDb + 45f) / 48f).coerceIn(0f, 1f)
                val vuRise = 1f - exp(-dt * 20f)
                val vuFall = 1f - exp(-dt * 7.5f)
                val lCur = leftNeedle.floatValue
                val rCur = rightNeedle.floatValue
                leftNeedle.floatValue = lCur + (lTarget - lCur) * (if (lTarget > lCur) vuRise else vuFall)
                rightNeedle.floatValue = rCur + (rTarget - rCur) * (if (rTarget > rCur) vuRise else vuFall)

                // Trigger Canvas draw pass only (zero layout recomposition)
                frameTick.longValue = frameNs

                if (frameNs - lastTextSyncNs >= 130_000_000L) {
                    lastTextSyncNs = frameNs
                    displayLeftDb = snap.leftDb
                    displayRightDb = snap.rightDb
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth > maxHeight * 1.15f
        val compact = maxHeight < 250.dp
        val gap = if (compact) 8.dp else 12.dp

        @Composable
        fun SpectrumCard(cardModifier: Modifier) {
            Box(
                modifier = cardModifier.rampStyledCard(baseCorner = 18.dp, elevated = true)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (compact) 10.dp else 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "32-BAND FLUID SPECTRUM",
                                color = colors.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "55 Hz – 14.5 kHz • 120Hz",
                                color = colors.textMuted,
                                fontSize = 9.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.accentSoftBg)
                                .border(1.dp, colors.accent.copy(alpha = 0.55f), RoundedCornerShape(50))
                                .clickable { visualModeIdx = (visualModeIdx + 1) % SpectrumVisualMode.entries.size }
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = visualMode.label,
                                color = colors.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(if (compact) 6.dp else 10.dp))
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        @Suppress("UNUSED_VARIABLE")
                        val tick = frameTick.longValue
                        val maxH = size.height
                        val width = size.width

                        when (visualMode) {
                            SpectrumVisualMode.BARS -> {
                                val slotWidth = width / DISPLAY_BANDS
                                val barWidth = (slotWidth * 0.62f).coerceAtLeast(2f)
                                val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
                                val barBrush = Brush.verticalGradient(
                                    colors = listOf(Color(0xFFF0C258), colors.accent, colors.secondaryOrb.copy(alpha = 0.85f))
                                )

                                for (i in 0 until DISPLAY_BANDS) {
                                    val level = smoothBands[i].coerceIn(0f, 1f)
                                    val peak = peakHold[i].coerceIn(0f, 1f)
                                    val x = i * slotWidth + (slotWidth - barWidth) / 2f

                                    drawRoundRect(
                                        color = colors.trackInactive.copy(alpha = 0.35f),
                                        topLeft = Offset(x, 0f),
                                        size = Size(barWidth, maxH),
                                        cornerRadius = radius
                                    )

                                    val barH = (maxH * level).coerceAtLeast(if (level > 0.008f) 3f else 0f)
                                    if (barH > 0f) {
                                        drawRoundRect(
                                            brush = barBrush,
                                            topLeft = Offset(x, maxH - barH),
                                            size = Size(barWidth, barH),
                                            cornerRadius = radius
                                        )
                                    }

                                    if (peak > 0.02f) {
                                        val peakY = (maxH * (1f - peak)).coerceIn(2f, maxH - 3f)
                                        drawRoundRect(
                                            color = Color(0xFFFFD875),
                                            topLeft = Offset(x, peakY),
                                            size = Size(barWidth, 2.5.dp.toPx()),
                                            cornerRadius = CornerRadius(2f, 2f)
                                        )
                                    }
                                }
                            }

                            SpectrumVisualMode.WAVE -> {
                                val stepX = width / (DISPLAY_BANDS - 1)
                                val linePath = Path()
                                val fillPath = Path()
                                var prevX = 0f
                                var prevY = maxH * (1f - smoothBands[0])
                                linePath.moveTo(prevX, prevY)
                                fillPath.moveTo(0f, maxH)
                                fillPath.lineTo(prevX, prevY)

                                for (i in 1 until DISPLAY_BANDS) {
                                    val cx = i * stepX
                                    val cy = maxH * (1f - smoothBands[i])
                                    val midX = (prevX + cx) * 0.5f
                                    linePath.cubicTo(midX, prevY, midX, cy, cx, cy)
                                    fillPath.cubicTo(midX, prevY, midX, cy, cx, cy)
                                    prevX = cx
                                    prevY = cy
                                }
                                fillPath.lineTo(width, maxH)
                                fillPath.close()

                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(colors.accent.copy(alpha = 0.45f), colors.secondaryOrb.copy(alpha = 0.05f))
                                    )
                                )
                                drawPath(
                                    path = linePath,
                                    color = colors.accent.copy(alpha = 0.3f),
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                drawPath(
                                    path = linePath,
                                    brush = Brush.horizontalGradient(listOf(colors.accent, Color(0xFFF0C258), colors.secondaryOrb)),
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }

                            SpectrumVisualMode.MIRROR -> {
                                val midY = maxH / 2f
                                val slotWidth = width / DISPLAY_BANDS
                                val barWidth = (slotWidth * 0.58f).coerceAtLeast(2f)
                                val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
                                val mirrorBrush = Brush.verticalGradient(
                                    colors = listOf(colors.secondaryOrb, colors.accent, Color(0xFFF0C258), colors.accent, colors.secondaryOrb)
                                )
                                drawLine(
                                    color = colors.border.copy(alpha = 0.4f),
                                    start = Offset(0f, midY),
                                    end = Offset(width, midY),
                                    strokeWidth = 1.dp.toPx()
                                )
                                for (i in 0 until DISPLAY_BANDS) {
                                    val level = smoothBands[i].coerceIn(0f, 1f)
                                    val halfH = (midY * 0.94f * level).coerceAtLeast(2f)
                                    val x = i * slotWidth + (slotWidth - barWidth) / 2f
                                    drawRoundRect(
                                        brush = mirrorBrush,
                                        topLeft = Offset(x, midY - halfH),
                                        size = Size(barWidth, halfH * 2f),
                                        cornerRadius = radius
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    AnalogVuDial(
                        channelLabel = "CH-L",
                        dbValue = displayLeftDb,
                        needleState = leftNeedle,
                        compact = compact,
                        modifier = Modifier.weight(1f)
                    )
                    AnalogVuDial(
                        channelLabel = "CH-R",
                        dbValue = displayRightDb,
                        needleState = rightNeedle,
                        compact = compact,
                        modifier = Modifier.weight(1f)
                    )
                }
                SpectrumCard(
                    Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    AnalogVuDial(
                        channelLabel = "CH-L",
                        dbValue = displayLeftDb,
                        needleState = leftNeedle,
                        compact = compact,
                        modifier = Modifier.weight(1f)
                    )
                    AnalogVuDial(
                        channelLabel = "CH-R",
                        dbValue = displayRightDb,
                        needleState = rightNeedle,
                        compact = compact,
                        modifier = Modifier.weight(1f)
                    )
                }
                SpectrumCard(
                    Modifier
                        .fillMaxWidth()
                        .weight(1.1f)
                )
            }
        }
    }
}

private fun catmullRom(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
    val t2 = t * t
    val t3 = t2 * t
    return 0.5f * (
        (2f * p1) +
            (-p0 + p2) * t +
            (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
            (-p0 + 3f * p1 - 3f * p2 + p3) * t3
        )
}

@Composable
private fun AnalogVuDial(
    channelLabel: String,
    dbValue: Float,
    needleState: FloatState,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    // Vintage warm illuminated dial (matches RAMP desktop VU_FACE_BG)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFF3E6C8),
        modifier = modifier
            .fillMaxSize()
            .border(1.5.dp, Color(0xFFD6BE8A), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (compact) 8.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = channelLabel,
                    color = Color(0xFF2B241C),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = String.format("%+.1f dB", dbValue),
                    color = Color(0xFF5A4B38),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val pivot = Offset(size.width / 2f, size.height * 0.92f)
                val radius = (size.width.coerceAtMost(size.height * 1.4f)) * 0.44f

                val startAngle = 225f
                val sweep = 90f
                drawArc(
                    color = Color(0xFF3A3024),
                    startAngle = startAngle,
                    sweepAngle = sweep * 0.72f,
                    useCenter = false,
                    topLeft = Offset(pivot.x - radius, pivot.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color(0xFFCE302C),
                    startAngle = startAngle + sweep * 0.72f,
                    sweepAngle = sweep * 0.28f,
                    useCenter = false,
                    topLeft = Offset(pivot.x - radius, pivot.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                val angleDeg = -135.0 + needleState.floatValue.coerceIn(0f, 1f) * 90.0
                val angleRad = angleDeg * (PI / 180.0)
                val tip = Offset(
                    x = pivot.x + (radius * 0.94f) * cos(angleRad).toFloat(),
                    y = pivot.y + (radius * 0.94f) * sin(angleRad).toFloat()
                )
                drawLine(
                    color = Color(0xFFDA3824),
                    start = pivot,
                    end = tip,
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color(0xFF2B241C),
                    radius = 5.dp.toPx(),
                    center = pivot
                )
            }
        }
    }
}
