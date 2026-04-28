package com.ba.domain.auth.usecase

import com.ba.core.logger.AppLogger
import com.ba.core.result.Result
import com.ba.core.usecase.BaseUseCase
import com.ba.domain.auth.error.AuthError
import com.ba.domain.auth.repository.GoogleAuthRepository
import com.ba.domain.session.model.Session
import com.ba.domain.session.repository.LocalSessionDataCleanupRepository
import com.ba.domain.session.repository.SessionRepository
import javax.inject.Inject

class SignOutUseCase @Inject constructor(
    private val googleAuthRepository: GoogleAuthRepository,
    private val localSessionDataCleanupRepository: LocalSessionDataCleanupRepository,
    private val sessionRepository: SessionRepository,
    private val logger: AppLogger
) : BaseUseCase<Unit, Unit>() {

    override suspend fun execute(params: Unit): Result<Unit> {
        // 1. Capture the current user's uid BEFORE signing out.
        //    After signOut() the session becomes Guest and the uid is lost.
        val uid = when (val session = sessionRepository.currentSession()) {
            is Session.User -> session.uid
            Session.Guest -> null
        }

        logger.i(TAG, "Sign-out started. uid=$uid")

        // 2. Sign out from Firebase first — auth state must change before cleanup
        //    so that any reactive Flow immediately switches to Guest.
        try {
            logger.d(TAG, "Auth sign-out started. uid=$uid")
            googleAuthRepository.signOut()
            logger.i(TAG, "Auth sign-out succeeded. uid=$uid")
        } catch (e: Exception) {
            logger.e(TAG, "Auth sign-out failed. uid=$uid", e)
            return Result.Error(
                message = e.message,
                throwable = e,
                error = AuthError.SignOutFailed
            )
        }

        // 3. Delete the signed-out user's local data inside a Room transaction.
        //    Guest data (ownerId = null) is never touched.
        if (uid == null) {
            logger.d(TAG, "Local cleanup skipped — no authenticated user (Guest session).")
            return Result.Success(Unit)
        }

        try {
            logger.d(TAG, "Local cleanup started. uid=$uid")
            localSessionDataCleanupRepository.clearUserData(uid)
            logger.i(TAG, "Local cleanup succeeded. uid=$uid")
        } catch (e: Exception) {
            // Sign-out already succeeded — the user is in Guest mode.
            // Cleanup failure is non-fatal but must be reported so callers
            // (e.g. ViewModel) can decide whether to surface a warning.
            logger.e(TAG, "Local cleanup failed after auth sign-out. uid=$uid", e)
            return Result.Error(
                message = "Sign-out succeeded but local cleanup failed: ${e.message}",
                throwable = e,
                error = AuthError.SignOutFailed
            )
        }

        logger.i(TAG, "Sign-out completed successfully. uid=$uid")
        return Result.Success(Unit)
    }

    private companion object {
        const val TAG = "SignOutUseCase"
    }
}
