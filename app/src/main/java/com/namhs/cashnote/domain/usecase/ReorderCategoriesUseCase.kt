package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.repository.CategoryRepository
import javax.inject.Inject

/**
 * 한 유형(수입/지출)의 카테고리 순서를 저장한다.
 * [orderedIds]는 그 유형의 카테고리 전체를 원하는 순서로 담아야 한다.
 */
class ReorderCategoriesUseCase @Inject constructor(private val repository: CategoryRepository) {
    suspend operator fun invoke(type: TransactionType, orderedIds: List<Long>) =
        repository.reorder(type, orderedIds)
}
