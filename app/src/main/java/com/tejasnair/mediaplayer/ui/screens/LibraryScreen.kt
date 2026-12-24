package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.VinylDraft
import com.tejasnair.mediaplayer.ui.components.ActionPill
import com.tejasnair.mediaplayer.ui.components.EmptyLibrary
import com.tejasnair.mediaplayer.ui.components.FilterRow
import com.tejasnair.mediaplayer.ui.components.HeaderButton
import com.tejasnair.mediaplayer.ui.components.LibraryBar
import com.tejasnair.mediaplayer.ui.components.LibrarySearchField
import com.tejasnair.mediaplayer.ui.components.NewPlaylistDialog
import com.tejasnair.mediaplayer.ui.components.PageHeader
import com.tejasnair.mediaplayer.ui.components.SortOption
import com.tejasnair.mediaplayer.ui.components.SortPill
import com.tejasnair.mediaplayer.ui.components.StatusBarFade
import com.tejasnair.mediaplayer.ui.components.countOf
import com.tejasnair.mediaplayer.ui.components.headerScroll
import com.tejasnair.mediaplayer.ui.components.isPageArriving
import com.tejasnair.mediaplayer.ui.navigation.BottomTab
import com.tejasnair.mediaplayer.ui.navigation.openVinyl
import com.tejasnair.mediaplayer.ui.theme.ThemedScreen
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.QueueSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val songSorts = listOf(SortOption.SongName, SortOption.SongAlbum, SortOption.SongArtist, SortOption.SongYear)
private val albumSorts = listOf(SortOption.AlbumName, SortOption.AlbumArtist, SortOption.AlbumYear)
private val playlistSorts = listOf(SortOption.PlaylistName, SortOption.PlaylistSongCount)

