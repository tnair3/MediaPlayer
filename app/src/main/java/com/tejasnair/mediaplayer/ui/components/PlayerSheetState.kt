package com.tejasnair.mediaplayer.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity

/** The places the player can rest, in order from the top of the screen to below the bottom of it. */
enum class PlayerPosition(internal val value: Float) {
    OPEN(-1f),
    MINI(0f),
    DISMISSED(1f)
}

private const val FLING_DP_PER_SECOND = 450f
private const val OPEN_AT = -0.5f

/**
 * Moves [value] by a drag, where negative pixels go up and opening covers [travelPx]. Dragging
 * only opens and closes the player: the mini player is cleared by swiping it sideways instead.
 * An open player stops just short of the mini player, so a drag that closes it ends there.
 */
internal fun dragPlayer(
    value: Float,
    deltaPx: Float,
    travelPx: Float,
    miniHeightPx: Float,
    startedOpen: Boolean
): Float {
    val px = (if (value < 0f) value * travelPx else value * miniHeightPx) + deltaPx
    val moved = if (px < 0f) px / travelPx else px / miniHeightPx
    return moved.coerceIn(PlayerPosition.OPEN.value, if (startedOpen) -0.001f else PlayerPosition.MINI.value)
}

/** Where the player goes when it is let go at [value]. */
internal fun settlePlayer(value: Float, velocityDpPerSecond: Float): PlayerPosition = when {
    velocityDpPerSecond < -FLING_DP_PER_SECOND -> PlayerPosition.OPEN
    velocityDpPerSecond > FLING_DP_PER_SECOND -> PlayerPosition.MINI
    value <= OPEN_AT -> PlayerPosition.OPEN
    else -> PlayerPosition.MINI
}

private const val SWIPE_AWAY_AT = 0.4f
private const val SWIPE_FLING_DP_PER_SECOND = 900f

/** Whether a sideways swipe that ends here clears the queue, rather than springing back. */
internal fun shouldSwipeAway(offsetPx: Float, widthPx: Float, velocityDpPerSecond: Float): Boolean =
    offsetPx > widthPx * SWIPE_AWAY_AT || velocityDpPerSecond > SWIPE_FLING_DP_PER_SECOND

// The cards part here, becoming two pills
private const val PINCH_SPLIT = 0.1f
// While they pinch, the player half only follows the finger this much, so the split happens in place
private const val PINCH_LAG = 0.35f

/**
 * The seam-side corners of both cards while the player half is swiped [progress] of the way across,
 * as a horizontal and a vertical radius in pixels. The sides curve in at the seam, quicker in height
 * than in width so it reads as a pinch, and reach ordinary [finalPx] corners just as the cards part.
 */
internal fun pinchCorner(progress: Float, finalPx: Float): Pair<Float, Float> {
    val ease = FastOutSlowInEasing
    val p = (progress / PINCH_SPLIT).coerceIn(0f, 1f)
    return finalPx * ease.transform(p) to finalPx * ease.transform((p * 2f).coerceAtMost(1f))
}

/**
 * How far across the bar the player half has moved, from 0 to 1, when the finger has swiped
 * [progress] of the way. It holds back while the cards pinch, then catches up with the finger.
 */
internal fun pinchTravel(progress: Float): Float {
    val p = progress.coerceAtLeast(0f)
    val atSplit = PINCH_LAG * PINCH_SPLIT
    return if (p <= PINCH_SPLIT) PINCH_LAG * p else atSplit + (p - PINCH_SPLIT) * (1f - atSplit) / (1f - PINCH_SPLIT)
}

/** Whether the two cards are still joined at the seam. */
internal fun stillJoined(progress: Float): Boolean = progress < PINCH_SPLIT

/** How faded the player half is: it only starts to fade once it has parted from the tabs. */
internal fun partedFade(progress: Float): Float =
    ((progress - PINCH_SPLIT) / (1f - PINCH_SPLIT)).coerceIn(0f, 1f)

/** Where the full player is drawn at one moment of opening: its edges, scale and corners, in pixels. */
internal data class PlayerFrame(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val scale: Float,
    val corner: Float,
    val seamCorner: Float
)

/**
 * The full player's frame at [expansion], growing from the mini player's card [from] to the whole
 * of [full]. Its contents are drawn at full size and scaled to the frame's width, so nothing reflows.
 *
 * Its top corners start as the card's and square off as it fills the screen. Its bottom corners
 * start square, where the card meets the tabs, curve as it parts from them, then square off too.
 */
