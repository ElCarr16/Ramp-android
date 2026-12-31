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

@Composable
fun WavySeekBar(
    progress: Float,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Long = 0L,
    activeColor: Color = LocalRampColors.current.accent,
    trackColor: Color = LocalRampColors.current.trackInactive
) {
    val colors = LocalRampColors.current
    val haptic = LocalHapticFeedback.current
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(progress) }
    var lastHapticSec by remember { mutableLongStateOf(-1L) }
    val shownProgress = (if (isDragging) dragProgress else progress).coerceIn(0f, 1f)

    val amplitudeFactor = animateFloatAsState(
        targetValue = if (isPlaying && !isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "waveAmplitude"
    )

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
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSeek(ratio)
                    }
                }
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

            // Inactive track
            if (activeX < width) {
                drawLine(
                    color = trackColor,
                    start = Offset(activeX, centerY),
                    end = Offset(width, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }

            // Active wavy line (reads animated phase only during draw pass)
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

                drawPath(
                    path = path,
                    color = activeColor.copy(alpha = 0.28f),
                    style = Stroke(width = strokePx + 4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = path,
                    color = activeColor,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Thumb glow + handle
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

        AnimatedVisibility(
            visible = isDragging && durationMs > 0L,
            enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.85f),
            exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset {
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
