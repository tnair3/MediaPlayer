package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.components.EmptyLibrary
import com.tejasnair.mediaplayer.ui.components.HeaderButton
import com.tejasnair.mediaplayer.ui.components.LibrarySearchField
import com.tejasnair.mediaplayer.ui.components.countOf
import com.tejasnair.mediaplayer.ui.theme.ThemedScreen
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel

/** Chooses songs for a playlist. New ones go at the end, in the order they were ticked. */
@Composable
fun PlaylistSongPicker(playlistId: String, libraryViewModel: LibraryViewModel, navController: NavController) {
    val songs by libraryViewModel.allSongs.collectAsState()
    val playlists by libraryViewModel.playlistSummaries.collectAsState()
    val inPlaylist by remember(playlistId) { libraryViewModel.getSongsInPlaylist(playlistId) }
        .collectAsState(initial = emptyList())

    SongPickerScreen(
        destination = playlists.find { it.playlist.playlistId == playlistId }?.playlist?.playlistName.orEmpty(),
        songs = songs,
        alreadyAdded = remember(inPlaylist) { inPlaylist.map { it.songId }.toSet() },
        onAdd = { songIds ->
            libraryViewModel.addSongsToPlaylist(songIds, playlistId)
            navController.navigateUp()
        },
        onClose = { navController.navigateUp() }
    )
}

/**
 * A full-screen list for ticking songs to add to [destination]. Songs in [alreadyAdded] are ticked
 * and can't be changed. The title and search stay in place, so searching again never means scrolling.
 */
@Composable
fun SongPickerScreen(
    destination: String,
    songs: List<Song>,
    alreadyAdded: Set<String>,
    onAdd: (songIds: List<String>) -> Unit,
    onClose: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    // In the order they were ticked
    var pickedIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    val shownSongs = remember(songs, query) { songsMatching(songs, query) }

    ThemedScreen {
        // Includes the keyboard, so the Add button stays above it
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)
            ) {
                HeaderButton(R.drawable.close, "Cancel", onClose)
                Column {
                    Text(
                        text = "add songs",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() }
                    )
                    if (destination.isNotEmpty()) {
                        Text(
                            text = "to $destination",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            LibrarySearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "search your songs",
                focusOnOpen = false,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            )

            Box(modifier = Modifier.weight(1f)) {
                if (shownSongs.isEmpty()) {
                    EmptyLibrary(
                        imageId = R.drawable.disp_empty_library,
                        primaryText = if (query.isBlank()) "No Songs" else "No Results",
                        secondaryText = if (query.isBlank()) "Upload media to listen" else "No songs match \"$query\""
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(shownSongs, key = { it.songId }) { song ->
                            val isAdded = song.songId in alreadyAdded
                            val isPicked = song.songId in pickedIds
                            PickerCard(
                                song = song,
                                isTicked = isAdded || isPicked,
                                isAdded = isAdded,
                                onToggle = {
                                    pickedIds = if (isPicked) pickedIds - song.songId else pickedIds + song.songId
                                }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onAdd(pickedIds) },
                enabled = pickedIds.isNotEmpty(),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp)
                    .heightIn(min = 58.dp)
            ) {
                Text(
                    text = if (pickedIds.isEmpty()) "Choose songs" else "Add ${countOf(pickedIds.size, "song")}",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp)
                )
            }
        }
    }
}

/** Songs with [query] in their title, artist or album, sorted by title. */
internal fun songsMatching(songs: List<Song>, query: String): List<Song> {
    val text = query.trim()
    return songs
        .filter { song -> listOf(song.title, song.artists, song.album).any { it.contains(text, ignoreCase = true) } }
        .sortedBy { it.title.lowercase() }
}

@Composable
private fun PickerCard(song: Song, isTicked: Boolean, isAdded: Boolean, onToggle: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val border by animateColorAsState(
        targetValue = if (isTicked && !isAdded) colours.primary else colours.outlineVariant,
        label = "pickedBorder"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .alpha(if (isAdded) 0.5f else 1f)
            .clip(shape)
            .background(colours.surfaceContainer.copy(alpha = 0.86f))
            .border(1.dp, border, shape)
            .toggleable(value = isTicked, enabled = !isAdded, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(start = 9.dp, end = 16.dp, top = 9.dp, bottom = 9.dp)
    ) {
        AsyncImage(
            model = song.songArtUri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colours.surfaceVariant)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                color = colours.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isAdded) "already added" else song.artists,
                style = MaterialTheme.typography.bodySmall,
                color = colours.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        Tick(isTicked)
    }
}

@Composable
private fun Tick(isTicked: Boolean) {
    val colours = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (isTicked) colours.primary else Color.Transparent)
            .border(2.dp, if (isTicked) colours.primary else colours.outline, CircleShape)
    ) {
        if (isTicked) {
            Icon(
                painter = painterResource(R.drawable.tick),
                contentDescription = null,
                tint = colours.onPrimary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}
