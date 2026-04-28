package com.ba.domain.note.usecase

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

class UpdateNoteUseCaseTest {

    private lateinit var fakeRepo: FakeNoteRepository
    private lateinit var useCase: UpdateNoteUseCase

    private val existingNote = Note(
        id = "note-1",
        title = "Original Title",
        content = "Original Content",
        categoryId = null,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH
    )

    @Before
    fun setup() {
        fakeRepo = FakeNoteRepository()
        fakeRepo.setNotes(listOf(existingNote))
        useCase = UpdateNoteUseCase(fakeRepo)
    }

    @Test
    fun `updateNote_withValidNote_returnsSuccess`() = runTest {
        // ARRANGE
        val updated = existingNote.copy(title = "New Title", content = "New Content")

        // WHEN
        val result = useCase(updated)

        // THEN
        assertTrue(result is Result.Success)
        assertEquals("New Title", (result as Result.Success).data.title)
    }

    @Test
    fun `updateNote_withBlankId_returnsError`() = runTest {
        // ARRANGE
        val invalidNote = existingNote.copy(id = "")

        // WHEN
        val result = useCase(invalidNote)

        // THEN
        assertTrue(result is Result.Error)
        assertEquals(NoteError.EmptyNoteId, (result as Result.Error).error)
    }

    @Test
    fun `updateNote_withNewCategory_updatesCategoryId`() = runTest {
        // ARRANGE
        val updated = existingNote.copy(categoryId = "cat-1")

        // WHEN
        val result = useCase(updated)

        // THEN
        assertTrue(result is Result.Success)
        assertEquals("cat-1", (result as Result.Success).data.categoryId)
    }

    @Test
    fun `updateNote_withBothTitleAndContentBlank_returnsError`() = runTest {
        // ARRANGE
        val invalid = existingNote.copy(title = "", content = "")

        // WHEN
        val result = useCase(invalid)

        // THEN
        assertTrue(result is Result.Error)
    }
}

