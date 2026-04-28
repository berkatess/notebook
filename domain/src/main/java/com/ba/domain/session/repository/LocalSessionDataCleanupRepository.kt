package com.ba.domain.session.repository

/**
 * Clears user-scoped local data on sign-out.
 *
 * Contract:
 * - Only rows with `ownerId = uid` are deleted.
 * - Guest data (`ownerId IS NULL`) is never touched.
 * - The operation runs inside a single database transaction — either all
 *   user data is removed, or none of it is (atomicity).
 * - Safe to call multiple times (idempotent).
 *
 * This is intentionally separate from [com.ba.domain.auth.repository.LocalDataCleanupRepository]
 * which provides a nuclear `clearAllLocalData()` for account deletion.
 */
interface LocalSessionDataCleanupRepository {
    suspend fun clearUserData(uid: String)
}

