package com.tejasnair.mediaplayer.ui.components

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
import androidx.compose.ui.platform.LocalDensity

/** The places the player can rest, in order from the top of the screen to below the bottom of it. */
enum class PlayerPosition(internal val value: Float) {
    OPEN(-1f),
    MINI(0f),
    DISMISSED(1f)
}

private const val FLING_DP_PER_SECOND = 450f
private const val DISMISS_AT = 0.42f
private const val OPEN_AT = -0.5f

/**
 * Moves [value] by a drag, where negative pixels go up. Opening covers [travelPx] and dismissing
 * covers [miniHeightPx]. An open player stops short of the mini player, so closing it can never
 * carry on into clearing the queue. A drag also stops just short of dismissed, because the part
 * being dragged is removed there and the release would be missed.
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
    return moved.coerceIn(PlayerPosition.OPEN.value, if (startedOpen) -0.001f else 0.99f)
}

/** Where the player goes when it is let go at [value]. */
internal fun settlePlayer(value: Float, velocityDpPerSecond: Float): PlayerPosition = when {
    velocityDpPerSecond < -FLING_DP_PER_SECOND ->
        if (value > 0f) PlayerPosition.MINI else PlayerPosition.OPEN
    velocityDpPerSecond > FLING_DP_PER_SECOND ->
        if (value > 0f) PlayerPosition.DISMISSED else PlayerPosition.MINI
    value >= DISMISS_AT -> PlayerPosition.DISMISSED
    value <= OPEN_AT -> PlayerPosition.OPEN
    else -> PlayerPosition.MINI
}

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

    internal suspend fun endDrag(velocityPx: Float, onDismiss: () -> Unit) {
        val position = settlePlayer(value, velocityPx / density)
        if (position == PlayerPosition.DISMISSED) onDismiss()
        moveTo(position)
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

internal fun Modifier.playerDrag(state: PlayerSheetState, onDismiss: () -> Unit): Modifier = draggable(
    state = state.draggableState,
    orientation = Orientation.Vertical,
    onDragStarted = { state.startDrag() },
    onDragStopped = { velocity -> state.endDrag(velocity, onDismiss) }
)
