package com.ba.data.auth

import com.ba.core.logger.AppLogger
import com.ba.core.result.Result
import com.ba.data.category.remote.CategoryRemoteDataSource
import com.ba.data.note.remote.NoteRemoteDataSource
import com.ba.domain.auth.repository.RemoteDataCleanupRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteDataCleanupRepositoryImpl @Inject constructor(
    private val noteRemoteDataSource: NoteRemoteDataSource,
    private val categoryRemoteDataSource: CategoryRemoteDataSource,
    private val logger: AppLogger
) :RemoteDataCleanupRepository {

    override suspend fun clearUserData(uid: String): Result<Unit> {
        return try {
            logger.d(TAG, "Remote user data cleanup started. uid=$uid")

            val notes = noteRemoteDataSource.fetchNotesOnce(uid)
            notes.forEach { (noteDocId, _) ->
                noteRemoteDataSource.deleteNote(uid, noteDocId)
            }
            logger.i(TAG, "All remote notes deleted. count=${notes.size}")

            val categories = categoryRemoteDataSource.fetchCategoriesOnce(uid)
            categories.forEach { (categoryDocId, _) ->
                categoryRemoteDataSource.deleteCategory(uid, categoryDocId)
            }
            logger.i(TAG, "All remote categories deleted. count=${categories.size}")

            logger.d(TAG, "Remote user data cleanup finished. uid=$uid")
            Result.Success(Unit)

        } catch (e: Exception) {
            logger.e(TAG, "Remote user data cleanup failed. uid=$uid", e)
            Result.Error(
                message = e.message ?: "Remote user data cleanup failed",
                throwable = e
            )
        }
    }

    private companion object {
        const val TAG = "RemoteUserCleanup"
    }
}