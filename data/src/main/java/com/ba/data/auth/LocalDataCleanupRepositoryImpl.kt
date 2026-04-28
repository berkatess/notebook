package com.ba.data.auth

import android.content.Context
import androidx.work.WorkManager
import com.ba.core.logger.AppLogger
import com.ba.data.db.AppDatabase
import com.ba.domain.auth.repository.LocalDataCleanupRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalDataCleanupRepositoryImpl @Inject constructor(
    private val appDatabase: AppDatabase,
    @ApplicationContext private val context: Context,
    private val logger: AppLogger
) : LocalDataCleanupRepository {

    override suspend fun clearAllLocalData() = withContext(Dispatchers.IO) {
        logger.d(TAG, "Full local cleanup started.")

        appDatabase.clearAllTables()
        logger.i(TAG, "All Room tables cleared.")

        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork("note_sync")
        workManager.cancelUniqueWork("category_sync")
        logger.i(TAG, "Sync work cancelled.")

        logger.d(TAG, "Full local cleanup finished.")
    }

    private companion object {
        const val TAG = "LocalDataCleanup"
    }
}