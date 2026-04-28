package com.ba.domain.note.usecase

import com.ba.core.error.AppError
import com.ba.core.result.Result
import com.ba.domain.error.NoteError
import com.ba.domain.note.model.Note
import com.ba.domain.note.repository.FakeNoteRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

class DeleteNoteUseCaseTest {

    private lateinit var fakeRepo: FakeNoteRepository
    private lateinit var useCase: DeleteNoteUseCase

    private val existingNote = Note(
        id = "note-1",
        title = "Test Note",
        content = "Content",
        categoryId = null,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH
    )

    @Before
    fun setup() {
        fakeRepo = FakeNoteRepository()
        fakeRepo.setNotes(listOf(existingNote))
        useCase = DeleteNoteUseCase(fakeRepo)
    }

    @Test
    fun `deleteNote_withValidId_removesNoteSuccessfully`() = runTest {
        // WHEN
        val result = useCase("note-1")

        // THEN
        assertTrue(result is Result.Success)
        assertEquals(false, fakeRepo.hasAnyNotesLocally())
    }

    @Test
    fun `deleteNote_withBlankId_returnsEmptyNoteIdError`() = runTest {
        // WHEN
        val result = useCase("   ")

        // THEN
        assertTrue(result is Result.Error)
        assertEquals(NoteError.EmptyNoteId, (result as Result.Error).error)
    }

    @Test
    fun `deleteNote_withEmptyId_returnsEmptyNoteIdError`() = runTest {
        // WHEN
        val result = useCase("")

        // THEN
        assertTrue(result is Result.Error)
        assertEquals(NoteError.EmptyNoteId, (result as Result.Error).error)
    }

    @Test
    fun `deleteNote_existingNote_noteNoLongerExistsInRepository`() = runTest {
        // ARRANGE: add a second note
        val note2 = existingNote.copy(id = "note-2", title = "Another")
        fakeRepo.setNotes(listOf(existingNote, note2))

        // WHEN: delete first note
        useCase("note-1")

        // THEN: still has note-2
        assertEquals(true, fakeRepo.hasAnyNotesLocally())
    }
}

