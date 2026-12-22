package com.tejasnair.mediaplayer.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private const val WAVE_MILLIS = 1400f

/** A progress line that ripples while [isPlaying], and lies flat when paused. */
@Composable
fun WavyProgress(
    progress: () -> Float,
    isPlaying: Boolean,
    colour: Color,
    trackColour: Color,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
    thickness: Dp = 3.dp,
    amplitude: Dp = 3.dp,
    waveLength: Dp = 18.dp,
    showThumb: Boolean = false
) {
    val waveHeight by animateFloatAsState(if (isPlaying) 1f else 0f, label = "waveHeight")
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var previous = withInfiniteAnimationFrameMillis { it }
        while (true) {
            withInfiniteAnimationFrameMillis { now ->
                phase = (phase + (now - previous) / WAVE_MILLIS) % 1f
                previous = now
            }
        }
    }

    val path = remember { Path() }

    Canvas(modifier = modifier.height(height)) {
        val strokeWidth = thickness.toPx()
        val wave = waveLength.toPx()
        val waveAmplitude = amplitude.toPx() * waveHeight
        val start = strokeWidth / 2
        val end = size.width - strokeWidth / 2
        val middle = size.height / 2
        val playedTo = start + (end - start) * progress().coerceIn(0f, 1f)

        val trackStart = playedTo + if (showThumb) 12.dp.toPx() else strokeWidth * 2.5f
        if (trackStart < end) {
            drawLine(
                color = trackColour,
                start = Offset(trackStart, middle),
                end = Offset(end, middle),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }

        fun waveY(x: Float) = middle + waveAmplitude * sin(((x / wave - phase) * 2 * PI).toFloat())

        path.rewind()
        path.moveTo(start, waveY(start))
        var x = start
        while (x < playedTo) {
            x = (x + 2.dp.toPx()).coerceAtMost(playedTo)
            path.lineTo(x, waveY(x))
        }
        drawPath(
            path = path,
            color = colour,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        if (showThumb) {
            val thumbWidth = 5.dp.toPx()
            drawRoundRect(
                color = colour,
                topLeft = Offset(playedTo - thumbWidth / 2, 0f),
                size = Size(thumbWidth, size.height),
                cornerRadius = CornerRadius(thumbWidth / 2, thumbWidth / 2)
            )
        }
    }
}

/** Where along a bar [width] pixels wide a touch at [x] lands, from 0 to 1. */
internal fun seekFraction(x: Float, width: Int): Float =
    if (width <= 0) 0f else (x / width).coerceIn(0f, 1f)

/** The player's seek bar. Tap or drag to seek. Playback only moves when the finger lifts. */
@Composable
fun WavySlider(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit,
    colour: Color,
    trackColour: Color,
    modifier: Modifier = Modifier
) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val playedFraction = if (durationMs > 0) (positionMs / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val shownFraction = dragFraction ?: playedFraction

    fun seekTo(fraction: Float) {
        if (durationMs > 0) onSeek((fraction * durationMs).toLong())
    }

    WavyProgress(
        progress = { dragFraction ?: playedFraction },
        isPlaying = isPlaying && dragFraction == null,
        colour = colour,
        trackColour = trackColour,
        height = 22.dp,
        thickness = 5.dp,
        amplitude = 5.dp,
        waveLength = 28.dp,
        showThumb = true,
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(durationMs) {
                detectTapGestures { offset -> seekTo(seekFraction(offset.x, size.width)) }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset -> dragFraction = seekFraction(offset.x, size.width) },
                    onDragEnd = {
                        dragFraction?.let(::seekTo)
                        dragFraction = null
                    },
                    onDragCancel = { dragFraction = null }
                ) { change, _ ->
                    change.consume()
                    dragFraction = seekFraction(change.position.x, size.width)
                }
            }
            .semantics {
                contentDescription = "Seek"
                stateDescription = "${formatTime((shownFraction * durationMs).toLong())} of ${formatTime(durationMs)}"
                progressBarRangeInfo = ProgressBarRangeInfo(shownFraction, 0f..1f)
                setProgress { target ->
                    seekTo(target.coerceIn(0f, 1f))
                    true
                }
            }
            // Makes the touch area 48dp tall around the 22dp bar
            .padding(vertical = 13.dp)
    )
}
