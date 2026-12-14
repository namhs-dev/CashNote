package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.Notifier
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.LocalDate
import javax.inject.Inject

/**
 * 금액 변동 반복 거래 [recurringId]의 [dueDate] 결제를 기록하지 않고 입력 대기에서 뺀다 (#187).
 * 그 결제의 금액 입력 알림이 남아 있으면 닫는다. 대기가 이미 없으면 아무것도 바뀌지 않는다.
 */
class SkipRecurringPaymentUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository,
    private val notifier: Notifier
) {
    suspend operator fun invoke(recurringId: Long, dueDate: LocalDate) {
        repository.skipPendingPayment(recurringId, dueDate)
        notifier.cancelRecurringAmountNeeded(recurringId, dueDate)
    }
}
