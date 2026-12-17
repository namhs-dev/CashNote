package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.Notifier
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.LocalDate
import javax.inject.Inject

/**
 * 금액 변동 반복 거래 [recurringId]의 [dueDate] 결제를 사용자가 입력한 [transaction]으로 기록한다 (#187).
 * 저장한 거래의 id를 반환한다.
 *
 * 입력 대기에서 빼고, 그 결제의 금액 입력 알림이 남아 있으면 닫는다.
 * 대기가 이미 없어도(다른 곳에서 처리함) 거래는 저장한다.
 * [dueDate]는 입력 화면을 연 결제일이며, 사용자가 거래 날짜를 바꿔도 이 날짜로 대기를 찾는다.
 */
class RecordRecurringPaymentUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository,
    private val notifier: Notifier
) {
    suspend operator fun invoke(
        transaction: Transaction,
        recurringId: Long,
        dueDate: LocalDate
    ): Long {
        val id = repository.recordPendingPayment(transaction, recurringId, dueDate)
        notifier.cancelRecurringAmountNeeded(recurringId, dueDate)
        return id
    }
}
