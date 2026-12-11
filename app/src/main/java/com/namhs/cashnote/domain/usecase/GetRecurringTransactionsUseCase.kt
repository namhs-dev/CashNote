package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.RecurringTransactionWithCategory
import com.namhs.cashnote.domain.repository.CategoryRepository
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 반복 거래 목록을 카테고리 정보와 함께 결제일 순서로 구독한다 (#104) */
class GetRecurringTransactionsUseCase @Inject constructor(
    private val recurringRepository: RecurringTransactionRepository,
    private val categoryRepository: CategoryRepository
) {
    operator fun invoke(): Flow<List<RecurringTransactionWithCategory>> = combine(
        recurringRepository.observeAll(),
        categoryRepository.observeCategories()
    ) { recurringList, categories ->
        val categoryById = categories.associateBy { it.id }
        // 두 Flow 갱신 시점이 어긋나 카테고리가 아직 없는 반복 거래는 건너뛴다
        recurringList.mapNotNull { recurring ->
            categoryById[recurring.categoryId]?.let { category ->
                RecurringTransactionWithCategory(recurring, category)
            }
        }
    }
}
