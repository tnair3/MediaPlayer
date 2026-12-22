package com.tejasnair.mediaplayer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
private val TabRowHeight = 66.dp

// The tabs keep the spacing from the design on wide screens, instead of spreading out
private val TabRowMaxWidth = 330.dp

/** Space a page should leave at the end of its content, so the dock never covers it. */
val LocalDockPadding = compositionLocalOf { 0.dp }

@Composable
fun dockPadding(state: PlayerSheetState, hasSong: Boolean): Dp {
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val player = if (hasSong) with(LocalDensity.current) { state.miniHeightPx.toDp() } else 0.dp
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
    playbackViewModel: PlaybackViewModel,
    modifier: Modifier = Modifier
) {
    val appColours = MaterialTheme.colorScheme
    val songAmount by animateFloatAsState(if (hasSong) 1f else 0f, label = "dockColours")
    val showsPlayer by remember(sheetState) { derivedStateOf { sheetState.dismissal < 1f } }

    Box(
        modifier = modifier.graphicsLayer { alpha = (1f - sheetState.expansion * 4f).coerceIn(0f, 1f) }
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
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
            UndoBar(visible = showUndo, onUndo = onUndo)

            SongTheme {
                val songColours = MaterialTheme.colorScheme
                fun blend(app: Color, song: Color) = lerp(app, song, songAmount)

                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = blend(appColours.surface, songColours.surface),
                    contentColor = appColours.onBackground,
                    border = BorderStroke(1.dp, blend(appColours.outlineVariant, songColours.outlineVariant))
                ) {
                    Column {
                        if (showsPlayer) {
                            MiniPlayer(
                                song = song,
                                playbackViewModel = playbackViewModel,
                                onOpenPlayer = onOpenPlayer,
                                onDismissQueue = onDismissQueue,
                                modifier = Modifier
                                    .playerDrag(sheetState, onDismiss = onDismissQueue)
                                    .shrinkAsDismissed(sheetState)
                            )
                        }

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

/** Closes the player half up as it is swiped down, with the content moving slightly behind the edge. */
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

// Player Half

@Composable
private fun MiniPlayer(
    song: Song?,
    playbackViewModel: PlaybackViewModel,
    onOpenPlayer: () -> Unit,
    onDismissQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPlaying = playbackViewModel.isPlaying
    val duration = playbackViewModel.duration
    val hasFinished = !isPlaying && duration in 1..playbackViewModel.currentPosition
    val hasNext = playbackViewModel.currentQueueIndex < playbackViewModel.currentQueue.lastIndex ||
            playbackViewModel.repeatMode == Player.REPEAT_MODE_ALL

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

// Undo

@Composable
private fun UndoBar(visible: Boolean, onUndo: () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 }
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.onBackground,
            contentColor = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .padding(start = 20.dp, end = 6.dp)
            ) {
                Text(
                    text = "Queue cleared",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onUndo) {
                    Text(
                        text = "Undo",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primaryContainer
                    )
                }
            }
        }
    }
}
