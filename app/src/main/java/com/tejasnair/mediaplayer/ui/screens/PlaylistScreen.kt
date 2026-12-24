package com.tejasnair.mediaplayer.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.PinType
import com.tejasnair.mediaplayer.data.model.PlaylistSummary
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.SongToPlaylist
import com.tejasnair.mediaplayer.ui.components.DeleteConfirmationDialog
import com.tejasnair.mediaplayer.ui.components.HeaderButton
import com.tejasnair.mediaplayer.ui.components.LocalDockPadding
import com.tejasnair.mediaplayer.ui.components.PlaylistCover
import com.tejasnair.mediaplayer.ui.components.PlaylistRowCorner
import com.tejasnair.mediaplayer.ui.components.SongCard
import com.tejasnair.mediaplayer.ui.components.SongSheet
import com.tejasnair.mediaplayer.ui.components.StatusBarFade
import com.tejasnair.mediaplayer.ui.components.StyledDropdownItem
import com.tejasnair.mediaplayer.ui.components.UndoBar
import com.tejasnair.mediaplayer.ui.components.countOf
import com.tejasnair.mediaplayer.ui.components.formatLongTime
import com.tejasnair.mediaplayer.ui.components.headerScroll
import com.tejasnair.mediaplayer.ui.components.playlistCoverKey
import com.tejasnair.mediaplayer.ui.navigation.openAlbum
import com.tejasnair.mediaplayer.ui.navigation.openPlaylistPicker
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.QueueSource
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

@Composable
fun PlaylistScreen(
    playlistId: String,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController,
    onOpenPlayer: () -> Unit
) {
    val summaries by libraryViewModel.playlistSummaries.collectAsState()
    val summary = summaries.find { it.playlist.playlistId == playlistId }
    val songs by remember(playlistId) { libraryViewModel.getSongsInPlaylist(playlistId) }
        .collectAsState(initial = emptyList())

    // Leaves once the playlist has been deleted
    var hasLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(summary == null) {
        if (summary != null) hasLoaded = true
        else if (hasLoaded) navController.navigateUp()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (summary != null) {
            PlaylistPage(summary, songs, libraryViewModel, playbackViewModel, navController, onOpenPlayer)
        }
    }
}

