package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.components.PlayingBars
import com.tejasnair.mediaplayer.ui.components.UndoBar
import com.tejasnair.mediaplayer.ui.components.formatTime
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

internal const val UNDO_MILLIS = 5_000L

// A queued song with its real position in the player's queue
private data class QueuedSong(val queueIndex: Int, val entryId: String, val song: Song)

private enum class RowKind { PLAYED, CURRENT, UPCOMING }

/** The queue, opened at the song playing now, with played songs above it. */
@Composable
fun QueueScreen(
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    onBack: () -> Unit
) {
    val allSongs by libraryViewModel.allSongs.collectAsState()
    val songsById = remember(allSongs) { allSongs.associateBy { it.songId } }
    val queue = playbackViewModel.currentQueue.mapIndexedNotNull { index, entry ->
        songsById[entry.songId]?.let { QueuedSong(index, entry.entryId, it) }
    }
    val currentIndex = queue.indexOfFirst { it.queueIndex == playbackViewModel.currentQueueIndex }
    val played = if (currentIndex > 0) queue.take(currentIndex) else emptyList()
    val current = queue.getOrNull(currentIndex)
    val queuedUpcoming = if (currentIndex >= 0) queue.drop(currentIndex + 1) else queue

    // While a row is dragged, the list shows its draft. The new order only reaches the player on release
    val order = remember { ListDrag<QueuedSong> { it.entryId } }
    val upcoming = order.draft?.let { draft ->
        // A song can start playing while the list is being dragged
        val stillUpcoming = queuedUpcoming.mapTo(HashSet()) { it.entryId }
        draft.filter { it.entryId in stillUpcoming }
    } ?: queuedUpcoming

    // Opens with the song playing now at the top
    val firstCurrentItem = if (played.isEmpty()) 0 else played.size + 1
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = firstCurrentItem)
    val drag = rememberRowDrag(listState, order)

    fun startDrag(item: QueuedSong) {
        order.start(queuedUpcoming, item)
        drag.start(item.entryId)
    }

    fun endDrag(item: QueuedSong) {
        val from = queuedUpcoming.find { it.entryId == item.entryId }
        val to = queuedUpcoming.getOrNull(upcoming.indexOfFirst { it.entryId == item.entryId })
        if (from != null && to != null && from.queueIndex != to.queueIndex) {
            playbackViewModel.moveQueueItem(from.queueIndex, to.queueIndex)
        }
        drag.end()
        order.end()
        order.clear()
    }

    // Undo only lasts a few seconds, and not past leaving the queue
    val canUndo = playbackViewModel.canUndoRemove
    LaunchedEffect(canUndo) {
        if (canUndo) {
            delay(UNDO_MILLIS.milliseconds)
            playbackViewModel.forgetRemovedSong()
        }
    }
    DisposableEffect(Unit) { onDispose { playbackViewModel.forgetRemovedSong() } }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            ListHeader(
                title = "queue",
                details = "${played.size} played · ${counted(upcoming.size, "song")} left",
                onBack = onBack
            )

            LazyColumn(
                state = listState,
                userScrollEnabled = drag.key == null,
                contentPadding = listPadding(),
                modifier = Modifier.fillMaxSize()
            ) {
                if (played.isNotEmpty()) {
                    item(key = "playedHeading") { SectionHeading("played") }
                    items(played, key = { it.entryId }) { item ->
                        QueueRow(
                            song = item.song,
                            kind = RowKind.PLAYED,
                            isPlaying = false,
                            onClick = { playbackViewModel.playFromQueue(item.queueIndex) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }

                current?.let { item ->
                    item(key = item.entryId) {
                        QueueRow(
                            song = item.song,
                            kind = RowKind.CURRENT,
                            isPlaying = playbackViewModel.isPlaying,
                            onClick = playbackViewModel::togglePlayPause,
                            modifier = Modifier.animateItem()
                        )
                    }
                }

                if (upcoming.isNotEmpty()) {
                    item(key = "upNextHeading") { SectionHeading("up next") }
                }

                itemsIndexed(upcoming, key = { _, item -> item.entryId }) { place, item ->
                    val isDragged = item.entryId == drag.key

                    SwipeToRemove(
                        enabled = drag.key == null && playbackViewModel.canSkip,
                        onRemove = { playbackViewModel.removeFromQueue(item.queueIndex) },
                        modifier = Modifier
                            .then(if (drag.isRaised(item.entryId)) Modifier else Modifier.animateItem())
                            .draggedBy(drag, item.entryId)
                            .semantics {
                                if (playbackViewModel.canSkip) customActions = buildList {
                                    if (place > 0) add(CustomAccessibilityAction("Move up") {
                                        playbackViewModel.moveQueueItem(item.queueIndex, upcoming[place - 1].queueIndex); true
                                    })
                                    if (place < upcoming.lastIndex) add(CustomAccessibilityAction("Move down") {
                                        playbackViewModel.moveQueueItem(item.queueIndex, upcoming[place + 1].queueIndex); true
                                    })
                                    add(CustomAccessibilityAction("Remove from queue") {
                                        playbackViewModel.removeFromQueue(item.queueIndex); true
                                    })
                                }
                            }
                    ) {
                        QueueRow(
                            song = item.song,
                            kind = RowKind.UPCOMING,
                            isPlaying = false,
                            isDragged = isDragged,
                            onClick = { playbackViewModel.playFromQueue(item.queueIndex) },
                            handle = if (!playbackViewModel.canSkip) null else {
                                {
                                    DragHandle(
                                        title = item.song.title,
                                        onDragStart = { startDrag(item) },
                                        onDrag = drag::move,
                                        onDragEnd = { endDrag(item) }
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        UndoBar(
            message = "Removed from queue",
            visible = canUndo,
            onUndo = playbackViewModel::undoRemove,
            onClose = playbackViewModel::forgetRemovedSong,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 14.dp, bottom = 22.dp)
        )
    }
}

/** The tracks on the side of a vinyl that is playing. They stay in order, so there is nothing to drag or remove. */
@Composable
internal fun SideTracksScreen(
    sideName: String,
    songsById: Map<String, Song>,
    playbackViewModel: PlaybackViewModel,
    onBack: () -> Unit
) {
    val tracks = playbackViewModel.currentQueue.mapIndexedNotNull { index, entry ->
        songsById[entry.songId]?.let { QueuedSong(index, entry.entryId, it) }
    }
    val length = tracks.sumOf { it.song.duration }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        ListHeader(
            title = sideName,
            details = "${counted(tracks.size, "song")} · ${formatTime(length)}",
            onBack = onBack
        )
        LazyColumn(contentPadding = listPadding(), modifier = Modifier.fillMaxSize()) {
            items(tracks, key = { it.entryId }) { track ->
                val isCurrent = track.queueIndex == playbackViewModel.currentQueueIndex && !playbackViewModel.hasFinished
                QueueRow(
                    song = track.song,
                    kind = if (isCurrent) RowKind.CURRENT else RowKind.UPCOMING,
                    isPlaying = isCurrent && playbackViewModel.isPlaying,
                    onClick = {
                        if (isCurrent) playbackViewModel.togglePlayPause()
                        else playbackViewModel.playFromQueue(track.queueIndex)
                    }
                )
            }
        }
    }
}

@Composable
private fun ListHeader(title: String, details: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp)
    ) {
        PlayerRoundButton(iconRes = R.drawable.chevron_down, contentDescription = "Back to player", onClick = onBack)
        Text(
            text = details,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.secondary
        )
    }

    Text(
        text = title,
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp)
            .semantics { heading() }
    )
}

@Composable
private fun listPadding() = PaddingValues(
    start = 14.dp,
    end = 14.dp,
    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 88.dp
)

private fun counted(count: Int, noun: String) = if (count == 1) "1 $noun" else "$count ${noun}s"

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp, lineHeight = 24.sp),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .padding(start = 6.dp, top = 8.dp, bottom = 12.dp)
            .semantics { heading() }
    )
}

