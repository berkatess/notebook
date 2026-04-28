package com.ba.domain.note.usecase

import com.ba.core.result.Result
import com.ba.core.usecase.BaseUseCase
import com.ba.domain.error.NoteError
import com.ba.domain.note.repository.NoteRepository
import javax.inject.Inject

class DeleteNoteUseCase @Inject constructor(
    private val repository: NoteRepository
) : BaseUseCase<String, Unit>() {

    override suspend fun execute(params: String): Result<Unit> {
        val id = params.trim()
        if (id.isEmpty()) {
            return Result.Error(error = NoteError.EmptyNoteId)
        }

        return repository.deleteNote(id)
    }
}