@Composable
fun LibraryScreen(
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController,
    tabRetaps: Flow<BottomTab>,
    onOpenPlayer: () -> Unit
) {
    val songs by libraryViewModel.allSongs.collectAsState()
    val playlists by libraryViewModel.playlistSummaries.collectAsState()
    val vinyls by libraryViewModel.vinylSummaries.collectAsState()
    val isEmpty = songs.isEmpty() && playlists.isEmpty() && vinyls.isEmpty()

    val options = listOf("Songs", "Albums", "Playlists", "Vinyls")
    val focusManager = LocalFocusManager.current
    val pagerState = rememberPagerState(pageCount = { options.size })
    val coroutineScope = rememberCoroutineScope()

    // The header scrolls away with the tab below it, so each tab's position is kept here
    val songsState = rememberLazyListState()
    val albumsState = rememberLazyGridState()
    val playlistsState = rememberLazyListState()
    val vinylsState = rememberLazyGridState()
    // Saved, so coming back shows the lists straight away without measuring the header first
    var headerHeightPx by rememberSaveable { mutableIntStateOf(0) }
    val headerHeight = with(LocalDensity.current) { headerHeightPx.toDp() }

    var showSearch by rememberSaveable { mutableStateOf(false) }
    val searchQuery = libraryViewModel.librarySearch
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showCreateVinylDialog by remember { mutableStateOf(false) }

    // The page being moved to, so the title does not flick through the tabs in between
    val currentPage = pagerState.targetPage

    val filteredSongs by libraryViewModel.shownSongs.collectAsState()
    val filteredAlbums by libraryViewModel.shownAlbums.collectAsState()
    val filteredPlaylists by libraryViewModel.shownPlaylists.collectAsState()
    val filteredVinyls by libraryViewModel.shownVinyls.collectAsState()
    val featuredVinyl by libraryViewModel.featuredVinyl.collectAsState()

    if (showCreatePlaylistDialog) {
        NewPlaylistDialog(
            onCreate = { name, cover ->
                libraryViewModel.createPlaylist(name, cover)
                showCreatePlaylistDialog = false
            },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    if (showCreateVinylDialog) {
        CreateVinylDialog(
            onDismiss = { showCreateVinylDialog = false },
            onCreateRequested = { title, artist, cover ->
                coroutineScope.launch {
                    val draft = VinylDraft(
                        title = title.trim(),
                        artist = artist.trim().ifEmpty { null },
                        cover = cover?.toString()
                    )
                    libraryViewModel.saveVinyl(draft)
                    showCreateVinylDialog = false
                    navController.openVinyl(draft.vinylId)
                }
            }
        )
    }

    fun playSide(vinylId: String, sideId: String) {
        coroutineScope.launch {
            val side = libraryViewModel.getSongsInVinylSide(sideId).first()
            val firstSong = side.firstOrNull() ?: return@launch
            playbackViewModel.playSong(firstSong, side, source = QueueSource.vinyl(vinylId))
            onOpenPlayer()
        }
    }

    fun headerScroll(): Int = pagerState.headerScroll { page ->
        when (page) {
            0 -> if (filteredSongs.isEmpty()) 0 else songsState.headerScroll(headerHeightPx)
            1 -> if (filteredAlbums.isEmpty()) 0 else albumsState.headerScroll(headerHeightPx)
            2 -> if (filteredPlaylists.isEmpty()) 0 else playlistsState.headerScroll(headerHeightPx)
            else -> if (filteredVinyls.isEmpty()) 0 else vinylsState.headerScroll(headerHeightPx)
        }
    }

    LaunchedEffect(tabRetaps) {
        // Latest, so touching the list to stop it scrolling only ends that one tap
        tabRetaps.filter { it == BottomTab.LIBRARY }.collectLatest {
            when (pagerState.currentPage) {
                0 -> songsState.animateScrollToItem(0)
                1 -> albumsState.animateScrollToItem(0)
                2 -> playlistsState.animateScrollToItem(0)
                else -> vinylsState.animateScrollToItem(0)
            }
        }
    }

    ThemedScreen {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
            ) {
                if (isEmpty) {
                    EmptyLibrary(R.drawable.disp_empty_library, "Library is Empty", "Upload media to listen")
                } else if (headerHeightPx > 0) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.Top,
                        // The tabs on either side can wait until the page has arrived
                        beyondViewportPageCount = if (isPageArriving()) 0 else 1
                    ) { pageIndex ->
                        when (pageIndex) {
                            0 -> {
                                if (filteredSongs.isEmpty()) {
                                    EmptyTab("songs", searchQuery, headerHeight)
                                } else {
                                    SongsTab(
                                        songs = filteredSongs,
                                        listState = songsState,
                                        headerHeight = headerHeight,
                                        libraryViewModel = libraryViewModel,
                                        playbackViewModel = playbackViewModel,
                                        navController = navController,
                                        onOpenPlayer = onOpenPlayer
                                    )
                                }
                            }
                            1 -> {
                                if (filteredAlbums.isEmpty()) {
                                    EmptyTab("albums", searchQuery, headerHeight)
                                } else {
                                    AlbumsTab(filteredAlbums, albumsState, headerHeight, navController)
                                }
                            }
                            2 -> {
                                if (filteredPlaylists.isEmpty()) {
                                    EmptyTab("playlists", searchQuery, headerHeight, hint = "Make one with New playlist")
                                } else {
                                    PlaylistsTab(filteredPlaylists, playlistsState, headerHeight, navController)
                                }
                            }
                            3 -> {
                                if (filteredVinyls.isEmpty()) {
                                    EmptyTab("vinyls", searchQuery, headerHeight, hint = "Make one with Press a record")
                                } else {
                                    VinylsTab(
                                        vinyls = filteredVinyls,
                                        // A search shows its results as equals
                                        featured = featuredVinyl.takeIf { searchQuery.isBlank() },
                                        gridState = vinylsState,
                                        headerHeight = headerHeight,
                                        navController = navController,
                                        onPlaySide = ::playSide
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .offset { IntOffset(x = 0, y = -headerScroll()) }
                    .onSizeChanged { headerHeightPx = it.height }
                    .windowInsetsPadding(insets = WindowInsets.safeDrawing.only(sides = WindowInsetsSides.Top))
            ) {
                PageHeader(
                    path = "~/library",
                    title = "your ${options[currentPage].lowercase()}",
                    modifier = Modifier.padding(top = 8.dp),
                    actions = {
                        if (!isEmpty) {
                            HeaderButton(
                                iconRes = if (showSearch) R.drawable.close else R.drawable.search,
                                contentDescription = if (showSearch) "Close search" else "Search library",
                                onClick = {
                                    showSearch = !showSearch
                                    libraryViewModel.librarySearch = ""
                                }
                            )
                        }
                    }
                )

                if (!isEmpty) {
                    FilterRow(
                        options = options,
                        selectedIndex = currentPage,
                        onOptionSelected = { index ->
                            coroutineScope.launch { pagerState.animateScrollToPage(index) }
                        }
                    )

                    AnimatedVisibility(visible = showSearch) {
                        LibrarySearchField(
                            query = searchQuery,
                            onQueryChange = { libraryViewModel.librarySearch = it },
                            placeholder = "search your ${options[currentPage].lowercase()}",
                            focusOnOpen = searchQuery.isEmpty(),
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)
                        )
                    }

                    LibraryBar(
                        count = when (currentPage) {
                            0 -> countOf(filteredSongs.size, "song")
                            1 -> countOf(filteredAlbums.size, "album")
                            2 -> countOf(filteredPlaylists.size, "playlist")
                            else -> countOf(filteredVinyls.size, "record")
                        }
                    ) {
                        when (currentPage) {
                            0 -> {
                                if (filteredSongs.isNotEmpty()) {
                                    ActionPill(
                                        iconRes = R.drawable.song_shuffle,
                                        label = "Shuffle",
                                        onClick = {
                                            val shuffled = filteredSongs.shuffled()
                                            playbackViewModel.playSong(shuffled.first(), shuffled, source = QueueSource.Library)
                                            onOpenPlayer()
                                        }
                                    )
                                }
                                SortPill(libraryViewModel.songSort, songSorts, onSort = { libraryViewModel.songSort = it })
                            }
                            1 -> SortPill(libraryViewModel.albumSort, albumSorts, onSort = { libraryViewModel.albumSort = it })
                            2 -> {
                                ActionPill(
                                    iconRes = R.drawable.add,
                                    label = "New playlist",
                                    onClick = { showCreatePlaylistDialog = true }
                                )
                                SortPill(libraryViewModel.playlistSort, playlistSorts, onSort = { libraryViewModel.playlistSort = it })
                            }
                            3 -> ActionPill(
                                iconRes = R.drawable.add,
                                label = "Press a record",
                                onClick = { showCreateVinylDialog = true }
                            )
                        }
                    }
                }
            }

            StatusBarFade(amount = { if (headerHeightPx == 0) 0f else headerScroll().toFloat() / headerHeightPx })
        }
    }
}

@Composable
private fun EmptyTab(
    items: String,
    searchQuery: String,
    headerHeight: Dp,
    hint: String = "Upload media to listen"
) {
    Box(modifier = Modifier.padding(top = headerHeight)) {
        if (searchQuery.isBlank()) {
            EmptyLibrary(R.drawable.disp_empty_library, "No ${items.replaceFirstChar { it.uppercase() }}", hint)
        } else {
            EmptyLibrary(R.drawable.disp_empty_library, "No Results", "No $items match \"$searchQuery\"")
        }
    }
}
