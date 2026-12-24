package com.tejasnair.mediaplayer.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.rememberAsyncImagePainter
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.VinylSide
import com.tejasnair.mediaplayer.ui.components.DeleteConfirmationDialog
import com.tejasnair.mediaplayer.ui.components.VinylSongsView
import com.tejasnair.mediaplayer.ui.components.drawScrollbar
import com.tejasnair.mediaplayer.ui.theme.ThemedScreen
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.io.File

/** Edits a vinyl's details, sides and songs. */
@Composable
fun VinylDetailsScreen(vinylId: String, libraryViewModel: LibraryViewModel, navController: NavController) {
    val record by libraryViewModel.getFullVinylRecordById(vinylId).collectAsState(initial = null)
    val vinyl by remember(record) { derivedStateOf { record?.vinyl } }
    val sides by remember(record) { derivedStateOf { record?.sides?.map { it.side }?.sortedBy { it.position } ?: emptyList() } }
    val sideSongsMap by remember(sides) {
        if (sides.isEmpty()) flowOf(emptyMap())
        else combine(
            sides.map { side ->
                libraryViewModel.getSongsInVinylSide(side.vinylSideId).map { songs -> side.vinylSideId to songs }
            }
        ) { pairs -> pairs.toMap() }
    }.collectAsState(initial = emptyMap())

    val orderedSongs by remember(sides, sideSongsMap) { derivedStateOf { sides.flatMap { sideSongsMap[it.vinylSideId] ?: emptyList() } } }
    var showSongsOptionsMenu by remember { mutableStateOf(value = false) }
    var showEditDetailsDialog by remember { mutableStateOf(value = false) }
    var showManageSidesDialog by remember { mutableStateOf(value = false) }
    var showAddSongsDialog by remember { mutableStateOf(value = false) }
    var hasLoadedInitially by remember { mutableStateOf(value = false) }

    LaunchedEffect(key1 = record) {
        if (record != null) hasLoadedInitially = true
        if (record == null && hasLoadedInitially) navController.navigateUp()
    }

    val currentVinyl = vinyl
    if (currentVinyl == null) {
        ThemedScreen {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        return
    }

    if (showEditDetailsDialog) {
        var editTitle by remember { mutableStateOf(value = currentVinyl.title) }
        var editArtist by remember { mutableStateOf(value = currentVinyl.artist ?: "") }
        var editCoverUri by remember { mutableStateOf<Uri?>(value = null) }

        val imagePickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri: Uri? -> if (uri != null) editCoverUri = uri }

        AlertDialog(
            onDismissRequest = { showEditDetailsDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val title = editTitle.trim()
                        val artist = editArtist.trim().ifEmpty { null }
                        val cover = editCoverUri?.toString()
                        libraryViewModel.editVinyl(vinylId) {
                            it.copy(title = title, artist = artist, cover = cover ?: it.cover)
                        }
                        showEditDetailsDialog = false
                    },
                    enabled = editTitle.isNotBlank()
                ) { Text(text = "Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDetailsDialog = false }) { Text(text = "Cancel") }
            },
            icon = { Icon(painter = painterResource(id = R.drawable.options_edit), contentDescription = "Editing") },
            title = { Text(text = "Edit Vinyl Details") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(space = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(size = 100.dp)
                            .clip(shape = RoundedCornerShape(size = 8.dp))
                            .background(color = MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { imagePickerLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        val previewUri = editCoverUri
                        val existingPath = currentVinyl.coverArtUri
                        when {
                            previewUri != null -> Image(
                                painter = rememberAsyncImagePainter(model = previewUri),
                                contentDescription = "Selected artwork",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            existingPath != null && File(existingPath).exists() -> Image(
                                painter = rememberAsyncImagePainter(model = File(existingPath)),
                                contentDescription = "Current artwork",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            else -> Icon(
                                painter = painterResource(id = R.drawable.options_edit),
                                contentDescription = "Change Cover",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(text = "Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(size = 12.dp)
                    )
                    OutlinedTextField(
                        value = editArtist,
                        onValueChange = { editArtist = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(text = "Artist (Optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(size = 12.dp)
                    )
                }
            }
        )
    }

    if (showManageSidesDialog) {
        var sideToDelete by remember { mutableStateOf<VinylSide?>(value = null) }
        val renameDrafts = remember(sides) {
            mutableStateMapOf<String, String>().apply { sides.forEach { put(it.vinylSideId, it.sideName) } }
        }
        val lazyListState = rememberLazyListState()

        AlertDialog(
            onDismissRequest = { showManageSidesDialog = false },
            modifier = Modifier
                .padding(vertical = 28.dp)
                .heightIn(max = 650.dp),
            confirmButton = {
                TextButton(onClick = {
                    val names = renameDrafts.toMap()
                    libraryViewModel.editVinyl(vinylId) { it.withSideNames(names) }
                    showManageSidesDialog = false
                }) { Text(text = "Done") }
            },
            title = { Text(text = "Manage Sides") },
            text = {
                Column {
                    val scrollbarColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    LazyColumn(
                        state = lazyListState,
                        verticalArrangement = Arrangement.spacedBy(space = 8.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .drawScrollbar(lazyListState, scrollbarColor)
                            .padding(end = 8.dp)
                    ) {
                        items(sides, key = { it.vinylSideId }) { side ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = renameDrafts[side.vinylSideId] ?: side.sideName,
                                    onValueChange = { renameDrafts[side.vinylSideId] = it },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = { Text(text = "Side name") },
                                    shape = RoundedCornerShape(size = 12.dp)
                                )
                                IconButton(
                                    onClick = { sideToDelete = side },
                                    enabled = sides.size > 1
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.options_delete),
                                        contentDescription = "Delete Side",
                                        tint = if (sides.size > 1) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                    )
                                }
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            val names = renameDrafts.toMap()
                            libraryViewModel.editVinyl(vinylId) { it.withSideNames(names).withNewSide() }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.add),
                            contentDescription = "Add Side",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(text = "Add Side", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        )

        sideToDelete?.let { side ->
            DeleteConfirmationDialog(
                primaryText = "Delete ${side.sideName}",
                secondaryText = "Are you sure you want to delete \"${side.sideName}\"? Its songs will be removed from the vinyl. This cannot be undone.",
                onConfirm = {
                    libraryViewModel.editVinyl(vinylId) { it.withoutSide(side.vinylSideId) }
                    sideToDelete = null
                },
                onDismiss = { sideToDelete = null }
            )
        }
    }

    if (showAddSongsDialog) {
        val allSongs by libraryViewModel.allSongs.collectAsState(initial = emptyList())
        val existingIds = remember(orderedSongs) { orderedSongs.map { it.songId }.toHashSet() }
        val availableSongs = remember(allSongs, existingIds) { allSongs.filter { it.songId !in existingIds } }
        var selectedSideId by remember { mutableStateOf(sides.firstOrNull()?.vinylSideId) }
        val songsSelectedForAdd = remember { mutableStateSetOf<String>() }
        val lazyListState = rememberLazyListState()
        var searchQuery by remember { mutableStateOf("") }
        val filteredSongs = remember(availableSongs, searchQuery) {
            if (searchQuery.isBlank()) availableSongs
            else availableSongs.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                        it.artists.contains(searchQuery, ignoreCase = true)
            }
        }

        AlertDialog(
            onDismissRequest = { showAddSongsDialog = false },
            modifier = Modifier
                .padding(vertical = 28.dp)
                .heightIn(max = 650.dp),
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetSideId = selectedSideId
                        if (targetSideId != null && songsSelectedForAdd.isNotEmpty()) {
                            val songIds = songsSelectedForAdd.toList()
                            libraryViewModel.editVinyl(vinylId) { it.withSongs(targetSideId, songIds) }
                        }
                        showAddSongsDialog = false
                    },
                    enabled = selectedSideId != null && songsSelectedForAdd.isNotEmpty()
                ) { Text(text = "Add (${songsSelectedForAdd.size})") }
            },
            dismissButton = {
                TextButton(onClick = { showAddSongsDialog = false }) { Text(text = "Cancel") }
            },
            icon = { Icon(painter = painterResource(id = R.drawable.add), contentDescription = "Adding Songs") },
            title = { Text(text = "Add Songs to Vinyl") },
            text = {
                Column {
                    Text(
                        text = "Add to:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(space = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        items(sides, key = { it.vinylSideId }) { side ->
                            val isSelected = side.vinylSideId == selectedSideId
                            Text(
                                text = side.sideName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    )
                                    .clickable { selectedSideId = side.vinylSideId }
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (availableSongs.isNotEmpty()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            placeholder = { Text(text = "Search songs") },
                            leadingIcon = {
                                Icon(painterResource(R.drawable.search), contentDescription = "Search")
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(painterResource(R.drawable.close), contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(bottom = 4.dp))

                    if (availableSongs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Every song in your library is already on this vinyl.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (filteredSongs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No songs match your search.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val scrollbarColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        LazyColumn(
                            state = lazyListState,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .drawScrollbar(lazyListState, scrollbarColor)
                                .padding(end = 8.dp)
                        ) {
                            items(filteredSongs, key = { it.songId }) { song ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = song.songId in songsSelectedForAdd,
                                        onCheckedChange = { checked ->
                                            if (checked) songsSelectedForAdd.add(song.songId)
                                            else songsSelectedForAdd.remove(song.songId)
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artists,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        )
    }

    ThemedScreen {
        Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            VinylSongsView(
                vinylTitle = currentVinyl.title,
                sides = sides,
                sideSongsMap = sideSongsMap,
                showOptionsMenu = showSongsOptionsMenu,
                onOptionsMenuChange = { showSongsOptionsMenu = it },
                onBack = { navController.navigateUp() },
                onEditDetails = { showEditDetailsDialog = true },
                onRemoveSong = { sideId, songId -> libraryViewModel.editVinyl(vinylId) { it.withoutSong(sideId, songId) } },
                onReorderSong = { sideId, orderedIds -> libraryViewModel.editVinyl(vinylId) { it.withOrder(sideId, orderedIds) } },
                onAddSongs = { showAddSongsDialog = true },
                onManageSides = { showManageSidesDialog = true }
            )
        }
    }
}
