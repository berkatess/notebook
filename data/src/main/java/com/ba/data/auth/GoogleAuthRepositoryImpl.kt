package com.ba.data.auth

import com.ba.core.logger.AppLogger
import com.ba.core.result.Result
import com.ba.domain.auth.error.AuthError
import com.ba.domain.auth.model.UserInfo
import com.ba.domain.auth.repository.GoogleAuthRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GoogleAuthRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val logger: AppLogger
) : GoogleAuthRepository {

    override val user: Flow<UserInfo?> = callbackFlow {
        trySend(firebaseAuth.currentUser.toUserInfoOrNull())

        val listener = FirebaseAuth.IdTokenListener { auth ->
            trySend(auth.currentUser.toUserInfoOrNull())
        }

        firebaseAuth.addIdTokenListener(listener)
        awaitClose { firebaseAuth.removeIdTokenListener(listener) }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String) {
        require(idToken.isNotBlank()) { "Google ID token must not be blank" }

        val credential = GoogleAuthProvider.getCredential(idToken, null)
        firebaseAuth.signInWithCredential(credential).await()

        firebaseAuth.currentUser?.reload()?.await()
        firebaseAuth.currentUser?.getIdToken(true)?.await()
    }

    override suspend fun reauthenticateWithGoogleIdToken(idToken: String): Result<Unit> {
        val user = firebaseAuth.currentUser
        if (user == null) {
            logger.w(TAG, "reauthenticateWithGoogleIdToken called with no authenticated user.")
            return Result.Error(error = AuthError.ReAuthenticationFailed)
        }

        val trimmedToken = idToken.trim()
        if (trimmedToken.isBlank()) {
            logger.w(TAG, "reauthenticateWithGoogleIdToken called with blank idToken.")
            return Result.Error(error = AuthError.ReAuthenticationFailed)
        }

        return try {
            logger.d(TAG, "Firebase re-authentication started. uid=${user.uid}")

            val credential = GoogleAuthProvider.getCredential(trimmedToken, null)
            user.reauthenticate(credential).await()
            user.reload().await()
            user.getIdToken(true).await()

            logger.i(TAG, "Firebase re-authentication succeeded. uid=${user.uid}")
            Result.Success(Unit)
        } catch (e: Exception) {
            logger.e(TAG, "Firebase re-authentication failed. uid=${user.uid}", e)
            Result.Error(
                message = e.message,
                throwable = e,
                error = AuthError.ReAuthenticationFailed
            )
        }
    }

    override suspend fun signOut() {
        logger.d(TAG, "Firebase signOut called.")
        firebaseAuth.signOut()
        logger.d(TAG, "Firebase signOut completed.")
    }

    override suspend fun deleteAccount(): Result<Unit> {
        val user = firebaseAuth.currentUser
        if (user == null) {
            logger.w(TAG, "deleteAccount called with no authenticated user.")
            return Result.Error(error = AuthError.DeleteAccountFailed)
        }

        logger.d(TAG, "Deleting Firebase Auth account. uid=${user.uid}")
        return try {
            user.delete().await()
            logger.i(TAG, "Firebase Auth account deleted successfully. uid=${user.uid}")
            Result.Success(Unit)
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            logger.w(TAG, "Firebase Auth account deletion requires recent login. uid=${user.uid}", e)
            Result.Error(
                message = e.message,
                throwable = e,
                error = AuthError.RequiresRecentLogin
            )
        } catch (e: Exception) {
            logger.e(TAG, "Firebase Auth account deletion threw an exception. uid=${user.uid}", e)
            Result.Error(
                message = e.message,
                throwable = e,
                error = AuthError.DeleteAccountFailed
            )
        }
    }

    private companion object {
        const val TAG = "GoogleAuthRepository"
    }
}

private fun FirebaseUser?.toUserInfoOrNull(): UserInfo? {
    val user = this ?: return null

    if (user.isAnonymous) return null

    val emailValue = user.email
        ?: user.providerData.firstOrNull { !it.email.isNullOrBlank() }?.email

    return UserInfo(
        uid = user.uid,
        email = emailValue,
        isAnonymous = user.isAnonymous
    )
}