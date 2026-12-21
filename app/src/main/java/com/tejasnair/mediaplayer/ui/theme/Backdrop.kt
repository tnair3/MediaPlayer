package com.tejasnair.mediaplayer.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.tejasnair.mediaplayer.data.model.AppTheme
import kotlin.math.hypot

/** Glow and fading dots. The Black theme keeps the dots but not the glow. */
@Composable
internal fun ScreenBackdrop() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer()
            .glowAndDots(
                colour = MaterialTheme.colorScheme.primary,
                showGlow = LocalAppearance.current.theme == AppTheme.DARK
            )
    )
}

/** Draws a soft glow from the top left, and dots that fade out from the top right. */
internal fun Modifier.glowAndDots(colour: Color, showGlow: Boolean): Modifier = drawWithCache {
    val glow = Brush.radialGradient(
        0f to colour.copy(alpha = 0.26f),
        0.5f to colour.copy(alpha = 0.09f),
        1f to Color.Transparent,
        center = Offset(size.width * 0.08f, 0f),
        radius = 340.dp.toPx()
    )

    val spacing = 18.dp.toPx()
    val dotRadius = 1.dp.toPx()
    val reach = 290.dp.toPx()
    val width = size.width
    val height = size.height

    // Each dot's position with its opacity
    val dots = buildList {
        var x = width - spacing / 2
        while (x > width - reach && x > 0f) {
            var y = spacing / 2
            while (y < reach && y < height) {
                val alpha = 0.6f * (1f - hypot(width - x, y) / reach)
                if (alpha > 0.02f) add(Offset(x, y) to alpha)
                y += spacing
            }
            x -= spacing
        }
    }

    onDrawBehind {
        if (showGlow) drawRect(glow)
        dots.forEach { (centre, alpha) ->
            drawCircle(color = colour, radius = dotRadius, center = centre, alpha = alpha)
        }
    }
}
