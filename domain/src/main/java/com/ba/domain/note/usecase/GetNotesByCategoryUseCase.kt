package com.ba.domain.note.usecase

import com.ba.core.data.FetchStrategy
import com.ba.core.result.Result
import com.ba.domain.note.model.Note
import com.ba.domain.note.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetNotesByCategoryUseCase @Inject constructor(
    private val repository: NoteRepository
) {
    operator fun invoke(
        categoryId: String,
        strategy: FetchStrategy = FetchStrategy.FAST
    ): Flow<Result<List<Note>>> {
        return repository.getNotesByCategory(categoryId, strategy)
    }

}
