package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.SideDraft
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.VinylDraft
import com.tejasnair.mediaplayer.ui.components.DashedButton
import com.tejasnair.mediaplayer.ui.components.LocalDockPadding
import com.tejasnair.mediaplayer.ui.components.PlayingBars
import com.tejasnair.mediaplayer.ui.components.QUARTER_COVER_PX
import com.tejasnair.mediaplayer.ui.components.arriving
import com.tejasnair.mediaplayer.ui.components.formatTime
import com.tejasnair.mediaplayer.ui.components.growHeight
import com.tejasnair.mediaplayer.ui.components.growWidth
import com.tejasnair.mediaplayer.ui.components.leaving
import com.tejasnair.mediaplayer.ui.components.rememberCoverRequest
import com.tejasnair.mediaplayer.ui.theme.FavouritePink

private val CardGap = 10.dp
private val CardCorner = 28.dp
private val CardMargin = 14.dp

/** A side with what the page shows of it. The count and length are known before [songs] have loaded. */
internal class ShownSide(val side: SideDraft, val songs: List<Song>, val songCount: Int, val durationMs: Long)

/** A row of the list. The three kinds make up one side's card. */
private sealed interface VinylRow {
    val key: String

    class SideTop(val shown: ShownSide) : VinylRow {
        override val key = topKey(shown.side.sideId)
    }

    class Track(val shown: ShownSide, val song: Song, val label: String) : VinylRow {
        override val key get() = song.songId
    }

    class SideBottom(val shown: ShownSide) : VinylRow {
        override val key = bottomKey(shown.side.sideId)
    }
}

private const val EDITOR_BUTTONS = "editor buttons"

private fun topKey(sideId: String) = "top/$sideId"
private fun bottomKey(sideId: String) = "bottom/$sideId"

/** A track's place on the record, such as A1 or B3. Sides past Z only have the number. */
internal fun trackLabel(sideIndex: Int, trackIndex: Int): String =
    (if (sideIndex < 26) "${'A' + sideIndex}" else "") + (trackIndex + 1)

/**
 * The [header], then a card for each side. It is the same list while editing, so every row only has to
 * grow or swap its buttons. [onDelete] is null for a vinyl that isn't saved yet.
 */
@Composable
internal fun VinylList(
    vinyl: VinylDraft,
    sides: List<ShownSide>,
    mainSide: ShownSide?,
    edit: EditProgress,
    listState: LazyListState,
    currentSongId: String?,
    isPlaying: Boolean,
    onChange: (VinylDraft) -> Unit,
    onPlay: (ShownSide, Song?) -> Unit,
    onOpenSong: (ShownSide, Song) -> Unit,
    onAddSongs: (SideDraft) -> Unit,
    onRemoveSide: (SideDraft) -> Unit,
    onDelete: (() -> Unit)?,
    header: @Composable () -> Unit
) {
    val latestVinyl by rememberUpdatedState(vinyl)
    val latestOnChange by rememberUpdatedState(onChange)
    val glide = rememberRowGlide(listState)
    fun changeOrder(changed: VinylDraft, dragged: String? = null) {
        glide.beforeChange(dragged)
        latestOnChange(changed)
    }
    val order = remember(glide) { SongDrag(draft = { latestVinyl }, onMoved = { changeOrder(it, dragged = songId) }) }
    val density = LocalDensity.current
    val drag = rememberRowDrag(
        listState = listState,
        mover = order,
        scale = 1.02f,
        topEdge = with(density) { WindowInsets.safeDrawing.getTop(density) + BarHeight.toPx() }
    )

    val rows = remember(sides) {
        sides.flatMapIndexed { sideIndex, shown ->
            listOf(VinylRow.SideTop(shown)) +
                    shown.songs.mapIndexed { index, song -> VinylRow.Track(shown, song, trackLabel(sideIndex, index)) } +
                    VinylRow.SideBottom(shown)
        }
    }

    LazyColumn(
        state = listState,
        userScrollEnabled = drag.key == null,
        contentPadding = PaddingValues(bottom = LocalDockPadding.current),
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .sideCards(vinyl, listState, glide, drag.key as? String)
    ) {
        item(key = "header") { header() }

        items(rows, key = { it.key }) { row ->
            when (row) {
                is VinylRow.SideTop -> SideTop(
                    shown = row.shown,
                    isMain = row.shown == mainSide,
                    canRemove = sides.size > 1,
                    edit = edit,
                    onRename = { onChange(vinyl.withSideName(row.shown.side.sideId, it)) },
                    onPlay = { onPlay(row.shown, row.shown.songs.firstOrNull()) },
                    onRemove = { onRemoveSide(row.shown.side) },
                    modifier = Modifier
                        .graphicsLayer { translationY = glide.offsetOf(row.key) }
                        .onSizeChanged { order.heights = order.heights.copy(sideTop = it.height) }
                )

                is VinylRow.Track -> {
                    val song = row.song
                    VinylTrack(
                        song = song,
                        label = row.label,
                        isCurrent = song.songId == currentSongId,
                        isPlaying = isPlaying,
                        isDragged = song.songId == drag.key,
                        edit = edit,
                        onDragStart = {
                            order.songId = song.songId
                            drag.start(song.songId, offset = glide.release(song.songId))
                        },
                        onDrag = drag::move,
                        onDragEnd = drag::end,
                        onPlay = { onPlay(row.shown, song) },
                        onOpenOptions = { onOpenSong(row.shown, song) },
                        onRemove = { changeOrder(vinyl.withoutSong(row.shown.side.sideId, song.songId)) },
                        modifier = Modifier
                            // Only fades, as the glide moves the songs so that they stay with their card
                            .then(if (edit.isDone) Modifier.animateItem(placementSpec = null) else Modifier)
                            .graphicsLayer { translationY = glide.offsetOf(song.songId) }
                            .draggedBy(drag, song.songId)
                            .semantics { if (edit.isEditing) customActions = moveActions(vinyl, song.songId) { changeOrder(it) } }
                    )
                }

                is VinylRow.SideBottom -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationY = glide.offsetOf(row.key) }
                        .onSizeChanged { order.heights = order.heights.copy(sideBottom = it.height) }
                        .growHeight(from = 8.dp + CardGap, progress = edit.value)
                ) {
                    if (edit.showsEditor) {
                        AddSongs(row.shown.side, onClick = { onAddSongs(row.shown.side) }, Modifier.arriving(edit.value))
                    } else {
                        Spacer(Modifier.height(8.dp + CardGap))
                    }
                }
            }
        }

        if (edit.showsEditor) {
            item(key = EDITOR_BUTTONS) {
                Column(
                    modifier = Modifier
                        .graphicsLayer { translationY = glide.offsetOf(EDITOR_BUTTONS) }
                        .growHeight(from = 0.dp, progress = edit.value)
                        .arriving(edit.value)
                ) {
                    DashedButton(
                        label = "Add a side",
                        onClick = { onChange(vinyl.withNewSide()) },
                        corner = CardCorner,
                        modifier = Modifier.padding(horizontal = CardMargin)
                    )
                    if (onDelete != null) DeleteButton(onDelete)
                }
            }
        }
    }
}

