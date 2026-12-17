package com.namhs.cashnote.presentation.widget

import com.namhs.cashnote.domain.model.BudgetStatus
import com.namhs.cashnote.domain.model.MonthlySummary
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

/** 위젯에 보여 줄 지출·남은 예산 (#113) */
class ExpenseWidgetStateTest {
    private val december = YearMonth.of(2026, 12)

    private fun state(expense: Long, budget: Long?) = expenseWidgetState(
        month = december,
        summary = MonthlySummary(income = 1_000_000, expense = expense),
        budgetStatus = budget?.let { BudgetStatus(budget = it, spent = expense) }
    )

    @Test
    fun noBudget_showsExpenseOnly() {
        assertEquals(
            ExpenseWidgetState(december, 352_000, WidgetBudget.None),
            state(expense = 352_000, budget = null)
        )
    }

    @Test
    fun underBudget_showsRemaining() {
        assertEquals(WidgetBudget.Remaining(148_000), state(352_000, 500_000).budget)
    }

    @Test
    fun exactlyBudget_remainingZero() {
        assertEquals(WidgetBudget.Remaining(0), state(500_000, 500_000).budget)
    }

    @Test
    fun overBudget_showsExceeded() {
        assertEquals(WidgetBudget.Exceeded(12_000), state(512_000, 500_000).budget)
    }

    @Test
    fun noExpense_fullBudgetRemains() {
        val state = state(expense = 0, budget = 500_000)

        assertEquals(0L, state.expense)
        assertEquals(WidgetBudget.Remaining(500_000), state.budget)
    }

    @Test
    fun incomeIsNotCountedAsExpense() {
        assertEquals(352_000L, state(352_000, null).expense)
        assertEquals(false, state(352_000, null).isAmountHidden)
    }

    @Test
    fun budgetSpentNotYetUpdated_usesSummaryExpense() {
        // 거래가 추가돼 요약은 바뀌었지만 예산 쪽 spent는 아직 옛 값인 순간
        val state = expenseWidgetState(
            month = december,
            summary = MonthlySummary(income = 0, expense = 352_000),
            budgetStatus = BudgetStatus(budget = 500_000, spent = 0)
        )

        assertEquals(WidgetBudget.Remaining(148_000), state.budget)
    }

    @Test
    fun hidden_carriesNoAmount() {
        val state = hiddenExpenseWidgetState(YearMonth.of(2026, 12))

        assertEquals(true, state.isAmountHidden)
        assertEquals(0L, state.expense)
        assertEquals(WidgetBudget.None, state.budget)
    }
}
