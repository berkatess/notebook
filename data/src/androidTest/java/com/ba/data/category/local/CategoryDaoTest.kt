package com.ba.data.category.local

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
class CategoryDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: CategoryDao

    private fun category(
        id: String,
        name: String = "Category",
        ownerId: String? = null,
        colorHex: String? = null,
        order: Int = 0,
        syncState: SyncState = SyncState.PENDING,
        isDeleted: Boolean = false
    ) = CategoryEntity(
        id = id,
        ownerId = ownerId,
        name = name,
        imageUrl = null,
        colorHex = colorHex,
        order = order,
        syncState = syncState,
        isDeleted = isDeleted
    )

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = db.categoryDao()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun insertCategory_thenGetById_returnsInsertedCategory() = runBlocking {
        // ARRANGE
        val cat = category("c1", name = "Work")
        dao.insertCategory(cat)

        // WHEN
        val result = dao.getCategoryById("c1")

        // THEN
        assertNotNull(result)
        assertEquals("c1", result!!.id)
        assertEquals("Work", result.name)
    }

    @Test
    fun getCategoryById_forNonExistentId_returnsNull() = runBlocking {
        val result = dao.getCategoryById("non-existent")
        assertNull(result)
    }

    @Test
    fun insertCategories_thenGetAll_returnsAllNonDeleted() = runBlocking {
        // ARRANGE
        dao.insertCategories(listOf(
            category("c1"),
            category("c2"),
            category("c3", isDeleted = true)
        ))

        // WHEN
        val results = dao.getCategories()

        // THEN: only non-deleted returned
        assertEquals(2, results.size)
    }

    @Test
    fun updateCategory_changesFieldsInDatabase() = runBlocking {
        // ARRANGE
        dao.insertCategory(category("c1", name = "Old Name"))
        val updated = category("c1", name = "New Name")

        // WHEN
        dao.updateCategory(updated)

        // THEN
        val result = dao.getCategoryById("c1")
        assertEquals("New Name", result!!.name)
    }

    @Test
    fun markDeleted_setsIsDeletedFlag() = runBlocking {
        // ARRANGE
        dao.insertCategory(category("c1"))

        // WHEN
        dao.markDeleted("c1")

        // THEN: getCategories filters isDeleted=0
        val nonDeleted = dao.getCategories()
        assertTrue(nonDeleted.none { it.id == "c1" })

        // getCategoryById does NOT filter isDeleted, so should still find it
        val deletedCategory = dao.getCategoryById("c1")
        assertNotNull(deletedCategory)
        assertTrue(deletedCategory!!.isDeleted)
        assertEquals(SyncState.PENDING_DELETE, deletedCategory.syncState)
    }

    @Test
    fun hardDelete_removesRowCompletely() = runBlocking {
        // ARRANGE
        dao.insertCategory(category("c1"))

        // WHEN
        dao.hardDelete("c1")

        // THEN
        assertNull(dao.getCategoryById("c1"))
    }

    @Test
    fun observeCategories_emitsOnlyNonDeletedInOrder() = runBlocking {
        // ARRANGE
        dao.insertCategories(listOf(
            category("c1", order = 2),
            category("c2", order = 0),
            category("c3", order = 1, isDeleted = true)
        ))

        // WHEN
        val results = dao.observeCategories().first()

        // THEN: non-deleted, ordered by `order` ASC
        assertEquals(2, results.size)
        assertEquals("c2", results[0].id)
        assertEquals("c1", results[1].id)
    }

    @Test
    fun observeCategoriesByOwner_returnsOnlyOwnerCategories() = runBlocking {
        // ARRANGE
        dao.insertCategories(listOf(
            category("c1", ownerId = "user-1"),
            category("c2", ownerId = "user-2"),
            category("c3", ownerId = "user-1")
        ))

        // WHEN
        val results = dao.observeCategoriesByOwner("user-1").first()

        // THEN
        assertEquals(2, results.size)
        assertTrue(results.all { it.ownerId == "user-1" })
    }

    @Test
    fun observeCategoriesByOwner_excludesDeletedCategories() = runBlocking {
        // ARRANGE
        dao.insertCategory(category("c1", ownerId = "user-1"))
        dao.insertCategory(category("c2", ownerId = "user-1", isDeleted = true))

        // WHEN
        val results = dao.observeCategoriesByOwner("user-1").first()

        // THEN
        assertEquals(1, results.size)
        assertEquals("c1", results.first().id)
    }

    @Test
    fun getBySyncState_returnsPendingCategories() = runBlocking {
        // ARRANGE
        dao.insertCategories(listOf(
            category("c1", syncState = SyncState.PENDING),
            category("c2", syncState = SyncState.SYNCED),
            category("c3", syncState = SyncState.PENDING)
        ))

        // WHEN
        val pending = dao.getBySyncState(SyncState.PENDING)

        // THEN
        assertEquals(2, pending.size)
    }

    @Test
    fun reassignGuestCategoriesToUser_updatesOwnerAndSyncState() = runBlocking {
        // ARRANGE: guest categories have ownerId = null
        dao.insertCategories(listOf(
            category("c1", ownerId = null, syncState = SyncState.SYNCED),
            category("c2", ownerId = "user-1", syncState = SyncState.SYNCED)
        ))

        // WHEN
        dao.reassignGuestCategoriesToUser("user-2")

        // THEN: c1 (guest) now belongs to user-2 and is PENDING
        val c1 = dao.getCategoryById("c1")!!
        assertEquals("user-2", c1.ownerId)
        assertEquals(SyncState.PENDING, c1.syncState)

        // c2 unchanged
        val c2 = dao.getCategoryById("c2")!!
        assertEquals("user-1", c2.ownerId)
        assertEquals(SyncState.SYNCED, c2.syncState)
    }
}

