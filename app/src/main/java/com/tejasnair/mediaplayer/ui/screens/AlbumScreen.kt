package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.PinType
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.components.DeleteConfirmationDialog
import com.tejasnair.mediaplayer.ui.components.DiscHeader
import com.tejasnair.mediaplayer.ui.components.HeaderButton
import com.tejasnair.mediaplayer.ui.components.LocalDockPadding
import com.tejasnair.mediaplayer.ui.components.PlaylistPicker
import com.tejasnair.mediaplayer.ui.components.SongSheet
import com.tejasnair.mediaplayer.ui.components.StatusBarFade
import com.tejasnair.mediaplayer.ui.components.StyledDropdownItem
import com.tejasnair.mediaplayer.ui.components.TrackRow
import com.tejasnair.mediaplayer.ui.components.countOf
import com.tejasnair.mediaplayer.ui.components.formatLongTime
import com.tejasnair.mediaplayer.ui.components.headerScroll
import com.tejasnair.mediaplayer.ui.navigation.openAlbum
import com.tejasnair.mediaplayer.ui.theme.SongTheme
import com.tejasnair.mediaplayer.ui.theme.rememberArtworkSeed
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.QueueSource

private enum class AlbumDialog { PLAYLISTS, EDIT, DELETE_SONGS, DELETE_ALBUM }

@Composable
fun AlbumScreen(
    albumName: String,
    albumArtist: String,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController,
    onOpenPlayer: () -> Unit
) {
    val songs by remember(albumName, albumArtist) { libraryViewModel.getSongsByAlbum(albumName, albumArtist) }
        .collectAsState(initial = emptyList())
    val isPinned by remember(albumName, albumArtist) { libraryViewModel.isPinned(PinType.ALBUM, albumName, albumArtist) }
        .collectAsState(initial = false)
    val cover = songs.firstOrNull()?.let { it.backCoverUri ?: it.songArtUri }
    val year = songs.firstOrNull()?.year

    val listState = rememberLazyListState()
    var selectedSongId by remember { mutableStateOf<String?>(null) }
    var openDialog by remember { mutableStateOf<AlbumDialog?>(null) }

    // Leaves once the last song is deleted. A renamed album also empties, but has its own page to go to
    var hasLoaded by remember { mutableStateOf(false) }
    var isLeaving by remember { mutableStateOf(false) }
    LaunchedEffect(songs) {
        if (songs.isNotEmpty()) hasLoaded = true
        else if (hasLoaded && !isLeaving) navController.navigateUp()
    }

    fun play(queue: List<Song>) {
        playbackViewModel.playSong(queue.first(), queue, source = QueueSource.album(albumName, albumArtist))
        onOpenPlayer()
    }

    SongTheme(seed = rememberArtworkSeed(cover)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = LocalDockPadding.current)
            ) {
                item(key = "header") {
                    CollectionHeader(
                        title = albumName,
                        subtitle = albumArtist,
                        details = if (songs.isEmpty()) "" else listOfNotNull(
                            year,
                            countOf(songs.size, "song"),
                            formatLongTime(songs.sumOf { it.duration })
                        ).joinToString(" · "),
                        glowCover = cover,
                        buttons = {
                            AlbumButtons(
                                isPinned = isPinned,
                                onBack = { navController.navigateUp() },
                                onTogglePin = { libraryViewModel.togglePin(PinType.ALBUM, albumName, albumArtist) },
                                onAddToQueue = { playbackViewModel.addAlbumToQueue(songs) },
                                onOpenDialog = { openDialog = it }
                            )
                        }
                    ) { modifier ->
                        AsyncImage(
                            model = cover,
                            contentDescription = "Album cover",
                            contentScale = ContentScale.Crop,
                            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)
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

                val discs = songs.groupBy { it.discNumber }
                discs.forEach { (disc, discSongs) ->
                    if (discs.size > 1) item(key = "disc$disc") { DiscHeader(discNumber = disc) }
                    items(discSongs, key = { it.songId }) { song ->
                        TrackRow(
                            song = song,
                            albumArtist = albumArtist,
                            isCurrent = song.songId == playbackViewModel.currentSongId,
                            isPlaying = playbackViewModel.isPlaying,
                            onClick = { selectedSongId = song.songId },
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 2.dp)
                        )
                    }
                }
            }

            StatusBarFade(amount = { listState.headerScroll(FADE_DISTANCE_PX) / FADE_DISTANCE_PX.toFloat() })
        }

        AlbumDialogs(
            open = openDialog,
            albumName = albumName,
            albumArtist = albumArtist,
            songs = songs,
            libraryViewModel = libraryViewModel,
            onRenamed = { name, artist ->
                isLeaving = true
                navController.popBackStack()
                navController.openAlbum(name, artist)
            },
            onClose = { openDialog = null }
        )

        songs.find { it.songId == selectedSongId }?.let { song ->
            SongSheet(
                song = song,
                playlist = songs,
                source = QueueSource.album(albumName, albumArtist),
                playbackViewModel = playbackViewModel,
                libraryViewModel = libraryViewModel,
                onDelete = { libraryViewModel.deleteSong(it) },
                onDismiss = { selectedSongId = null },
                onOpenPlayer = onOpenPlayer
            )
        }
    }
}

