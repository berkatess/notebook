package com.ba.data.category.remote

import androidx.annotation.Keep

@Keep
data class CategoryRemoteDto(
    val name: String = "",
    val imageUrl: String? = null,
    val colorHex: String? = null,
    val order: Int = 0
)