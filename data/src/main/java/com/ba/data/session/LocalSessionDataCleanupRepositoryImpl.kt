package com.ba.data.session

import android.content.Context
import androidx.room.withTransaction
import androidx.work.WorkManager
import com.ba.core.logger.AppLogger
import com.ba.data.category.local.CategoryDao
import com.ba.data.db.AppDatabase
import com.ba.data.note.local.NoteDao
import com.ba.domain.session.repository.LocalSessionDataCleanupRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deletes all local Room data belonging to the given user inside a single
 * database transaction, then cancels any pending sync work.
 *
 * ## Referential integrity
 *
 * Notes reference categories via `categoryId`. Although Room has no explicit
 * foreign-key constraint in this project, notes are deleted **first** so that
 * no stale category references can exist — even momentarily.
 *
 * ## Safety
 *
 * - Guest data (`ownerId IS NULL`) is never touched.
 * - The Room transaction guarantees atomicity: if any step fails, the entire
 *   cleanup is rolled back — no partial deletions.
 * - Runs on [Dispatchers.IO] to keep the caller's coroutine context clean.
 * - Idempotent: calling this with a uid that has no data is a harmless no-op.
 */
@Singleton
class LocalSessionDataCleanupRepositoryImpl @Inject constructor(
    private val appDatabase: AppDatabase,
    private val noteDao: NoteDao,
    private val categoryDao: CategoryDao,
    @ApplicationContext private val context: Context,
    private val logger: AppLogger
) : LocalSessionDataCleanupRepository {

    override suspend fun clearUserData(uid: String) {
        logger.i(TAG, "Cleanup started. uid=$uid")

        try {
            withContext(Dispatchers.IO) {
                logger.d(TAG, "Room transaction started. uid=$uid")
                appDatabase.withTransaction {
                    logger.d(TAG, "Deleting notes. uid=$uid")
                    noteDao.deleteNotesByOwner(uid)
                    logger.d(TAG, "Notes deleted. uid=$uid")

                    logger.d(TAG, "Deleting categories. uid=$uid")
                    categoryDao.deleteCategoriesByOwner(uid)
                    logger.d(TAG, "Categories deleted. uid=$uid")
                }
                logger.i(TAG, "Room transaction completed. uid=$uid")
            }
        } catch (e: Exception) {
            logger.e(TAG, "Room transaction failed — cleanup rolled back. uid=$uid", e)
            throw e
        }

        logger.d(TAG, "Cancelling pending sync work. uid=$uid")
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork("note_sync")
        workManager.cancelUniqueWork("category_sync")
        logger.i(TAG, "Sync work cancelled. Cleanup complete. uid=$uid")
    }

    private companion object {
        const val TAG = "LocalSessionDataCleanup"
    }
}