// Rows

@Composable
private fun QueueRow(
    song: Song,
    kind: RowKind,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDragged: Boolean = false,
    handle: (@Composable () -> Unit)? = null
) {
    val colours = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (kind == RowKind.CURRENT) 33.dp else 20.dp)
    val background = when (kind) {
        RowKind.PLAYED -> Color.Transparent
        RowKind.CURRENT -> colours.primaryContainer
        RowKind.UPCOMING -> colours.surfaceContainer
    }
    val border = when {
        isDragged -> colours.primary
        kind == RowKind.CURRENT -> colours.primary.copy(alpha = 0.5f)
        else -> colours.outlineVariant
    }
    val isPlayed = kind == RowKind.PLAYED

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .heightIn(min = 66.dp)
            .clip(shape)
            .background(background)
            .border(BorderStroke(1.dp, border), shape)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 64.dp)
                .clickable(
                    onClickLabel = when (kind) {
                        RowKind.PLAYED -> "Play again"
                        RowKind.CURRENT -> if (isPlaying) "Pause" else "Play"
                        RowKind.UPCOMING -> "Play now"
                    },
                    onClick = onClick
                )
                .padding(start = 9.dp, end = 4.dp)
        ) {
            AsyncImage(
                model = song.songArtUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(if (kind == RowKind.CURRENT) CircleShape else RoundedCornerShape(13.dp))
                    .background(colours.surfaceVariant)
                    .alpha(if (isPlayed) 0.55f else 1f)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.Medium,
                    color = if (isPlayed) colours.onSurfaceVariant else colours.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artists,
                    style = MaterialTheme.typography.bodySmall,
                    color = colours.onSurfaceVariant.copy(alpha = if (isPlayed) 0.8f else 1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }

        when {
            kind == RowKind.CURRENT -> PlayingBars(
                isPlaying = isPlaying,
                colour = colours.primary,
                modifier = Modifier.padding(end = 18.dp)
            )
            handle != null -> handle()
        }
    }
}

