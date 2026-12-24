package com.tejasnair.mediaplayer

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import com.tejasnair.mediaplayer.data.local.database.MusicDatabase
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.repository.PinRepository
import com.tejasnair.mediaplayer.data.repository.PlaylistRepository
import com.tejasnair.mediaplayer.data.repository.SongRepository
import com.tejasnair.mediaplayer.data.repository.VinylRepository
import com.tejasnair.mediaplayer.ui.components.AlbumPeek
import com.tejasnair.mediaplayer.ui.components.AlbumPeekState
import com.tejasnair.mediaplayer.ui.components.BottomDock
import com.tejasnair.mediaplayer.ui.components.CoverFlightPage
import com.tejasnair.mediaplayer.ui.components.CoverFlights
import com.tejasnair.mediaplayer.ui.components.ExpandingPlayerBound
import com.tejasnair.mediaplayer.ui.components.LocalAlbumPeek
import com.tejasnair.mediaplayer.ui.components.LocalDockPadding
import com.tejasnair.mediaplayer.ui.components.NowPlaying
import com.tejasnair.mediaplayer.ui.components.PlayerPosition
import com.tejasnair.mediaplayer.ui.components.UploadToast
import com.tejasnair.mediaplayer.ui.components.dockPadding
import com.tejasnair.mediaplayer.ui.components.nowPlaying
import com.tejasnair.mediaplayer.ui.components.rememberPlayerSheetState
import com.tejasnair.mediaplayer.ui.navigation.BottomTab
import com.tejasnair.mediaplayer.ui.navigation.ALBUM_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.NEW_VINYL_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.PLAYLIST_PICKER_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.PLAYLIST_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.VINYL_EDITOR_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.VINYL_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.backEnter
import com.tejasnair.mediaplayer.ui.navigation.backExit
import com.tejasnair.mediaplayer.ui.navigation.openEnter
import com.tejasnair.mediaplayer.ui.navigation.openExit
import com.tejasnair.mediaplayer.ui.navigation.openTab
import com.tejasnair.mediaplayer.ui.navigation.showsDock
import com.tejasnair.mediaplayer.ui.screens.*
import com.tejasnair.mediaplayer.ui.theme.MediaPlayerTheme
import com.tejasnair.mediaplayer.ui.theme.rememberArtworkSeed
import com.tejasnair.mediaplayer.ui.viewmodel.*

private const val UNDO_MILLIS = 5_000L

class MainActivity : ComponentActivity() {

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark, so keep the system bar icons light in both phone themes
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val database = MusicDatabase.getDatabase(applicationContext)
        val songRepository = SongRepository(database.songDao(), applicationContext)
        val playlistRepository = PlaylistRepository(database.playlistDao(), applicationContext)
        val vinylRepository = VinylRepository(database.vinylDao(), applicationContext)
        val pinRepository = PinRepository(database.pinDao())

