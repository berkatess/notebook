package com.ba.domain.session.repository

/**
 * Migrates guest-owned local data (ownerId = null) to a signed-in user.
 *
 * Contract:
 * - Categories are migrated first, then notes.
 * - Note → Category references are preserved because category IDs do not change.
 * - The operation is idempotent: re-running it when no guest data exists is a no-op.
 * - Must execute inside a single database transaction.
 */
interface GuestDataMigrationRepository {
    suspend fun migrateGuestDataToUser(uid: String)
}

