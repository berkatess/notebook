package com.ba.domain.auth.repository

/**
 * Nuclear local cleanup — used exclusively for **account deletion**.
 *
 * Wipes every Room table and cancels all pending sync work.
 * App-level preferences (theme, language) are NOT cleared.
 *
 * For sign-out cleanup (owner-scoped) see
 * [com.ba.domain.session.repository.LocalSessionDataCleanupRepository].
 */
interface LocalDataCleanupRepository {
    /** Clears ALL local data (tables + sync jobs). Used for account deletion. */
    suspend fun clearAllLocalData()
}

