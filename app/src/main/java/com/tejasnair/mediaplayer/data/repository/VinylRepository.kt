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
import com.tejasnair.mediaplayer.data.model.FullVinylRecord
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

    fun getFullVinylRecordById(vinylId: String): Flow<FullVinylRecord?> = vinylDao.getFullVinylRecordById(vinylId)

    // Edits read the vinyl, change it and save it, so two at once could undo each other
    private val saving = Mutex()

    /** Saves a new or edited vinyl in one go. */
    suspend fun saveVinyl(draft: VinylDraft) = withContext(Dispatchers.IO) {
        saving.withLock { save(draft, oldCover = vinylDao.getVinyl(draft.vinylId)?.coverArtUri) }
    }

    /** Changes a saved vinyl. Does nothing if it has been deleted. */
    suspend fun editVinyl(vinylId: String, change: (VinylDraft) -> VinylDraft) = withContext(Dispatchers.IO) {
        saving.withLock {
            vinylDao.getDraft(vinylId)?.let { draft -> save(change(draft), oldCover = draft.cover) }
        }
    }

    private suspend fun save(draft: VinylDraft, oldCover: String?) {
        val picked = draft.cover?.takeIf { it.startsWith("content:") }
        // If the picture can't be read, the vinyl keeps the cover it has
        val cover = if (picked == null) draft.cover else copyCover(picked.toUri(), draft.vinylId) ?: oldCover
        vinylDao.saveDraft(draft.copy(cover = cover))
        if (oldCover != null && oldCover != cover) CoverGlow.deleteCover(oldCover)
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

    suspend fun clearVinylProgress(vinylId: String) =
        vinylDao.updateVinylProgress(vinylId, sideId = null, songId = null, positionMs = 0L)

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