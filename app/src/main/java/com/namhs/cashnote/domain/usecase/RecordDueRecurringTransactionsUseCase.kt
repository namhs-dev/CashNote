package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.RecurringAmountRequest
import com.namhs.cashnote.domain.model.RecurringDueResult
import com.namhs.cashnote.domain.model.RecurringSchedule
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * 켜진 반복 거래마다 오늘까지 빠진 결제일을 처리한다 (#104).
 *
 * - 금액 고정: 결제일 날짜로 거래를 기록한다. 생성 시각은 기록한 시각이다.
 * - 금액 변동: 거래는 넣지 않고 처리한 것으로 표시하며 입력 대기로 남기고(#187), 금액 입력이 필요한 결제로 돌려준다.
 *
 * 여러 번 실행해도, 동시에 실행돼도 같은 결제일은 한 번만 처리된다.
 */
class RecordDueRecurringTransactionsUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository,
    private val clock: Clock
) {
    suspend operator fun invoke(): RecurringDueResult {
        val today = LocalDate.now(clock)
        val createdAt = clock.instant()
        val recorded = mutableListOf<Transaction>()
        val needsAmount = mutableListOf<RecurringAmountRequest>()
        repository.getEnabled().forEach { recurring ->
            val dueDates = RecurringSchedule.dueDates(recurring, today)
            if (dueDates.isEmpty()) return@forEach
            if (recurring.amountVaries) {
                // 다른 실행이 먼저 처리했으면 false라 같은 결제를 두 번 돌려주지 않는다
                if (repository.markProcessed(recurring, dueDates)) {
                    needsAmount += dueDates.sorted().map { dueDate ->
                        RecurringAmountRequest(recurring.id, dueDate)
                    }
                }
            } else {
                recorded += repository.record(recurring, dueDates, createdAt)
            }
        }
        return RecurringDueResult(recorded = recorded, needsAmount = needsAmount)
    }
}
