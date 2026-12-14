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
 * @property expense [month]의 지출 합계. 원 단위. 금액을 숨기면 0
 * @property isAmountHidden 앱 잠금 중이라 금액 대신 "잠금 중"을 보인다. 이때는 금액을 담지 않는다
 */
data class ExpenseWidgetState(
    val month: YearMonth,
    val expense: Long,
    val budget: WidgetBudget,
    val isAmountHidden: Boolean = false
)

/** 앱 잠금 중의 위젯 값. 금액을 읽지 않고 "잠금 중"만 보인다 */
fun hiddenExpenseWidgetState(month: YearMonth): ExpenseWidgetState =
    ExpenseWidgetState(month, expense = 0, budget = WidgetBudget.None, isAmountHidden = true)

/**
 * [month]의 요약과 예산으로 위젯 값을 만든다. 예산이 없으면 [budgetStatus]는 null.
 *
 * 남은 예산은 [budgetStatus]의 spent가 아니라 [summary]의 지출로 센다. 거래가 바뀌면 두 값이 따로 도착해
 * 잠깐 어긋나는데, 지출 한 값으로 세면 위젯에 보이는 지출과 남은 예산이 늘 맞는다
 */
fun expenseWidgetState(
    month: YearMonth,
    summary: MonthlySummary,
    budgetStatus: BudgetStatus?
): ExpenseWidgetState {
    val spent = summary.expense
    val budget = when {
        budgetStatus == null -> WidgetBudget.None
        spent > budgetStatus.budget -> WidgetBudget.Exceeded(spent - budgetStatus.budget)
        else -> WidgetBudget.Remaining(budgetStatus.budget - spent)
    }
    return ExpenseWidgetState(month = month, expense = summary.expense, budget = budget)
}
