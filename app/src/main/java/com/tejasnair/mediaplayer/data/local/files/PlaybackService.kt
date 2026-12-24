package com.tejasnair.mediaplayer.data.local.files

// 1. Android & Core
import android.app.PendingIntent
import android.content.Intent
import android.os.PowerManager

// 2. Media3
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

// 3. Local Project Imports
import com.tejasnair.mediaplayer.MainActivity
import com.tejasnair.mediaplayer.data.local.database.MusicDatabase
import com.tejasnair.mediaplayer.data.repository.VinylRepository

// 4. Coroutines
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    private val vinyls by lazy {
        VinylRepository(MusicDatabase.getDatabase(applicationContext).vinylDao(), applicationContext)
    }

    // Not cancelled with the service, so the last place is still saved when the app is closed
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val saving = Mutex()

    /** One at a time, so an older place can't replace a newer one. */
    private fun saveInOrder(save: suspend () -> Unit) {
        saveScope.launch { saving.withLock { save() } }
    }

    // This is where you'll link your existing ExoPlayer
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onCreate() {
        super.onCreate()

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val player = ExoPlayer.Builder(this).apply {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()
            setAudioAttributes(audioAttributes, true)
            setHandleAudioBecomingNoisy(true)
            setWakeMode(PowerManager.PARTIAL_WAKE_LOCK)
        }.build()

        player.addListener(SideProgress(
            player = player,
            onProgress = { side, songId, position ->
                saveInOrder { vinyls.saveVinylProgress(side.vinylId, side.sideId, songId, position) }
            },
            onFinished = { side -> saveInOrder { vinyls.finishSide(side.vinylId, side.sideId) } }
        ))

        mediaSession = MediaSession.Builder(this, SidePlayer(player))
            .setSessionActivity(pendingIntent)
            .build()
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player

        if (player?.playWhenReady == false || player?.playbackState == Player.STATE_IDLE) {
            stopSelf()
        } else {
            player?.pause()
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }
}