package com.ba.domain.category.usecase

import com.ba.core.result.Result
import com.ba.core.usecase.BaseUseCase
import com.ba.domain.category.model.Category
import com.ba.domain.category.repository.CategoryRepository
import com.ba.domain.error.CategoryError

class GetCategoryByIdUseCase(
    private val repository: CategoryRepository
) : BaseUseCase<String, Category>() {

    override suspend fun execute(params: String): Result<Category> {
        if (params.isBlank()) {
           return Result.Error(error = CategoryError.EmptyCategoryName)
        }
        return repository.getCategoryById(params)
    }
}