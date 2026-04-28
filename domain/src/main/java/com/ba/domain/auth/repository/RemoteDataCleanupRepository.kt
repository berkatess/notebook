package com.ba.domain.auth.repository

import com.ba.core.result.Result

interface RemoteDataCleanupRepository {
    suspend fun clearUserData(uid: String): Result<Unit>
}