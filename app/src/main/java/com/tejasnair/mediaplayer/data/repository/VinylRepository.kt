package com.tejasnair.mediaplayer.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.tejasnair.mediaplayer.data.local.dao.VinylDao
import com.tejasnair.mediaplayer.data.local.files.CoverGlow
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.VinylDraft
import com.tejasnair.mediaplayer.data.model.VinylSummary
import com.tejasnair.mediaplayer.data.model.summariseVinyls

class VinylRepository(
    private val vinylDao: VinylDao,
    private val context: Context
) {

    val summaries: Flow<List<VinylSummary>> =
        combine(vinylDao.getAllVinyls(), vinylDao.getAllSideTracks(), ::summariseVinyls)
            .flowOn(Dispatchers.Default)

    // One at a time, as each one also clears up the cover it replaces
    private val saving = Mutex()

    // Waits for any cover that is being saved, so the draft doesn't start with the one it replaces
    suspend fun getDraft(vinylId: String): VinylDraft? = saving.withLock { vinylDao.getDraft(vinylId) }

    /** Saves a new or edited vinyl in one go. */
    suspend fun saveVinyl(draft: VinylDraft) = withContext(Dispatchers.IO) {
        saving.withLock { save(draft, oldCover = vinylDao.getVinyl(draft.vinylId)?.coverArtUri) }
    }

    private suspend fun save(draft: VinylDraft, oldCover: String?) {
        val picked = draft.cover?.takeIf { draft.hasPickedCover }
        // If the picture can't be read, the vinyl keeps the cover it has
        val cover = if (picked == null) draft.cover else copyCover(picked.toUri(), draft.vinylId) ?: oldCover
        vinylDao.saveDraft(draft.copy(cover = cover))
        if (oldCover != null && oldCover != cover) CoverGlow.deleteCover(oldCover)
    }

    /** Changes only the cover. If the picture can't be read, the vinyl keeps the one it has. */
    suspend fun setCover(vinylId: String, picked: Uri) = withContext(Dispatchers.IO) {
        saving.withLock {
            val vinyl = vinylDao.getVinyl(vinylId) ?: return@withLock
            val cover = copyCover(picked, vinylId) ?: return@withLock
            vinylDao.updateVinylDetails(vinylId, vinyl.title, vinyl.artist, cover)
            vinyl.coverArtUri?.let(CoverGlow::deleteCover)
        }
    }

    suspend fun deleteVinyl(vinylId: String) = withContext(Dispatchers.IO) {
        saving.withLock {
            val cover = vinylDao.getVinyl(vinylId)?.coverArtUri
            vinylDao.deleteVinylById(vinylId)
            cover?.let(CoverGlow::deleteCover)
        }
    }

    suspend fun saveVinylProgress(vinylId: String, sideId: String, songId: String, positionMs: Long) =
        vinylDao.updateVinylProgress(vinylId, sideId, songId, positionMs)

    /** Moves on to the start of the next side, or back to the beginning after the last one. */
    suspend fun finishSide(vinylId: String, sideId: String) {
        val next = vinylDao.getDraft(vinylId)?.sideAfter(sideId)
        vinylDao.updateVinylProgress(vinylId, next?.sideId, next?.songIds?.first(), positionMs = 0L)
    }

    /** Each side's songs by the side's ID. Sides without songs are left out. */
    fun getSongsBySide(vinylId: String): Flow<Map<String, List<Song>>> =
        vinylDao.getSongsWithSides(vinylId).map { songs -> songs.groupBy({ it.vinylSideId }, { it.song }) }

    fun getSongsInVinylSide(vinylSideId: String): Flow<List<Song>> = vinylDao.getSongsInVinylSide(vinylSideId)

    private fun copyCover(uri: Uri, vinylId: String): String? {
        return try {
            val dir = File(context.filesDir, "vinyl_art").apply { mkdirs() }
            // A new name each time, otherwise the old picture would stay in the image cache
            val dest = File(dir, "vinyl_${vinylId}_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            } ?: return null
            dest.absolutePath
        } catch (e: Exception) {
            Log.e("VinylRepository", "Failed to copy vinyl cover", e)
            null
        }
    }
}