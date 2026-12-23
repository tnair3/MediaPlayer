package com.tejasnair.mediaplayer.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.ui.components.DeleteConfirmationDialog
import com.tejasnair.mediaplayer.ui.components.EmptyLibrary
import com.tejasnair.mediaplayer.ui.components.LocalDockPadding
import com.tejasnair.mediaplayer.ui.components.SongRow
import com.tejasnair.mediaplayer.ui.components.SongSheet
import com.tejasnair.mediaplayer.ui.components.StyledDropdownItem
import com.tejasnair.mediaplayer.ui.navigation.openAlbum
import com.tejasnair.mediaplayer.ui.theme.ThemedScreen
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.QueueSource
import java.io.File

@Composable
fun PlaylistScreen(
    playlistId: String,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController,
    onOpenPlayer: () -> Unit
) {
    val playlists by libraryViewModel.allPlaylists.collectAsState()
    val playlist = playlists.find { it.playlistId == playlistId }
    val playlistSongs by remember(playlistId) { libraryViewModel.getSongsInPlaylist(playlistId) }
        .collectAsState(initial = emptyList())
    val favouriteSongs by libraryViewModel.favouriteSongs.collectAsState()
    val favouriteIds by remember(favouriteSongs) {
        derivedStateOf { favouriteSongs.map { it.songId }.toHashSet() }
    }

    var selectedSongId by remember { mutableStateOf<String?>(null) }
    val selectedSong by remember { derivedStateOf { playlistSongs.find { it.songId == selectedSongId } } }

    var showOptionsMenu by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showEditSongsMode by remember { mutableStateOf(false) }
    var editName by remember(playlist?.playlistName) { mutableStateOf(playlist?.playlistName ?: "") }

    val artUri = playlist?.playlistArtUri
    var localArtUri by remember(playlistId, artUri) { mutableStateOf(artUri) }
    var artVersion by remember { mutableLongStateOf(0L) }

    LaunchedEffect(artUri) {
        localArtUri = artUri
        artVersion = System.currentTimeMillis()
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            val savedPath = libraryViewModel.copyImageToInternalStorage(it, playlistId)
            libraryViewModel.updatePlaylistArt(playlistId, savedPath)
            localArtUri = savedPath
            artVersion = System.currentTimeMillis()
        }
    }

    LaunchedEffect(playlist) {
        if (playlist == null && playlists.isNotEmpty()) navController.navigateUp()
    }

    // Edit name dialog
    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            confirmButton = {
                TextButton(
                    enabled = editName.isNotBlank(),
                    onClick = {
                        libraryViewModel.updatePlaylistName(playlistId, editName.trim())
                        showEditNameDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) { Text("Cancel") }
            },
            icon = { Icon(painter = painterResource(id = R.drawable.options_edit), contentDescription = "Editing") },
            title = { Text("Edit Playlist Name") },
            text = {
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            },
        )
    }

    // Delete dialog
    if (showDeleteDialog) {
        DeleteConfirmationDialog(
            primaryText = "Delete Playlist",
            secondaryText = "Are you sure you want to delete \"${playlist?.playlistName}\"? This cannot be undone.",
            onConfirm = {
                libraryViewModel.deletePlaylist(playlistId)
                showDeleteDialog = false
                navController.navigateUp()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    ThemedScreen {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
            ) {

                // Top Title Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .clip(shape = RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                )
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    val hasArt = localArtUri != null && File(localArtUri!!).exists()

                    if (hasArt) {
                        Box(modifier = Modifier.matchParentSize()) {
                            val imageModel = remember(localArtUri, artVersion) {
                                localArtUri?.let { path ->
                                    val file = File(path)
                                    if (file.exists()) {
                                        Uri.fromFile(file).buildUpon().appendQueryParameter("t", artVersion.toString()).build()
                                    } else null
                                }
                            }

                            Image(
                                painter = rememberAsyncImagePainter(model = imageModel),
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .blur(20.dp),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.4f))
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { navController.navigateUp() }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.nav_back_arrow),
                                    contentDescription = "Back",
                                    tint = if (hasArt) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (showEditSongsMode) {
                                Surface(
                                    onClick = { showEditSongsMode = false },
                                    shape = RoundedCornerShape(50.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    tonalElevation = 4.dp,
                                    shadowElevation = 4.dp
                                ) {
                                    Text(
                                        text = "Confirm",
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }

                            Box {
                                IconButton(onClick = { showOptionsMenu = true }) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.options),
                                        contentDescription = "Options",
                                        tint = if (hasArt) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                DropdownMenu(
                                    expanded = showOptionsMenu,
                                    onDismissRequest = { showOptionsMenu = false },
                                    offset = DpOffset(x = (-10).dp, y = (-10).dp),
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(8.dp),
                                    modifier = Modifier.width(220.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Text(
                                            text = playlist?.playlistName ?: "Playlist",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${playlistSongs.size} songs",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                    Spacer(Modifier.height(4.dp))

                                    StyledDropdownItem(R.drawable.song_play, "Play Playlist") {
                                        showOptionsMenu = false
                                        if (playlistSongs.isNotEmpty()) {
                                            playbackViewModel.playSong(playlistSongs.first(), playlistSongs, source = QueueSource.playlist(playlistId))
                                            onOpenPlayer()
                                        }
                                    }
                                    StyledDropdownItem(R.drawable.song_shuffle, "Shuffle Playlist") {
                                        showOptionsMenu = false
                                        if (playlistSongs.isNotEmpty()) {
                                            val shuffled = playlistSongs.shuffled()
                                            playbackViewModel.playSong(shuffled.first(), shuffled, source = QueueSource.playlist(playlistId))
                                            onOpenPlayer()
                                        }
                                    }
                                    StyledDropdownItem(R.drawable.song_options_addtoqueue, "Add to Queue") {
                                        showOptionsMenu = false
                                        playlistSongs.forEach { playbackViewModel.addToQueue(it) }
                                    }

                                    Spacer(Modifier.height(4.dp))
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                    Spacer(Modifier.height(4.dp))

                                    StyledDropdownItem(
                                        icon = R.drawable.playlist_cover_add,
                                        label = if (hasArt) "Change Cover Art" else "Add Cover Art")
                                    {
                                        showOptionsMenu = false
                                        imagePickerLauncher.launch("image/*")
                                    }

                                    if (hasArt) {
                                        StyledDropdownItem(R.drawable.playlist_cover_remove, "Remove Cover Art") {
                                            showOptionsMenu = false
                                            try {
                                                artUri?.let { File(it).delete() }
                                            } catch (_: Exception) {}
                                            libraryViewModel.updatePlaylistArt(playlistId, null)
                                            localArtUri = null
                                            artVersion = System.currentTimeMillis()
                                        }
                                    }

                                    Spacer(Modifier.height(4.dp))
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                    Spacer(Modifier.height(4.dp))

                                    StyledDropdownItem(R.drawable.options_edit, "Edit Details") {
                                        showOptionsMenu = false
                                        editName = playlist?.playlistName ?: ""
                                        showEditNameDialog = true
                                    }
                                    StyledDropdownItem(R.drawable.options_deletesome, "Edit Songs") {
                                        showOptionsMenu = false
                                        showEditSongsMode = !showEditSongsMode
                                    }
                                    StyledDropdownItem(
                                        icon = R.drawable.options_delete,
                                        label = "Delete Playlist",
                                        tint = MaterialTheme.colorScheme.error
                                    ) {
                                        showOptionsMenu = false
                                        showDeleteDialog = true
                                    }

                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hasArt) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    val imageModel = remember(localArtUri, artVersion) {
                                        localArtUri?.let { path ->
                                            val file = File(path)
                                            if (file.exists()) {
                                                Uri.fromFile(file).buildUpon().appendQueryParameter("t", artVersion.toString()).build()
                                            } else null
                                        }
                                    }
                                    Image(
                                        painter = rememberAsyncImagePainter(model = imageModel),
                                        contentDescription = playlist?.playlistName,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }

                                Spacer(Modifier.width(16.dp))
                            }

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = playlist?.playlistName ?: "Playlist",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasArt) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (playlistSongs.size == 1) "1 song" else "${playlistSongs.size} songs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hasArt) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Play + Shuffle row
                if (playlistSongs.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 12.dp, top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                playbackViewModel.playSong(playlistSongs.first(), playlistSongs, source = QueueSource.playlist(playlistId))
                                onOpenPlayer()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(painterResource(R.drawable.song_play), "Play", Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Play")
                        }
                        OutlinedButton(
                            onClick = {
                                val shuffled = playlistSongs.shuffled()
                                playbackViewModel.playSong(shuffled.first(), shuffled, source = QueueSource.playlist(playlistId))
                                onOpenPlayer()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(painterResource(R.drawable.song_shuffle), "Shuffle", Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Shuffle")
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }

                // Gradient divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    Color.Transparent
                                )
                            )
                        )
                )

                Spacer(Modifier.height(4.dp))

                // Song list
                if (playlistSongs.isEmpty()) {
                    EmptyLibrary(
                        imageId = R.drawable.disp_empty_library,
                        primaryText = "Empty Playlist",
                        secondaryText = "Add songs from the library"
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            bottom = LocalDockPadding.current,
                            top = 0.dp,
                            start = 0.dp,
                            end = 0.dp
                        )
                    ) {
                        itemsIndexed(
                            items = playlistSongs,
                            key = { _, song -> song.songId }
                        ) { index, song ->
                            if (showEditSongsMode) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        SongRow(
                                            song = song, onClick = {},
                                            showTrackNumbers = false,
                                            isFavourite = song.songId in favouriteIds
                                        )
                                    }

                                    IconButton(
                                        onClick = { libraryViewModel.removeSongFromPlaylist(song.songId, playlistId) },
                                        modifier = Modifier
                                            .padding(end = 4.dp)
                                            .size(36.dp)
                                    ) {
                                        Icon(
                                            painterResource(
                                                id = R.drawable.options_delete),
                                            contentDescription = "Remove",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else {
                                SongRow(
                                    song = song,
                                    onClick = { selectedSongId = song.songId },
                                    showTrackNumbers = false,
                                    isFavourite = song.songId in favouriteIds
                                )
                            }
                        }
                    }
                }
            }
        }

        selectedSong?.let { song ->
            SongSheet(
                song = song,
                playlist = playlistSongs,
                source = QueueSource.playlist(playlistId),
                playbackViewModel = playbackViewModel,
                libraryViewModel = libraryViewModel,
                onDelete = { libraryViewModel.deleteSong(it) },
                onDismiss = { selectedSongId = null },
                onOpenPlayer = onOpenPlayer,
                onGoToAlbum = { navController.openAlbum(song.album, song.albumArtists) }
            )
        }
    }
}