package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.ui.components.drawDisc
import com.tejasnair.mediaplayer.ui.components.rememberCoverRequest
import com.tejasnair.mediaplayer.ui.viewmodel.FLIP_MILLIS
import kotlin.math.abs

private const val SPIN_MILLIS = 7_000f

// Sizes compared to the whole turntable, or to the record for the ones on it
private const val RECORD_SIZE = 316f / 342f
private const val LABEL_SIZE = 110f / 316f
private const val HOLE_SIZE = 12f / 316f

/** Degrees the arm turns to: off the record, then from its outer edge in to the label. */
private const val ARM_LIFTED = -26f
private const val ARM_START = -11f
private const val ARM_END = 12f

/** Where the arm sits for how far through the side it is, from 0 to 1. */
internal fun armAngle(progress: Float): Float = ARM_START + (ARM_END - ARM_START) * progress.coerceIn(0f, 1f)

/** The record's turn while it flips, from 0 to 1. The new side comes round from behind, so it never looks mirrored. */
internal fun flipAngle(progress: Float): Float = if (progress < 0.5f) progress * 180f else progress * 180f - 180f

/**
 * A record that spins at [speed], where 1 is playing and less than 0 is backwards. While [isDown], the arm
 * follows [progress] through the side.
 * [spin] is how far round it is. It is kept outside, so the cover can straighten up as the player closes.
 */
@Composable
internal fun Turntable(
    cover: String?,
    speed: Float,
    isDown: Boolean,
    progress: Float,
    flip: Animatable<Float, *>,
    isFlippingBack: Boolean,
    spin: MutableFloatState,
    labelAlpha: () -> Float,
    onLabelPositioned: (LayoutCoordinates?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colours = MaterialTheme.colorScheme
    val reportPosition by rememberUpdatedState(onLabelPositioned)
    DisposableEffect(Unit) { onDispose { reportPosition(null) } }
    Spin(speed, spin)

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxSize(RECORD_SIZE)
                .graphicsLayer {
                    rotationY = flipAngle(flip.value) * if (isFlippingBack) -1f else 1f
                    cameraDistance = 16f * density
                }
                .shadow(18.dp, CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = spin.floatValue }
                    .drawBehind { drawDisc(colours.primaryContainer, colours.background, LABEL_SIZE, HOLE_SIZE) }
            ) {
                AsyncImage(
                    model = rememberCoverRequest(cover),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxSize(LABEL_SIZE)
                        .graphicsLayer { alpha = labelAlpha() }
                        .clip(CircleShape)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxSize(HOLE_SIZE)
                        .background(colours.background, CircleShape)
                )
            }
            // The light on it stays still as it spins
            Box(modifier = Modifier.fillMaxSize().background(remember { sheen() }, CircleShape))
            // Where the label is, without its spin, for the cover to fly to
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxSize(LABEL_SIZE)
                    .onGloballyPositioned { reportPosition(it) }
            )
        }
        Arm(isDown = isDown, progress = progress)
    }
}

/**
 * The hole and the light in front of a record's label, for a cover that is flying to or from it.
 * They match the ones on the [Turntable], so it can't be seen when one takes over from the other.
 */
@Composable
internal fun LabelFront(modifier: Modifier = Modifier) {
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize(HOLE_SIZE / LABEL_SIZE)
                .background(MaterialTheme.colorScheme.background, CircleShape)
        )
        // The light goes out from the middle, so it is the same on the label as on the whole record
        Box(modifier = Modifier.fillMaxSize().background(remember { sheen() }, CircleShape))
    }
}

/** Two soft streaks of light across the record. */
private fun sheen() = Brush.sweepGradient(
    0f to Color.Transparent,
    0.305f to Color.Transparent,
    0.383f to Color.White.copy(alpha = 0.13f),
    0.467f to Color.Transparent,
    0.805f to Color.Transparent,
    0.883f to Color.White.copy(alpha = 0.13f),
    0.967f to Color.Transparent,
    1f to Color.Transparent
)

/** Turns the record, taking a moment to get up to speed and to stop. Still when animations are off. */
@Composable
private fun Spin(speed: Float, spin: MutableFloatState) {
    val current = remember { FloatArray(1) }
    LaunchedEffect(speed) {
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        val target = speed * 360f / SPIN_MILLIS
        var last = withFrameNanos { it }
        while (speed != 0f || abs(current[0]) > 0.0005f) {
            withFrameNanos { now ->
                // A long gap, such as the screen being off, isn't a big turn
                val millis = ((now - last) / 1_000_000f).coerceAtMost(50f)
                last = now
                current[0] += (target - current[0]) * (millis / 300f).coerceAtMost(1f)
                spin.floatValue = (spin.floatValue + current[0] * millis).mod(360f)
            }
        }
        current[0] = 0f
    }
}

@Composable
private fun BoxScope.Arm(isDown: Boolean, progress: Float) {
    val colours = MaterialTheme.colorScheme
    val angle by animateFloatAsState(
        targetValue = if (isDown) armAngle(progress) else ARM_LIFTED,
        // A spring, as it also has to keep up while the side is wound along
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "arm"
    )

    // Drawn on a grid of 342 by 342, the size of the design
    Canvas(modifier = Modifier.matchParentSize()) {
        val unit = size.width / 342f
        fun at(x: Float, y: Float) = Offset(x * unit, y * unit)
        val pivot = at(318f, 30f)

        drawCircle(colours.surfaceContainerHigh, 21f * unit, pivot)
        drawCircle(colours.outline, 21f * unit, pivot, style = Stroke(1.5f * unit))
        rotate(angle, pivot) {
            val tube = Path().apply {
                moveTo(pivot.x, pivot.y)
                lineTo(276f * unit, 176f * unit)
                lineTo(256f * unit, 218f * unit)
            }
            drawPath(tube, colours.onSurface, style = Stroke(5f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawLine(colours.primary, at(263f, 203f), at(250f, 230f), 13f * unit, StrokeCap.Round)
        }
        drawCircle(colours.onSurface, 8f * unit, pivot)
    }
}

/** Runs the flip each time [isFlipping] starts, and is back at 0 when nothing is flipping. */
@Composable
internal fun rememberFlip(isFlipping: Boolean): Animatable<Float, *> {
    val flip = remember { Animatable(0f) }
    LaunchedEffect(isFlipping) {
        flip.snapTo(0f)
        if (isFlipping) flip.animateTo(1f, tween(FLIP_MILLIS.toInt(), easing = FastOutSlowInEasing))
    }
    return flip
}
