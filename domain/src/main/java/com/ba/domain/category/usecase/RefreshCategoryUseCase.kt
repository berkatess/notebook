package com.ba.domain.category.usecase

import com.ba.core.result.Result
import com.ba.domain.category.repository.CategoryRepository
import javax.inject.Inject

class RefreshCategoriesUseCase @Inject constructor(
    private val repository: CategoryRepository
) {
    suspend operator fun invoke(): Result<Unit> = repository.refreshCategories()
}
