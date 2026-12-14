package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.model.BudgetLevel
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.testing.FakeAppLockRepository
import com.namhs.cashnote.testing.FakeBudgetRepository
import com.namhs.cashnote.testing.FakeNotifier
import com.namhs.cashnote.testing.FakeRecurringTransactionRepository
import com.namhs.cashnote.testing.FakeSettingsRepository
import com.namhs.cashnote.testing.FakeTransactionRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessDueRecurringTransactionsUseCaseTest {
    /** 2026-12-11 10:00 (Asia/Seoul) */
    private val clock = Clock.fixed(Instant.parse("2026-12-11T01:00:00Z"), ZoneId.of("Asia/Seoul"))
    private val december = YearMonth.of(2026, 12)

    private val recurringRepository = FakeRecurringTransactionRepository()
    private val notifier = FakeNotifier()

    // 예산 알림 확인이 불렸는지 보려고, 12월 예산의 80%를 이미 쓴 상태로 둔다
    private val settingsRepository = FakeSettingsRepository().apply {
        notificationSettings.value = NotificationSettings(budgetAlertEnabled = true)
    }
    private val budgetRepository = FakeBudgetRepository(mapOf(december to 100_000L))
    private val transactionRepository = FakeTransactionRepository(
        listOf(
            Transaction(
                id = 1,
                amount = 80_000,
                type = TransactionType.EXPENSE,
                categoryId = 1,
                date = LocalDate.of(2026, 12, 1),
                createdAt = Instant.parse("2026-12-01T00:00:00Z")
            )
        )
    )

    private val appLockRepository = FakeAppLockRepository()
    private val shouldHideAmount =
        ShouldHideAmountUseCase(ObserveShouldHideAmountUseCase(appLockRepository))

    private val process = ProcessDueRecurringTransactionsUseCase(
        recordDue = RecordDueRecurringTransactionsUseCase(recurringRepository, clock),
        repository = recurringRepository,
        notifier = notifier,
        checkBudgetAlert = CheckBudgetAlertUseCase(
            settingsRepository,
            GetBudgetStatusUseCase(budgetRepository, transactionRepository),
            notifier,
            shouldHideAmount
        ),
        shouldHideAmount = shouldHideAmount,
        clock = clock
    )

    private fun recurring(
        id: Long,
        name: String,
        dayOfMonth: Int,
        lastRecordedDate: LocalDate?,
        type: TransactionType = TransactionType.EXPENSE,
        amountVaries: Boolean = false
    ) = RecurringTransaction(
        id = id,
        name = name,
        amount = 50_000,
        type = type,
        categoryId = 4,
        paymentMethod = PaymentMethod.BANK_TRANSFER,
        dayOfMonth = dayOfMonth,
        startDate = LocalDate.of(2026, 1, 1),
        lastRecordedDate = lastRecordedDate,
        amountVaries = amountVaries
    )

    private fun stored(vararg items: RecurringTransaction) {
        recurringRepository.items.value = items.toList()
    }

    @Test
    fun nothingDue_sendsNothing() = runTest {
        stored(recurring(1, "월세", 25, lastRecordedDate = LocalDate.of(2026, 11, 25)))

        process()

        assertTrue(notifier.recurringRecorded.isEmpty())
        assertTrue(notifier.recurringAmountNeeded.isEmpty())
        assertTrue(notifier.budgetAlerts.isEmpty())
    }

    @Test
    fun oneRecorded_sendsOneNotificationWithIt() = runTest {
        stored(recurring(1, "통신비", 5, lastRecordedDate = LocalDate.of(2026, 11, 5)))

        process()

        val sent = notifier.recurringRecorded.single()
        assertEquals(listOf("통신비"), sent.map { it.memo })
        assertEquals(LocalDate.of(2026, 12, 5), sent.single().date)
    }

    @Test
    fun manyRecorded_sendsOneGroupedNotification() = runTest {
        stored(
            recurring(1, "통신비", 5, lastRecordedDate = LocalDate.of(2026, 10, 5)),
            recurring(2, "월세", 10, lastRecordedDate = LocalDate.of(2026, 11, 10))
        )

        process()

        // 통신비 11·12월, 월세 12월을 한 알림으로 묶는다
        assertEquals(3, notifier.recurringRecorded.single().size)
    }

    @Test
    fun amountVaries_sendsOneNotificationPerDueDate() = runTest {
        stored(
            recurring(
                1,
                "가스비",
                5,
                lastRecordedDate = LocalDate.of(2026, 10, 5),
                amountVaries = true
            )
        )

        process()

        assertTrue(notifier.recurringRecorded.isEmpty())
        assertEquals(
            listOf(LocalDate.of(2026, 11, 5), LocalDate.of(2026, 12, 5)),
            notifier.recurringAmountNeeded.map { it.second }
        )
        assertTrue(notifier.recurringAmountNeeded.all { it.first.name == "가스비" })
    }

    @Test
    fun runTwice_notifiesOnlyOnce() = runTest {
        stored(
            recurring(1, "통신비", 5, lastRecordedDate = LocalDate.of(2026, 11, 5)),
            recurring(
                2,
                "가스비",
                10,
                lastRecordedDate = LocalDate.of(2026, 11, 10),
                amountVaries = true
            )
        )

        process()
        process()

        assertEquals(1, notifier.recurringRecorded.size)
        assertEquals(1, notifier.recurringAmountNeeded.size)
    }

    @Test
    fun expenseRecordedThisMonth_checksBudgetAlert() = runTest {
        stored(recurring(1, "통신비", 5, lastRecordedDate = LocalDate.of(2026, 11, 5)))

        process()

        assertEquals(BudgetLevel.WARNING, notifier.budgetAlerts.single().first)
    }

    @Test
    fun onlyIncomeRecorded_doesNotCheckBudgetAlert() = runTest {
        stored(
            recurring(
                1,
                "급여",
                5,
                lastRecordedDate = LocalDate.of(2026, 11, 5),
                type = TransactionType.INCOME
            )
        )

        process()

        assertEquals(1, notifier.recurringRecorded.size)
        assertTrue(notifier.budgetAlerts.isEmpty())
    }

    @Test
    fun onlyPastMonthRecorded_doesNotCheckBudgetAlert() = runTest {
        // 25일 결제는 12월에는 아직이고, 빠진 11월 25일만 기록된다
        stored(recurring(1, "월세", 25, lastRecordedDate = LocalDate.of(2026, 10, 25)))

        process()

        assertEquals(LocalDate.of(2026, 11, 25), notifier.recurringRecorded.single().single().date)
        assertTrue(notifier.budgetAlerts.isEmpty())
    }

    // 앱 잠금 중 금액 숨기기 (#206)

    @Test
    fun appLockOff_recordedShowsAmount() = runTest {
        stored(recurring(1, "통신비", 5, lastRecordedDate = LocalDate.of(2026, 11, 5)))

        process()

        assertEquals(listOf(false), notifier.recurringRecordedHideAmount)
    }

    @Test
    fun appLockOn_recordedHidesAmount() = runTest {
        appLockRepository.settings.value = AppLockSettings(enabled = true)
        stored(recurring(1, "통신비", 5, lastRecordedDate = LocalDate.of(2026, 11, 5)))

        process()

        assertEquals(listOf(true), notifier.recurringRecordedHideAmount)
        // 함께 확인한 예산 알림도 금액을 숨긴다
        assertEquals(listOf(true), notifier.budgetAlertHideAmount)
    }

    @Test
    fun appLockReadFails_recordedHidesAmount() = runTest {
        appLockRepository.readError = IllegalStateException("읽기 실패")
        stored(recurring(1, "통신비", 5, lastRecordedDate = LocalDate.of(2026, 11, 5)))

        process()

        assertEquals(1, notifier.recurringRecorded.size)
        assertEquals(listOf(true), notifier.recurringRecordedHideAmount)
    }
}
