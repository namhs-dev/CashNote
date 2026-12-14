package com.namhs.cashnote.presentation.widget

import com.namhs.cashnote.domain.model.BudgetStatus
import com.namhs.cashnote.domain.model.MonthlySummary
import java.time.YearMonth

/** 위젯 둘째 줄의 예산 표시 (#113) */
sealed interface WidgetBudget {
    /** 이 달 예산이 없다. 둘째 줄을 비운다 */
    data object None : WidgetBudget

    /** 남은 예산. 예산만큼 딱 썼으면 0이다 */
    data class Remaining(val amount: Long) : WidgetBudget

    /** 예산을 넘은 금액. 0보다 크다 */
    data class Exceeded(val amount: Long) : WidgetBudget
}

/**
 * 홈 화면 위젯이 보여 주는 값 (#113). 위젯은 ViewModel이 없어 이 값을 만든 뒤 그리기만 한다.
 *
 * @property expense [month]의 지출 합계. 원 단위
 */
data class ExpenseWidgetState(val month: YearMonth, val expense: Long, val budget: WidgetBudget)

/** [month]의 요약과 예산으로 위젯 값을 만든다. 예산이 없으면 [budgetStatus]는 null */
fun expenseWidgetState(
    month: YearMonth,
    summary: MonthlySummary,
    budgetStatus: BudgetStatus?
): ExpenseWidgetState {
    val budget = when {
        budgetStatus == null -> WidgetBudget.None

        budgetStatus.spent > budgetStatus.budget ->
            WidgetBudget.Exceeded(budgetStatus.spent - budgetStatus.budget)

        else -> WidgetBudget.Remaining(budgetStatus.budget - budgetStatus.spent)
    }
    return ExpenseWidgetState(month = month, expense = summary.expense, budget = budget)
}
