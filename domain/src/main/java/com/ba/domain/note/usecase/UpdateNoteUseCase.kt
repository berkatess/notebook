package com.ba.domain.note.usecase

import com.ba.core.result.Result
import com.ba.domain.error.NoteError
import com.ba.domain.note.model.Note
import com.ba.domain.note.repository.NoteRepository
import javax.inject.Inject

class UpdateNoteUseCase @Inject constructor(
    private val repository: NoteRepository
) {
    suspend operator fun invoke(note: Note): Result<Note> {
        if (note.id.isBlank()) return Result.Error(error = NoteError.EmptyNoteId)
        if ( note.title.isBlank() && note.content.isBlank())
            return Result.Error(error = NoteError.EmptyNoteId)
        return repository.updateNote(note)
    }
}


