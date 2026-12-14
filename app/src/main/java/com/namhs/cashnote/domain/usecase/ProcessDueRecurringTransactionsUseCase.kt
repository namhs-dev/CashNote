package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.RecurringDueResult
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.repository.Notifier
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.Clock
import java.time.YearMonth
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * 결제일이 된 반복 거래를 처리하고 알린다 (#104). 매일 도는 작업과 앱 시작 때 부른다.
 *
 * - 금액 고정: 기록한 거래를 알리고, 이번 달 지출을 기록했으면 예산 알림도 확인한다.
 * - 금액 변동: 결제마다 금액 입력 알림을 보낸다.
 *
 * 같은 결제일은 [RecordDueRecurringTransactionsUseCase]가 한 번만 처리하므로 알림도 한 번만 간다.
 */
class ProcessDueRecurringTransactionsUseCase @Inject constructor(
    private val recordDue: RecordDueRecurringTransactionsUseCase,
    private val repository: RecurringTransactionRepository,
    private val notifier: Notifier,
    private val checkBudgetAlert: CheckBudgetAlertUseCase,
    private val shouldHideAmount: ShouldHideNotificationAmountUseCase,
    private val clock: Clock
) {
    suspend operator fun invoke(): RecurringDueResult {
        val result = recordDue()

        if (result.recorded.isNotEmpty()) {
            notifier.showRecurringRecorded(result.recorded, shouldHideAmount())
            val thisMonth = YearMonth.now(clock)
            val spentThisMonth = result.recorded.any {
                it.type == TransactionType.EXPENSE && YearMonth.from(it.date) == thisMonth
            }
            if (spentThisMonth) checkBudgetAlertQuietly(thisMonth)
        }

        result.needsAmount.forEach { request ->
            // 처리한 사이에 지워졌으면 알릴 내용이 없으므로 건너뛴다
            val recurring = repository.get(request.recurringId) ?: return@forEach
            notifier.showRecurringAmountNeeded(recurring, request.dueDate)
        }
        return result
    }

    // 기록은 이미 끝났으므로 예산 알림 확인이 실패해도 처리 실패로 보지 않는다
    private suspend fun checkBudgetAlertQuietly(month: YearMonth) {
        try {
            checkBudgetAlert(month)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 다음 거래를 저장할 때 다시 확인한다
        }
    }
}
