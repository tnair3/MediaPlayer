package com.tejasnair.mediaplayer.data.local.database

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tejasnair.mediaplayer.data.local.dao.PinDao
import com.tejasnair.mediaplayer.data.local.dao.PlaybackSessionDao
import com.tejasnair.mediaplayer.data.local.dao.PlaylistDao
import com.tejasnair.mediaplayer.data.local.dao.SongDao
import com.tejasnair.mediaplayer.data.local.dao.VinylDao
import com.tejasnair.mediaplayer.data.model.*

// Avoids window functions, which the SQLite on Android 8 to 10 does not have
private const val NUMBER_PLAYLIST_SONGS_BY_TITLE = """
    UPDATE songToPlaylist SET position = (
        SELECT COUNT(*) FROM songToPlaylist AS other
        INNER JOIN songs AS otherSong ON otherSong.songId = other.songId
        INNER JOIN songs AS thisSong ON thisSong.songId = songToPlaylist.songId
        WHERE other.playlistId = songToPlaylist.playlistId
        AND (
            LOWER(otherSong.title) < LOWER(thisSong.title)
            OR (LOWER(otherSong.title) = LOWER(thisSong.title) AND otherSong.songId < thisSong.songId)
        )
    )
"""

@Database(
    entities = [
        Song::class,
        Playlist::class,
        SongToPlaylist::class,
        Vinyl::class,
        VinylSide::class,
        SongToVinylSide::class,
        Pin::class,
        PlaybackSession::class
               ],
    version = 6,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5, spec = MusicDatabase.Migration4To5::class),
        AutoMigration(from = 5, to = 6, spec = MusicDatabase.Migration5To6::class)
    ]
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun vinylDao(): VinylDao
    abstract fun pinDao(): PinDao
    abstract fun playbackSessionDao(): PlaybackSessionDao

    @DeleteColumn(tableName = "songToPlaylist", columnName = "position")
    class Migration4To5 : AutoMigrationSpec

    class Migration5To6 : AutoMigrationSpec {
        override fun onPostMigrate(db: SupportSQLiteDatabase) {
            db.execSQL(NUMBER_PLAYLIST_SONGS_BY_TITLE)
        }
    }

    companion object {
        @Volatile private var INSTANCE: MusicDatabase? = null

        fun getDatabase(context: Context): MusicDatabase {
            return INSTANCE ?: synchronized(lock = this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    klass = MusicDatabase::class.java,
                    name = "music_database"
                )
                    .fallbackToDestructiveMigrationFrom(true, 1, 2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}