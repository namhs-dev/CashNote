package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.LocalDate
import javax.inject.Inject

/**
 * [SkipRecurringPaymentUseCase]로 건너뛴 결제를 입력 대기로 되돌린다 (#187). 스낵바의 실행 취소에 쓴다.
 *
 * 이미 대기에 있으면 그대로 두고, 그사이 반복 거래가 지워졌으면 오류 없이 아무것도 하지 않는다.
 * 닫은 알림은 다시 띄우지 않는다. 대기 목록에서 다시 입력할 수 있다.
 */
class RestoreRecurringPaymentUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository
) {
    suspend operator fun invoke(recurringId: Long, dueDate: LocalDate) {
        repository.restorePendingPayment(recurringId, dueDate)
    }
}
