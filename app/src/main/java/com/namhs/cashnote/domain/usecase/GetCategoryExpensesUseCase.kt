package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.CategoryExpense
import com.namhs.cashnote.domain.model.PercentRounding
import com.namhs.cashnote.domain.model.StatisticsPeriod
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.repository.CategoryRepository
import com.namhs.cashnote.domain.repository.TransactionRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** [period]의 카테고리별 지출과 비율을 금액이 큰 순서로 구독한다 (#102). 지출이 없으면 빈 리스트 */
class GetCategoryExpensesUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository
) {
    operator fun invoke(period: StatisticsPeriod): Flow<List<CategoryExpense>> = combine(
        transactionRepository.observeCategoryTotals(
            start = period.start,
            endExclusive = period.endExclusive,
            type = TransactionType.EXPENSE
        ),
        categoryRepository.observeCategories()
    ) { totals, categories ->
        val categoryById = categories.associateBy { it.id }
        // 카테고리를 찾은 항목만 남겨, 그 합계를 분모로 써야 비율의 합이 1(100%)이 된다
        val matched = totals.mapNotNull { total ->
            categoryById[total.categoryId]?.let { category -> category to total.amount }
        }
        val sum = matched.sumOf { (_, amount) -> amount }
        if (sum == 0L) return@combine emptyList()
        // 금액이 큰 순서라 나머지가 같으면 금액이 큰 항목이 먼저 1%p를 받는다
        val percents = PercentRounding.largestRemainder(matched.map { (_, amount) -> amount })
        matched.mapIndexed { index, (category, amount) ->
            CategoryExpense(
                category = category,
                amount = amount,
                ratio = amount.toFloat() / sum,
                percent = percents[index]
            )
        }
    }
}
