package com.ba.domain.category.repository

import com.ba.core.data.FetchStrategy
import com.ba.domain.category.model.Category
import com.ba.core.result.Result
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {

    fun observeCategories(
        strategy: FetchStrategy = FetchStrategy.FAST
    ): Flow<Result<List<Category>>>


    suspend fun getCategories(): Result<List<Category>>

    suspend fun getCategoryById(id: String): Result<Category>

    suspend fun createCategory(
        name: String,
        imageUrl: String? = null,
        colorHex: String? = null,
        order: Int = 0
    ): Result<Category>

    suspend fun updateCategory(
        id: String,
        name: String,
        imageUrl: String?,
        colorHex: String?,
        order: Int
    ): Result<Category>

    suspend fun refreshCategories(): Result<Unit>

    suspend fun deleteCategory(id: String): Result<Unit>
}