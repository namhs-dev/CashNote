package com.namhs.cashnote.presentation.statusnotification

import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.model.NotificationSettings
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
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 다음 날 0시·재부팅·시계 변경·앱 업데이트 때 다시 띄우기 (#261) */
class StatusNotificationReposterTest {
    private val december = YearMonth.of(2026, 12)
    private val transactions = FakeTransactionRepository()
    private val budgets = FakeBudgetRepository(mapOf(december to 500_000L))
    private val appLock = FakeAppLockRepository()
    private val settings = FakeSettingsRepository()
    private val poster = FakePoster()
    private val scheduler = FakeDailyScheduler()

    private fun TestScope.reposter() = StatusNotificationReposter(
        GetNotificationSettingsUseCase(settings),
        ExpenseWidgetStateSource(
            observeCurrentMonth = ObserveCurrentMonthUseCase(
                VirtualTimeClock(
                    LocalDateTime.of(2026, 12, 16, 0, 0).atZone(ZoneId.of("Asia/Seoul")),
                    testScheduler
                )
            ),
            observeShouldHideAmount = ObserveShouldHideAmountUseCase(appLock),
            getMonthlySummary = GetMonthlySummaryUseCase(transactions),
            getBudgetStatus = GetBudgetStatusUseCase(budgets, transactions)
        ),
        poster,
        scheduler
    )

    @Test
    fun on_postsEvenIfDismissed() = runTest {
        settings.notificationSettings.value = NotificationSettings(statusBarEnabled = true)
        poster.dismiss()

        val reposted = reposter().repost()

        assertTrue(reposted)
        assertEquals(
            listOf(ExpenseWidgetState(december, 0, WidgetBudget.Remaining(500_000))),
            poster.posted
        )
        assertTrue(poster.showing)
        // 다음 날 예약은 부른 쪽(Worker)이 한다
        assertTrue(scheduler.calls.isEmpty())
    }

    @Test
    fun locked_postsLocked() = runTest {
        settings.notificationSettings.value = NotificationSettings(statusBarEnabled = true)
        appLock.settings.value = AppLockSettings(enabled = true)

        reposter().repost()

        assertEquals(listOf(hiddenExpenseWidgetState(december)), poster.posted)
    }

    @Test
    fun off_doesNotPostAndCancelsSchedule() = runTest {
        val reposted = reposter().repost()

        assertFalse(reposted)
        assertTrue(poster.posted.isEmpty())
        assertEquals(listOf("cancel"), scheduler.calls)
    }
}
