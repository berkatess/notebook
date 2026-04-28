package com.ba.data.category.mapper

import com.ba.data.category.local.CategoryEntity
import com.ba.data.category.remote.CategoryRemoteDto
import com.ba.data.sync.SyncState
import com.ba.domain.category.model.Category

fun Category.toEntity(
    ownerId: String? = null,
    syncState: SyncState = SyncState.SYNCED,
    isDeleted: Boolean = false
): CategoryEntity =
    CategoryEntity(
        id = id,
        ownerId = ownerId,
        name = name,
        imageUrl = imageUrl,
        colorHex = colorHex,
        order = order,
        syncState = syncState,
        isDeleted = isDeleted
    )

fun CategoryEntity.toDomain(): Category =
    Category(
        id = id,
        name = name,
        imageUrl = imageUrl,
        colorHex = colorHex,
        order = order
    )

fun Category.toRemoteDto(): CategoryRemoteDto =
    CategoryRemoteDto(
        name = name,
        imageUrl = imageUrl,
        colorHex = colorHex,
        order = order
    )

fun CategoryRemoteDto.toDomain(id: String): Category =
    Category(
        id = id,
        name = name,
        imageUrl = imageUrl,
        colorHex = colorHex,
        order = order
    )