/** Dragging for screen readers. */
private fun moveActions(vinyl: VinylDraft, songId: String, onChange: (VinylDraft) -> Unit) =
    listOf("Move up" to false, "Move down" to true).mapNotNull { (label, isDown) ->
        vinyl.withSongMoved(songId, isDown)?.let { moved ->
            CustomAccessibilityAction(label) {
                onChange(moved)
                true
            }
        }
    }

/**
 * Draws the card behind each side's rows. It is behind the whole list, rather than part of the rows,
 * so the cards stay in one piece while songs move around on them.
 */
@Composable
private fun Modifier.sideCards(
    vinyl: VinylDraft,
    listState: LazyListState,
    glide: RowGlide,
    draggedSong: String?
): Modifier {
    val colours = MaterialTheme.colorScheme
    val fill = colours.surfaceContainer.copy(alpha = 0.72f)
    val draggedSide = draggedSong?.let(vinyl::sideOf)

    return clipToBounds().drawBehind {
        val layout = listState.layoutInfo
        val visible = layout.visibleItemsInfo.associateBy { it.key }
        val margin = CardMargin.toPx()
        val corner = CardCorner.toPx()
        val stroke = 1.dp.toPx()

        vinyl.sides.forEachIndexed { index, side ->
            val top = visible[topKey(side.sideId)]
            val bottom = visible[bottomKey(side.sideId)]
            if (top == null && bottom == null && side.songIds.none { it in visible }) return@forEachIndexed

            // The ends that are off the screen go far enough past it to hide their corners
            val start = if (top == null) -2 * corner else top.offset - layout.viewportStartOffset + glide.offsetOf(top.key)
            val end = if (bottom == null) size.height + 2 * corner
            else bottom.offset + bottom.size - layout.viewportStartOffset - CardGap.toPx() + glide.offsetOf(bottom.key)

            drawRoundRect(
                color = fill,
                topLeft = Offset(margin, start),
                size = Size(size.width - 2 * margin, end - start),
                cornerRadius = CornerRadius(corner)
            )
            drawRoundRect(
                color = if (index == draggedSide) colours.primary else colours.outlineVariant,
                topLeft = Offset(margin + stroke / 2, start + stroke / 2),
                size = Size(size.width - 2 * margin - stroke, end - start - stroke),
                cornerRadius = CornerRadius(corner),
                style = Stroke(stroke)
            )
        }
    }
}

