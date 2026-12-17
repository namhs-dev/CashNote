package com.namhs.cashnote.presentation.widget

import app.cash.turbine.test
import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.usecase.GetBudgetStatusUseCase
import com.namhs.cashnote.domain.usecase.GetMonthlySummaryUseCase
import com.namhs.cashnote.domain.usecase.ObserveCurrentMonthUseCase
import com.namhs.cashnote.domain.usecase.ObserveShouldHideAmountUseCase
import com.namhs.cashnote.testing.FakeAppLockRepository
import com.namhs.cashnote.testing.FakeBudgetRepository
import com.namhs.cashnote.testing.FakeTransactionRepository
import com.namhs.cashnote.testing.VirtualTimeClock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** 거래·예산·앱 잠금이 바뀌면 위젯 값이 바뀌고 위젯을 다시 그린다 (#113) */
class ExpenseWidgetRefresherTest {
    private val december = YearMonth.of(2026, 12)
    private val transactions = FakeTransactionRepository()
    private val budgets = FakeBudgetRepository(mapOf(december to 500_000L))
    private val appLock = FakeAppLockRepository()
    private val updater = FakeUpdater()

    private fun TestScope.stateSource() = ExpenseWidgetStateSource(
        observeCurrentMonth = ObserveCurrentMonthUseCase(
            VirtualTimeClock(
                LocalDateTime.of(2026, 12, 15, 10, 0).atZone(ZoneId.of("Asia/Seoul")),
                testScheduler
            )
        ),
        observeShouldHideAmount = ObserveShouldHideAmountUseCase(appLock),
        getMonthlySummary = GetMonthlySummaryUseCase(transactions),
        getBudgetStatus = GetBudgetStatusUseCase(budgets, transactions)
    )

    @Test
    fun state_followsTransactionsBudgetAndLock() = runTest {
        stateSource().observe().test {
            assertEquals(
                ExpenseWidgetState(december, 0, WidgetBudget.Remaining(500_000)),
                awaitItem()
            )

            transactions.add(transaction(1, 352_000, TransactionType.EXPENSE))
            assertEquals(
                ExpenseWidgetState(december, 352_000, WidgetBudget.Remaining(148_000)),
                awaitItem()
            )

            budgets.setBudget(december, 300_000)
            assertEquals(
                ExpenseWidgetState(december, 352_000, WidgetBudget.Exceeded(52_000)),
                awaitItem()
            )

            appLock.settings.value = AppLockSettings(enabled = true)
            assertEquals(hiddenExpenseWidgetState(december), awaitItem())

            appLock.settings.value = AppLockSettings(enabled = false)
            assertEquals(
                ExpenseWidgetState(december, 352_000, WidgetBudget.Exceeded(52_000)),
                awaitItem()
            )

            // 수입은 위젯에 보이지 않으므로 다시 내지 않는다
            transactions.add(transaction(2, 3_000_000, TransactionType.INCOME))
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun hidden_doesNotChangeWhenAmountsChange() = runTest {
        appLock.settings.value = AppLockSettings(enabled = true)

        stateSource().observe().test {
            assertEquals(hiddenExpenseWidgetState(december), awaitItem())

            transactions.add(transaction(1, 10_000, TransactionType.EXPENSE))
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun refresher_updatesOnChangeOnlyWhenWidgetsExist() = runTest {
        val refresher = ExpenseWidgetRefresher(stateSource(), updater)
        backgroundScope.launch { refresher.run() }
        runCurrent()
        // 앱을 시작할 때 한 번 그린다
        assertEquals(1, updater.updates)

        transactions.add(transaction(1, 10_000, TransactionType.EXPENSE))
        runCurrent()
        assertEquals(2, updater.updates)

        updater.hasWidgets = false
        transactions.add(transaction(2, 20_000, TransactionType.EXPENSE))
        runCurrent()
        assertEquals(2, updater.updates)
    }

    @Test
    fun refresher_keepsRunningAfterUpdateFails() = runTest {
        updater.failNext = true
        val refresher = ExpenseWidgetRefresher(stateSource(), updater)
        backgroundScope.launch { refresher.run() }
        runCurrent()

        transactions.add(transaction(1, 10_000, TransactionType.EXPENSE))
        runCurrent()
        assertEquals(1, updater.updates)
    }

    private class FakeUpdater : ExpenseWidgetUpdater {
        var hasWidgets = true
        var failNext = false
        var updates = 0

        override suspend fun hasWidgets(): Boolean = hasWidgets

        override suspend fun updateAll() {
            if (failNext) {
                failNext = false
                throw IllegalStateException("그리기 실패")
            }
            updates++
        }
    }

    private fun transaction(id: Long, amount: Long, type: TransactionType) = Transaction(
        id = id,
        amount = amount,
        type = type,
        categoryId = 1,
        date = LocalDate.of(2026, 12, 9),
        createdAt = Instant.parse("2026-12-09T03:00:00Z")
    )
}
