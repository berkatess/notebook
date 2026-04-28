package com.ba.domain.note.usecase

import com.ba.core.result.Result
import com.ba.domain.note.repository.NoteRepository
import javax.inject.Inject

class RefreshNotesUseCase @Inject constructor(
    private val repository: NoteRepository
) {
    suspend operator fun invoke(): Result<Unit> = repository.refreshNotes()
}
