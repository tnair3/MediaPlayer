package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.ui.navigation.ALBUM_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.NEW_VINYL_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.PLAYLIST_PICKER_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.PLAYLIST_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.PageMove
import com.tejasnair.mediaplayer.ui.navigation.VINYL_EDITOR_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.VINYL_ROUTE
import com.tejasnair.mediaplayer.ui.navigation.pageMove
import com.tejasnair.mediaplayer.ui.navigation.tabDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class PageMoveTest {

    @Test
    fun tabs_moveTheWayTheySitInTheBar() {
        assertEquals(PageMove.TAB, pageMove("library", "favourites"))
        assertEquals(1, tabDirection("library", "favourites"))
        assertEquals(-1, tabDirection("favourites", "library"))
        assertEquals(-1, tabDirection("library", "home"))
    }

    @Test
    fun albumsPlaylistsAndVinyls_openByTheirCoverFromAnywhere() {
        assertEquals(PageMove.COVER, pageMove("library", ALBUM_ROUTE))
        assertEquals(PageMove.COVER, pageMove(PLAYLIST_ROUTE, "library"))
        assertEquals(PageMove.COVER, pageMove("favourites", ALBUM_ROUTE))
        assertEquals(PageMove.COVER, pageMove("library", VINYL_ROUTE))
        assertEquals(PageMove.COVER, pageMove("library", VINYL_EDITOR_ROUTE))
    }

    @Test
    fun otherPages_slide() {
        assertEquals(PageMove.SLIDE, pageMove(PLAYLIST_ROUTE, PLAYLIST_PICKER_ROUTE))
        assertEquals(PageMove.SLIDE, pageMove("home", "settings"))
        assertEquals(PageMove.SLIDE, pageMove("library", NEW_VINYL_ROUTE))
    }
}
