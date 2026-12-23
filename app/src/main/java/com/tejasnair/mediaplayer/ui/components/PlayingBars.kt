package com.tejasnair.mediaplayer.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private const val BAR_COUNT = 3
private const val REST_HEIGHT = 0.3f

/** Three bars that bounce while the song plays, and settle down to rest when it is paused. */
@Composable
fun PlayingBars(isPlaying: Boolean, colour: Color, modifier: Modifier = Modifier) {
    // How much the bars move: 1 while playing, easing to 0 when paused
    val movement = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 450),
        label = "barMovement"
    )
    val isMoving by remember { derivedStateOf { movement.value > 0f } }
    // Nothing is animated once the bars are at rest
    val heights = if (isMoving) bouncingHeights() else null

    Canvas(
        modifier = modifier
            .size(20.dp)
            .semantics { contentDescription = if (isPlaying) "Playing" else "Paused" }
    ) {
        val barWidth = size.width / 5
        repeat(BAR_COUNT) { index ->
            val bounce = heights?.get(index)?.value ?: REST_HEIGHT
            val barHeight = size.height * (REST_HEIGHT + (bounce - REST_HEIGHT) * movement.value)
            drawRoundRect(
                color = colour,
                topLeft = Offset(barWidth * index * 2, (size.height - barHeight) / 2),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2, barWidth / 2)
            )
        }
    }
}

/** The height of each bar as it bounces, as a fraction of the full height. */
@Composable
private fun bouncingHeights(): List<State<Float>> {
    val transition = rememberInfiniteTransition(label = "playingBars")
    return List(BAR_COUNT) { index ->
        transition.animateFloat(
            initialValue = REST_HEIGHT,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420 + index * 130, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar$index"
        )
    }
}
