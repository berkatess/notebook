package com.ba.domain.category.usecase

import com.ba.core.result.Result
import com.ba.domain.category.model.Category
import com.ba.domain.category.repository.CategoryRepository
import com.ba.domain.error.CategoryError
import javax.inject.Inject

class CreateCategoryUseCase @Inject constructor(
    private val repository: CategoryRepository
) {
    suspend operator fun invoke(
        name: String,
        imageUrl: String? = null,
        colorHex: String? = null,
        order: Int = 0
    ): Result<Category> {
        if (name.isBlank()) {
            return Result.Error(error = CategoryError.EmptyCategoryName)
        }
        return repository.createCategory(
            name = name.trim(),
            imageUrl = imageUrl,
            colorHex = colorHex,
            order = order
        )
    }
}
