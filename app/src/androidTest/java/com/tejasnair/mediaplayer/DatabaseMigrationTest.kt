package com.tejasnair.mediaplayer

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tejasnair.mediaplayer.data.local.database.MusicDatabase
import com.tejasnair.mediaplayer.data.model.PinType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Builds a library exactly as 1.0-alpha2 stored it, then opens it with the current app. */
@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: MusicDatabase

    @Before
    fun openAlpha2Library() {
        context.deleteDatabase(TEST_DATABASE)
        context.openOrCreateDatabase(TEST_DATABASE, Context.MODE_PRIVATE, null).use { old ->
            VERSION_5_SCHEMA.forEach(old::execSQL)
            old.insertSong(id = "1", title = "cedar", favourite = 1)
            old.insertSong(id = "2", title = "Birch", favourite = 0)
            old.insertSong(id = "3", title = "alder", favourite = 0)
            old.execSQL("INSERT INTO playlists VALUES ('p1', 'Trees', NULL), ('p2', 'Short', NULL)")
            old.execSQL("INSERT INTO songToPlaylist VALUES ('1', 'p1'), ('2', 'p1'), ('3', 'p1'), ('1', 'p2')")
            old.execSQL("INSERT INTO vinyls VALUES ('v1', 'Record', 'Artist', NULL, 5)")
            old.execSQL("INSERT INTO vinylSides VALUES ('s1', 'v1', 0, 'Side A')")
            old.execSQL("INSERT INTO songToVinylSide VALUES ('2', 's1', 0), ('1', 's1', 1)")
            old.version = 5
        }
        database = Room.databaseBuilder(context, MusicDatabase::class.java, TEST_DATABASE).build()
    }

    @After
    fun closeDatabase() {
        database.close()
        context.deleteDatabase(TEST_DATABASE)
    }

    @Test
    fun songsPlaylistsAndVinyls_areKept() = runBlocking {
        val songs = database.songDao().getAllSongsOnce()
        assertEquals(setOf("1", "2", "3"), songs.map { it.songId }.toSet())
        assertEquals(listOf("1"), songs.filter { it.isFavourite }.map { it.songId })
        assertEquals(2, database.playlistDao().getAllPlaylists().first().size)

        val record = database.vinylDao().getAllFullVinylRecords().first().single()
        assertEquals("Record", record.vinyl.title)
        assertNull(record.vinyl.lastSideId)
        assertEquals(listOf("2", "1"), database.vinylDao().getSongsInVinylSide("s1").first().map { it.songId })
    }

    @Test
    fun existingPlaylists_keepTheirTitleOrder() = runBlocking {
        assertEquals(listOf("3", "2", "1"), playlistSongIds())
    }

    @Test
    fun playlists_addToTheEndAndCanBeReordered() = runBlocking {
        val playlists = database.playlistDao()
        playlists.addSongsToEnd("p2", listOf("3", "1", "2"))
        assertEquals(listOf("1", "3", "2"), playlistSongIds("p2"))

        playlists.reorderPlaylist("p2", listOf("2", "1", "3"))
        assertEquals(listOf("2", "1", "3"), playlistSongIds("p2"))

        playlists.updateSortByTitle("p2", true)
        assertEquals(listOf("3", "2", "1"), playlistSongIds("p2"))
    }

    @Test
    fun pins_followRenamedAlbumsAndHideDeletedItems() = runBlocking {
        val pins = database.pinDao()
        pins.togglePin(PinType.SONG, "3", "")
        pins.togglePin(PinType.ALBUM, "Album", "Artist")
        pins.togglePin(PinType.PLAYLIST, "p1", "")

        database.songDao().editAlbum("Album", "Artist", "New name", "Artist", null)
        assertEquals(listOf("3", "New name", "p1"), pins.getPins().first().map { it.itemId })
        assertEquals(3, database.songDao().getUniqueAlbums().first().single().songCount)

        database.songDao().deleteSongById("3")
        pins.togglePin(PinType.PLAYLIST, "p1", "")
        assertEquals(listOf("New name"), pins.getPins().first().map { it.itemId })
    }

    private suspend fun playlistSongIds(playlistId: String = "p1") =
        database.playlistDao().getSongsInPlaylist(playlistId).first().map { it.songId }

    private fun SQLiteDatabase.insertSong(id: String, title: String, favourite: Int) = execSQL(
        "INSERT INTO songs VALUES (?, ?, ?, 1000, 'Artist', 'Album', 'Artist', 1, 1, ?, NULL, 0, NULL, NULL)",
        arrayOf<Any>(id, "/music/$id.mp3", title, favourite)
    )

    private companion object {
        const val TEST_DATABASE = "migration_test"

        // Copied from app/schemas, version 5
        val VERSION_5_SCHEMA = listOf(
            "CREATE TABLE IF NOT EXISTS `songs` (`songId` TEXT NOT NULL, `filePath` TEXT NOT NULL, `title` TEXT NOT NULL, `duration` INTEGER NOT NULL, `artists` TEXT NOT NULL, `album` TEXT NOT NULL, `albumArtists` TEXT NOT NULL, `discNumber` INTEGER NOT NULL, `trackNumber` INTEGER NOT NULL, `isFavourite` INTEGER NOT NULL, `year` TEXT, `dateAdded` INTEGER NOT NULL, `songArtUri` TEXT, `backCoverUri` TEXT, PRIMARY KEY(`songId`))",
            "CREATE TABLE IF NOT EXISTS `playlists` (`playlistId` TEXT NOT NULL, `playlistName` TEXT NOT NULL, `playlistArtUri` TEXT, PRIMARY KEY(`playlistId`))",
            "CREATE TABLE IF NOT EXISTS `songToPlaylist` (`songId` TEXT NOT NULL, `playlistId` TEXT NOT NULL, PRIMARY KEY(`songId`, `playlistId`), FOREIGN KEY(`songId`) REFERENCES `songs`(`songId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`playlistId`) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX IF NOT EXISTS `index_songToPlaylist_playlistId` ON `songToPlaylist` (`playlistId`)",
            "CREATE TABLE IF NOT EXISTS `vinyls` (`vinylId` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT, `coverArtUri` TEXT, `dateCreated` INTEGER NOT NULL, PRIMARY KEY(`vinylId`))",
            "CREATE TABLE IF NOT EXISTS `vinylSides` (`vinylSideId` TEXT NOT NULL, `vinylId` TEXT NOT NULL, `position` INTEGER NOT NULL, `sideName` TEXT NOT NULL, PRIMARY KEY(`vinylSideId`), FOREIGN KEY(`vinylId`) REFERENCES `vinyls`(`vinylId`) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX IF NOT EXISTS `index_vinylSides_vinylId` ON `vinylSides` (`vinylId`)",
            "CREATE TABLE IF NOT EXISTS `songToVinylSide` (`songId` TEXT NOT NULL, `vinylSideId` TEXT NOT NULL, `trackPosition` INTEGER NOT NULL, PRIMARY KEY(`songId`, `vinylSideId`), FOREIGN KEY(`songId`) REFERENCES `songs`(`songId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`vinylSideId`) REFERENCES `vinylSides`(`vinylSideId`) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX IF NOT EXISTS `index_songToVinylSide_vinylSideId` ON `songToVinylSide` (`vinylSideId`)",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '586025a9ca66bfc53f954cd95fba7ad7')"
        )
    }
}
