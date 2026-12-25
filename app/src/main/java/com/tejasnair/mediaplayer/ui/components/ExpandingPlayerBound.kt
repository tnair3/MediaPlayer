package com.tejasnair.mediaplayer.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.ui.screens.LabelFront
import com.tejasnair.mediaplayer.ui.screens.NowPlayingScreen
import com.tejasnair.mediaplayer.ui.theme.PlayerTheme
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The full player. The mini player's card in [BottomDock] grows into it: the card keeps its colour
 * and shape as it moves and fills the screen, and the cover flies into the large cover. Only the
 * details that differ, such as text and buttons, fade. Closing shrinks it back into the card.
 */
@Composable
fun ExpandingPlayerBound(
    state: PlayerSheetState,
    playing: NowPlaying?,
    onClose: () -> Unit,
    playbackViewModel: PlaybackViewModel,
    libraryViewModel: LibraryViewModel
) {
    val scope = rememberCoroutineScope()
    val isVisible by remember(state) { derivedStateOf { state.expansion > 0f } }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var screen by remember { mutableStateOf(IntSize.Zero) }

    // Only added while open, so it comes before any back handling on the page underneath
    if (state.target == PlayerPosition.OPEN) {
        PredictiveBackHandler { gesture ->
            try {
                gesture.collect { event -> state.previewBack(event.progress) }
                onClose()
            } catch (e: CancellationException) {
                scope.launch { state.moveTo(PlayerPosition.OPEN) }
                throw e
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                state.travelPx = it.size.height.toFloat().coerceAtLeast(1f)
                origin = it.positionInRoot()
                screen = it.size
            }
    ) {
        if (isVisible && screen != IntSize.Zero) {
            PlayerTheme {
                val playerColour = MaterialTheme.colorScheme.background
                val density = LocalDensity.current
                val cornerPx = with(density) { 32.dp.toPx() }
                val full = Size(screen.width.toFloat(), screen.height.toFloat())
                val card = state.miniBounds?.translate(-origin) ?: fallbackMiniBounds(full)

                // The large cover, at full size inside the player, and the player laid out at full size
                var artInPlayer by remember { mutableStateOf<Rect?>(null) }
                // How far round a record is, so its label straightens up on the way back to the mini player
                val spin = remember { mutableFloatStateOf(0f) }
                val turn = remember { CoverTurn() }
                var playerLayout by remember { mutableStateOf<LayoutCoordinates?>(null) }

                fun frame() = playerFrame(state.expansion, card, full, cornerPx)

                fun frameShape(frame: PlayerFrame) = RoundedCornerShape(
                    topStart = frame.corner,
                    topEnd = frame.corner,
                    bottomEnd = frame.seamCorner,
                    bottomStart = frame.seamCorner
                )

                Box(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val frame = frame()
                            val placeable = measurable.measure(
                                Constraints.fixed(
                                    frame.width.roundToInt().coerceAtLeast(1),
                                    frame.height.roundToInt().coerceAtLeast(1)
                                )
                            )
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(frame.left.roundToInt(), frame.top.roundToInt())
                            }
                        }
                        .graphicsLayer {
                            shape = frameShape(frame())
                            clip = true
                        }
                        .drawWithContent {
                            drawContent()
                            // The card's outline, fading as it grows. Drawn twice as wide, as half is clipped away
                            val outline = state.borderColour
                            val fade = borderFade(state.expansion)
                            if (outline.isSpecified && fade > 0f) {
                                drawOutline(
                                    outline = frameShape(frame()).createOutline(size, layoutDirection, this),
                                    color = outline.copy(alpha = outline.alpha * fade),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }
                        }
                        .playerDrag(state)
                        .drawBehind {
                            // Solid throughout: it is the card, changing colour into the player's background
                            val startColour = state.cardColour.takeOrElse { playerColour }
                            drawRect(lerp(startColour, playerColour, ((state.expansion - 0.1f) / 0.5f).coerceIn(0f, 1f)))
                        }
                ) {
                    // The full player, laid out at full size and scaled to the frame's width so nothing reflows
                    Box(
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(Constraints.fixed(screen.width, screen.height))
                                layout(constraints.maxWidth, constraints.maxHeight) {
                                    placeable.placeWithLayer(0, 0) {
                                        val frame = frame()
                                        transformOrigin = TransformOrigin(0f, 0f)
                                        scaleX = frame.scale
                                        scaleY = frame.scale
                                        alpha = fullPlayerFade(state.expansion)
                                    }
                                }
                            }
                            .onGloballyPositioned { playerLayout = it }
                    ) {
                        NowPlayingScreen(
                            libraryViewModel = libraryViewModel,
                            playbackViewModel = playbackViewModel,
                            cover = playing?.cover,
                            onBackClick = onClose,
                            spin = spin,
                            // The flying cover stands in for it until the player is fully open
                            artworkAlpha = { if (state.expansion < 1f && artInPlayer != null) 0f else 1f },
                            onArtworkPositioned = { artwork ->
                                artInPlayer = artwork?.let { playerLayout?.localBoundingBoxOf(it) }
                            }
                        )
                    }

                    // The mini player's details, fading as it opens. Its cover is the flying one below
                    MiniPlayer(
                        playing = playing,
                        playbackViewModel = playbackViewModel,
                        onOpenPlayer = {},
                        onDismissQueue = {},
                        showArt = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(with(density) { card.height.toDp() })
                            .graphicsLayer { alpha = miniPlayerFade(state.expansion) }
                    )

                    val artFrom = state.miniArtBounds?.let { art -> state.miniBounds?.let { art.translate(-it.topLeft) } }
                    if (playing != null && artFrom != null) {
                        val isOnRecord = holdWhileClosing(
                            isCurrent = playbackViewModel.currentSongId != null,
                            playbackViewModel.playingSide != null
                        )
                        Box(
                            modifier = Modifier
                                .layout { measurable, constraints ->
                                    val to = artInPlayer
                                    val e = state.expansion
                                    val art = if (to == null || e >= 1f) Rect.Zero else artFrame(coverProgress(e), artFrom, to.scaledBy(frame().scale))
                                    val placeable = measurable.measure(
                                        Constraints.fixed(art.width.roundToInt().coerceAtLeast(0), art.height.roundToInt().coerceAtLeast(0))
                                    )
                                    layout(constraints.maxWidth, constraints.maxHeight) {
                                        placeable.place(art.left.roundToInt(), art.top.roundToInt())
                                    }
                                }
                        ) {
                            AsyncImage(
                                model = playing.cover,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        // From a circle to the large cover's rounded square, or a record's round label
                                        val from = artFrom.width / 2
                                        val to = if (isOnRecord) (artInPlayer?.width ?: 0f) / 2 * frame().scale
                                        else cornerPx * frame().scale
                                        if (isOnRecord) {
                                            val isAtRest = state.expansion >= 1f
                                            rotationZ = turn.follow(spin.floatValue, isAtRest) * coverProgress(state.expansion)
                                        }
                                        shape = RoundedCornerShape(from + (to - from) * coverProgress(state.expansion))
                                        clip = true
                                    }
                            )
                            // Comes in with the rest of the record. The light stays still, so it is outside of the spin
                            if (isOnRecord) LabelFront(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = fullPlayerFade(state.expansion) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * How far a cover has to turn to match a spinning record. It picks the shorter way as it sets off, then
 * keeps to it. Otherwise it would jump to the other side when the record passes half a turn on the way.
 */
internal class CoverTurn {
    private var angle: Float? = null

    fun follow(spin: Float, isAtRest: Boolean): Float {
        val last = angle.takeUnless { isAtRest }
        val next = if (last == null) nearestTurn(spin) else last + nearestTurn((spin - last).mod(360f))
        angle = next
        return next
    }
}

/** The same angle, turning whichever way is shorter. */
internal fun nearestTurn(degrees: Float): Float = if (degrees > 180f) degrees - 360f else degrees

private fun Rect.scaledBy(scale: Float) = Rect(left * scale, top * scale, right * scale, bottom * scale)
