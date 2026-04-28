package com.ba.data.category.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ba.data.sync.SyncState

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val ownerId: String?,
    val name: String,
    val imageUrl: String?,
    val colorHex: String?,
    val order: Int,
    val syncState: SyncState = SyncState.PENDING,
    val isDeleted: Boolean = false
)