internal fun playerFrame(expansion: Float, from: Rect, full: Size, cornerPx: Float): PlayerFrame {
    val e = expansion.coerceIn(0f, 1f)
    fun between(start: Float, end: Float) = start + (end - start) * e
    val width = between(from.width, full.width)
    return PlayerFrame(
        left = between(from.left, 0f),
        top = between(from.top, 0f),
        width = width,
        height = between(from.height, full.height),
        scale = if (full.width > 0f) width / full.width else 1f,
        corner = between(cornerPx, 0f),
        seamCorner = cornerPx * (e / OPEN_SPLIT).coerceAtMost(1f) * (1f - e)
    )
}

// How far the player opens before the song card has fully parted from the tabs
internal const val OPEN_SPLIT = 0.08f

/** How far the cover has flown at [expansion]. It leads the card, so it never looks left behind. */
internal fun coverProgress(expansion: Float): Float = FastOutSlowInEasing.transform(expansion.coerceIn(0f, 1f))

/** The cover's place at [expansion], flying from the mini player's [from] to the full player's [to]. */
internal fun artFrame(expansion: Float, from: Rect, to: Rect): Rect {
    val e = expansion.coerceIn(0f, 1f)
    fun between(start: Float, end: Float) = start + (end - start) * e
    return Rect(between(from.left, to.left), between(from.top, to.top), between(from.right, to.right), between(from.bottom, to.bottom))
}

/** Where the full player starts when the mini player's card has not been seen: a strip at the bottom. */
internal fun fallbackMiniBounds(full: Size): Rect =
    Rect(0f, full.height * 0.85f, full.width, full.height)

/** How visible the mini player and the full player's contents are while it opens. They cross over. */
/** How visible the card's outline is while it opens: it fades over the first third. */
internal fun borderFade(expansion: Float): Float = (1f - expansion / 0.3f).coerceIn(0f, 1f)

internal fun miniPlayerFade(expansion: Float): Float = (1f - expansion * 4f).coerceIn(0f, 1f)

internal fun fullPlayerFade(expansion: Float): Float = ((expansion - 0.15f) / 0.55f).coerceIn(0f, 1f)

/** Shared by the mini player and the full player, so one drag can carry on from one to the other. */
@Stable
class PlayerSheetState(initial: PlayerPosition) {

    private var value by mutableFloatStateOf(initial.value)
    private val mutex = MutatorMutex()
    private var startedOpen = false

    var target by mutableStateOf(initial)
        private set

    /** 0 for the mini player, 1 when the player fills the screen. */
    val expansion: Float get() = (-value).coerceIn(0f, 1f)

    /** 0 for the mini player, 1 when it has gone. */
    val dismissal: Float get() = value.coerceIn(0f, 1f)

    var travelPx by mutableFloatStateOf(1f)
    var miniHeightPx by mutableFloatStateOf(1f)

    /** Where the mini player's card is on screen, which the full player grows out of. */
    var miniBounds by mutableStateOf<Rect?>(null)

    /** Where the mini player's cover is on screen, which flies into the full player's cover. */
    var miniArtBounds by mutableStateOf<Rect?>(null)

    /** The mini player card's colour and outline, which the full player starts with. */
    var cardColour by mutableStateOf(Color.Unspecified)
    var borderColour by mutableStateOf(Color.Unspecified)
    internal var density = 1f

    internal val draggableState = DraggableState { delta ->
        value = dragPlayer(value, delta, travelPx, miniHeightPx, startedOpen)
    }

    suspend fun moveTo(position: PlayerPosition) {
        target = position
        mutex.mutate {
            animate(
                initialValue = value,
                targetValue = position.value,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = 0.0005f
                )
            ) { current, _ -> value = current }
        }
    }

    internal suspend fun startDrag() {
        mutex.mutate { startedOpen = target == PlayerPosition.OPEN }
    }

    internal suspend fun endDrag(velocityPx: Float) {
        moveTo(settlePlayer(value, velocityPx / density))
    }

    /** Pulls an open player down slightly while a back gesture is held. */
    internal suspend fun previewBack(progress: Float) {
        mutex.mutate { value = PlayerPosition.OPEN.value + progress * 0.12f }
    }
}

@Composable
fun rememberPlayerSheetState(): PlayerSheetState {
    val density = LocalDensity.current.density
    val state = rememberSaveable(
        saver = Saver<PlayerSheetState, String>(
            save = { it.target.name },
            restore = { PlayerSheetState(PlayerPosition.valueOf(it)) }
        )
    ) {
        PlayerSheetState(PlayerPosition.DISMISSED)
    }
    SideEffect { state.density = density }
    return state
}

internal fun Modifier.playerDrag(state: PlayerSheetState): Modifier = draggable(
    state = state.draggableState,
    orientation = Orientation.Vertical,
    onDragStarted = { state.startDrag() },
    onDragStopped = { velocity -> state.endDrag(velocity) }
)
