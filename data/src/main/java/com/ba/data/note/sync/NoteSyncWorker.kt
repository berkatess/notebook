package com.ba.data.note.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ba.data.note.local.NoteLocalDataSource
import com.ba.data.note.mapper.toDomain
import com.ba.data.note.mapper.toRemoteDto
import com.ba.data.note.remote.NoteRemoteDataSource
import com.ba.domain.auth.repository.AuthRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class NoteSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val local: NoteLocalDataSource,
    private val remote: NoteRemoteDataSource,
    private val authRepository: AuthRepository
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        android.util.Log.d("NoteSyncWorker", "WORKER STARTED")

        val uid = authRepository.currentNonAnonymousUserIdOrNull() ?: return Result.success()

        val pendingDeletes = local.getPendingDeletes()
        for (entity in pendingDeletes) {
            try {
                remote.deleteNote(uid, entity.id)
                local.hardDelete(entity.id)
            } catch (e: Exception) {
                return Result.retry()
            }
        }

        val pendingNotes = local.getPendingNotes()
        for (entity in pendingNotes) {
            try {
                val dto = entity.toDomain().toRemoteDto()
                remote.updateNote(uid, entity.id, dto)
                local.markAsSynced(entity.id)
            } catch (e: Exception) {
                return Result.retry()
            }
        }

        return Result.success()
    }
}
