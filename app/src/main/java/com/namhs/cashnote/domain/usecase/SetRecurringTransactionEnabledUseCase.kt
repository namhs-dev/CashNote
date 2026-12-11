package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.RecurringSchedule
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * 반복 거래를 켜거나 끈다 (#104).
 *
 * 켤 때는 꺼져 있던 동안의 결제일을 소급해 기록하지 않는다. 오늘이 결제일이면 오늘 바로 기록된다.
 */
class SetRecurringTransactionEnabledUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository,
    private val clock: Clock
) {
    suspend operator fun invoke(id: Long, enabled: Boolean) {
        if (enabled) {
            val recurring = repository.get(id) ?: return
            // 켜기 전에 표시해, 켠 직후 기록이 돌아도 꺼져 있던 달이 기록되지 않게 한다
            RecurringSchedule.latestDueDateBefore(recurring, LocalDate.now(clock))
                ?.let { repository.skipThrough(id, it) }
        }
        repository.setEnabled(id, enabled)
    }
}
