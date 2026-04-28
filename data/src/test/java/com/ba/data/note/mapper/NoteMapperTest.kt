package com.ba.data.note.mapper

import com.ba.data.note.local.NoteEntity
import com.ba.data.sync.SyncState
import com.ba.domain.note.model.Note
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/**
 * Unit tests for Note <-> NoteEntity mapper functions.
 *
 * Note: toRemoteDto() and NoteRemoteDto.toDomain() are NOT tested here because
 * they depend on com.google.firebase.Timestamp which requires Android runtime.
 * Those are candidates for instrumented tests if needed.
 */
class NoteMapperTest {

    private val now = Instant.ofEpochMilli(1_700_000_000_000L)
    private val later = Instant.ofEpochMilli(1_700_000_100_000L)

    private val note = Note(
        id = "note-1",
        title = "Test Note",
        content = "Test Content",
        categoryId = "cat-1",
        createdAt = now,
        updatedAt = later
    )

    private val entity = NoteEntity(
        id = "note-1",
        ownerId = "user-1",
        title = "Test Note",
        content = "Test Content",
        categoryId = "cat-1",
        createdAtMillis = now.toEpochMilli(),
        updatedAtMillis = later.toEpochMilli(),
        syncState = SyncState.SYNCED
    )

    // ---- Note → NoteEntity ----

    @Test
    fun `toEntity_mapsAllFieldsCorrectly`() {
        // WHEN
        val result = note.toEntity(ownerId = "user-1", syncState = SyncState.SYNCED)

        // THEN
        assertEquals("note-1", result.id)
        assertEquals("user-1", result.ownerId)
        assertEquals("Test Note", result.title)
        assertEquals("Test Content", result.content)
        assertEquals("cat-1", result.categoryId)
        assertEquals(now.toEpochMilli(), result.createdAtMillis)
        assertEquals(later.toEpochMilli(), result.updatedAtMillis)
        assertEquals(SyncState.SYNCED, result.syncState)
    }

    @Test
    fun `toEntity_withNullOwnerAndDefaultSyncState_usesDefaults`() {
        // WHEN
        val result = note.toEntity()

        // THEN
        assertNull(result.ownerId)
        assertEquals(SyncState.PENDING, result.syncState)
    }

    @Test
    fun `toEntity_withNullCategoryId_preservesNull`() {
        // ARRANGE
        val noteNoCategory = note.copy(categoryId = null)

        // WHEN
        val result = noteNoCategory.toEntity()

        // THEN
        assertNull(result.categoryId)
    }

    @Test
    fun `toEntity_timestampsConvertedToMillis`() {
        // WHEN
        val result = note.toEntity()

        // THEN
        assertEquals(now.toEpochMilli(), result.createdAtMillis)
        assertEquals(later.toEpochMilli(), result.updatedAtMillis)
    }

    // ---- NoteEntity → Note ----

    @Test
    fun `toDomain_mapsAllFieldsCorrectly`() {
        // WHEN
        val result = entity.toDomain()

        // THEN
        assertEquals("note-1", result.id)
        assertEquals("Test Note", result.title)
        assertEquals("Test Content", result.content)
        assertEquals("cat-1", result.categoryId)
        assertEquals(now, result.createdAt)
        assertEquals(later, result.updatedAt)
    }

    @Test
    fun `toDomain_ownerIdIsNotExposed`() {
        // Note domain model has no ownerId - verify mapping doesn't fail
        val result = entity.toDomain()
        assertEquals("note-1", result.id)
    }

    @Test
    fun `toDomain_withNullCategoryId_returnsNullCategoryId`() {
        // ARRANGE
        val entityNoCategory = entity.copy(categoryId = null)

        // WHEN
        val result = entityNoCategory.toDomain()

        // THEN
        assertNull(result.categoryId)
    }

    @Test
    fun `toDomain_epochMillisConvertedToInstant`() {
        // ARRANGE
        val epochEntity = entity.copy(createdAtMillis = 0L, updatedAtMillis = 0L)

        // WHEN
        val result = epochEntity.toDomain()

        // THEN
        assertEquals(Instant.EPOCH, result.createdAt)
        assertEquals(Instant.EPOCH, result.updatedAt)
    }

    // ---- Round-trip ----

    @Test
    fun `toEntity_thenToDomain_roundTripsAllDomainFields`() {
        // WHEN
        val roundTripped = note.toEntity(ownerId = "u1").toDomain()

        // THEN
        assertEquals(note.id, roundTripped.id)
        assertEquals(note.title, roundTripped.title)
        assertEquals(note.content, roundTripped.content)
        assertEquals(note.categoryId, roundTripped.categoryId)
        assertEquals(note.createdAt, roundTripped.createdAt)
        assertEquals(note.updatedAt, roundTripped.updatedAt)
    }
}

