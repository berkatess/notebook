package com.ba.domain.note.usecase

import com.ba.core.result.Result
import com.ba.domain.note.model.Note
import com.ba.domain.note.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetNoteByIdUseCase @Inject constructor(
    private val repository: NoteRepository
) {
    operator fun invoke(id: String): Flow<Result<Note>> {
        return repository.getNoteById(id)
    }
}
