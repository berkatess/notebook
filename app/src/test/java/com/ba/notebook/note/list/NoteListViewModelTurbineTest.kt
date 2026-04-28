package com.ba.notebook.note.list

import app.cash.turbine.test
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
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import kotlinx.coroutines.test.advanceUntilIdle
import com.ba.domain.auth.model.UserInfo
import com.ba.domain.auth.usecase.ObserveGoogleUserUseCase

@OptIn(ExperimentalCoroutinesApi::class)
class NoteListViewModelTurbineTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun buildVm(
        getNotesUseCase: GetNotesUseCase,
        observeCategoriesUseCase: ObserveCategoriesUseCase,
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
        deleteCategoryUseCase = mockk(relaxed = true),
        deleteNoteUseCase = mockk(relaxed = true),
        hasAnyNotesLocallyUseCase = hasAnyNotesLocallyUseCase,
        networkMonitor = networkMonitor,
        observeGoogleUserUseCase = observeGoogleUserUseCase
    )

    @Test
    fun `uiState emits Loading then Success`() = runTest {
        val getNotesUseCase = mockk<GetNotesUseCase>()
        val observeCategoriesUseCase = mockk<ObserveCategoriesUseCase>()

        val categories = listOf(Category(id = "c1", name = "Work", colorHex = "#FF0000"))
        val notes = listOf(
            Note(id = "n1", title = "Buy milk", content = "Remember",
                categoryId = "c1", createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)
        )

        every { getNotesUseCase(any()) } returns flow {
            emit(Result.Loading)
            emit(Result.Success(notes))
        }
        every { observeCategoriesUseCase(any()) } returns flow {
            emit(Result.Loading)
            emit(Result.Success(categories))
        }

        val vm = buildVm(getNotesUseCase, observeCategoriesUseCase)

        vm.uiState.test {
            advanceUntilIdle()

            val first = awaitItem()
            val loadingState = if (first is NotesUiState.Loading) first else awaitItem()
            assertTrue(loadingState is NotesUiState.Loading)

            advanceUntilIdle()

            val successState = awaitItem()
            assertTrue(successState is NotesUiState.Success)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState emits Loading then Error when notes fail`() = runTest {
        val getNotesUseCase = mockk<GetNotesUseCase>()
        val observeCategoriesUseCase = mockk<ObserveCategoriesUseCase>()

        every { getNotesUseCase(any()) } returns flow {
            emit(Result.Loading)
            emit(Result.Error("boom"))
        }
        every { observeCategoriesUseCase(any()) } returns flow {
            emit(Result.Success(emptyList()))
        }

        val vm = buildVm(getNotesUseCase, observeCategoriesUseCase)

        vm.uiState.test {
            advanceUntilIdle()

            val first = awaitItem()
            val loading = if (first is NotesUiState.Loading) first else awaitItem()
            assertTrue(loading is NotesUiState.Loading)

            advanceUntilIdle()

            val error = awaitItem()
            assertTrue(error is NotesUiState.Error)

            cancelAndIgnoreRemainingEvents()
        }
    }
}
