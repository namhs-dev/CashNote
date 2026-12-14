package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.PendingRecurringPaymentWithCategory
import com.namhs.cashnote.domain.repository.CategoryRepository
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * 금액 입력을 기다리는 결제 목록을 카테고리 정보와 함께 결제일이 오래된 순서로 구독한다 (#187).
 * 반복 거래 이름·예상 금액은 [PendingRecurringPaymentWithCategory.payment]의 반복 거래에 있다
 */
class GetPendingRecurringPaymentsUseCase @Inject constructor(
    private val recurringRepository: RecurringTransactionRepository,
    private val categoryRepository: CategoryRepository
) {
    operator fun invoke(): Flow<List<PendingRecurringPaymentWithCategory>> = combine(
        recurringRepository.observePendingPayments(),
        categoryRepository.observeCategories()
    ) { payments, categories ->
        val categoryById = categories.associateBy { it.id }
        // 두 Flow 갱신 시점이 어긋나 카테고리가 아직 없는 결제는 건너뛴다 (반복 거래 목록과 같음)
        payments.mapNotNull { payment ->
            categoryById[payment.recurring.categoryId]?.let { category ->
                PendingRecurringPaymentWithCategory(payment, category)
            }
        }
    }
}
