package com.ba.notebook.category

import androidx.lifecycle.SavedStateHandle
import com.ba.core.network.NetworkMonitor
import com.ba.core.result.Result
import com.ba.domain.category.model.Category
import com.ba.domain.category.usecase.CreateCategoryUseCase
import com.ba.domain.category.usecase.ObserveCategoriesUseCase
import com.ba.domain.category.usecase.RefreshCategoriesUseCase
import com.ba.domain.category.usecase.UpdateCategoryUseCase
import com.ba.notebook.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryManagementViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val cat1 = Category(id = "c1", name = "Work", colorHex = "#FF0000")
    private val cat2 = Category(id = "c2", name = "Home", colorHex = "#00FF00")

    private fun buildVm(
        observeCategoriesUseCase: ObserveCategoriesUseCase = mockk {
            every { this@mockk.invoke(any()) } returns flowOf(Result.Success(listOf(cat1, cat2)))
        },
        createCategoryUseCase: CreateCategoryUseCase = mockk(relaxed = true),
        updateCategoryUseCase: UpdateCategoryUseCase = mockk(relaxed = true),
        refreshCategoriesUseCase: RefreshCategoriesUseCase = mockk {
            coEvery { this@mockk() } returns Result.Success(Unit)
        },
        networkMonitor: NetworkMonitor = mockk {
            every { isOnline } returns MutableStateFlow(true)
        },
        savedStateHandle: SavedStateHandle = SavedStateHandle()
    ) = CategoryManagementViewModel(
        savedStateHandle = savedStateHandle,
        observeCategoriesUseCase = observeCategoriesUseCase,
        createCategoryUseCase = createCategoryUseCase,
        updateCategoryUseCase = updateCategoryUseCase,
        networkMonitor = networkMonitor,
        refreshCategoriesUseCase = refreshCategoriesUseCase
    )

    @Test
    fun `uiState_onLoad_showsCategoriesSuccessfully`() = runTest {
        // ARRANGE + WHEN
        val vm = buildVm()
        advanceUntilIdle()

        // THEN
        val state = vm.uiState.value as CategoryUiState.Success
        assertEquals(2, state.categories.size)
    }

    @Test
    fun `onSubmitCategory_withBlankName_setsErrorMessage`() = runTest {
        // ARRANGE
        val vm = buildVm()
        advanceUntilIdle()

        vm.onNameChange("")

        // WHEN
        vm.onSubmitCategory()
        advanceUntilIdle()

        // THEN
        val form = vm.formState.value
        assertNotNull(form.errorMessage)
        assertEquals("Category name is required", form.errorMessage)
    }

    @Test
    fun `onSubmitCategory_inCreateMode_callsCreateCategoryUseCase`() = runTest {
        // ARRANGE
        val createCategoryUseCase = mockk<CreateCategoryUseCase> {
            coEvery { this@mockk(any(), any(), any(), any()) } returns Result.Success(cat1)
        }
        val vm = buildVm(createCategoryUseCase = createCategoryUseCase)
        advanceUntilIdle()

        vm.onNameChange("New Category")

        // WHEN
        vm.onSubmitCategory()
        advanceUntilIdle()

        // THEN
        coVerify(exactly = 1) { createCategoryUseCase("New Category", any(), any(), any()) }
    }

    @Test
    fun `onSubmitCategory_inEditMode_callsUpdateCategoryUseCase`() = runTest {
        // ARRANGE
        val updateCategoryUseCase = mockk<UpdateCategoryUseCase> {
            coEvery { this@mockk(any(), any(), any(), any(), any()) } returns Result.Success(cat1)
        }
        val vm = buildVm(updateCategoryUseCase = updateCategoryUseCase)
        advanceUntilIdle()

        vm.onEditCategory(cat1)
        vm.onNameChange("Renamed Work")

        // WHEN
        vm.onSubmitCategory()
        advanceUntilIdle()

        // THEN
        coVerify(exactly = 1) { updateCategoryUseCase("c1", "Renamed Work", any(), any(), any()) }
    }

    @Test
    fun `onEditCategory_populatesFormState`() = runTest {
        // ARRANGE
        val vm = buildVm()
        advanceUntilIdle()

        // WHEN
        vm.onEditCategory(cat1)

        // THEN
        val form = vm.formState.value
        assertEquals("c1", form.editingCategoryId)
        assertEquals("Work", form.name)
        assertEquals("#FF0000", form.selectedColorHex)
    }

    @Test
    fun `prepareForCreate_resetsFormState`() = runTest {
        // ARRANGE
        val vm = buildVm()
        advanceUntilIdle()

        vm.onEditCategory(cat1) // enter edit mode

        // WHEN
        vm.prepareForCreate()

        // THEN
        val form = vm.formState.value
        assertNull(form.editingCategoryId)
        assertEquals("", form.name)
        assertNull(form.errorMessage)
    }

    @Test
    fun `onCancelEdit_resetsFormState`() = runTest {
        // ARRANGE
        val vm = buildVm()
        advanceUntilIdle()

        vm.onEditCategory(cat1)

        // WHEN
        vm.onCancelEdit()

        // THEN
        val form = vm.formState.value
        assertNull(form.editingCategoryId)
        assertEquals("", form.name)
    }

    @Test
    fun `requestEditCategory_whenCategoriesLoaded_immediatelyEntersEditMode`() = runTest {
        // ARRANGE
        val vm = buildVm()
        advanceUntilIdle()

        // WHEN
        vm.requestEditCategory("c1")

        // THEN
        val form = vm.formState.value
        assertEquals("c1", form.editingCategoryId)
        assertEquals("Work", form.name)
    }

    @Test
    fun `onColorSelected_updatesSelectedColorHex`() = runTest {
        // ARRANGE
        val vm = buildVm()
        advanceUntilIdle()

        // WHEN
        vm.onColorSelected("#ABCDEF")

        // THEN
        assertEquals("#ABCDEF", vm.formState.value.selectedColorHex)
    }

    @Test
    fun `onSubmitCategory_success_resetsFormToDefault`() = runTest {
        // ARRANGE
        val createCategoryUseCase = mockk<CreateCategoryUseCase> {
            coEvery { this@mockk(any(), any(), any(), any()) } returns Result.Success(cat1)
        }
        val vm = buildVm(createCategoryUseCase = createCategoryUseCase)
        advanceUntilIdle()

        vm.onNameChange("Something")

        // WHEN
        vm.onSubmitCategory()
        advanceUntilIdle()

        // THEN: form should be reset
        val form = vm.formState.value
        assertEquals("", form.name)
        assertNull(form.editingCategoryId)
    }
}


