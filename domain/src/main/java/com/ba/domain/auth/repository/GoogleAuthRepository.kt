package com.ba.domain.auth.repository

import com.ba.core.result.Result
import com.ba.domain.auth.model.UserInfo
import kotlinx.coroutines.flow.Flow

interface GoogleAuthRepository {
    val user: Flow<UserInfo?>

    suspend fun signInWithGoogleIdToken(idToken: String)

    suspend fun reauthenticateWithGoogleIdToken(idToken: String): Result<Unit>

    suspend fun signOut()

    suspend fun deleteAccount(): Result<Unit>
}