package com.tejasnair.mediaplayer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.navigation.BottomTab
import com.tejasnair.mediaplayer.ui.theme.SongTheme
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import kotlin.math.roundToInt

private val DockMargin = 8.dp

// The small gap left between the song card and the tabs once they part
private val SeamGap = 6.dp
private val TabRowHeight = 66.dp

// The tabs keep the spacing from the design on wide screens, instead of spreading out
private val TabRowMaxWidth = 330.dp

/** Space a page should leave at the end of its content, so the dock never covers it. */
val LocalDockPadding = compositionLocalOf { 0.dp }

@Composable
fun dockPadding(state: PlayerSheetState, hasSong: Boolean): Dp {
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val player = if (hasSong) with(LocalDensity.current) { state.miniHeightPx.toDp() } + SeamGap else 0.dp
    return navigationBar + DockMargin + TabRowHeight + player + 16.dp
}

/**
 * The mini player and the tabs in one card. Swipe the player half up to open it, or down to clear
 * the queue. [song] is the last song played, so it can still be drawn while it is swiped away.
 */
@Composable
fun BottomDock(
    song: Song?,
    hasSong: Boolean,
    sheetState: PlayerSheetState,
    selectedTab: BottomTab,
    onTabSelected: (BottomTab) -> Unit,
    onOpenPlayer: () -> Unit,
    onDismissQueue: () -> Unit,
    showUndo: Boolean,
    onUndo: () -> Unit,
    onCloseUndo: () -> Unit,
    playbackViewModel: PlaybackViewModel,
    modifier: Modifier = Modifier
) {
    val appColours = MaterialTheme.colorScheme
    val songAmount by animateFloatAsState(if (hasSong) 1f else 0f, label = "dockColours")
    val showsPlayer by remember(sheetState) { derivedStateOf { sheetState.dismissal < 1f } }
    val swipe = remember { SwipeAwayState() }
    val screenDensity = LocalDensity.current.density
    SideEffect { swipe.density = screenDensity }

    // Brings the player half back if the queue returns, for example after Undo
    LaunchedEffect(hasSong) {
        if (hasSong) swipe.reset()
    }

    Box(
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = (1f - sheetState.expansion * 2f).coerceIn(0f, 1f) }
                .background(
                    Brush.verticalGradient(
                        0f to appColours.background.copy(alpha = 0f),
                        0.75f to appColours.background
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, top = 48.dp, bottom = DockMargin)
        ) {
            UndoBar(
                message = "Queue cleared",
                visible = showUndo,
                onUndo = onUndo,
                onClose = onCloseUndo,
                spacing = PaddingValues(bottom = 10.dp)
            )

            SongTheme {
                val songColours = MaterialTheme.colorScheme
                fun blend(app: Color, song: Color) = lerp(app, song, songAmount)

                val cardColour = blend(appColours.surface, songColours.surface)
                val borderColour = blend(appColours.outlineVariant, songColours.outlineVariant)
                SideEffect {
                    sheetState.cardColour = cardColour
                    sheetState.borderColour = borderColour
                }

                // Two cards that read as one at rest: the tabs card reaches up over a small gap to meet
                // the song card. Swiping pinches them at the seam until they part as two pills, and the
                // tabs card settles back to its own height, opening the gap. See pinchCorner
                val density = LocalDensity.current
                val cornerPx = with(density) { 32.dp.toPx() }
                val (pinchX, pinchY) = pinchCorner(swipe.progress, cornerPx)
                // The tabs card's top corners also curve as the player opens and parts from it
                val parting = maxOf(sheetState.dismissal, (sheetState.expansion / OPEN_SPLIT).coerceAtMost(1f))
                val tabsX = pinchX + (cornerPx - pinchX) * parting
                val tabsY = pinchY + (cornerPx - pinchY) * parting
                val border = BorderStroke(1.dp, borderColour)

                val reach by animateFloatAsState(
                    targetValue = if (stillJoined(swipe.progress) && sheetState.expansion == 0f) 1f else 0f,
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                    label = "tabsReach"
                )
                val gapPx = with(density) { SeamGap.toPx() } * (1f - sheetState.dismissal)
                val reachPx = (gapPx * reach).roundToInt()

                Column(
                    modifier = Modifier.drawWithContent {
                        drawContent()
                        // Hides the two borders along the part of the seam where the cards still touch
                        if (showsPlayer && sheetState.dismissal < 1f && sheetState.expansion == 0f && stillJoined(swipe.progress)) {
                            val seam = sheetState.miniHeightPx
                            val inset = 1.dp.toPx()
                            val moved = pinchTravel(swipe.progress) * size.width
                            val start = moved + pinchX + inset
                            val end = size.width - pinchX - inset
                            // The tabs card only meets the song card once it has reached all the way up
                            if (reachPx < gapPx.roundToInt()) return@drawWithContent
                            if (end > start) {
                                drawRect(
                                    color = cardColour,
                                    topLeft = Offset(start, seam - inset),
                                    size = Size(end - start, inset * 2)
                                )
                            }
                        }
                    }
                ) {
                    if (showsPlayer) {
                        Surface(
                            shape = SeamShape(outerPx = cornerPx, seamX = pinchX, seamY = pinchY, seamAtTop = false),
                            color = cardColour,
                            contentColor = appColours.onBackground,
                            border = border,
                            modifier = Modifier
                                // The full player grows out of this card, so it needs to know where it is
                                .onGloballyPositioned { sheetState.miniBounds = it.boundsInRoot() }
                                // The full player takes this card's place the moment it starts to open
                                .graphicsLayer { alpha = if (sheetState.expansion > 0f) 0f else 1f }
                                .playerDrag(sheetState)
                                .swipeAway(swipe, enabled = hasSong, onSwipedAway = onDismissQueue)
                                .shrinkAsDismissed(sheetState)
                        ) {
                            MiniPlayer(
                                song = song,
                                playbackViewModel = playbackViewModel,
                                onOpenPlayer = onOpenPlayer,
                                onDismissQueue = onDismissQueue,
                                onArtPositioned = { sheetState.miniArtBounds = it }
                            )
                        }
                    }

                    if (showsPlayer) {
                        Spacer(modifier = Modifier.height(with(density) { gapPx.toDp() }))
                    }

                    Surface(
                        shape = SeamShape(outerPx = cornerPx, seamX = tabsX, seamY = tabsY, seamAtTop = true),
                        color = cardColour,
                        contentColor = appColours.onBackground,
                        border = border,
                        // Reaches up into the gap without taking up any more room, and drops away as the player opens
                        modifier = Modifier
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                layout(placeable.width, placeable.height - reachPx) {
                                    placeable.place(0, -reachPx)
                                }
                            }
                            .graphicsLayer { translationY = sheetState.expansion * 200.dp.toPx() }
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(with(density) { reachPx.toDp() }))
                            TabRow(
                                selectedTab = selectedTab,
                                onTabSelected = onTabSelected,
                                colour = blend(appColours.primary, songColours.primary),
                                onColour = blend(appColours.onPrimary, songColours.onPrimary)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Closes the player half up once the queue is cleared, with the content moving slightly behind the edge. */
private fun Modifier.shrinkAsDismissed(state: PlayerSheetState): Modifier = this
    .clipToBounds()
    .graphicsLayer { alpha = 1f - state.dismissal }
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val height = (placeable.height * (1f - state.dismissal)).roundToInt()
        layout(placeable.width, height) {
            placeable.place(0, ((placeable.height - height) * 0.35f).roundToInt())
        }
    }
    .onSizeChanged { state.miniHeightPx = it.height.toFloat().coerceAtLeast(1f) }

// Swiping away

@Stable
private class SwipeAwayState {
    var offset by mutableFloatStateOf(0f)
    var width by mutableIntStateOf(1)
    var density = 1f
    val progress: Float get() = (offset / width).coerceIn(0f, 1f)

    // Only moves right: the player half has nowhere to go on the left
    val draggable = DraggableState { delta -> offset = (offset + delta).coerceAtLeast(0f) }

    suspend fun settle(velocityPx: Float, onSwipedAway: () -> Unit) {
        if (shouldSwipeAway(offset, width.toFloat(), velocityPx / density)) {
            animate(offset, width * 1.1f, animationSpec = tween(220, easing = FastOutLinearInEasing)) { value, _ ->
                offset = value
            }
            onSwipedAway()
        } else {
            animate(offset, 0f, animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)) { value, _ ->
                offset = value
            }
        }
    }

    suspend fun reset() {
        animate(offset, 0f, animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { value, _ ->
            offset = value
        }
    }
}

/**
 * Swipe right to clear the queue. The player half travels with the finger, pinching away from the
 * tabs, and fades once it has parted. Then the bar closes up behind it. Its shape is set where it is drawn.
 */
private fun Modifier.swipeAway(state: SwipeAwayState, enabled: Boolean, onSwipedAway: () -> Unit): Modifier = this
    .onSizeChanged { state.width = it.width.coerceAtLeast(1) }
    .draggable(
        state = state.draggable,
        orientation = Orientation.Horizontal,
        enabled = enabled,
        onDragStopped = { velocity -> state.settle(velocity, onSwipedAway) }
    )
    .graphicsLayer {
        translationX = pinchTravel(state.progress) * state.width
        alpha = 1f - 0.7f * partedFade(state.progress)
    }

/**
 * A card with [outerPx] corners on its outer edge, and corners [seamX] wide and [seamY] tall on the
 * edge it shares with the other card. Wide seam corners curve in from both sides towards the middle.
 */
private class SeamShape(
    private val outerPx: Float,
    private val seamX: Float,
    private val seamY: Float,
    private val seamAtTop: Boolean
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val outer = CornerRadius(outerPx, outerPx)
        val seam = CornerRadius(seamX.coerceIn(0f, size.width / 2), seamY.coerceIn(0f, size.height / 2))
        val rect = RoundRect(
            rect = Rect(Offset.Zero, size),
            topLeft = if (seamAtTop) seam else outer,
            topRight = if (seamAtTop) seam else outer,
            bottomRight = if (seamAtTop) outer else seam,
            bottomLeft = if (seamAtTop) outer else seam
        )
        return Outline.Generic(Path().apply { addRoundRect(rect) })
    }
}

// Player Half

@Composable
internal fun MiniPlayer(
    song: Song?,
    playbackViewModel: PlaybackViewModel,
    onOpenPlayer: () -> Unit,
    onDismissQueue: () -> Unit,
    modifier: Modifier = Modifier,
    showArt: Boolean = true,
    onArtPositioned: ((Rect) -> Unit)? = null
) {
    val isPlaying = playbackViewModel.isPlaying
    val duration = playbackViewModel.duration
    val hasFinished = !isPlaying && duration in 1..playbackViewModel.currentPosition
    val hasNext = playbackViewModel.canSkip &&
            (playbackViewModel.currentQueueIndex < playbackViewModel.currentQueue.lastIndex ||
                    playbackViewModel.repeatMode == Player.REPEAT_MODE_ALL)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 80.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Open player", role = Role.Button, onClick = onOpenPlayer)
                    .semantics {
                        customActions = listOf(
                            CustomAccessibilityAction("Clear queue") { onDismissQueue(); true }
                        )
                    }
            ) {
                AsyncImage(
                    model = song?.songArtUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .then(if (onArtPositioned != null) Modifier.onGloballyPositioned { onArtPositioned(it.boundsInRoot()) } else Modifier)
                        .graphicsLayer { alpha = if (showArt) 1f else 0f }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )

                Column(modifier = Modifier.padding(end = 12.dp)) {
                    Text(
                        text = song?.title.orEmpty(),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, lineHeight = 21.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Text(
                        text = song?.artists.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(role = Role.Button, onClick = playbackViewModel::togglePlayPause)
            ) {
                Icon(
                    painter = painterResource(
                        when {
                            isPlaying -> R.drawable.song_pause
                            hasFinished -> R.drawable.song_restart
                            else -> R.drawable.song_play
                        }
                    ),
                    contentDescription = when {
                        isPlaying -> "Pause"
                        hasFinished -> "Play again"
                        else -> "Play"
                    },
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = hasNext, role = Role.Button, onClick = playbackViewModel::skipToNext)
            ) {
                Icon(
                    painter = painterResource(R.drawable.song_next),
                    contentDescription = "Next song",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (hasNext) 1f else 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        SmoothProgress(
            positionMs = playbackViewModel.currentPosition,
            durationMs = duration,
            isPlaying = isPlaying,
            colour = MaterialTheme.colorScheme.primary,
            trackColour = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        )
    }
}

/**
 * A straight progress line. The position only updates once a second, so the line glides between
 * updates while playing, and jumps straight to seeks and song changes.
 */
@Composable
private fun SmoothProgress(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    colour: Color,
    trackColour: Color,
    modifier: Modifier = Modifier
) {
    val target = if (durationMs > 0) (positionMs / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val progress = remember { Animatable(target) }

    LaunchedEffect(target, isPlaying) {
        val stepMs = (target - progress.value) * durationMs
        if (isPlaying && stepMs in 0f..GLIDE_LIMIT_MS) {
            progress.animateTo(target, tween(durationMillis = 1000, easing = LinearEasing))
        } else {
            progress.snapTo(target)
        }
    }

    Canvas(modifier = modifier.height(12.dp)) {
        val thickness = 3.dp.toPx()
        val start = thickness / 2
        val end = size.width - thickness / 2
        val middle = size.height / 2

        drawLine(trackColour, Offset(start, middle), Offset(end, middle), thickness, StrokeCap.Round)
        if (progress.value > 0f) {
            val playedTo = start + (end - start) * progress.value
            drawLine(colour, Offset(start, middle), Offset(playedTo, middle), thickness, StrokeCap.Round)
        }
    }
}

private const val GLIDE_LIMIT_MS = 1500f

// Tabs

@Composable
private fun TabRow(
    selectedTab: BottomTab,
    onTabSelected: (BottomTab) -> Unit,
    colour: Color,
    onColour: Color
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(TabRowHeight)
            .padding(horizontal = 18.dp)
            .wrapContentWidth()
            .widthIn(max = TabRowMaxWidth)
            .fillMaxWidth()
            .selectableGroup()
    ) {
        BottomTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            TabButton(
                tab = tab,
                isSelected = isSelected,
                onClick = { onTabSelected(tab) },
                colour = colour,
                onColour = onColour,
                // Lets the label shrink instead of pushing the other tabs off small screens
                modifier = if (isSelected) Modifier.weight(1f, fill = false) else Modifier
            )
        }
    }
}

/** An icon that turns into the tab's name when selected. Only one of the two is ever shown. */
@Composable
private fun TabButton(
    tab: BottomTab,
    isSelected: Boolean,
    onClick: () -> Unit,
    colour: Color,
    onColour: Color,
    modifier: Modifier = Modifier
) {
    val labelStyle = MaterialTheme.typography.labelMedium.copy(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    )
    val label = tab.label.lowercase()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelWidth = remember(tab, labelStyle, density) {
        with(density) { measurer.measure(label, labelStyle, maxLines = 1).size.width.toDp() } + 50.dp
    }

    // The width springs past its target slightly, but the fade must not
    val stretch by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "tabMorph"
    )
    val morph = stretch.coerceIn(0f, 1f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .width(lerp(56.dp, labelWidth, stretch))
            .height(48.dp)
            .clip(CircleShape)
            .background(colour.copy(alpha = morph))
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = tab.label }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clearAndSetSemantics {}
        ) {
            Icon(
                painter = painterResource(tab.iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(22.dp)
                    .morphing(visibility = 1f - morph)
            )
            Text(
                text = label,
                style = labelStyle,
                color = onColour,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .morphing(visibility = morph)
            )
        }
    }
}

private fun Modifier.morphing(visibility: Float): Modifier = this
    .graphicsLayer {
        scaleX = 0.4f + 0.6f * visibility
        scaleY = 0.4f + 0.6f * visibility
    }
    .alpha(visibility)
    .blur(6.dp * (1f - visibility))
