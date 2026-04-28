package com.ba.domain.note.usecase

import com.ba.domain.note.repository.NoteRepository
import javax.inject.Inject

/**
 * Check if any notes exist in local storage.
 *
 * This is typically used on app startup to decide whether to trigger
 * an initial sync from remote storage.
 */
class HasAnyNotesLocallyUseCase @Inject constructor(
    private val repository: NoteRepository
) {
    suspend operator fun invoke(): Boolean {
        return repository.hasAnyNotesLocally()
    }
}

