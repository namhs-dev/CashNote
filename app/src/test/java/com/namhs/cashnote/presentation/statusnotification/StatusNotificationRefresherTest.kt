package com.namhs.cashnote.presentation.statusnotification

import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.usecase.GetBudgetStatusUseCase
import com.namhs.cashnote.domain.usecase.GetMonthlySummaryUseCase
import com.namhs.cashnote.domain.usecase.GetNotificationSettingsUseCase
import com.namhs.cashnote.domain.usecase.ObserveCurrentMonthUseCase
import com.namhs.cashnote.domain.usecase.ObserveShouldHideAmountUseCase
import com.namhs.cashnote.presentation.widget.ExpenseWidgetState
import com.namhs.cashnote.presentation.widget.ExpenseWidgetStateSource
import com.namhs.cashnote.presentation.widget.WidgetBudget
import com.namhs.cashnote.presentation.widget.hiddenExpenseWidgetState
import com.namhs.cashnote.testing.FakeAppLockRepository
import com.namhs.cashnote.testing.FakeBudgetRepository
import com.namhs.cashnote.testing.FakeSettingsRepository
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 알림창 지출 요약을 고칠지, 다시 띄울지, 그냥 둘지 (#261) */
class StatusNotificationRefresherTest {
    private val december = YearMonth.of(2026, 12)
    private val transactions = FakeTransactionRepository()
    private val budgets = FakeBudgetRepository(mapOf(december to 500_000L))
    private val appLock = FakeAppLockRepository()
    private val settings = FakeSettingsRepository()
    private val poster = FakePoster()
    private val scheduler = FakeDailyScheduler()

    private fun TestScope.startRefresher() {
        val stateSource = ExpenseWidgetStateSource(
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
        val refresher = StatusNotificationRefresher(
            GetNotificationSettingsUseCase(settings),
            stateSource,
            poster,
            scheduler
        )
        backgroundScope.launch { refresher.run() }
        runCurrent()
    }

    private suspend fun TestScope.setEnabled(enabled: Boolean) {
        settings.setStatusBarEnabled(enabled)
        runCurrent()
    }

    private suspend fun TestScope.addExpense(id: Long, amount: Long) {
        transactions.add(transaction(id, amount, TransactionType.EXPENSE))
        runCurrent()
    }

    // 켜기·끄기

    @Test
    fun off_atStart_doesNotPost() = runTest {
        startRefresher()

        assertTrue(poster.posted.isEmpty())
        assertFalse(poster.showing)
    }

    @Test
    fun turnedOn_postsRightAway() = runTest {
        startRefresher()

        setEnabled(true)

        assertEquals(listOf(state(0, 500_000)), poster.posted)
        assertTrue(poster.showing)
    }

    @Test
    fun turnedOff_cancels() = runTest {
        startRefresher()
        setEnabled(true)

        setEnabled(false)

        assertFalse(poster.showing)
        // 꺼진 동안에는 지출이 늘어도 띄우지 않는다
        addExpense(1, 10_000)
        assertEquals(1, poster.posted.size)
        assertFalse(poster.showing)
    }

    @Test
    fun otherNotificationSettings_doNotRepost() = runTest {
        startRefresher()
        setEnabled(true)
        poster.dismiss()

        settings.setReminderEnabled(true)
        runCurrent()

        assertEquals(1, poster.posted.size)
        assertFalse(poster.showing)
    }

    // 프로세스 시작

    @Test
    fun processStart_whileOnAndShowing_updatesContent() = runTest {
        settings.notificationSettings.value = NotificationSettings(statusBarEnabled = true)
        poster.showing = true

        startRefresher()

        assertEquals(listOf(state(0, 500_000)), poster.posted)
    }

    @Test
    fun processStart_whileOnButDismissed_doesNotRevive() = runTest {
        settings.notificationSettings.value = NotificationSettings(statusBarEnabled = true)

        startRefresher()

        assertTrue(poster.posted.isEmpty())
        assertFalse(poster.showing)
    }

    // 떠 있을 때

    @Test
    fun showing_updatesOnTransactionAndBudgetChange() = runTest {
        startRefresher()
        setEnabled(true)

        addExpense(1, 352_000)
        budgets.setBudget(december, 300_000)
        runCurrent()

        assertEquals(
            listOf(
                state(0, 500_000),
                state(352_000, 148_000),
                ExpenseWidgetState(december, 352_000, WidgetBudget.Exceeded(52_000))
            ),
            poster.posted
        )
    }

    // 지운 뒤

    @Test
    fun dismissed_expenseIncreased_postsAgain() = runTest {
        startRefresher()
        setEnabled(true)
        poster.dismiss()

        addExpense(1, 10_000)

        assertEquals(state(10_000, 490_000), poster.posted.last())
        assertTrue(poster.showing)
    }

    @Test
    fun dismissed_expenseDecreasedOrBudgetChanged_staysDismissed() = runTest {
        startRefresher()
        addExpense(1, 10_000)
        setEnabled(true)
        poster.dismiss()

        transactions.delete(transaction(1, 10_000, TransactionType.EXPENSE))
        runCurrent()
        budgets.setBudget(december, 300_000)
        runCurrent()

        assertEquals(1, poster.posted.size)
        assertFalse(poster.showing)
    }

    @Test
    fun dismissed_incomeAdded_staysDismissed() = runTest {
        startRefresher()
        setEnabled(true)
        poster.dismiss()

        transactions.add(transaction(1, 3_000_000, TransactionType.INCOME))
        runCurrent()

        assertEquals(1, poster.posted.size)
        assertFalse(poster.showing)
    }

    // 앱 잠금

    @Test
    fun lockToggled_whileShowing_switchesBetweenLockedAndAmounts() = runTest {
        startRefresher()
        addExpense(1, 10_000)
        setEnabled(true)

        appLock.settings.value = AppLockSettings(enabled = true)
        runCurrent()
        appLock.settings.value = AppLockSettings(enabled = false)
        runCurrent()

        assertEquals(
            listOf(
                state(10_000, 490_000),
                hiddenExpenseWidgetState(december),
                state(10_000, 490_000)
            ),
            poster.posted
        )
    }

    @Test
    fun lockToggled_whileDismissed_staysDismissed() = runTest {
        startRefresher()
        setEnabled(true)
        poster.dismiss()

        appLock.settings.value = AppLockSettings(enabled = true)
        runCurrent()
        appLock.settings.value = AppLockSettings(enabled = false)
        runCurrent()

        assertEquals(1, poster.posted.size)
        assertFalse(poster.showing)
    }

    @Test
    fun locked_expenseAdded_doesNothing() = runTest {
        appLock.settings.value = AppLockSettings(enabled = true)
        startRefresher()
        setEnabled(true)
        assertEquals(listOf(hiddenExpenseWidgetState(december)), poster.posted)
        poster.dismiss()

        // 잠금 중에는 금액을 구독하지 않아 지출이 늘어도 다시 띄우지 않는다
        addExpense(1, 10_000)

        assertEquals(1, poster.posted.size)
        assertFalse(poster.showing)
    }

    @Test
    fun unlockedAfterExpenseWhileLocked_doesNotRepostDismissed() = runTest {
        startRefresher()
        setEnabled(true)
        appLock.settings.value = AppLockSettings(enabled = true)
        runCurrent()
        poster.dismiss()
        addExpense(1, 10_000)

        // 잠금을 푼 것은 지출이 늘어난 것으로 보지 않는다
        appLock.settings.value = AppLockSettings(enabled = false)
        runCurrent()

        assertEquals(2, poster.posted.size)
        assertFalse(poster.showing)
    }

    @Test
    fun postFailure_keepsRunning() = runTest {
        startRefresher()
        poster.failNext = true
        setEnabled(true)

        addExpense(1, 10_000)

        assertEquals(listOf(state(10_000, 490_000)), poster.posted)
    }

    // 다음 날 예약 (3단계)

    @Test
    fun processStart_whileOff_cancelsSchedule() = runTest {
        startRefresher()

        assertEquals(listOf("cancel"), scheduler.calls)
    }

    @Test
    fun processStart_whileOn_keepsExistingSchedule() = runTest {
        settings.notificationSettings.value = NotificationSettings(statusBarEnabled = true)

        startRefresher()

        assertEquals(listOf("ensureScheduled"), scheduler.calls)
    }

    @Test
    fun toggled_schedulesAndCancels_onlyWhenSwitchChanges() = runTest {
        startRefresher()
        scheduler.calls.clear()

        setEnabled(true)
        addExpense(1, 10_000)
        setEnabled(false)

        assertEquals(listOf("ensureScheduled", "cancel"), scheduler.calls)
    }

    private fun state(expense: Long, remaining: Long) =
        ExpenseWidgetState(december, expense, WidgetBudget.Remaining(remaining))

    private fun transaction(id: Long, amount: Long, type: TransactionType) = Transaction(
        id = id,
        amount = amount,
        type = type,
        categoryId = 1,
        date = LocalDate.of(2026, 12, 9),
        createdAt = Instant.parse("2026-12-09T03:00:00Z")
    )
}
