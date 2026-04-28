package com.ba.domain.session.usecase

import com.ba.core.result.Result
import com.ba.core.usecase.BaseUseCase
import com.ba.domain.session.repository.GuestDataMigrationRepository
import javax.inject.Inject

/**
 * Migrates local guest data (ownerId = null) to the signed-in user.
 *
 * Should be invoked exactly once right after a successful sign-in.
 * Idempotent — safe to retry on failure without duplicating data.
 *
 * @param params the signed-in user's uid
 */
class MigrateGuestDataToUserUseCase @Inject constructor(
    private val guestDataMigrationRepository: GuestDataMigrationRepository
) : BaseUseCase<String, Unit>() {

    override suspend fun execute(params: String): Result<Unit> {
        guestDataMigrationRepository.migrateGuestDataToUser(params)
        return Result.Success(Unit)
    }
}

