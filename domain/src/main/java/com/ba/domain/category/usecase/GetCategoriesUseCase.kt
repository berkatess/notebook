package com.ba.domain.category.usecase

import com.ba.core.result.Result
import com.ba.core.usecase.BaseUseCase
import com.ba.domain.category.model.Category
import com.ba.domain.category.repository.CategoryRepository

class GetCategoriesUseCase(
    private val repository: CategoryRepository
) : BaseUseCase<Unit, List<Category>>() {

    override suspend fun execute(params: Unit): Result<List<Category>> {
        return repository.getCategories()
    }
}