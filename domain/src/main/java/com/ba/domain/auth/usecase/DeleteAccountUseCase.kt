package com.ba.domain.auth.usecase

import com.ba.core.logger.AppLogger
import com.ba.core.result.Result
import com.ba.core.usecase.BaseUseCase
import com.ba.domain.auth.error.AuthError
import com.ba.domain.auth.repository.GoogleAuthRepository
import com.ba.domain.auth.repository.RemoteDataCleanupRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class DeleteAccountUseCase @Inject constructor(
    private val googleAuthRepository: GoogleAuthRepository,
    private val remoteDataCleanupRepository: RemoteDataCleanupRepository,
    private val postAccountDeletionCleanup: PostAccountDeletionCleanup,
    private val logger: AppLogger
) : BaseUseCase<DeleteAccountUseCase.Params, Unit>() {

    data class Params(
        val idToken: String? = null
    )

    override suspend fun execute(params: Params): Result<Unit> {
        logger.i(TAG, "Delete account flow started. hasIdToken=${params.idToken != null}")

        val currentUser = googleAuthRepository.user.first()

        if (currentUser == null || currentUser.uid.isBlank()) {
            logger.e(TAG, "User is not logged in.")
            return Result.Error(message = "User not logged in")
        }

        val uid = currentUser.uid

        // Re-authenticate only when an ID token is provided (retry path).
        val token = params.idToken?.trim()
        if (token != null) {
            if (token.isBlank()) {
                logger.e(TAG, "Delete account aborted: blank Google ID token.")
                return Result.Error(error = AuthError.ReAuthenticationFailed)
            }

            logger.d(TAG, "Re-authentication started. uid=$uid")
            when (val reAuthResult = googleAuthRepository.reauthenticateWithGoogleIdToken(token)) {
                is Result.Error -> {
                    logger.e(
                        TAG,
                        "Re-authentication failed. message=${reAuthResult.message}",
                        reAuthResult.throwable
                    )
                    return reAuthResult
                }

                is Result.Success -> {
                    logger.i(TAG, "Re-authentication succeeded. uid=$uid")
                }

                Result.Loading -> Unit
            }
        }

        logger.d(TAG, "Remote user data cleanup started. uid=$uid")
        when (val remoteResult = remoteDataCleanupRepository.clearUserData(uid)) {
            is Result.Error -> {
                logger.e(
                    TAG,
                    "Remote cleanup failed. message=${remoteResult.message}",
                    remoteResult.throwable
                )
                return remoteResult
            }

            is Result.Success -> {
                logger.i(TAG, "Remote cleanup succeeded. uid=$uid")
            }

            Result.Loading -> Unit
        }

        logger.d(TAG, "Firebase Auth account deletion started. uid=$uid")
        val deleteResult = googleAuthRepository.deleteAccount()

        if (deleteResult is Result.Error) {
            logger.e(
                TAG,
                "Firebase Auth account deletion failed. error=${deleteResult.error}, message=${deleteResult.message}",
                deleteResult.throwable
            )
            return deleteResult
        }

        logger.i(TAG, "Firebase Auth account deletion succeeded. uid=$uid")

        logger.d(TAG, "Starting post-deletion cleanup (best-effort).")
        postAccountDeletionCleanup.execute()

        logger.i(TAG, "Delete account flow completed successfully. uid=$uid")
        return Result.Success(Unit)
    }

    private companion object {
        const val TAG = "DeleteAccountUseCase"
    }
}