@Composable
internal fun DragHandle(
    title: String,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    // The gesture outlives this composition, so it calls whatever was passed in most recently
    val start by rememberUpdatedState(onDragStart)
    val move by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)

    // The row can go while it is still held, such as when its song starts playing
    var isHeld by remember { mutableStateOf(false) }
    fun letGo() {
        if (isHeld) end()
        isHeld = false
    }
    DisposableEffect(Unit) { onDispose { letGo() } }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 48.dp, height = 64.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var distance = 0f
                    val first = awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
                        change.consume()
                        distance = overSlop.y
                    } ?: return@awaitEachGesture

                    isHeld = true
                    start()
                    move(distance)
                    try {
                        // Takes every event, even ones where the finger is still. Otherwise the player
                        // would think that nothing wants the gesture, and use it to close itself
                        do {
                            val event = awaitPointerEvent()
                            val finger = event.changes.find { it.id == first.id }
                            if (finger != null) move(finger.positionChange().y)
                            event.changes.forEach { it.consume() }
                        } while (finger?.pressed == true)
                    } finally {
                        letGo()
                    }
                }
            }
            .semantics { contentDescription = "Drag to reorder $title" }
    ) {
        Icon(
            painter = painterResource(R.drawable.drag_handle),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** Swipe a row left past a short distance to remove it. A shorter swipe springs back. */
@Composable
internal fun SwipeToRemove(
    enabled: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var width by remember { mutableIntStateOf(0) }
    val threshold = with(LocalDensity.current) { 110.dp.toPx() }
    val flingSpeed = with(LocalDensity.current) { 1200.dp.toPx() }

    Box(modifier = modifier.onSizeChanged { width = it.width }) {
        if (offset.value < 0f) {
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .matchParentSize()
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(end = 22.dp)
            ) {
                Text(
                    text = "remove",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .draggable(
                    enabled = enabled,
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch { offset.snapTo((offset.value + delta).coerceAtMost(0f)) }
                    },
                    onDragStopped = { velocity ->
                        if (offset.value < -threshold || velocity < -flingSpeed) {
                            offset.animateTo(-width.toFloat(), tween(180))
                            onRemove()
                        } else {
                            offset.animateTo(0f)
                        }
                    }
                )
        ) {
            content()
        }
    }
}
