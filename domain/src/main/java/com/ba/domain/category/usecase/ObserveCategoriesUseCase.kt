package com.ba.domain.category.usecase

import com.ba.core.data.FetchStrategy
import com.ba.core.result.Result
import com.ba.domain.category.model.Category
import com.ba.domain.category.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveCategoriesUseCase @Inject constructor(
    private val repository: CategoryRepository
) {
    operator fun invoke(
        strategy: FetchStrategy = FetchStrategy.FAST
    ): Flow<Result<List<Category>>> {
        return repository.observeCategories(strategy)
    }
}