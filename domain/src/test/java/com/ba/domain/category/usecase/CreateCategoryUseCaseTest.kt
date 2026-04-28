package com.ba.domain.category.usecase

import com.ba.core.result.Result
import com.ba.domain.category.repository.FakeCategoryRepository
import com.ba.domain.error.CategoryError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CreateCategoryUseCaseTest {

    private lateinit var fakeRepo: FakeCategoryRepository
    private lateinit var useCase: CreateCategoryUseCase

    @Before
    fun setup() {
        fakeRepo = FakeCategoryRepository()
        useCase = CreateCategoryUseCase(fakeRepo)
    }

    @Test
    fun `createCategory_withValidName_addsSuccessfully`() = runTest {
        // WHEN
        val result = useCase(name = "Work")

        // THEN
        assertTrue(result is Result.Success)
        assertEquals("Work", (result as Result.Success).data.name)
    }

    @Test
    fun `createCategory_withBlankName_returnsValidationError`() = runTest {
        // WHEN
        val result = useCase(name = "   ")

        // THEN
        assertTrue(result is Result.Error)
        assertEquals(CategoryError.EmptyCategoryName, (result as Result.Error).error)
    }

    @Test
    fun `createCategory_withEmptyName_returnsValidationError`() = runTest {
        // WHEN
        val result = useCase(name = "")

        // THEN
        assertTrue(result is Result.Error)
        assertEquals(CategoryError.EmptyCategoryName, (result as Result.Error).error)
    }

    @Test
    fun `createCategory_withColorAndImageUrl_persistsAllFields`() = runTest {
        // WHEN
        val result = useCase(name = "Personal", imageUrl = "https://example.com/img.png", colorHex = "#0000FF")

        // THEN
        assertTrue(result is Result.Success)
        val category = (result as Result.Success).data
        assertEquals("Personal", category.name)
        assertEquals("https://example.com/img.png", category.imageUrl)
        assertEquals("#0000FF", category.colorHex)
    }

    @Test
    fun `createCategory_trimsWhitespacefromName`() = runTest {
        // WHEN
        val result = useCase(name = "  Home  ")

        // THEN
        assertTrue(result is Result.Success)
        assertEquals("Home", (result as Result.Success).data.name)
    }
}

