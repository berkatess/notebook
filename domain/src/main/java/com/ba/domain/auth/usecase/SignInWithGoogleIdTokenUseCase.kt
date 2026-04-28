package com.ba.domain.auth.usecase

import com.ba.core.result.Result
import com.ba.core.sync.CategorySyncScheduler
import com.ba.core.sync.NoteSyncScheduler
import com.ba.core.usecase.BaseUseCase
import com.ba.domain.auth.error.AuthError
import com.ba.domain.auth.repository.GoogleAuthRepository
import com.ba.domain.category.usecase.RefreshCategoriesUseCase
import com.ba.domain.note.usecase.RefreshNotesUseCase
import com.ba.domain.session.model.Session
import com.ba.domain.session.repository.SessionRepository
import com.ba.domain.session.usecase.MigrateGuestDataToUserUseCase
import javax.inject.Inject

class SignInWithGoogleIdTokenUseCase @Inject constructor(
    private val googleAuthRepository: GoogleAuthRepository,
    private val noteSyncScheduler: NoteSyncScheduler,
    private val categorySyncScheduler: CategorySyncScheduler,
    private val sessionRepository: SessionRepository,
    private val migrateGuestDataToUserUseCase: MigrateGuestDataToUserUseCase,
    private val refreshCategoriesUseCase: RefreshCategoriesUseCase,
    private val refreshNotesUseCase: RefreshNotesUseCase
) : BaseUseCase<String, Unit>() {

    override suspend fun execute(params: String): Result<Unit> {
        val token = params.trim()
        if (token.isEmpty()) {
            return Result.Error(error = AuthError.EmptyGoogleIdToken)
        }

        googleAuthRepository.signInWithGoogleIdToken(token)

        // Migrate guest-owned local data to the newly signed-in user.
        // This runs inside a Room transaction and is idempotent.
        val session = sessionRepository.currentSession()
        if (session is Session.User) {
            migrateGuestDataToUserUseCase(session.uid)
        }

        // Fetch remote data and cache into local Room DB so the user sees
        // their previously-synced notes/categories immediately after login.
        // Categories first — notes may reference them.
        refreshCategoriesUseCase()
        refreshNotesUseCase()

        // After refresh + migration, push any remaining pending local changes to remote.
        noteSyncScheduler.schedule()
        categorySyncScheduler.schedule()

        return Result.Success(Unit)
    }
}
