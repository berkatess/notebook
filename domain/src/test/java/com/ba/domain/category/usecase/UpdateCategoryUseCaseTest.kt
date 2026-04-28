package com.ba.domain.category.usecase

import com.ba.core.result.Result
import com.ba.domain.category.model.Category
import com.ba.domain.category.repository.FakeCategoryRepository
import com.ba.domain.error.CategoryError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UpdateCategoryUseCaseTest {

    private lateinit var fakeRepo: FakeCategoryRepository
    private lateinit var useCase: UpdateCategoryUseCase

    private val existingCategory = Category(id = "cat-1", name = "Work", colorHex = "#FF0000")

    @Before
    fun setup() {
        fakeRepo = FakeCategoryRepository()
        fakeRepo.setCategories(listOf(existingCategory))
        useCase = UpdateCategoryUseCase(fakeRepo)
    }

    @Test
    fun `updateCategory_withValidInput_updatesSuccessfully`() = runTest {
        // WHEN
        val result = useCase(id = "cat-1", name = "Personal")

        // THEN
        assertTrue(result is Result.Success)
        assertEquals("Personal", (result as Result.Success).data.name)
    }

    @Test
    fun `updateCategory_withBlankId_returnsEmptyIdError`() = runTest {
        // WHEN
        val result = useCase(id = "", name = "Valid Name")

        // THEN
        assertTrue(result is Result.Error)
        assertEquals(CategoryError.EmptyCategoryId, (result as Result.Error).error)
    }

    @Test
    fun `updateCategory_withBlankName_returnsEmptyNameError`() = runTest {
        // WHEN
        val result = useCase(id = "cat-1", name = "   ")

        // THEN
        assertTrue(result is Result.Error)
        assertEquals(CategoryError.EmptyCategoryName, (result as Result.Error).error)
    }

    @Test
    fun `updateCategory_updatesColorHex`() = runTest {
        // WHEN
        val result = useCase(id = "cat-1", name = "Work", colorHex = "#00FF00")

        // THEN
        assertTrue(result is Result.Success)
        assertEquals("#00FF00", (result as Result.Success).data.colorHex)
    }

    @Test
    fun `updateCategory_trimsWhitespaceFromName`() = runTest {
        // WHEN
        val result = useCase(id = "cat-1", name = "  Home  ")

        // THEN
        assertTrue(result is Result.Success)
        assertEquals("Home", (result as Result.Success).data.name)
    }
}

