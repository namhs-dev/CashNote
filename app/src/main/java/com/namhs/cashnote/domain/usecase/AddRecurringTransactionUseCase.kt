package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.RecurringSchedule
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * 반복 거래를 추가하고 저장된 id를 반환한다 (#104).
 *
 * 등록하기 전 결제일은 소급해 기록하지 않는다. 오늘보다 앞선 가장 최근 결제일까지 처리한 것으로 표시해서 넣는다.
 * 오늘이 결제일이면 오늘 바로 기록된다.
 */
class AddRecurringTransactionUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository,
    private val clock: Clock
) {
    suspend operator fun invoke(recurring: RecurringTransaction): Long {
        val skipped = RecurringSchedule.latestDueDateBefore(recurring, LocalDate.now(clock))
        return repository.add(recurring.copy(lastRecordedDate = skipped))
    }
}
