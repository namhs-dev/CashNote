package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import javax.inject.Inject

/** 반복 거래 하나의 입력 대기 결제 수 (#187). 지우면 함께 지워지므로 삭제 확인 문구에 쓴다 */
class CountRecurringPendingPaymentsUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository
) {
    suspend operator fun invoke(recurringId: Long): Int =
        repository.countPendingPayments(recurringId)
}
