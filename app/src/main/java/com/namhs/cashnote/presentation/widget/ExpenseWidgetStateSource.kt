package com.namhs.cashnote.presentation.widget

import com.namhs.cashnote.domain.usecase.GetBudgetStatusUseCase
import com.namhs.cashnote.domain.usecase.GetMonthlySummaryUseCase
import com.namhs.cashnote.domain.usecase.ObserveCurrentMonthUseCase
import com.namhs.cashnote.domain.usecase.ObserveShouldHideAmountUseCase
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * 위젯이 보여 줄 값을 구독한다 (#113). 위젯 화면과 [ExpenseWidgetRefresher]가 같은 값을 쓴다.
 *
 * 이번 달이 바뀌거나, 앱 잠금이 켜지고 꺼지거나, 이번 달 거래·예산이 바뀌면 새 값을 낸다.
 * 잠금 중에는 금액을 구독하지 않는다
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseWidgetStateSource @Inject constructor(
    private val observeCurrentMonth: ObserveCurrentMonthUseCase,
    private val observeShouldHideAmount: ObserveShouldHideAmountUseCase,
    private val getMonthlySummary: GetMonthlySummaryUseCase,
    private val getBudgetStatus: GetBudgetStatusUseCase
) {
    fun observe(): Flow<ExpenseWidgetState> = observeCurrentMonth()
        .flatMapLatest { month ->
            observeShouldHideAmount().flatMapLatest { hide ->
                if (hide) {
                    flowOf(hiddenExpenseWidgetState(month))
                } else {
                    combine(getMonthlySummary(month), getBudgetStatus(month)) { summary, budget ->
                        expenseWidgetState(month, summary, budget)
                    }
                }
            }
        }
        .distinctUntilChanged()
}
