package com.ba.domain.auth.usecase

import com.ba.domain.auth.model.UserInfo
import com.ba.domain.auth.repository.GoogleAuthRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveGoogleUserUseCase @Inject constructor(
    private val googleAuthRepository: GoogleAuthRepository
) {
    operator fun invoke(): Flow<UserInfo?> = googleAuthRepository.user
}
