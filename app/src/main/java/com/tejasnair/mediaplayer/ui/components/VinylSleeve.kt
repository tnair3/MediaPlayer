package com.tejasnair.mediaplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.ui.theme.rememberArtworkSeed

private val DiscBlack = Color(0xFF1B1A1D)
private val GrooveGrey = Color(0xFF343238)

/**
 * A cover with its record sticking out of the right side. [discShowing] is how much of it can be
 * seen, compared to the width of the cover. The size comes from the width given in [modifier].
 * [flight] is from a [CoverFlight]. The record slides in or out on the way if the two sleeves differ.
 */
@Composable
fun VinylSleeve(
    cover: String?,
    discShowing: Float,
    corner: Dp,
    modifier: Modifier = Modifier,
    flight: Modifier = Modifier
) {
    val label = Color(rememberArtworkSeed(cover))
    val hole = MaterialTheme.colorScheme.background
    val shape = RoundedCornerShape(corner)

    Box(
        modifier = modifier
            .aspectRatio(1f + discShowing)
            .then(flight)
            .fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(0.94f)
                .aspectRatio(1f)
                .drawBehind { drawDisc(label, hole) }
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(1f)
                .shadow(8.dp, shape)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (cover == null) {
                Icon(
                    painter = painterResource(R.drawable.vinyl_placeholder),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxSize(0.35f)
                )
            } else {
                AsyncImage(
                    model = rememberCoverRequest(cover),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/** A record that fills the space. The label and hole are sized compared to it. */
internal fun DrawScope.drawDisc(label: Color, hole: Color, labelSize: Float = 0.32f, holeSize: Float = 0.05f) {
    val radius = size.minDimension / 2
    drawCircle(DiscBlack, radius)
    for (groove in 21..48 step 3) {
        drawCircle(GrooveGrey, radius * groove / 50f, style = Stroke(radius / 100f))
    }
    drawCircle(label, radius * labelSize)
    drawCircle(hole, radius * holeSize)
}
