package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.RecurringSchedule
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * 반복 거래 내용을 바꾼다 (#104). 켜짐 여부와 마지막 기록일은 바꾸지 않는다.
 *
 * 결제일이나 시작일이 바뀌면, 바뀐 일정으로 오늘보다 앞선 결제일은 소급해 기록하지 않는다.
 * 금액·이름 등만 바뀌면 빠진 결제일은 그대로 다음 실행 때 기록된다.
 */
class UpdateRecurringTransactionUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository,
    private val clock: Clock
) {
    suspend operator fun invoke(recurring: RecurringTransaction) {
        val old = repository.get(recurring.id) ?: return
        val scheduleChanged =
            old.dayOfMonth != recurring.dayOfMonth || old.startDate != recurring.startDate
        if (scheduleChanged) {
            // 내용보다 먼저 표시해, 그 사이에 기록이 돌아도 바뀐 일정으로 소급되지 않게 한다
            RecurringSchedule.latestDueDateBefore(recurring, LocalDate.now(clock))
                ?.let { repository.skipThrough(recurring.id, it) }
        }
        repository.update(recurring)
    }
}
