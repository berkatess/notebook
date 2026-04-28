package com.ba.data.session

import androidx.room.withTransaction
import com.ba.data.category.local.CategoryDao
import com.ba.data.db.AppDatabase
import com.ba.data.note.local.NoteDao
import com.ba.domain.session.repository.GuestDataMigrationRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Migrates all guest-owned Room data (`ownerId IS NULL`) to the signed-in user
 * inside a single database transaction.
 *
 * ## Strategy
 *
 * Both notes and categories use globally unique UUID primary keys, so ID collisions
 * between guest records and existing user records cannot happen.
 * Category IDs never change during migration, so `note.categoryId` references are
 * preserved automatically — no remapping is necessary.
 *
 * Migrated rows have their `syncState` set to `PENDING` so the existing sync
 * pipeline (WorkManager) pushes them to the remote backend on the next run.
 *
 * ## Idempotency
 *
 * The UPDATE … WHERE ownerId IS NULL queries are naturally idempotent:
 * once guest rows are reassigned, running the query again is a no-op (zero rows matched).
 */
@Singleton
class GuestDataMigrationRepositoryImpl @Inject constructor(
    private val appDatabase: AppDatabase,
    private val noteDao: NoteDao,
    private val categoryDao: CategoryDao
) : GuestDataMigrationRepository {

    override suspend fun migrateGuestDataToUser(uid: String) {
        appDatabase.withTransaction {
            // Categories first — so that any categoryId references in notes remain valid
            // (IDs are UUIDs and do not change, but ordering clarifies intent).
            categoryDao.reassignGuestCategoriesToUser(uid)
            noteDao.reassignGuestNotesToUser(uid)
        }
    }
}

