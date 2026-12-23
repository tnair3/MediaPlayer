package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.components.LocalDockPadding
import com.tejasnair.mediaplayer.ui.components.SongCard
import com.tejasnair.mediaplayer.ui.components.SongSheet
import com.tejasnair.mediaplayer.ui.navigation.openAlbum
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.QueueSource

/** The library's songs tab. Playing from a song's sheet queues all of [songs], in the order shown. */
@Composable
fun SongsTab(
    songs: List<Song>,
    listState: LazyListState,
    headerHeight: Dp,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController,
    onOpenPlayer: () -> Unit
) {
    var selectedSongId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = LocalDockPadding.current),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item { Spacer(Modifier.height(headerHeight)) }
        items(songs) { song ->
            SongCard(
                song = song,
                isCurrent = song.songId == playbackViewModel.currentSongId,
                isPlaying = playbackViewModel.isPlaying,
                onClick = { selectedSongId = song.songId }
            )
        }
    }

    // Looked up each time, so the sheet shows changes such as favouriting
    songs.find { it.songId == selectedSongId }?.let { song ->
        SongSheet(
            song = song,
            playlist = songs,
            source = QueueSource.Library,
            playbackViewModel = playbackViewModel,
            libraryViewModel = libraryViewModel,
            onDelete = { libraryViewModel.deleteSong(it) },
            onDismiss = { selectedSongId = null },
            onOpenPlayer = onOpenPlayer,
            onGoToAlbum = { navController.openAlbum(song.album, song.albumArtists) }
        )
    }
}
