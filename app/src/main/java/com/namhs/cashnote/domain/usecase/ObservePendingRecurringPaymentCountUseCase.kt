package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** 금액 입력을 기다리는 결제 수를 구독한다 (#187). 0이면 홈 카드를 보이지 않는다 */
class ObservePendingRecurringPaymentCountUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository
) {
    operator fun invoke(): Flow<Int> = repository.observePendingPaymentCount()
}
