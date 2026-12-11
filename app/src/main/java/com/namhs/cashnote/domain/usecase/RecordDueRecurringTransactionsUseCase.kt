package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.RecurringSchedule
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * 켜진 반복 거래마다 오늘까지 빠진 결제일의 거래를 기록하고, 새로 기록한 거래(id 포함)를 반환한다 (#104).
 *
 * 거래 날짜는 결제일, 생성 시각은 기록한 시각이다. 여러 번 실행해도, 동시에 실행돼도 같은 결제일은 한 번만 기록된다.
 */
class RecordDueRecurringTransactionsUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository,
    private val clock: Clock
) {
    suspend operator fun invoke(): List<Transaction> {
        val today = LocalDate.now(clock)
        val createdAt = clock.instant()
        return repository.getEnabled().flatMap { recurring ->
            val dueDates = RecurringSchedule.dueDates(recurring, today)
            if (dueDates.isEmpty()) {
                emptyList()
            } else {
                repository.record(recurring, dueDates, createdAt)
            }
        }
    }
}
