package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.PendingPaymentCard
import com.namhs.cashnote.domain.model.RecurringAmountRequest
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.testing.FakeCategoryRepository
import com.namhs.cashnote.testing.FakeNotifier
import com.namhs.cashnote.testing.FakeRecurringTransactionRepository
import com.namhs.cashnote.testing.FakeSettingsRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringTransactionUseCasesTest {
    /** 2026-12-11 10:00 (Asia/Seoul) */
    private val now = Instant.parse("2026-12-11T01:00:00Z")
    private val clock = Clock.fixed(now, ZoneId.of("Asia/Seoul"))
    private val today = LocalDate.of(2026, 12, 11)

    private val repository = FakeRecurringTransactionRepository()

    private val add = AddRecurringTransactionUseCase(repository, clock)
    private val update = UpdateRecurringTransactionUseCase(repository, clock)
    private val delete = DeleteRecurringTransactionUseCase(repository)
    private val setEnabled = SetRecurringTransactionEnabledUseCase(repository, clock)
    private val telecom = Category(4, "주거·통신", TransactionType.EXPENSE, "home", 0xFF9575CD)
    private val categoryRepository = FakeCategoryRepository(listOf(telecom))
    private val getAll = GetRecurringTransactionsUseCase(repository, categoryRepository)
    private val getOne = GetRecurringTransactionUseCase(repository)
    private val recordDue = RecordDueRecurringTransactionsUseCase(repository, clock)

    private fun recurring(
        id: Long = 0,
        dayOfMonth: Int = 5,
        startDate: LocalDate = LocalDate.of(2026, 10, 1),
        enabled: Boolean = true,
        lastRecordedDate: LocalDate? = null
    ) = RecurringTransaction(
        id = id,
        name = "통신비",
        amount = 55_000,
        type = TransactionType.EXPENSE,
        categoryId = 4,
        paymentMethod = PaymentMethod.BANK_TRANSFER,
        dayOfMonth = dayOfMonth,
        startDate = startDate,
        enabled = enabled,
        lastRecordedDate = lastRecordedDate
    )

    private fun stored(vararg items: RecurringTransaction) {
        repository.items.value = items.toList()
    }

    // 결제일 거래 기록

    @Test
    fun recordDue_recordsEachMissedMonthWithDueDateAndNow() = runTest {
        stored(recurring(id = 1))

        val recorded = recordDue().recorded

        assertEquals(
            listOf(
                LocalDate.of(2026, 10, 5),
                LocalDate.of(2026, 11, 5),
                LocalDate.of(2026, 12, 5)
            ),
            recorded.map { it.date }
        )
        val first = recorded.first()
        assertEquals(
            Transaction(
                id = first.id,
                amount = 55_000,
                type = TransactionType.EXPENSE,
                categoryId = 4,
                memo = "통신비",
                date = LocalDate.of(2026, 10, 5),
                createdAt = now,
                paymentMethod = PaymentMethod.BANK_TRANSFER
            ),
            first
        )
        assertTrue(recorded.all { it.id != 0L })
        assertEquals(LocalDate.of(2026, 12, 5), repository.get(1)?.lastRecordedDate)
    }

    @Test
    fun recordDue_twice_doesNotDuplicate() = runTest {
        stored(recurring(id = 1), recurring(id = 2, dayOfMonth = 11))

        val first = recordDue().recorded
        val second = recordDue().recorded

        assertEquals(6, first.size)
        assertTrue(second.isEmpty())
        assertEquals(6, repository.recordedTransactions.size)
        assertEquals(
            repository.recordedTransactions.size,
            repository.recordedTransactions.map { it.date to it.memo }.distinct().size
        )
    }

    @Test
    fun recordDue_skipsDisabled() = runTest {
        stored(recurring(id = 1, enabled = false), recurring(id = 2, dayOfMonth = 11))

        val recorded = recordDue().recorded

        assertEquals(3, recorded.size)
        assertNull(repository.get(1)?.lastRecordedDate)
    }

    @Test
    fun recordDue_nothingDue_returnsEmpty() = runTest {
        stored(recurring(id = 1, lastRecordedDate = LocalDate.of(2026, 12, 5)))

        assertTrue(recordDue().recorded.isEmpty())
    }

    // 금액 변동: 거래 없이 금액 입력이 필요한 결제로 돌려준다

    @Test
    fun recordDue_amountVaries_returnsRequestWithoutTransaction() = runTest {
        stored(
            recurring(id = 1, lastRecordedDate = LocalDate.of(2026, 11, 5))
                .copy(amountVaries = true)
        )

        val result = recordDue()

        assertTrue(result.recorded.isEmpty())
        assertEquals(
            listOf(RecurringAmountRequest(recurringId = 1, dueDate = LocalDate.of(2026, 12, 5))),
            result.needsAmount
        )
        assertTrue(repository.recordedTransactions.isEmpty())
        assertEquals(LocalDate.of(2026, 12, 5), repository.get(1)?.lastRecordedDate)
        // 알림을 지워도 남도록 입력 대기로 저장된다 (#187)
        assertEquals(
            setOf(RecurringAmountRequest(recurringId = 1, dueDate = LocalDate.of(2026, 12, 5))),
            repository.pendingPayments.value
        )
    }

    @Test
    fun recordDue_amountVaries_twice_doesNotDuplicate() = runTest {
        stored(recurring(id = 1).copy(amountVaries = true))

        val first = recordDue()
        val second = recordDue()

        assertEquals(3, first.needsAmount.size)
        assertTrue(second.needsAmount.isEmpty())
        assertTrue(second.recorded.isEmpty())
        assertEquals(first.needsAmount.toSet(), repository.pendingPayments.value)
    }

    @Test
    fun recordDue_amountVaries_missedMonths_onePerMonth() = runTest {
        // 9월 5일까지 처리했고 오늘은 12월 11일: 10·11·12월 5일이 빠졌다
        stored(
            recurring(id = 1, lastRecordedDate = LocalDate.of(2026, 9, 5)).copy(amountVaries = true)
        )
        val missed =
            listOf(LocalDate.of(2026, 10, 5), LocalDate.of(2026, 11, 5), LocalDate.of(2026, 12, 5))

        assertEquals(missed, recordDue().needsAmount.map { it.dueDate })
        assertEquals(
            missed.map { RecurringAmountRequest(1, it) }.toSet(),
            repository.pendingPayments.value
        )
    }

    @Test
    fun recordDue_fixedAmount_leavesNoPending() = runTest {
        stored(recurring(id = 1))

        recordDue()

        assertEquals(3, repository.recordedTransactions.size)
        assertTrue(repository.pendingPayments.value.isEmpty())
    }

    @Test
    fun recordDue_mixedFixedAndVaries_splitsResult() = runTest {
        stored(
            recurring(id = 1, lastRecordedDate = LocalDate.of(2026, 11, 5)),
            recurring(id = 2, dayOfMonth = 10, lastRecordedDate = LocalDate.of(2026, 11, 10))
                .copy(amountVaries = true),
            // 꺼진 금액 변동은 처리하지 않는다
            recurring(id = 3, enabled = false).copy(amountVaries = true)
        )

        val result = recordDue()

        assertEquals(listOf(LocalDate.of(2026, 12, 5)), result.recorded.map { it.date })
        assertEquals(
            listOf(RecurringAmountRequest(recurringId = 2, dueDate = LocalDate.of(2026, 12, 10))),
            result.needsAmount
        )
        assertNull(repository.get(3)?.lastRecordedDate)
    }

    @Test
    fun recordDue_amountVaries_processedByOtherRun_isSkipped() = runTest {
        val stale = recurring(id = 1, lastRecordedDate = LocalDate.of(2026, 11, 5))
            .copy(amountVaries = true)
        stored(stale)
        // 다른 실행이 먼저 12월 5일을 처리했다
        assertTrue(repository.markProcessed(stale, listOf(LocalDate.of(2026, 12, 5))))

        // 같은 옛 값으로 다시 처리하려 하면 거절된다
        assertFalse(repository.markProcessed(stale, listOf(LocalDate.of(2026, 12, 5))))
        assertTrue(recordDue().needsAmount.isEmpty())
        // 먼저 처리한 실행이 남긴 대기 하나뿐이다
        assertEquals(1, repository.pendingPayments.value.size)
    }

    // 추가: 등록하기 전 결제일은 소급하지 않는다

    @Test
    fun add_startingToday_onDueDate_recordsToday() = runTest {
        val id = add(recurring(dayOfMonth = 11, startDate = today))

        assertNull(repository.get(id)?.lastRecordedDate)
        assertEquals(listOf(today), recordDue().recorded.map { it.date })
    }

    @Test
    fun add_withPastStartDate_doesNotBackfill() = runTest {
        val id = add(recurring(dayOfMonth = 5, startDate = LocalDate.of(2026, 1, 1)))

        assertEquals(LocalDate.of(2026, 12, 5), repository.get(id)?.lastRecordedDate)
        assertTrue(recordDue().recorded.isEmpty())
    }

    @Test
    fun add_dueDateLaterThisMonth_recordsNothingYet() = runTest {
        val id = add(recurring(dayOfMonth = 25, startDate = today))

        assertNull(repository.get(id)?.lastRecordedDate)
        assertTrue(recordDue().recorded.isEmpty())
    }

    // 켜고 끄기: 꺼져 있던 동안의 결제일은 소급하지 않는다

    @Test
    fun enable_doesNotBackfillMonthsWhileDisabled() = runTest {
        stored(recurring(id = 1, enabled = false, lastRecordedDate = LocalDate.of(2026, 9, 5)))

        setEnabled(1, true)

        assertTrue(repository.get(1)!!.enabled)
        assertEquals(LocalDate.of(2026, 12, 5), repository.get(1)?.lastRecordedDate)
        assertTrue(recordDue().recorded.isEmpty())
    }

    @Test
    fun enable_onDueDate_recordsToday() = runTest {
        stored(
            recurring(
                id = 1,
                dayOfMonth = 11,
                enabled = false,
                lastRecordedDate = LocalDate.of(2026, 9, 11)
            )
        )

        setEnabled(1, true)

        assertEquals(listOf(today), recordDue().recorded.map { it.date })
    }

    @Test
    fun disable_keepsLastRecorded() = runTest {
        stored(recurring(id = 1, lastRecordedDate = LocalDate.of(2026, 9, 5)))

        setEnabled(1, false)

        assertFalse(repository.get(1)!!.enabled)
        assertEquals(LocalDate.of(2026, 9, 5), repository.get(1)?.lastRecordedDate)
    }

    // 수정

    @Test
    fun update_dayChanged_doesNotBackfillWithNewDay() = runTest {
        stored(recurring(id = 1, dayOfMonth = 25, lastRecordedDate = LocalDate.of(2026, 11, 25)))

        update(recurring(id = 1, dayOfMonth = 5))

        assertEquals(5, repository.get(1)?.dayOfMonth)
        assertEquals(LocalDate.of(2026, 12, 5), repository.get(1)?.lastRecordedDate)
        assertTrue(recordDue().recorded.isEmpty())
    }

    @Test
    fun update_amountOnly_keepsMissedDueDates() = runTest {
        stored(recurring(id = 1, lastRecordedDate = LocalDate.of(2026, 10, 5)))

        update(
            recurring(id = 1, lastRecordedDate = LocalDate.of(2026, 10, 5)).copy(amount = 60_000)
        )

        assertEquals(LocalDate.of(2026, 10, 5), repository.get(1)?.lastRecordedDate)
        val recorded = recordDue().recorded
        assertEquals(
            listOf(LocalDate.of(2026, 11, 5), LocalDate.of(2026, 12, 5)),
            recorded.map { it.date }
        )
        assertTrue(recorded.all { it.amount == 60_000L })
    }

    @Test
    fun update_keepsEnabled() = runTest {
        stored(recurring(id = 1, enabled = false))

        update(recurring(id = 1, enabled = true).copy(name = "인터넷"))

        assertEquals("인터넷", repository.get(1)?.name)
        assertFalse(repository.get(1)!!.enabled)
    }

    // 목록·삭제

    @Test
    fun getAll_ordersByDayOfMonth() = runTest {
        stored(recurring(id = 1, dayOfMonth = 25), recurring(id = 2, dayOfMonth = 5))

        val items = getAll().first()
        assertEquals(listOf(2L, 1L), items.map { it.recurring.id })
        assertEquals(listOf(telecom, telecom), items.map { it.category })
    }

    @Test
    fun getAll_skipsRecurringWhoseCategoryIsNotLoadedYet() = runTest {
        stored(recurring(id = 1), recurring(id = 2).copy(categoryId = 99))

        assertEquals(listOf(1L), getAll().first().map { it.recurring.id })
    }

    @Test
    fun getOne_returnsByIdOrNull() = runTest {
        stored(recurring(id = 1, dayOfMonth = 25))

        assertEquals(25, getOne(1)?.dayOfMonth)
        assertNull(getOne(2))
    }

    @Test
    fun delete_keepsRecordedTransactions() = runTest {
        stored(recurring(id = 1))
        val recorded = recordDue().recorded

        delete(repository.get(1)!!)

        assertNull(repository.get(1))
        assertEquals(recorded, repository.recordedTransactions)
    }

    // 입력 대기 해소·건너뛰기 (#187)

    private val notifier = FakeNotifier()
    private val recordPayment = RecordRecurringPaymentUseCase(repository, notifier)
    private val skipPayment = SkipRecurringPaymentUseCase(repository, notifier)

    private val nov5 = LocalDate.of(2026, 11, 5)
    private val dec5 = LocalDate.of(2026, 12, 5)

    /** 10월 5일까지 처리한 금액 변동 반복 거래를 처리해 11·12월 5일 결제를 대기에 남긴다 */
    private suspend fun storedWithPending() {
        stored(
            recurring(
                id = 1,
                lastRecordedDate = LocalDate.of(2026, 10, 5)
            ).copy(amountVaries = true)
        )
        recordDue()
    }

    private fun payment(date: LocalDate) = Transaction(
        amount = 48_300,
        type = TransactionType.EXPENSE,
        categoryId = 4,
        memo = "통신비",
        date = date,
        createdAt = now,
        paymentMethod = PaymentMethod.BANK_TRANSFER
    )

    @Test
    fun recordPayment_savesAndRemovesOnlyThatPending() = runTest {
        storedWithPending()

        val id = recordPayment(payment(nov5), recurringId = 1, dueDate = nov5)

        assertEquals(payment(nov5).copy(id = id), repository.recordedTransactions.single())
        assertEquals(setOf(RecurringAmountRequest(1, dec5)), repository.pendingPayments.value)
        assertEquals(listOf(1L to nov5), notifier.recurringAmountCanceled)
    }

    @Test
    fun recordPayment_withoutPending_stillSaves() = runTest {
        storedWithPending()
        skipPayment(recurringId = 1, dueDate = nov5)

        // 다른 곳에서 이미 처리한 결제여도 입력한 금액은 저장한다
        recordPayment(payment(nov5), recurringId = 1, dueDate = nov5)

        assertEquals(1, repository.recordedTransactions.size)
        assertEquals(setOf(RecurringAmountRequest(1, dec5)), repository.pendingPayments.value)
    }

    @Test
    fun skipPayment_removesPendingWithoutTransaction() = runTest {
        storedWithPending()

        skipPayment(recurringId = 1, dueDate = dec5)

        assertTrue(repository.recordedTransactions.isEmpty())
        assertEquals(setOf(RecurringAmountRequest(1, nov5)), repository.pendingPayments.value)
        assertEquals(listOf(1L to dec5), notifier.recurringAmountCanceled)
    }

    private val getPending = GetPendingRecurringPaymentsUseCase(repository, categoryRepository)
    private val observePendingCount = ObservePendingRecurringPaymentCountUseCase(repository)

    @Test
    fun getPending_ordersByDueDateWithRecurringAndCategory() = runTest {
        storedWithPending()
        // 다른 반복 거래의 11월 1일 결제가 가장 오래됐다
        stored(
            repository.get(1)!!,
            recurring(id = 2, dayOfMonth = 1).copy(name = "전기세", amount = 0, amountVaries = true)
        )
        repository.pendingPayments.value += RecurringAmountRequest(2, LocalDate.of(2026, 11, 1))

        val items = getPending().first()

        assertEquals(
            listOf(2L to LocalDate.of(2026, 11, 1), 1L to nov5, 1L to dec5),
            items.map { it.payment.recurring.id to it.payment.dueDate }
        )
        // 이름·예상 금액은 반복 거래에서, 카테고리는 함께 붙여 준다
        assertEquals(listOf("전기세", "통신비", "통신비"), items.map { it.payment.recurring.name })
        assertEquals(listOf(0L, 55_000L, 55_000L), items.map { it.payment.recurring.amount })
        assertEquals(listOf(telecom, telecom, telecom), items.map { it.category })
    }

    @Test
    fun getPending_skipsPaymentWhoseCategoryIsNotLoadedYet() = runTest {
        storedWithPending()
        stored(repository.get(1)!!.copy(categoryId = 99))

        assertTrue(getPending().first().isEmpty())
    }

    @Test
    fun observePendingCount_followsRecordAndSkip() = runTest {
        storedWithPending()
        assertEquals(2, observePendingCount().first())

        recordPayment(payment(nov5), recurringId = 1, dueDate = nov5)
        assertEquals(1, observePendingCount().first())

        skipPayment(recurringId = 1, dueDate = dec5)
        assertEquals(0, observePendingCount().first())
    }

    // 건너뛰기 실행 취소·반복 거래별 개수·홈 카드 (#187)

    private val restorePayment = RestoreRecurringPaymentUseCase(repository)
    private val countPending = CountRecurringPendingPaymentsUseCase(repository)
    private val settingsRepository = FakeSettingsRepository()
    private val observeCard = ObservePendingPaymentCardUseCase(repository, settingsRepository)
    private val dismissCard = DismissPendingPaymentCardUseCase(repository, settingsRepository)

    @Test
    fun restorePayment_bringsBackSkippedPending() = runTest {
        storedWithPending()
        skipPayment(recurringId = 1, dueDate = nov5)

        restorePayment(recurringId = 1, dueDate = nov5)

        assertEquals(
            setOf(RecurringAmountRequest(1, nov5), RecurringAmountRequest(1, dec5)),
            repository.pendingPayments.value
        )
    }

    @Test
    fun restorePayment_alreadyPending_staysOne() = runTest {
        storedWithPending()

        restorePayment(recurringId = 1, dueDate = nov5)

        assertEquals(2, repository.pendingPayments.value.size)
    }

    @Test
    fun restorePayment_deletedRecurring_doesNothing() = runTest {
        storedWithPending()
        skipPayment(recurringId = 1, dueDate = nov5)
        delete(repository.get(1)!!)

        restorePayment(recurringId = 1, dueDate = nov5)

        assertTrue(repository.pendingPayments.value.isEmpty())
    }

    @Test
    fun countPending_countsOnlyThatRecurring() = runTest {
        storedWithPending()
        stored(repository.get(1)!!, recurring(id = 2))
        repository.pendingPayments.value += RecurringAmountRequest(2, dec5)

        assertEquals(2, countPending(1))
        assertEquals(1, countPending(2))
        assertEquals(0, countPending(3))
    }

    @Test
    fun card_noPending_isHidden() = runTest {
        assertEquals(PendingPaymentCard(count = 0, isVisible = false), observeCard().first())
    }

    @Test
    fun card_dismissed_hidesUntilNewPending() = runTest {
        storedWithPending()
        assertEquals(PendingPaymentCard(count = 2, isVisible = true), observeCard().first())

        dismissCard()
        assertEquals(PendingPaymentCard(count = 2, isVisible = false), observeCard().first())

        // 하나 건너뛰고 새 대기가 하나 생기면 개수는 같지만 새 대기라 다시 보인다
        skipPayment(recurringId = 1, dueDate = nov5)
        repository.items.value = listOf(
            repository.get(1)!!.copy(lastRecordedDate = dec5),
            recurring(id = 2, dayOfMonth = 10, lastRecordedDate = LocalDate.of(2026, 11, 10))
                .copy(amountVaries = true)
        )
        recordDue()
        assertEquals(PendingPaymentCard(count = 2, isVisible = true), observeCard().first())
    }

    @Test
    fun card_dismissed_staysHiddenAfterResolvingOldPending() = runTest {
        storedWithPending()
        dismissCard()

        recordPayment(payment(nov5), recurringId = 1, dueDate = nov5)

        assertEquals(PendingPaymentCard(count = 1, isVisible = false), observeCard().first())
    }

    @Test
    fun card_allResolved_isHidden() = runTest {
        storedWithPending()

        skipPayment(recurringId = 1, dueDate = nov5)
        skipPayment(recurringId = 1, dueDate = dec5)

        assertEquals(PendingPaymentCard(count = 0, isVisible = false), observeCard().first())
    }

    @Test
    fun dismissCard_withoutPending_savesNothing() = runTest {
        dismissCard()

        assertNull(settingsRepository.pendingCardDismissedId.value)
    }

    @Test
    fun delete_removesPending() = runTest {
        storedWithPending()

        delete(repository.get(1)!!)

        assertTrue(repository.pendingPayments.value.isEmpty())
    }

    @Test
    fun disableOrFixedAmount_keepsPending() = runTest {
        storedWithPending()
        val pending = repository.pendingPayments.value

        setEnabled(1, false)
        update(repository.get(1)!!.copy(amountVaries = false))

        // 이미 지나간 결제라 입력하거나 건너뛰는 건 사용자 몫이다
        assertEquals(2, pending.size)
        assertEquals(pending, repository.pendingPayments.value)
    }
}
