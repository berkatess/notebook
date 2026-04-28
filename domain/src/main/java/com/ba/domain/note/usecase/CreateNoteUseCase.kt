package com.ba.domain.note.usecase

import com.ba.core.result.Result
import com.ba.core.usecase.BaseUseCase
import com.ba.domain.error.NoteError
import com.ba.domain.note.model.Note
import com.ba.domain.note.repository.NoteRepository
import javax.inject.Inject

class CreateNoteUseCase @Inject constructor(
    private val repository: NoteRepository
) : BaseUseCase<Note, Note>() {

    override suspend fun execute(params: Note): Result<Note> {
        if (params.title.isBlank() && params.content.isBlank()) {
            return Result.Error(error = NoteError.EmptyTitleAndContent)
        }

        return repository.createNote(params)
    }
}
