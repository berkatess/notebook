package com.ba.notebook.note.list

import com.ba.core.network.NetworkMonitor
import com.ba.core.result.Result
import com.ba.domain.category.model.Category
import com.ba.domain.category.usecase.DeleteCategoryUseCase
import com.ba.domain.category.usecase.ObserveCategoriesUseCase
import com.ba.domain.note.model.Note
import com.ba.domain.note.usecase.DeleteNoteUseCase
import com.ba.domain.note.usecase.GetNotesUseCase
import com.ba.domain.note.usecase.HasAnyNotesLocallyUseCase
import com.ba.notebook.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.every
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import com.ba.domain.auth.model.UserInfo
import com.ba.domain.auth.usecase.ObserveGoogleUserUseCase

@OptIn(ExperimentalCoroutinesApi::class)
class NoteListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun buildVm(
        getNotesUseCase: GetNotesUseCase,
        observeCategoriesUseCase: ObserveCategoriesUseCase,
        deleteCategoryUseCase: DeleteCategoryUseCase = mockk(relaxed = true),
        deleteNoteUseCase: DeleteNoteUseCase = mockk(relaxed = true),
        hasAnyNotesLocallyUseCase: HasAnyNotesLocallyUseCase = mockk { coEvery { this@mockk() } returns true },
        networkMonitor: NetworkMonitor = mockk {
            every { isOnline } returns MutableStateFlow(true)
            coEvery { isOnlineNow() } returns true
        },
        observeGoogleUserUseCase: ObserveGoogleUserUseCase = mockk {
            every { this@mockk() } returns flowOf(UserInfo(uid = "u1", email = null, isAnonymous = false))
        }
    ) = NoteListViewModel(
        getNotesUseCase = getNotesUseCase,
        observeCategoriesUseCase = observeCategoriesUseCase,
        deleteCategoryUseCase = deleteCategoryUseCase,
        deleteNoteUseCase = deleteNoteUseCase,
        hasAnyNotesLocallyUseCase = hasAnyNotesLocallyUseCase,
        networkMonitor = networkMonitor,
        observeGoogleUserUseCase = observeGoogleUserUseCase
    )

    @Test
    fun `uiState becomes Success and maps category name`() = runTest {
        // --- Mocks ---
        val getNotesUseCase = mockk<GetNotesUseCase>()
        val observeCategoriesUseCase = mockk<ObserveCategoriesUseCase>()

        val cat1 = Category(id = "c1", name = "Work", colorHex = "#FF0000")
        val categories = listOf(cat1)

        val note1 = Note(
            id = "n1",
            title = "Buy milk",
            content = "Remember to buy milk from market",
            categoryId = "c1",
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH
        )
        val note2 = Note(
            id = "n2",
            title = "Random",
            content = "No category note",
            categoryId = null,
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH
        )
        val notes = listOf(note1, note2)

        // UseCases flow -> Success
        every { getNotesUseCase(any()) } returns flowOf(Result.Success(notes))
        every { observeCategoriesUseCase(any()) } returns flowOf(Result.Success(categories))

        // --- Create VM ---
        val observeGoogleUserUseCase = mockk<ObserveGoogleUserUseCase>()
        every { observeGoogleUserUseCase() } returns flowOf(UserInfo(uid = "u1", email = null, isAnonymous = false))

        val vm = buildVm(
            getNotesUseCase = getNotesUseCase,
            observeCategoriesUseCase = observeCategoriesUseCase,
            deleteCategoryUseCase = mockk(relaxed = true),
            deleteNoteUseCase = mockk(relaxed = true),
            hasAnyNotesLocallyUseCase = mockk { coEvery { this@mockk() } returns true },
            networkMonitor = mockk {
                every { isOnline } returns MutableStateFlow(true)
                coEvery { isOnlineNow() } returns true
            },
            observeGoogleUserUseCase = observeGoogleUserUseCase
        )

        // coroutine/flow
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state is NotesUiState.Success)

        val success = state as NotesUiState.Success
        assertEquals(2, success.notes.size)

        // n1 kategorili -> categoryName "Work" olmalı
        val uiModelForN1 = success.notes.first { it.id == "n1" }
        assertEquals("Work", uiModelForN1.categoryName)
        assertEquals("#FF0000", uiModelForN1.categoryColorHex)

        // n2 kategorisiz -> null olmalı
        val uiModelForN2 = success.notes.first { it.id == "n2" }
        assertEquals(null, uiModelForN2.categoryName)
        assertEquals(null, uiModelForN2.categoryColorHex)
    }

    @Test
    fun `search query filters notes by title or content`() = runTest {
        // --- Mocks ---
        val getNotesUseCase = mockk<GetNotesUseCase>()
        val observeCategoriesUseCase = mockk<ObserveCategoriesUseCase>()

        val note1 = Note(
            id = "n1",
            title = "Buy milk",
            content = "Remember to buy milk",
            categoryId = null,
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH
        )
        val note2 = Note(
            id = "n2",
            title = "Workout plan",
            content = "Leg day",
            categoryId = null,
            createdAt = Instant.EPOCH,
            updatedAt = Instant.EPOCH
        )
        val notes = listOf(note1, note2)

        every { getNotesUseCase(any()) } returns flowOf(Result.Success(notes))
        every { observeCategoriesUseCase(any()) } returns flowOf(Result.Success(emptyList()))

        val observeGoogleUserUseCase = mockk<ObserveGoogleUserUseCase>()
        every { observeGoogleUserUseCase() } returns flowOf(UserInfo(uid = "u1", email = null, isAnonymous = false))

        val vm = buildVm(
            getNotesUseCase = getNotesUseCase,
            observeCategoriesUseCase = observeCategoriesUseCase,
            deleteCategoryUseCase = mockk(relaxed = true),
            deleteNoteUseCase = mockk(relaxed = true),
            hasAnyNotesLocallyUseCase = mockk { coEvery { this@mockk() } returns true },
            networkMonitor = mockk {
                every { isOnline } returns MutableStateFlow(true)
                coEvery { isOnlineNow() } returns true
            },
            observeGoogleUserUseCase = observeGoogleUserUseCase
        )

        advanceUntilIdle()

        // WHEN: arama
        vm.onSearchQueryChange("milk")
        advanceUntilIdle()

        val state = vm.uiState.value as NotesUiState.Success
        assertEquals(1, state.notes.size)
        assertEquals("n1", state.notes.first().id)

        // WHEN: arama temizle
        vm.clearSearch()
        advanceUntilIdle()

        val state2 = vm.uiState.value as NotesUiState.Success
        assertEquals(2, state2.notes.size)
    }

    @Test
    fun `selecting a category filters notes by categoryId`() = runTest {
        val getNotesUseCase = mockk<GetNotesUseCase>()
        val observeCategoriesUseCase = mockk<ObserveCategoriesUseCase>()

        val categories = listOf(Category(id = "c1", name = "Work"), Category(id = "c2", name = "Home"))
        val notes = listOf(
            Note("n1", "A", "aaa", "c1", Instant.EPOCH, Instant.EPOCH),
            Note("n2", "B", "bbb", "c2", Instant.EPOCH, Instant.EPOCH),
            Note("n3", "C", "ccc", null, Instant.EPOCH, Instant.EPOCH),
        )

        every { getNotesUseCase(any()) } returns flowOf(Result.Success(notes))
        every { observeCategoriesUseCase(any()) } returns flowOf(Result.Success(categories))

        val observeGoogleUserUseCase = mockk<ObserveGoogleUserUseCase>()
        every { observeGoogleUserUseCase() } returns flowOf(UserInfo(uid = "u1", email = null, isAnonymous = false))

        val vm = buildVm(
            getNotesUseCase = getNotesUseCase,
            observeCategoriesUseCase = observeCategoriesUseCase,
            deleteCategoryUseCase = mockk(relaxed = true),
            deleteNoteUseCase = mockk(relaxed = true),
            hasAnyNotesLocallyUseCase = mockk { coEvery { this@mockk() } returns true },
            networkMonitor = mockk {
                every { isOnline } returns MutableStateFlow(true)
                coEvery { isOnlineNow() } returns true
            },
            observeGoogleUserUseCase = observeGoogleUserUseCase
        )

        advanceUntilIdle()

        // Başta tüm notlar
        val allState = vm.uiState.value as NotesUiState.Success
        assertEquals(3, allState.notes.size)

        // WHEN: c1 seç
        vm.onCategorySelected("c1")
        advanceUntilIdle()

        val filteredState = vm.uiState.value as NotesUiState.Success
        assertEquals(1, filteredState.notes.size)
        assertEquals("n1", filteredState.notes.first().id)

        // WHEN: aynı category tekrar seç -> toggle -> filtre kalkar
        vm.onCategorySelected("c1")
        advanceUntilIdle()

        val unfilteredState = vm.uiState.value as NotesUiState.Success
        assertEquals(3, unfilteredState.notes.size)
    }

    @Test
    fun `uiState is Error when notes use case returns error`() = runTest {
        val getNotesUseCase = mockk<GetNotesUseCase>()
        val observeCategoriesUseCase = mockk<ObserveCategoriesUseCase>()

        every { getNotesUseCase(any()) } returns flowOf(Result.Error(message = "DB failure"))
        every { observeCategoriesUseCase(any()) } returns flowOf(Result.Success(emptyList()))

        val vm = buildVm(getNotesUseCase, observeCategoriesUseCase)

        advanceUntilIdle()

        assertTrue(vm.uiState.value is NotesUiState.Error)
    }

    @Test
    fun `uiState is Success with empty list when repository returns empty notes`() = runTest {
        val getNotesUseCase = mockk<GetNotesUseCase>()
        val observeCategoriesUseCase = mockk<ObserveCategoriesUseCase>()

        every { getNotesUseCase(any()) } returns flowOf(Result.Success(emptyList()))
        every { observeCategoriesUseCase(any()) } returns flowOf(Result.Success(emptyList()))

        val vm = buildVm(getNotesUseCase, observeCategoriesUseCase)

        advanceUntilIdle()

        val state = vm.uiState.value as NotesUiState.Success
        assertEquals(0, state.notes.size)
    }

    @Test
    fun `requestDeleteNote sets confirmationUiState and dismissConfirmation clears it`() = runTest {
        val getNotesUseCase = mockk<GetNotesUseCase>()
        val observeCategoriesUseCase = mockk<ObserveCategoriesUseCase>()

        every { getNotesUseCase(any()) } returns flowOf(Result.Success(emptyList()))
        every { observeCategoriesUseCase(any()) } returns flowOf(Result.Success(emptyList()))

        val vm = buildVm(getNotesUseCase, observeCategoriesUseCase)
        advanceUntilIdle()

        val noteUiModel = NoteListItemUiModel(id = "n1", title = "Test", contentPreview = "", categoryName = null, categoryColorHex = null)
        vm.requestDeleteNote(noteUiModel)

        val confirmation = vm.confirmationUiState.value
        assertTrue(confirmation != null)
        assertTrue(confirmation!!.action is NoteListConfirmationAction.DeleteNote)

        vm.dismissConfirmation()
        assertEquals(null, vm.confirmationUiState.value)
    }
}
