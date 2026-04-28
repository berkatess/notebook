package com.ba.domain.category.repository

import com.ba.core.data.FetchStrategy
import com.ba.core.result.Result
import com.ba.domain.category.model.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

class FakeCategoryRepository : CategoryRepository {

    private val categoriesState = MutableStateFlow<List<Category>>(emptyList())
    private var categoriesResult: Result<List<Category>> = Result.Success(emptyList())

    fun setCategories(list: List<Category>) {
        categoriesState.value = list
        categoriesResult = Result.Success(list)
    }

    fun setError(message: String) {
        categoriesResult = Result.Error(message)
    }

    override fun observeCategories(strategy: FetchStrategy): Flow<Result<List<Category>>> {
        return flowOf(categoriesResult)
    }

    override suspend fun getCategories(): Result<List<Category>> = categoriesResult

    override suspend fun getCategoryById(id: String): Result<Category> {
        val category = categoriesState.value.firstOrNull { it.id == id }
        return if (category != null) Result.Success(category) else Result.Error(message = "Not found")
    }

    override suspend fun createCategory(
        name: String,
        imageUrl: String?,
        colorHex: String?,
        order: Int
    ): Result<Category> {
        val category = Category(id = "fake-${System.nanoTime()}", name = name, imageUrl = imageUrl, colorHex = colorHex, order = order)
        categoriesState.value = categoriesState.value + category
        return Result.Success(category)
    }

    override suspend fun updateCategory(
        id: String,
        name: String,
        imageUrl: String?,
        colorHex: String?,
        order: Int
    ): Result<Category> {
        val existing = categoriesState.value.firstOrNull { it.id == id }
            ?: return Result.Error(message = "Not found")
        val updated = existing.copy(name = name, imageUrl = imageUrl, colorHex = colorHex, order = order)
        categoriesState.value = categoriesState.value.map { if (it.id == id) updated else it }
        return Result.Success(updated)
    }

    override suspend fun refreshCategories(): Result<Unit> = Result.Success(Unit)

    override suspend fun deleteCategory(id: String): Result<Unit> {
        categoriesState.value = categoriesState.value.filterNot { it.id == id }
        return Result.Success(Unit)
    }
}

