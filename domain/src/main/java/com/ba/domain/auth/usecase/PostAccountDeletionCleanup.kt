package com.ba.domain.auth.usecase

import com.ba.core.logger.AppLogger
import com.ba.domain.auth.repository.GoogleAuthRepository
import com.ba.domain.auth.repository.LocalDataCleanupRepository
import javax.inject.Inject

/**
 * Best-effort cleanup after a successful Firebase account deletion.
 *
 * Once the Firebase account is deleted, this class must NOT throw.
 * Both local data cleanup and sign-out are wrapped in [runCatching]
 * so that a failure in one step never prevents the other from executing.
 *
 * After cleanup the app simply continues in guest mode —
 * no login/auth screen navigation is triggered.
 */
class PostAccountDeletionCleanup @Inject constructor(
    private val localDataCleanupRepository: LocalDataCleanupRepository,
    private val googleAuthRepository: GoogleAuthRepository,
    private val logger: AppLogger
) {
    suspend fun execute() {
        logger.d(TAG, "Post-deletion cleanup started.")

        // Step 1 — clear all local Room data (nuclear wipe; the account no longer exists).
        val localCleanupResult = runCatching { localDataCleanupRepository.clearAllLocalData() }
        if (localCleanupResult.isSuccess) {
            logger.i(TAG, "Local data cleanup succeeded.")
        } else {
            logger.e(
                TAG,
                "Local data cleanup failed (best-effort — continuing with sign-out).",
                localCleanupResult.exceptionOrNull()
            )
        }

        // Step 2 — sign out from Firebase so the in-memory auth state is cleared.
        //           Always executed even if local cleanup failed.
        val signOutResult = runCatching { googleAuthRepository.signOut() }
        if (signOutResult.isSuccess) {
            logger.i(TAG, "Auth sign-out succeeded.")
        } else {
            logger.e(
                TAG,
                "Auth sign-out failed (best-effort — app will remain in guest mode).",
                signOutResult.exceptionOrNull()
            )
        }

        logger.d(TAG, "Post-deletion cleanup finished.")
    }

    private companion object {
        const val TAG = "PostAccountDeletionCleanup"
    }
}
