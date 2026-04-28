package com.ba.data.note.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ba.data.db.AppDatabase
import com.ba.data.sync.SyncState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoteDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: NoteDao

    private fun note(
        id: String,
        title: String = "Title",
        content: String = "Content",
        ownerId: String? = null,
        categoryId: String? = null,
        syncState: SyncState = SyncState.PENDING,
        isDeleted: Boolean = false
    ) = NoteEntity(
        id = id,
        ownerId = ownerId,
        title = title,
        content = content,
        categoryId = categoryId,
        createdAtMillis = System.currentTimeMillis(),
        updatedAtMillis = System.currentTimeMillis(),
        syncState = syncState,
        isDeleted = isDeleted
    )

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = db.noteDao()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun insertNote_thenGetById_returnsInsertedNote() = runBlocking {
        // ARRANGE
        val n = note("n1", title = "Shopping List")
        dao.insertNote(n)

        // WHEN
        val result = dao.getNoteById("n1")

        // THEN
        assertNotNull(result)
        assertEquals("n1", result!!.id)
        assertEquals("Shopping List", result.title)
    }

    @Test
    fun getNoteById_forNonExistentId_returnsNull() = runBlocking {
        val result = dao.getNoteById("non-existent")
        assertNull(result)
    }

    @Test
    fun insertNotes_thenGetAll_returnsAllNotes() = runBlocking {
        // ARRANGE
        dao.insertNotes(listOf(note("n1"), note("n2"), note("n3")))

        // WHEN
        val results = dao.getNotes()

        // THEN
        assertEquals(3, results.size)
    }

    @Test
    fun updateNote_changesFieldsInDatabase() = runBlocking {
        // ARRANGE
        dao.insertNote(note("n1", title = "Old Title"))
        val updated = note("n1", title = "New Title")

        // WHEN
        dao.updateNote(updated)

        // THEN
        val result = dao.getNoteById("n1")
        assertEquals("New Title", result!!.title)
    }

    @Test
    fun deleteNote_removesNoteFromDatabase() = runBlocking {
        // ARRANGE
        dao.insertNote(note("n1"))

        // WHEN
        dao.deleteNote("n1")

        // THEN
        assertNull(dao.getNoteById("n1"))
    }

    @Test
    fun markDeleted_setsIsDeletedFlag() = runBlocking {
        // ARRANGE
        dao.insertNote(note("n1"))

        // WHEN
        dao.markDeleted("n1")

        // THEN: getNoteById filters isDeleted=0, so returns null
        val result = dao.getNoteById("n1")
        assertNull(result)

        // But getNotes() returns all regardless of isDeleted
        val allNotes = dao.getNotes()
        val deletedNote = allNotes.firstOrNull { it.id == "n1" }
        assertNotNull(deletedNote)
        assertTrue(deletedNote!!.isDeleted)
        assertEquals(SyncState.PENDING_DELETE, deletedNote.syncState)
    }

    @Test
    fun hardDelete_removesRowCompletely() = runBlocking {
        // ARRANGE
        dao.insertNote(note("n1"))

        // WHEN
        dao.hardDelete("n1")

        // THEN
        assertEquals(0, dao.getNotes().size)
    }

    @Test
    fun getNotesByCategory_returnsOnlyMatchingNotes() = runBlocking {
        // ARRANGE
        dao.insertNotes(listOf(
            note("n1", categoryId = "cat-1"),
            note("n2", categoryId = "cat-2"),
            note("n3", categoryId = "cat-1")
        ))

        // WHEN
        val results = dao.getNotesByCategory("cat-1")

        // THEN
        assertEquals(2, results.size)
        assertTrue(results.all { it.categoryId == "cat-1" })
    }

    @Test
    fun observeNotesByOwner_returnsOnlyOwnerNotes() = runBlocking {
        // ARRANGE
        dao.insertNotes(listOf(
            note("n1", ownerId = "user-1"),
            note("n2", ownerId = "user-2"),
            note("n3", ownerId = "user-1")
        ))

        // WHEN
        val results = dao.observeNotesByOwner("user-1").first()

        // THEN
        assertEquals(2, results.size)
        assertTrue(results.all { it.ownerId == "user-1" })
    }

    @Test
    fun observeNotesByOwner_excludesDeletedNotes() = runBlocking {
        // ARRANGE
        dao.insertNote(note("n1", ownerId = "user-1"))
        dao.insertNote(note("n2", ownerId = "user-1", isDeleted = true))

        // WHEN
        val results = dao.observeNotesByOwner("user-1").first()

        // THEN
        assertEquals(1, results.size)
        assertEquals("n1", results.first().id)
    }

    @Test
    fun getNotesBySyncState_returnsPendingNotes() = runBlocking {
        // ARRANGE
        dao.insertNote(note("n1", syncState = SyncState.PENDING))
        dao.insertNote(note("n2", syncState = SyncState.SYNCED))
        dao.insertNote(note("n3", syncState = SyncState.PENDING))

        // WHEN
        val pending = dao.getNotesBySyncState(SyncState.PENDING)

        // THEN
        assertEquals(2, pending.size)
        assertTrue(pending.all { it.syncState == SyncState.PENDING })
    }

    @Test
    fun updateSyncState_changesSyncStateForNote() = runBlocking {
        // ARRANGE
        dao.insertNote(note("n1", syncState = SyncState.PENDING))

        // WHEN
        dao.updateSyncState("n1", SyncState.SYNCED)

        // THEN
        val allNotes = dao.getNotes()
        val n1 = allNotes.first { it.id == "n1" }
        assertEquals(SyncState.SYNCED, n1.syncState)
    }

    @Test
    fun countNotesByOwner_returnsCorrectCount() = runBlocking {
        // ARRANGE
        dao.insertNotes(listOf(
            note("n1", ownerId = "user-1"),
            note("n2", ownerId = "user-1"),
            note("n3", ownerId = "user-2")
        ))

        // WHEN + THEN
        assertEquals(2, dao.countNotesByOwner("user-1"))
        assertEquals(1, dao.countNotesByOwner("user-2"))
    }

    @Test
    fun reassignGuestNotesToUser_updatesOwnerAndSyncState() = runBlocking {
        // ARRANGE: guest notes have ownerId = null
        dao.insertNotes(listOf(
            note("n1", ownerId = null, syncState = SyncState.SYNCED),
            note("n2", ownerId = "user-1", syncState = SyncState.SYNCED)
        ))

        // WHEN
        dao.reassignGuestNotesToUser("user-2")

        // THEN: guest note n1 now belongs to user-2 and is PENDING
        val allNotes = dao.getNotes()
        val n1 = allNotes.first { it.id == "n1" }
        assertEquals("user-2", n1.ownerId)
        assertEquals(SyncState.PENDING, n1.syncState)

        // n2 is unchanged
        val n2 = allNotes.first { it.id == "n2" }
        assertEquals("user-1", n2.ownerId)
        assertEquals(SyncState.SYNCED, n2.syncState)
    }
}