@Composable
private fun SideTop(
    shown: ShownSide,
    isMain: Boolean,
    canRemove: Boolean,
    edit: EditProgress,
    onRename: (String) -> Unit,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier
) {
    val colours = MaterialTheme.colorScheme
    val name = shown.side.name
    val nameStyle = MaterialTheme.typography.titleMedium.copy(color = colours.onBackground)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CardMargin)
            .heightIn(min = 68.dp)
            .padding(start = 20.dp, end = 12.dp, top = 11.dp, bottom = 8.dp)
    ) {
        if (edit.isEditing) {
            BasicTextField(
                value = name,
                onValueChange = onRename,
                singleLine = true,
                textStyle = nameStyle,
                cursorBrush = SolidColor(colours.primary),
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Side name" }
            )
        } else {
            Text(
                text = name,
                style = nameStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
        }
        Text(
            text = if (shown.songCount == 0) "empty" else formatTime(shown.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = colours.onSurfaceVariant
        )
        // Always there, so the length stays put
        Box(modifier = Modifier.size(48.dp)) {
            if (edit.showsPage && shown.songCount > 0) {
                FilledIconButton(
                    onClick = onPlay,
                    shape = if (isMain) RoundedCornerShape(16.dp) else CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isMain) colours.primary else colours.secondaryContainer,
                        contentColor = if (isMain) colours.onPrimary else colours.onSecondaryContainer
                    ),
                    modifier = Modifier.leaving(edit.value).size(48.dp)
                ) {
                    Icon(painterResource(R.drawable.song_play), "Play $name", Modifier.size(20.dp))
                }
            }
            if (edit.showsEditor && canRemove) {
                IconButton(onClick = onRemove, modifier = Modifier.arriving(edit.value)) {
                    Icon(
                        painter = painterResource(R.drawable.options_delete),
                        contentDescription = "Remove $name",
                        tint = colours.error,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VinylTrack(
    song: Song,
    label: String,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isDragged: Boolean,
    edit: EditProgress,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onPlay: () -> Unit,
    onOpenOptions: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier
) {
    val colours = MaterialTheme.colorScheme
    val isHighlighted = isCurrent && !edit.isEditing
    val shape = RoundedCornerShape(if (isHighlighted) 29.dp else 18.dp)
    val detailColour =
        if (isHighlighted) colours.onPrimaryContainer.copy(alpha = 0.75f) else colours.onSurfaceVariant

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CardMargin + 8.dp)
            .heightIn(min = 58.dp)
            .clip(shape)
            .background(
                when {
                    isDragged -> colours.surfaceContainerHighest
                    isHighlighted -> colours.primaryContainer
                    else -> Color.Transparent
                }
            )
            .then(
                if (edit.isEditing) Modifier else Modifier.combinedClickable(
                    onClickLabel = "Play from here",
                    onLongClickLabel = "Show options",
                    onLongClick = onOpenOptions,
                    onClick = onPlay
                )
            )
            .padding(end = 4.dp)
    ) {
        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.width(54.dp)) {
            if (edit.showsPage) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                    color = detailColour,
                    maxLines = 1,
                    modifier = Modifier.leaving(edit.value).padding(start = 16.dp)
                )
            }
            if (edit.showsEditor) {
                IconButton(onClick = onRemove, modifier = Modifier.arriving(edit.value)) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = "Remove ${song.title}",
                        tint = colours.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        AsyncImage(
            model = rememberCoverRequest(song.songArtUri, QUARTER_COVER_PX),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(colours.surfaceVariant)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp)
        ) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                color = if (isHighlighted) colours.onPrimaryContainer else colours.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artists,
                style = MaterialTheme.typography.bodySmall,
                color = detailColour,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (song.isFavourite && !edit.isEditing) {
                Icon(
                    painter = painterResource(R.drawable.song_favourite_true),
                    contentDescription = "Favourite",
                    tint = FavouritePink,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (isHighlighted) PlayingBars(isPlaying = isPlaying, colour = colours.primary)
            Text(
                text = formatTime(song.duration),
                style = MaterialTheme.typography.bodySmall,
                color = detailColour,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
        if (edit.showsEditor) {
            // No taller than the row, so the row stays the same height
            Box(modifier = Modifier.height(58.dp).growWidth(edit.value).arriving(edit.value)) {
                DragHandle(
                    title = song.title,
                    onDragStart = onDragStart,
                    onDrag = onDrag,
                    onDragEnd = onDragEnd
                )
            }
        }
    }
}

@Composable
private fun AddSongs(side: SideDraft, onClick: () -> Unit, modifier: Modifier) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(start = CardMargin + 8.dp, end = CardMargin + 8.dp, top = 8.dp, bottom = CardGap + 8.dp)
            .heightIn(min = 48.dp)
            .semantics { contentDescription = "Add songs to ${side.name}" }
    ) {
        Icon(painterResource(R.drawable.add), null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Add songs")
    }
}

@Composable
private fun DeleteButton(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = CardMargin, end = CardMargin, top = 10.dp)
            .heightIn(min = 54.dp)
    ) {
        Icon(painterResource(R.drawable.options_delete), null, Modifier.size(19.dp))
        Spacer(Modifier.width(9.dp))
        Text("Delete vinyl")
    }
}