        setContent {
            val settingsViewModel: SettingsViewModel = viewModel()
            val libraryViewModel: LibraryViewModel = viewModel(
                factory = LibraryViewModelFactory(
                    songRepository = songRepository,
                    playlistRepository = playlistRepository,
                    vinylRepository = vinylRepository,
                    pinRepository = pinRepository,
                    application = application
                )
            )
            val playbackViewModel: PlaybackViewModel = viewModel()
            val uploadViewModel: UploadViewModel = viewModel()

            val currentSongId = playbackViewModel.currentSongId
            val currentSong by remember(currentSongId) {
                currentSongId?.let { id -> libraryViewModel.getSong(id) } ?: flowOf(null)
            }.collectAsState(initial = null)

            val scope = rememberCoroutineScope()
            val sheetState = rememberPlayerSheetState()
            val hasSong = currentSongId != null
            val openPlayer: () -> Unit = { scope.launch { sheetState.moveTo(PlayerPosition.OPEN) } }
            val closePlayer: () -> Unit = {
                // With nothing left to play it slides all the way out, which the effect below does
                if (playbackViewModel.currentSongId != null) {
                    scope.launch { sheetState.moveTo(PlayerPosition.MINI) }
                }
            }

            LaunchedEffect(hasSong) {
                if (!hasSong) sheetState.moveTo(PlayerPosition.DISMISSED)
                else if (sheetState.target == PlayerPosition.DISMISSED) sheetState.moveTo(PlayerPosition.MINI)
            }

            // Kept after the queue is cleared, so the song stays visible while it slides away
            var lastSong by remember { mutableStateOf<Song?>(null) }
            LaunchedEffect(currentSong) { currentSong?.let { lastSong = it } }

            val canUndo = playbackViewModel.canUndoDismiss
            val accessibilityManager = LocalAccessibilityManager.current
            LaunchedEffect(canUndo) {
                if (!canUndo) return@LaunchedEffect
                // Longer for people who have asked Android for more time to respond
                val timeout = accessibilityManager?.calculateRecommendedTimeoutMillis(
                    originalTimeoutMillis = UNDO_MILLIS,
                    containsText = true,
                    containsControls = true
                ) ?: UNDO_MILLIS
                delay(timeout.milliseconds)
                playbackViewModel.forgetDismissedQueue()
            }

            val uploadProgress by uploadViewModel.uploadProgress.collectAsState()

            val savedAppearance by settingsViewModel.appearance.collectAsState()
            val appearance = savedAppearance ?: return@setContent
            // A vinyl keeps its own title, cover and colours all the way through
            val vinyls by libraryViewModel.vinylSummaries.collectAsState()
            val playingSide = playbackViewModel.playingSide
            val playingVinyl = vinyls.find { it.vinyl.vinylId == playingSide?.vinylId }
            val currentPlaying = nowPlaying(currentSong ?: lastSong, playingVinyl, playingSide?.sideId)
            // Kept after the queue is cleared, like the song
            var lastPlaying by remember { mutableStateOf<NowPlaying?>(null) }
            LaunchedEffect(currentPlaying, hasSong) { if (hasSong) lastPlaying = currentPlaying }
            val shownPlaying = if (hasSong) currentPlaying else lastPlaying
            val artworkSeed = rememberArtworkSeed(shownPlaying?.cover)

            MediaPlayerTheme(
                appearance = appearance,
                songSeed = if (currentSongId == null) null else artworkSeed
            ) {
                val navController = rememberNavController()
                val albumPeek = remember { AlbumPeekState() }
                // Sent when a tab is tapped while its first page is already open, to scroll it to the top
                val tabRetaps = remember { MutableSharedFlow<BottomTab>(extraBufferCapacity = 1) }
                val currentEntry by navController.currentBackStackEntryAsState()
                val currentRoute = currentEntry?.destination?.route

                // A vinyl is edited on its own page, so the route can't say when to hide the dock
                var isEditingVinyl by remember { mutableStateOf(false) }

                // Album and playlist pages belong to the tab they were opened from
                var selectedTab by rememberSaveable { mutableStateOf(BottomTab.HOME) }
                LaunchedEffect(currentRoute) {
                    BottomTab.fromRoute(currentRoute)?.let { selectedTab = it }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    CoverFlights(
                        LocalDockPadding provides dockPadding(sheetState, hasSong),
                        LocalAlbumPeek provides albumPeek
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = BottomTab.HOME.route,
                            modifier = Modifier.fillMaxSize(),
                            enterTransition = { openEnter() },
                            exitTransition = { openExit() },
                            popEnterTransition = { backEnter() },
                            popExitTransition = { backExit() },
                            predictivePopEnterTransition = { backEnter() },
                            predictivePopExitTransition = { backExit() }
                        ) {
                            composable("home") { HomeScreen(libraryViewModel, navController) }
                            composable("library") {
                                CoverFlightPage {
                                    LibraryScreen(libraryViewModel, playbackViewModel, navController, tabRetaps, openPlayer)
                                }
                            }
                            composable("settings") { SettingsScreen(settingsViewModel, libraryViewModel, navController) }
                            composable("upload") { UploadScreen(navController, uploadViewModel) }
                            composable("favourites") { FavouritesScreen(libraryViewModel, playbackViewModel, navController, tabRetaps, openPlayer) }
                            composable(
                                route = VINYL_ROUTE,
                                arguments = listOf(navArgument("vinylId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val vinylId = backStackEntry.arguments?.getString("vinylId") ?: ""
                                CoverFlightPage {
                                    VinylScreen(
                                        vinylId, libraryViewModel, playbackViewModel, navController, openPlayer,
                                        onEditingChange = { isEditingVinyl = it }
                                    )
                                }
                            }
                            composable(
                                route = VINYL_EDITOR_ROUTE,
                                arguments = listOf(navArgument("vinylId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val vinylId = backStackEntry.arguments?.getString("vinylId") ?: ""
                                CoverFlightPage {
                                    VinylScreen(
                                        vinylId, libraryViewModel, playbackViewModel, navController, openPlayer,
                                        opensInEditor = true
                                    )
                                }
                            }
                            composable(NEW_VINYL_ROUTE) {
                                CoverFlightPage {
                                    VinylScreen(null, libraryViewModel, playbackViewModel, navController, openPlayer)
                                }
                            }
                            composable(
                                route = ALBUM_ROUTE,
                                arguments = listOf(
                                    navArgument("albumName") { type = NavType.StringType },
                                    navArgument("albumArtist") { type = NavType.StringType }
                                )
                            ) { backStackEntry ->
                                val name = backStackEntry.arguments?.getString("albumName") ?: ""
                                val artist = backStackEntry.arguments?.getString("albumArtist") ?: ""
                                CoverFlightPage {
                                    AlbumScreen(name, artist, libraryViewModel, playbackViewModel, navController, openPlayer)
                                }
                            }
                            composable(
                                route = PLAYLIST_ROUTE,
                                arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val playlistId = backStackEntry.arguments?.getString("playlistId") ?: ""
                                CoverFlightPage {
                                    PlaylistScreen(playlistId, libraryViewModel, playbackViewModel, navController, openPlayer)
                                }
                            }
                            composable(
                                route = PLAYLIST_PICKER_ROUTE,
                                arguments = listOf(navArgument("playlistId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val playlistId = backStackEntry.arguments?.getString("playlistId") ?: ""
                                PlaylistSongPicker(playlistId, libraryViewModel, navController)
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showsDock(currentRoute) && !isEditingVinyl,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        BottomDock(
                            playing = shownPlaying,
                            hasSong = hasSong,
                            sheetState = sheetState,
                            selectedTab = selectedTab,
                            onTabSelected = { tab ->
                                if (tab.route == currentRoute) tabRetaps.tryEmit(tab)
                                else navController.openTab(tab, current = selectedTab)
                                selectedTab = tab
                            },
                            onOpenPlayer = openPlayer,
                            onDismissQueue = playbackViewModel::dismissQueue,
                            showUndo = canUndo,
                            onUndo = playbackViewModel::undoDismiss,
                            onCloseUndo = playbackViewModel::forgetDismissedQueue,
                            playbackViewModel = playbackViewModel
                        )
                    }

                    ExpandingPlayerBound(
                        state = sheetState,
                        playing = shownPlaying,
                        onClose = closePlayer,
                        playbackViewModel = playbackViewModel,
                        libraryViewModel = libraryViewModel
                    )

                    AlbumPeek(albumPeek)

                    UploadToast(progress = uploadProgress)
                }
            }
        }
    }
}