private const val FADE_DISTANCE_PX = 240

@Composable
private fun AlbumButtons(
    isPinned: Boolean,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onAddToQueue: () -> Unit,
    onOpenDialog: (AlbumDialog) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp)
    ) {
        HeaderButton(R.drawable.nav_back_arrow, "Back", onBack)
        Spacer(Modifier.weight(1f))
        HeaderButton(
            iconRes = R.drawable.pin,
            contentDescription = if (isPinned) "Unpin from Home" else "Pin to Home",
            onClick = onTogglePin,
            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
        )
        Box {
            HeaderButton(R.drawable.options, "Album options", onClick = { showMenu = true })
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.width(220.dp)
            ) {
                fun choose(action: () -> Unit) {
                    showMenu = false
                    action()
                }
                StyledDropdownItem(R.drawable.song_options_addtoqueue, "Add to queue") { choose(onAddToQueue) }
                StyledDropdownItem(R.drawable.song_options_playlist, "Add to playlist") {
                    choose { onOpenDialog(AlbumDialog.PLAYLISTS) }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                StyledDropdownItem(R.drawable.options_edit, "Edit details") { choose { onOpenDialog(AlbumDialog.EDIT) } }
                StyledDropdownItem(R.drawable.options_deletesome, "Delete songs") {
                    choose { onOpenDialog(AlbumDialog.DELETE_SONGS) }
                }
                StyledDropdownItem(R.drawable.options_delete, "Delete album", tint = MaterialTheme.colorScheme.error) {
                    choose { onOpenDialog(AlbumDialog.DELETE_ALBUM) }
                }
            }
        }
    }
}

@Composable
private fun AlbumDialogs(
    open: AlbumDialog?,
    albumName: String,
    albumArtist: String,
    songs: List<Song>,
    libraryViewModel: LibraryViewModel,
    onRenamed: (name: String, artist: String) -> Unit,
    onClose: () -> Unit
) {
    when (open) {
        AlbumDialog.PLAYLISTS -> {
            val playlists by libraryViewModel.playlistSummaries.collectAsState()
            val songIds = songs.map { it.songId }
            PlaylistPicker(
                playlists = playlists,
                onPick = { playlistId ->
                    libraryViewModel.addSongsToPlaylist(songIds, playlistId)
                    onClose()
                },
                onCreate = { name, cover ->
                    libraryViewModel.createPlaylist(name, cover, songIds)
                    onClose()
                },
                onDismiss = onClose
            )
        }
        AlbumDialog.EDIT -> EditAlbumDialog(
            name = albumName,
            artist = albumArtist,
            year = songs.firstOrNull()?.year.orEmpty(),
            onSave = { name, artist, year ->
                libraryViewModel.updateAlbumDetails(albumName, albumArtist, name, artist, year)
                onClose()
                if (name != albumName || artist != albumArtist) onRenamed(name, artist)
            },
            onDismiss = onClose
        )
        AlbumDialog.DELETE_SONGS -> {
            var toDelete by remember { mutableStateOf<List<Song>>(emptyList()) }
            DeleteSongsDialog(songs = songs, onDelete = { toDelete = it }, onDismiss = onClose)
            if (toDelete.isNotEmpty()) {
                DeleteConfirmationDialog(
                    primaryText = "Delete ${countOf(toDelete.size, "song")}?",
                    secondaryText = "This also deletes the audio from the app, and can't be undone.",
                    onConfirm = {
                        toDelete.forEach { libraryViewModel.deleteSong(it) }
                        onClose()
                    },
                    onDismiss = { toDelete = emptyList() }
                )
            }
        }
        AlbumDialog.DELETE_ALBUM -> DeleteConfirmationDialog(
            primaryText = "Delete album?",
            secondaryText = "This deletes all ${countOf(songs.size, "song")} in \"$albumName\", and can't be undone.",
            onConfirm = {
                songs.forEach { libraryViewModel.deleteSong(it) }
                onClose()
            },
            onDismiss = onClose
        )
        null -> {}
    }
}