@Composable
private fun PlaylistPage(
    summary: PlaylistSummary,
    songs: List<Song>,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController,
    onOpenPlayer: () -> Unit
) {
    val playlist = summary.playlist
    val id = playlist.playlistId
    val isPinned by remember(id) { libraryViewModel.isPinned(PinType.PLAYLIST, id) }.collectAsState(initial = false)

    var isEditing by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf(playlist.playlistName) }
    var selectedSongId by remember { mutableStateOf<String?>(null) }
    var showDelete by remember { mutableStateOf(false) }
    var removed by remember { mutableStateOf<SongToPlaylist?>(null) }

    val listState = rememberLazyListState()
    val drag = remember { ListDrag<Song> { it.songId } }
    val shownSongs = drag.draft ?: songs
    val canReorder = isEditing && !playlist.sortByTitle
    LaunchedEffect(songs) { drag.clear() }
    AutoScroll(drag, listState, bottomEdge = with(LocalDensity.current) { LocalDockPadding.current.toPx() })

    LaunchedEffect(removed) {
        if (removed != null) {
            delay(UNDO_MILLIS.milliseconds)
            removed = null
        }
    }

    fun saveName() {
        val name = newName.trim()
        if (isEditing && name.isNotEmpty() && name != playlist.playlistName) libraryViewModel.updatePlaylistName(id, name)
    }
    // Leaving the page part way through keeps the new name too
    val saveOnLeave by rememberUpdatedState(::saveName)
    DisposableEffect(Unit) { onDispose { saveOnLeave() } }

    fun toggleEditing() {
        saveName()
        if (!isEditing) newName = playlist.playlistName
        isEditing = !isEditing
    }

    fun play(queue: List<Song>) {
        playbackViewModel.playSong(queue.first(), queue, source = QueueSource.playlist(id))
        onOpenPlayer()
    }

    fun remove(song: Song) = libraryViewModel.removeSongFromPlaylist(song.songId, id) { removed = it }

    fun saveOrder(order: List<Song>) {
        removed = null // Its old place no longer means anything
        libraryViewModel.reorderPlaylist(id, order.map { it.songId })
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { picked ->
        if (picked != null) libraryViewModel.setPlaylistCover(playlist, picked)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = LocalDockPadding.current)
        ) {
            item(key = "header") {
                CollectionHeader(
                    title = playlist.playlistName,
                    subtitle = "",
                    details = "${countOf(summary.songCount, "song")} · ${formatLongTime(summary.durationMs)}",
                    glowCovers = playlist.playlistArtUri?.let { listOf(it) } ?: summary.covers,
                    coverKey = playlistCoverKey(id),
                    listCorner = PlaylistRowCorner,
                    buttons = {
                        CollectionButtons(
                            isPinned = isPinned,
                            onBack = { navController.navigateUp() },
                            onTogglePin = { libraryViewModel.togglePin(PinType.PLAYLIST, id) },
                            optionsLabel = "Playlist options",
                            moreButtons = { EditButton(isEditing, onClick = ::toggleEditing) }
                        ) { choose ->
                            StyledDropdownItem(R.drawable.song_options_addtoqueue, "Add to queue") {
                                choose { playbackViewModel.addAlbumToQueue(songs) }
                            }
                            StyledDropdownItem(
                                icon = if (playlist.sortByTitle) R.drawable.sort else R.drawable.sort_name,
                                label = if (playlist.sortByTitle) "Use custom order" else "Sort by title"
                            ) {
                                choose { libraryViewModel.setPlaylistSortByTitle(id, !playlist.sortByTitle) }
                            }
                            MenuDivider()
                            StyledDropdownItem(R.drawable.playlist_cover_add, "Choose cover") {
                                choose { coverPicker.launch("image/*") }
                            }
                            if (playlist.playlistArtUri != null) {
                                StyledDropdownItem(R.drawable.playlist_cover_remove, "Remove cover") {
                                    choose { libraryViewModel.setPlaylistCover(playlist, null) }
                                }
                            }
                            StyledDropdownItem(
                                R.drawable.options_delete, "Delete playlist", tint = MaterialTheme.colorScheme.error
                            ) {
                                choose { showDelete = true }
                            }
                        }
                    },
                    titleField = if (!isEditing) null else {
                        { NameField(newName, onChange = { newName = it }) }
                    }
                ) { flight ->
                    EditableCover(
                        summary, isEditing, onClick = { coverPicker.launch("image/*") }, squareCover(flight, 236.dp)
                    )
                }
            }

            item(key = "play") {
                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                    PlayAndShuffle(
                        enabled = songs.isNotEmpty(),
                        onPlay = { play(songs) },
                        onShuffle = { play(songs.shuffled()) }
                    )
                }
            }

            item(key = "add") { AddSongsButton(onClick = { navController.openPlaylistPicker(id) }) }

            val hint = when {
                songs.isEmpty() -> "No songs yet"
                isEditing && playlist.sortByTitle -> "Sorted by title. Use custom order to move songs around."
                else -> null
            }
            if (hint != null) item(key = "hint") { Hint(hint) }

            itemsIndexed(shownSongs, key = { _, song -> song.songId }) { place, song ->
                val isDragged = song.songId == drag.draggedKey

                fun moveBy(places: Int): Boolean {
                    saveOrder(shownSongs.toMutableList().apply { add(place + places, removeAt(place)) })
                    return true
                }

                SwipeToRemove(
                    enabled = isEditing && drag.draggedKey == null,
                    onRemove = { remove(song) },
                    modifier = Modifier
                        .then(if (isDragged) Modifier else Modifier.animateItem())
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragged) drag.offset else 0f
                            scaleX = if (isDragged) 1.02f else 1f
                            scaleY = scaleX
                        }
                        .onSizeChanged { drag.rowHeight = it.height }
                        .padding(horizontal = 14.dp)
                        .semantics {
                            if (canReorder) customActions = buildList {
                                if (place > 0) add(CustomAccessibilityAction("Move up") { moveBy(-1) })
                                if (place < shownSongs.lastIndex) add(CustomAccessibilityAction("Move down") { moveBy(1) })
                            }
                        }
                ) {
                    SongCard(
                        song = song,
                        isCurrent = song.songId == playbackViewModel.currentSongId,
                        isPlaying = playbackViewModel.isPlaying,
                        onClick = if (isEditing) null else ({ selectedSongId = song.songId }),
                        modifier = Modifier.padding(bottom = 6.dp),
                        trailing = if (!isEditing) null else {
                            {
                                IconButton(onClick = { remove(song) }) {
                                    Icon(
                                        painter = painterResource(R.drawable.close),
                                        contentDescription = "Remove ${song.title}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (canReorder) {
                                    DragHandle(
                                        title = song.title,
                                        onDragStart = { drag.start(shownSongs, song) },
                                        onDrag = drag::move,
                                        onDragEnd = { drag.end()?.let(::saveOrder) }
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }

        StatusBarFade(amount = { listState.headerScroll(FADE_DISTANCE_PX) / FADE_DISTANCE_PX.toFloat() })

        UndoBar(
            message = "Removed from playlist",
            visible = removed != null,
            onUndo = {
                removed?.let(libraryViewModel::restoreSongToPlaylist)
                removed = null
            },
            onClose = { removed = null },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 14.dp, end = 14.dp, bottom = LocalDockPadding.current)
        )
    }

    if (showDelete) {
        DeleteConfirmationDialog(
            primaryText = "Delete playlist?",
            secondaryText = "This deletes \"${playlist.playlistName}\", but keeps its songs in your library.",
            onConfirm = {
                showDelete = false
                libraryViewModel.deletePlaylist(playlist)
            },
            onDismiss = { showDelete = false }
        )
    }

    songs.find { it.songId == selectedSongId }?.let { song ->
        SongSheet(
            song = song,
            playlist = songs,
            source = QueueSource.playlist(id),
            playbackViewModel = playbackViewModel,
            libraryViewModel = libraryViewModel,
            onDelete = { libraryViewModel.deleteSong(it) },
            onDismiss = { selectedSongId = null },
            onOpenPlayer = onOpenPlayer,
            onGoToAlbum = { navController.openAlbum(song.album, song.albumArtists) }
        )
    }
}

@Composable
private fun EditButton(isEditing: Boolean, onClick: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    if (isEditing) {
        HeaderButton(
            R.drawable.tick, "Finish editing", onClick,
            tint = colours.background, background = colours.onBackground
        )
    } else {
        HeaderButton(R.drawable.options_edit, "Edit playlist", onClick)
    }
}

@Composable
private fun NameField(name: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = onChange,
        label = { Text("Name") },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 20.dp)
    )
}

/** The playlist's cover. While editing, tapping it chooses a new one. */
@Composable
private fun EditableCover(summary: PlaylistSummary, isEditing: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier.then(
            if (isEditing) Modifier.clickable(onClickLabel = "Choose cover", role = Role.Button, onClick = onClick)
            else Modifier
        )
    ) {
        PlaylistCover(summary = summary, modifier = Modifier.fillMaxSize())
        if (isEditing) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    painter = painterResource(R.drawable.options_edit),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AddSongsButton(onClick: () -> Unit) {
    val outline = MaterialTheme.colorScheme.outline
    val shape = RoundedCornerShape(20.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
            .heightIn(min = 54.dp)
            .clip(shape)
            .drawBehind {
                val width = 2.dp.toPx()
                drawRoundRect(
                    color = outline,
                    topLeft = Offset(width / 2, width / 2),
                    size = Size(size.width - width, size.height - width),
                    cornerRadius = CornerRadius(19.dp.toPx()),
                    style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
                )
            }
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Icon(
            painter = painterResource(R.drawable.add),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "Add songs",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, end = 28.dp, top = 4.dp, bottom = 16.dp)
    )
}
