package com.ba.domain.note.repository

import com.ba.core.result.Result
import com.ba.core.data.FetchStrategy
import com.ba.domain.note.model.Note
import kotlinx.coroutines.flow.Flow

interface NoteRepository {

    fun getNotes(strategy: FetchStrategy = FetchStrategy.FAST): Flow<Result<List<Note>>>

    fun getNotesByCategory(
        categoryId: String,
        strategy: FetchStrategy = FetchStrategy.FAST
    ): Flow<Result<List<Note>>>


    fun getNoteById(id: String): Flow<Result<Note>>

    suspend fun refreshNotes(): Result<Unit>

    suspend fun hasAnyNotesLocally(): Boolean

    suspend fun createNote(note: Note): Result<Note>

    suspend fun updateNote(note: Note): Result<Note>

    suspend fun deleteNote(id: String): Result<Unit>
}
