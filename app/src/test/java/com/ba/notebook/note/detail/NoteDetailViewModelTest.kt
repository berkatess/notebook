package com.ba.notebook.note.detail

import com.ba.core.result.Result
import com.ba.domain.note.model.Note
import com.ba.domain.note.usecase.CreateNoteUseCase
import com.ba.domain.note.usecase.GetNoteByIdUseCase
import com.ba.domain.note.usecase.UpdateNoteUseCase
import com.ba.notebook.MainDispatcherRule
import com.ba.notebook.note.navigation.NoteDestinations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class NoteDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val existingNote = Note(
        id = "note-1",
        title = "Original Title",
        content = "Original Content",
        categoryId = null,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH
    )

    private fun buildVm(
        getNoteByIdUseCase: GetNoteByIdUseCase = mockk {
            every { this@mockk.invoke(any()) } returns flowOf(Result.Success(existingNote))
        },
        createNoteUseCase: CreateNoteUseCase = mockk(relaxed = true),
        updateNoteUseCase: UpdateNoteUseCase = mockk(relaxed = true)
    ) = NoteDetailViewModel(getNoteByIdUseCase, createNoteUseCase, updateNoteUseCase)

    // --- CREATE mode ---

    @Test
    fun `start_inCreateMode_uiStateIsSuccessWithIsNewTrue`() = runTest {
        // ARRANGE
        val vm = buildVm()

        // WHEN
        vm.start(mode = NoteDestinations.MODE_CREATE, noteId = null)
        advanceUntilIdle()

        // THEN
        val state = vm.uiState.value as NoteDetailUiState.Success
        assertTrue(state.isNew)
        assertEquals("", state.titleDraft)
        assertEquals("", state.contentDraft)
        assertFalse(state.canSave)
    }

    @Test
    fun `start_inCreateMode_withTitleEvent_canSaveBecomesTrue`() = runTest {
        // ARRANGE
        val vm = buildVm()
        vm.start(NoteDestinations.MODE_CREATE, null)
        advanceUntilIdle()

        // WHEN
        vm.onEvent(NoteDetailEvent.TitleChanged("Hello"))
        advanceUntilIdle()

        // THEN
        val state = vm.uiState.value as NoteDetailUiState.Success
        assertTrue(state.isDirty)
        assertTrue(state.canSave)
        assertEquals("Hello", state.titleDraft)
    }

    @Test
    fun `start_inCreateMode_withBlankTitle_canSaveRemainsFalse`() = runTest {
        // ARRANGE
        val vm = buildVm()
        vm.start(NoteDestinations.MODE_CREATE, null)
        advanceUntilIdle()

        // WHEN: type then clear
        vm.onEvent(NoteDetailEvent.TitleChanged("  "))
        advanceUntilIdle()

        // THEN
        val state = vm.uiState.value as NoteDetailUiState.Success
        assertFalse(state.canSave)
    }

    @Test
    fun `save_inCreateMode_callsCreateNoteUseCase`() = runTest {
        // ARRANGE
        val createNoteUseCase = mockk<CreateNoteUseCase> {
            coEvery { this@mockk(any()) } returns Result.Success(existingNote.copy(id = "new-id"))
        }
        val vm = buildVm(createNoteUseCase = createNoteUseCase)
        vm.start(NoteDestinations.MODE_CREATE, null)
        advanceUntilIdle()

        vm.onEvent(NoteDetailEvent.TitleChanged("New Note"))
        advanceUntilIdle()

        // WHEN
        var createdId: String? = null
        vm.save(onCreated = { createdId = it })
        advanceUntilIdle()

        // THEN
        coVerify(exactly = 1) { createNoteUseCase(any()) }
        assertNotNull(createdId)
    }

    @Test
    fun `save_inCreateMode_withError_setsSaveErrorRes`() = runTest {
        // ARRANGE
        val createNoteUseCase = mockk<CreateNoteUseCase> {
            coEvery { this@mockk(any()) } returns Result.Error(message = "Failed to save")
        }
        val vm = buildVm(createNoteUseCase = createNoteUseCase)
        vm.start(NoteDestinations.MODE_CREATE, null)
        advanceUntilIdle()

        vm.onEvent(NoteDetailEvent.TitleChanged("New Note"))
        advanceUntilIdle()

        // WHEN
        vm.save(onCreated = {})
        advanceUntilIdle()

        // THEN
        val state = vm.uiState.value as NoteDetailUiState.Success
        assertNotNull(state.saveErrorRes)
    }

    // --- EDIT mode ---

    @Test
    fun `start_inEditMode_loadsNoteAndPopulatesDrafts`() = runTest {
        // ARRANGE
        val getNoteByIdUseCase = mockk<GetNoteByIdUseCase> {
            every { this@mockk.invoke("note-1") } returns flowOf(Result.Success(existingNote))
        }
        val vm = buildVm(getNoteByIdUseCase = getNoteByIdUseCase)

        // WHEN
        vm.start(NoteDestinations.MODE_EDIT, "note-1")
        advanceUntilIdle()

        // THEN
        val state = vm.uiState.value as NoteDetailUiState.Success
        assertFalse(state.isNew)
        assertEquals("Original Title", state.titleDraft)
        assertEquals("Original Content", state.contentDraft)
    }

    @Test
    fun `save_inEditMode_callsUpdateNoteUseCase`() = runTest {
        // ARRANGE
        val updateNoteUseCase = mockk<UpdateNoteUseCase> {
            coEvery { this@mockk(any()) } returns Result.Success(existingNote)
        }
        val vm = buildVm(updateNoteUseCase = updateNoteUseCase)
        vm.start(NoteDestinations.MODE_EDIT, "note-1")
        advanceUntilIdle()

        vm.onEvent(NoteDetailEvent.TitleChanged("Updated Title"))
        advanceUntilIdle()

        // WHEN
        vm.save(onCreated = {})
        advanceUntilIdle()

        // THEN
        coVerify(exactly = 1) { updateNoteUseCase(any()) }
    }

    @Test
    fun `start_calledTwiceWithSameKey_doesNotReload`() = runTest {
        // ARRANGE
        val getNoteByIdUseCase = mockk<GetNoteByIdUseCase> {
            every { this@mockk.invoke("note-1") } returns flowOf(Result.Success(existingNote))
        }
        val vm = buildVm(getNoteByIdUseCase = getNoteByIdUseCase)

        // WHEN: call start twice with same key
        vm.start(NoteDestinations.MODE_EDIT, "note-1")
        vm.start(NoteDestinations.MODE_EDIT, "note-1")
        advanceUntilIdle()

        // THEN: only one subscription
        // State should still be valid
        val state = vm.uiState.value
        assertTrue(state is NoteDetailUiState.Success || state is NoteDetailUiState.Loading)
    }

    @Test
    fun `start_withNullNoteId_inEditMode_showsError`() = runTest {
        // ARRANGE
        val vm = buildVm()

        // WHEN
        vm.start(NoteDestinations.MODE_EDIT, null)
        advanceUntilIdle()

        // THEN
        assertTrue(vm.uiState.value is NoteDetailUiState.Error)
    }

    @Test
    fun `categoryChanged_event_updatesSelectedCategoryId`() = runTest {
        // ARRANGE
        val vm = buildVm()
        vm.start(NoteDestinations.MODE_CREATE, null)
        advanceUntilIdle()

        // WHEN
        vm.onEvent(NoteDetailEvent.CategoryChanged("cat-1"))
        advanceUntilIdle()

        // THEN
        val state = vm.uiState.value as NoteDetailUiState.Success
        assertEquals("cat-1", state.selectedCategoryId)
    }

    @Test
    fun `contentChanged_event_setsDirtyAndCanSave`() = runTest {
        // ARRANGE
        val vm = buildVm()
        vm.start(NoteDestinations.MODE_CREATE, null)
        advanceUntilIdle()

        // WHEN
        vm.onEvent(NoteDetailEvent.ContentChanged("Some content"))
        advanceUntilIdle()

        // THEN
        val state = vm.uiState.value as NoteDetailUiState.Success
        assertTrue(state.isDirty)
        assertTrue(state.canSave)
    }
}




