package com.tejasnair.mediaplayer.ui.components

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.PinType
import com.tejasnair.mediaplayer.data.model.Playlist
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.theme.FavouritePink
import com.tejasnair.mediaplayer.ui.theme.SongTheme
import com.tejasnair.mediaplayer.ui.theme.glowAndDots
import com.tejasnair.mediaplayer.ui.theme.rememberArtworkSeed
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.QueueSource
import java.util.UUID

/**
 * Actions for one song. Play queues the whole of [playlist] from this song, and [source] says
 * where that list came from. Leave out [onGoToAlbum] on the album's own page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongSheet(
    song: Song,
    playlist: List<Song>? = null,
    source: QueueSource = QueueSource.Library,
    playbackViewModel: PlaybackViewModel,
    libraryViewModel: LibraryViewModel,
    onDelete: (Song) -> Unit,
    onDismiss: () -> Unit,
    onOpenPlayer: () -> Unit,
    onGoToAlbum: (() -> Unit)? = null
) {
    val playlists by libraryViewModel.allPlaylists.collectAsState()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    if (showDeleteDialog) {
        DeleteConfirmationDialog(
            primaryText = "Delete Song",
            secondaryText = "Are you sure you want to remove \"${song.title}\" from your library?",
            onConfirm = {
                showDeleteDialog = false
                onDelete(song)
                onDismiss()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showPlaylistPicker) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            title = { Text("Add to Playlist") },
            text = {
                LazyColumn {
                    item {
                        TextButton(
                            onClick = {
                                showPlaylistPicker = false
                                showNewPlaylistDialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start
                            ) {
                                Icon(
                                    painterResource(R.drawable.add),
                                    contentDescription = "New",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "New Playlist",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    }
                    if (playlists.isEmpty()) {
                        item {
                            Text(
                                "No playlists yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    else {
                        items(playlists) { pl ->
                            val count by libraryViewModel.getPlaylistSongCount(pl.playlistId)
                                .collectAsState(initial = 0)
                            TextButton(
                                onClick = {
                                    libraryViewModel.addSongToPlaylist(song.songId, pl.playlistId)
                                    showPlaylistPicker = false
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Start
                                ) {
                                    Icon(
                                        painterResource(R.drawable.song_options_playlist),
                                        contentDescription = "Add to Playlist",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            pl.playlistName,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            "$count songs",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPlaylistPicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showNewPlaylistDialog) {
        var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
        val imagePickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri: Uri? -> selectedImageUri = uri }

        AlertDialog(
            onDismissRequest = {
                showNewPlaylistDialog = false
                newPlaylistName = ""
                selectedImageUri = null
            },
            title = {
                Text(
                    text = "New Playlist",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { imagePickerLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedImageUri != null) {
                            Image(
                                painter = rememberAsyncImagePainter(model = selectedImageUri),
                                contentDescription = "Selected artwork",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.options_edit),
                                    contentDescription = "Upload Art",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Add Cover",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        label = { Text("Title (Required)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newPlaylistName.isNotBlank(),
                    onClick = {
                        val newId = UUID.randomUUID().toString()
                        var savedArtPath: String? = null
                        selectedImageUri?.let { uri ->
                            savedArtPath = libraryViewModel.copyImageToInternalStorage(uri, newId)
                        }
                        val newPlaylist = Playlist(
                            playlistId = newId,
                            playlistName = newPlaylistName.trim(),
                            playlistArtUri = savedArtPath
                        )
                        libraryViewModel.createPlaylistWithId(newPlaylist, songIds = listOf(song.songId))
                        showNewPlaylistDialog = false
                        newPlaylistName = ""
                        selectedImageUri = null
                        onDismiss()
                    }
                ) { Text("Create & Add") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNewPlaylistDialog = false
                    selectedImageUri = null
                }) { Text("Cancel") }
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    val isPinned by remember(song.songId) { libraryViewModel.isPinned(PinType.SONG, song.songId) }
        .collectAsState(initial = false)

    SongTheme(seed = rememberArtworkSeed(song.songArtUri)) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 8.dp)
                        .size(width = 40.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outline)
                )
            }
        ) {
            Box {
                SheetBackdrop(artUri = song.songArtUri, modifier = Modifier.matchParentSize())

                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AsyncImage(
                            model = song.songArtUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(104.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 23.sp, lineHeight = 28.sp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = song.artists.ifEmpty { "Unknown artist" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                            Text(
                                text = "${song.album} · ${formatTime(song.duration)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .padding(top = 20.dp)
                            .fillMaxWidth()
                            .height(60.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable(role = Role.Button) {
                                    playbackViewModel.playSong(song, playlist, source)
                                    onDismiss()
                                    onOpenPlayer()
                                }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.song_play),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Play",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }

                        IconTile(
                            iconRes = if (song.isFavourite) R.drawable.song_favourite_true else R.drawable.song_favourite,
                            contentDescription = if (song.isFavourite) "Remove from favourites" else "Add to favourites",
                            tint = if (song.isFavourite) FavouritePink else MaterialTheme.colorScheme.onSurface,
                            onClick = { libraryViewModel.toggleFavourite(song.songId) }
                        )
                        IconTile(
                            iconRes = R.drawable.pin,
                            contentDescription = if (isPinned) "Unpin from home" else "Pin to home",
                            tint = if (isPinned) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            background = if (isPinned) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { libraryViewModel.togglePin(PinType.SONG, song.songId) }
                        )
                    }

                    val big = 24.dp
                    val small = 8.dp
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        ActionTile(
                            iconRes = R.drawable.song_options_playnext,
                            label = "Play next",
                            shape = RoundedCornerShape(topStart = big, topEnd = small, bottomEnd = small, bottomStart = small),
                            onClick = { playbackViewModel.addToNext(song); onDismiss() },
                            modifier = Modifier.weight(1f)
                        )
                        ActionTile(
                            iconRes = R.drawable.song_options_addtoqueue,
                            label = "Add to queue",
                            shape = RoundedCornerShape(topStart = small, topEnd = big, bottomEnd = small, bottomStart = small),
                            onClick = { playbackViewModel.addToQueue(song); onDismiss() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        ActionTile(
                            iconRes = R.drawable.song_options_playlist,
                            label = "Add to playlist",
                            shape = RoundedCornerShape(
                                topStart = small,
                                topEnd = small,
                                bottomEnd = if (onGoToAlbum == null) big else small,
                                bottomStart = big
                            ),
                            onClick = { showPlaylistPicker = true },
                            modifier = Modifier.weight(1f)
                        )
                        if (onGoToAlbum != null) {
                            ActionTile(
                                iconRes = R.drawable.album,
                                label = "Go to album",
                                shape = RoundedCornerShape(topStart = small, topEnd = small, bottomEnd = big, bottomStart = small),
                                onClick = { onDismiss(); onGoToAlbum() },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(role = Role.Button) { showDeleteDialog = true }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.options_delete),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "Delete from library",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

/** A blurred copy of the cover in the top corner, with the theme's dots. Blur needs Android 12. */
@Composable
private fun SheetBackdrop(artUri: String?, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        if (artUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AsyncImage(
                model = artUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset(x = (-40).dp, y = (-90).dp)
                    .size(width = 300.dp, height = 260.dp)
                    // The fade goes inside the blur: outside, it would cut the blur off at the image's edges
                    .blur(56.dp, BlurredEdgeTreatment.Unbounded)
                    .alpha(0.4f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glowAndDots(colour = MaterialTheme.colorScheme.primary, showGlow = false)
        )
    }
}

@Composable
private fun IconTile(
    iconRes: Int,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    background: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(72.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(22.dp))
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun ActionTile(
    iconRes: Int,
    label: String,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}
