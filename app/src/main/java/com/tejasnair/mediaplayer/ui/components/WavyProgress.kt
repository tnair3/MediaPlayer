package com.tejasnair.mediaplayer.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
    modifier: Modifier = Modifier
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

    Canvas(modifier = modifier.height(12.dp)) {
        val thickness = 3.dp.toPx()
        val waveLength = 18.dp.toPx()
        val amplitude = 3.dp.toPx() * waveHeight
        val start = thickness / 2
        val end = size.width - thickness / 2
        val middle = size.height / 2
        val playedTo = start + (end - start) * progress().coerceIn(0f, 1f)

        val trackStart = playedTo + thickness * 2.5f
        if (trackStart < end) {
            drawLine(
                color = trackColour,
                start = Offset(trackStart, middle),
                end = Offset(end, middle),
                strokeWidth = thickness,
                cap = StrokeCap.Round
            )
        }

        fun waveY(x: Float) = middle + amplitude * sin(((x / waveLength - phase) * 2 * PI).toFloat())

        path.rewind()
        path.moveTo(start, waveY(start))
        var x = start
        while (x < playedTo) {
            x = (x + 2.dp.toPx()).coerceAtMost(playedTo)
            path.lineTo(x, waveY(x))
        }
        path.lineTo(playedTo, waveY(playedTo))
        drawPath(
            path = path,
            color = colour,
            style = Stroke(width = thickness, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
