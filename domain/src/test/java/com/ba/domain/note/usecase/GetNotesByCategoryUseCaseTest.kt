package com.ba.domain.note.usecase

import com.ba.core.result.Result
import com.ba.domain.note.model.Note
import com.ba.domain.note.repository.FakeNoteRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

class GetNotesByCategoryUseCaseTest {

    private lateinit var fakeRepo: FakeNoteRepository
    private lateinit var useCase: GetNotesByCategoryUseCase

    private val noteInCat1 = Note(id = "n1", title = "Work Note", content = "For work", categoryId = "cat-1", createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)
    private val noteInCat2 = Note(id = "n2", title = "Home Note", content = "For home", categoryId = "cat-2", createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)
    private val noteNoCategory = Note(id = "n3", title = "Misc", content = "No category", categoryId = null, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)

    @Before
    fun setup() {
        fakeRepo = FakeNoteRepository()
        fakeRepo.setNotes(listOf(noteInCat1, noteInCat2, noteNoCategory))
        useCase = GetNotesByCategoryUseCase(fakeRepo)
    }

    @Test
    fun `filterNotes_byCategory_returnsOnlyMatchingNotes`() = runTest {
        // WHEN
        val result = useCase("cat-1").first()

        // THEN
        assertTrue(result is Result.Success)
        val notes = (result as Result.Success).data
        assertEquals(1, notes.size)
        assertEquals("n1", notes.first().id)
    }

    @Test
    fun `filterNotes_byNonExistentCategory_returnsEmptyList`() = runTest {
        // WHEN
        val result = useCase("cat-999").first()

        // THEN
        assertTrue(result is Result.Success)
        assertEquals(0, (result as Result.Success).data.size)
    }

    @Test
    fun `filterNotes_eachCategoryReturnsSeparateNotes`() = runTest {
        // WHEN
        val result1 = useCase("cat-1").first()
        val result2 = useCase("cat-2").first()

        // THEN
        assertEquals(1, (result1 as Result.Success).data.size)
        assertEquals(1, (result2 as Result.Success).data.size)
        assertEquals("n1", result1.data.first().id)
        assertEquals("n2", result2.data.first().id)
    }
}
