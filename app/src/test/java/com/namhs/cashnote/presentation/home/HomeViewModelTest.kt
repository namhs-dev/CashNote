package com.namhs.cashnote.presentation.home

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.BudgetStatus
import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.Installment
import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.model.MonthlySummary
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.model.PendingPaymentCard
import com.namhs.cashnote.domain.model.RecurringAmountRequest
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.model.TransactionWithCategory
import com.namhs.cashnote.domain.model.withRounds
import com.namhs.cashnote.domain.usecase.AddInstallmentUseCase
import com.namhs.cashnote.domain.usecase.AddTransactionUseCase
import com.namhs.cashnote.domain.usecase.DeleteInstallmentUseCase
import com.namhs.cashnote.domain.usecase.DeleteTransactionUseCase
import com.namhs.cashnote.domain.usecase.DismissCancelNoticeUseCase
import com.namhs.cashnote.domain.usecase.DismissCardPaymentCardUseCase
import com.namhs.cashnote.domain.usecase.DismissPendingPaymentCardUseCase
import com.namhs.cashnote.domain.usecase.ExportMonthlyCsvUseCase
import com.namhs.cashnote.domain.usecase.GetBudgetStatusUseCase
import com.namhs.cashnote.domain.usecase.GetInstallmentUseCase
import com.namhs.cashnote.domain.usecase.GetMonthlySummaryUseCase
import com.namhs.cashnote.domain.usecase.GetMonthlyTransactionsUseCase
import com.namhs.cashnote.domain.usecase.ObserveCardPaymentCardUseCase
import com.namhs.cashnote.domain.usecase.ObserveLatestCancelNoticeUseCase
import com.namhs.cashnote.domain.usecase.ObservePendingPaymentCardUseCase
import com.namhs.cashnote.domain.usecase.SetMonthlyBudgetUseCase
import com.namhs.cashnote.domain.usecase.ShareMonthlyCsvUseCase
import com.namhs.cashnote.presentation.transaction.SavedRecord
import com.namhs.cashnote.testing.FakeBudgetRepository
import com.namhs.cashnote.testing.FakeCardPaymentRepository
import com.namhs.cashnote.testing.FakeCategoryRepository
import com.namhs.cashnote.testing.FakeExportFileRepository
import com.namhs.cashnote.testing.FakeInstallmentRepository
import com.namhs.cashnote.testing.FakeRecurringTransactionRepository
import com.namhs.cashnote.testing.FakeSettingsRepository
import com.namhs.cashnote.testing.FakeTransactionRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)

    // HomeViewModel은 이번 달을 구독하므로 날짜도 이번 달 기준으로 만든다.
    // 1일과 2일은 어느 달에나 있어 실행 날짜와 관계없이 서로 다른 날짜가 된다
    private val thisMonth = YearMonth.now()
    private val day1 = thisMonth.atDay(1)
    private val day2 = thisMonth.atDay(2)

    private val breakfast = transaction(id = 1, date = day1)
    private val lunch = transaction(id = 2, date = day2)
    private val dinner = transaction(id = 3, date = day2)

    // 다른 달 거래. 이번 달 목록에는 나오지 않는다
    private val nextMonth = thisMonth.plusMonths(1)
    private val nextMonthTransaction = transaction(id = 4, date = nextMonth.atDay(1))

    private val transactionRepository =
        FakeTransactionRepository(listOf(breakfast, lunch, dinner, nextMonthTransaction))
    private val installmentRepository = FakeInstallmentRepository()
    private val categoryRepository = FakeCategoryRepository(listOf(food))
    private val budgetRepository = FakeBudgetRepository()
    private val exportFileRepository = FakeExportFileRepository()
    private val recurringRepository = FakeRecurringTransactionRepository()
    private val settingsRepository = FakeSettingsRepository()
    private val cardPaymentRepository = FakeCardPaymentRepository()

    // 목록

    @Test
    fun init_groupsTransactionsByDateNewestFirst() {
        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals(listOf(day2, day1), state.dailyGroups.map { it.date })
        assertEquals(
            listOf(listOf(dinner, lunch), listOf(breakfast)),
            state.dailyGroups.map { group -> group.items.map { it.transaction } }
        )
    }

    @Test
    fun init_noTransactions_isEmpty() {
        val viewModel = viewModel(FakeTransactionRepository())

        assertTrue(viewModel.uiState.value.isEmpty)
    }

    // 월 이동

    @Test
    fun nextMonthClicked_showsNextMonthTransactions() {
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.NextMonthClicked)

        val state = viewModel.uiState.value
        assertEquals(nextMonth, state.month)
        assertEquals(
            listOf(nextMonthTransaction),
            state.dailyGroups.flatMap { group -> group.items.map { it.transaction } }
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun nextMonthClicked_contentMonthChangesTogetherWithTransactions() = runTest {
        // 내역이 늦게 도착하는 것을 보려고 직접 진행시키는 디스패처를 쓴다
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onIntent(HomeIntent.NextMonthClicked)

        // 달 이름은 바로 바뀌지만 목록은 아직 이전 달 것이다
        val waiting = viewModel.uiState.value
        assertEquals(nextMonth, waiting.month)
        assertEquals(thisMonth, waiting.contentMonth)
        assertEquals(listOf(day2, day1), waiting.dailyGroups.map { it.date })

        advanceUntilIdle()

        val loaded = viewModel.uiState.value
        assertEquals(nextMonth, loaded.contentMonth)
        assertEquals(listOf(nextMonthTransaction.date), loaded.dailyGroups.map { it.date })
    }

    @Test
    fun previousMonthClicked_movesToPreviousMonth() {
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.PreviousMonthClicked)

        assertEquals(thisMonth.minusMonths(1), viewModel.uiState.value.month)
    }

    @Test
    fun nextMonthClicked_inDecember_movesToJanuaryOfNextYear() {
        val viewModel = viewModel(savedStateHandle = savedMonth("2026-12"))

        viewModel.onIntent(HomeIntent.NextMonthClicked)

        assertEquals(YearMonth.of(2027, 1), viewModel.uiState.value.month)
    }

    @Test
    fun previousMonthClicked_inJanuary_movesToDecemberOfPreviousYear() {
        val viewModel = viewModel(savedStateHandle = savedMonth("2026-01"))

        viewModel.onIntent(HomeIntent.PreviousMonthClicked)

        assertEquals(YearMonth.of(2025, 12), viewModel.uiState.value.month)
    }

    @Test
    fun monthChanged_toEmptyMonth_isEmpty() {
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.PreviousMonthClicked)

        // 이번 달 목록이 남아 있지 않아야 한다
        assertTrue(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun monthChanged_savesMonthToSavedStateHandle() {
        val savedStateHandle = SavedStateHandle()
        val viewModel = viewModel(savedStateHandle = savedStateHandle)

        viewModel.onIntent(HomeIntent.NextMonthClicked)

        assertEquals(nextMonth.toString(), savedStateHandle.get<String>(HomeViewModel.KEY_MONTH))
    }

    @Test
    fun init_withSavedMonth_restoresMonthAndItsTransactions() {
        val march = transaction(id = 1, date = LocalDate.of(2026, 3, 5))
        val viewModel = viewModel(
            repository = FakeTransactionRepository(listOf(march)),
            savedStateHandle = savedMonth("2026-03")
        )

        val state = viewModel.uiState.value
        assertEquals(YearMonth.of(2026, 3), state.month)
        assertEquals(listOf(march), state.dailyGroups.single().items.map { it.transaction })
    }

    @Test
    fun monthChanged_ignoresChangesInPreviousMonth() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(HomeIntent.NextMonthClicked)

        // 이전 달 구독이 취소되지 않았다면 이 변경이 목록을 이번 달 거래로 덮어쓴다
        transactionRepository.add(transaction(id = 5, date = day1))

        assertEquals(
            listOf(nextMonth.atDay(1)),
            viewModel.uiState.value.dailyGroups.map { it.date }
        )
    }

    // 저장한 내역 강조 (#332)

    @Test
    fun recordSaved_inShownMonth_highlightsOnce() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.RecordSaved(SavedRecord(lunch.id, day2)))
            assertEquals(HomeSideEffect.HighlightSaved(lunch.id, day2), awaitItem())

            // 그 뒤 목록이 바뀌어도 다시 강조하지 않는다
            transactionRepository.add(transaction(id = 9, date = day1))
            expectNoEvents()
        }
    }

    @Test
    fun recordSaved_inOtherMonth_movesThenHighlights() = runTest {
        val viewModel = viewModel()
        val saved = SavedRecord(nextMonthTransaction.id, nextMonthTransaction.date)

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.RecordSaved(saved))
            assertEquals(HomeSideEffect.HighlightSaved(saved.id, saved.date), awaitItem())
        }
        assertEquals(nextMonth, viewModel.uiState.value.month)
    }

    @Test
    fun recordSaved_beforeListUpdates_waitsForSavedTransaction() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            // 새 거래가 아직 목록에 없다
            viewModel.onIntent(HomeIntent.RecordSaved(SavedRecord(9, day1)))
            expectNoEvents()
            transactionRepository.add(transaction(id = 9, date = day1))
            assertEquals(HomeSideEffect.HighlightSaved(9, day1), awaitItem())

            // 날짜를 고쳤는데 목록에는 아직 예전 날짜로 있다
            viewModel.onIntent(HomeIntent.RecordSaved(SavedRecord(9, day2)))
            expectNoEvents()
            transactionRepository.update(transaction(id = 9, date = day2))
            assertEquals(HomeSideEffect.HighlightSaved(9, day2), awaitItem())
        }
    }

    @Test
    fun recordSaved_thenMonthMovedByUser_isDropped() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.RecordSaved(SavedRecord(9, day1)))
            viewModel.onIntent(HomeIntent.NextMonthClicked)
            transactionRepository.add(transaction(id = 9, date = day1))
            viewModel.onIntent(HomeIntent.PreviousMonthClicked)
            expectNoEvents()
        }
    }

    @Test
    fun recordSaved_installment_highlightsRoundOfShownMonth() = runTest {
        // 지난달에 산 할부라 이번 달은 2회차다
        val round = addInstallment(thisMonth.minusMonths(1)).rounds[1]
        val viewModel = viewModel()
        val saved = SavedRecord(5, thisMonth.minusMonths(1).atDay(3), isInstallment = true)

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.RecordSaved(saved))
            assertEquals(HomeSideEffect.HighlightSaved(round.id, round.date), awaitItem())
        }
        assertEquals(thisMonth, viewModel.uiState.value.month)
    }

    @Test
    fun recordSaved_installmentOutsideShownMonth_movesToFirstRound() = runTest {
        val first = addInstallment(thisMonth).rounds.first()
        val viewModel = viewModel(
            savedStateHandle = savedMonth(thisMonth.minusMonths(1).toString())
        )

        viewModel.sideEffect.test {
            viewModel.onIntent(
                HomeIntent.RecordSaved(SavedRecord(5, first.date, isInstallment = true))
            )
            assertEquals(HomeSideEffect.HighlightSaved(first.id, first.date), awaitItem())
        }
        assertEquals(thisMonth, viewModel.uiState.value.month)
    }

    // 월 합계

    @Test
    fun init_showsSummaryOfMonth() {
        val salary = transaction(id = 1, date = day1)
            .copy(type = TransactionType.INCOME, amount = 3_000_000)
        val coffee = transaction(id = 2, date = day2).copy(amount = 4_500)
        val viewModel = viewModel(FakeTransactionRepository(listOf(salary, coffee)))

        val summary = viewModel.uiState.value.summary
        assertEquals(MonthlySummary(income = 3_000_000, expense = 4_500), summary)
        assertEquals(2_995_500L, summary.balance)
    }

    @Test
    fun nextMonthClicked_showsSummaryOfNextMonth() {
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.NextMonthClicked)

        assertEquals(MonthlySummary(expense = 10_000), viewModel.uiState.value.summary)
    }

    @Test
    fun monthChanged_toEmptyMonth_summaryIsZero() {
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.PreviousMonthClicked)

        // 이번 달 합계가 남아 있지 않아야 한다
        assertEquals(MonthlySummary(), viewModel.uiState.value.summary)
    }

    @Test
    fun deleteAndUndo_updatesSummary() {
        val viewModel = viewModel()
        assertEquals(MonthlySummary(expense = 30_000), viewModel.uiState.value.summary)

        viewModel.onIntent(HomeIntent.DeleteRequested(breakfast.id))
        assertEquals(MonthlySummary(expense = 20_000), viewModel.uiState.value.summary)

        viewModel.onIntent(HomeIntent.UndoDeleteClicked)
        assertEquals(MonthlySummary(expense = 30_000), viewModel.uiState.value.summary)
    }

    // 예산

    @Test
    fun init_noBudget_budgetIsNull() {
        assertNull(viewModel().uiState.value.budget)
    }

    @Test
    fun init_withBudget_showsBudgetAgainstThisMonthExpense() = runTest {
        budgetRepository.setBudget(thisMonth, 50_000)

        val budget = viewModel().uiState.value.budget

        // 이번 달 지출은 10,000원 × 3건
        assertEquals(BudgetStatus(budget = 50_000, spent = 30_000), budget)
    }

    @Test
    fun budgetClicked_showsDialogAndDismissHidesIt() {
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.BudgetClicked)
        assertTrue(viewModel.uiState.value.isBudgetDialogVisible)

        viewModel.onIntent(HomeIntent.BudgetDialogDismissed)
        assertFalse(viewModel.uiState.value.isBudgetDialogVisible)
    }

    @Test
    fun budgetSaved_savesFromDisplayedMonthAndHidesDialog() {
        val viewModel = viewModel()
        viewModel.onIntent(HomeIntent.NextMonthClicked)
        viewModel.onIntent(HomeIntent.BudgetClicked)

        viewModel.onIntent(HomeIntent.BudgetSaved("100,000원"))

        // 숫자만 남겨 보고 있던 다음 달부터 적용한다
        assertEquals(listOf(nextMonth to 100_000L), budgetRepository.saved)
        val state = viewModel.uiState.value
        assertFalse(state.isBudgetDialogVisible)
        assertEquals(BudgetStatus(budget = 100_000, spent = 10_000), state.budget)
    }

    @Test
    fun budgetSaved_emptyInput_savesZeroToRemoveBudget() = runTest {
        budgetRepository.setBudget(thisMonth, 50_000)
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.BudgetSaved(""))

        assertEquals(thisMonth to 0L, budgetRepository.saved.last())
        assertNull(viewModel.uiState.value.budget)
    }

    @Test
    fun budgetSaved_limitsTo12Digits() {
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.BudgetSaved("1234567890123"))

        assertEquals(thisMonth to 123_456_789_012L, budgetRepository.saved.single())
    }

    @Test
    fun budgetSaved_failure_showsMessage() = runTest {
        val viewModel = viewModel()
        budgetRepository.failure = IllegalStateException("디스크 오류")

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.BudgetSaved("100000"))

            assertEquals(
                HomeSideEffect.ShowMessage(R.string.home_budget_save_failed),
                awaitItem()
            )
        }
    }

    // 화면 이동

    @Test
    fun addClicked_navigatesToNewTransaction() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.AddClicked)

            assertEquals(HomeSideEffect.NavigateToEdit(0), awaitItem())
        }
    }

    @Test
    fun transactionClicked_navigatesToEdit() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.TransactionClicked(lunch.id))

            assertEquals(HomeSideEffect.NavigateToEdit(lunch.id), awaitItem())
        }
    }

    // 삭제와 실행 취소

    @Test
    fun deleteRequested_deletesAndShowsUndo() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.DeleteRequested(breakfast.id))

            assertEquals(
                HomeSideEffect.ShowDeleteUndo(R.string.home_deleted_message),
                awaitItem()
            )
        }
        assertEquals(listOf(breakfast), transactionRepository.deleted)
        assertEquals(listOf(day2), viewModel.uiState.value.dailyGroups.map { it.date })
    }

    @Test
    fun undoDeleteClicked_restoresSameTransaction() {
        val viewModel = viewModel()
        viewModel.onIntent(HomeIntent.DeleteRequested(breakfast.id))

        viewModel.onIntent(HomeIntent.UndoDeleteClicked)

        // 같은 id 그대로 다시 넣는다
        assertEquals(listOf(breakfast), transactionRepository.added)
        assertEquals(listOf(day2, day1), viewModel.uiState.value.dailyGroups.map { it.date })
    }

    @Test
    fun undoDeleteClicked_postsRevealRestored() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.DeleteRequested(breakfast.id))
            assertEquals(
                HomeSideEffect.ShowDeleteUndo(R.string.home_deleted_message),
                awaitItem()
            )

            viewModel.onIntent(HomeIntent.UndoDeleteClicked)

            // 되살린 거래가 화면 위에 가려져 있으면 그 날짜까지 스크롤하도록 알린다 (#245)
            assertEquals(HomeSideEffect.RevealRestored(breakfast.id, breakfast.date), awaitItem())
        }
    }

    @Test
    fun undoDeleteClicked_withoutDelete_doesNothing() {
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.UndoDeleteClicked)

        assertTrue(transactionRepository.added.isEmpty())
    }

    @Test
    fun undoDeleteClicked_twice_restoresOnlyOnce() {
        val viewModel = viewModel()
        viewModel.onIntent(HomeIntent.DeleteRequested(breakfast.id))

        viewModel.onIntent(HomeIntent.UndoDeleteClicked)
        viewModel.onIntent(HomeIntent.UndoDeleteClicked)

        assertEquals(1, transactionRepository.added.size)
    }

    @Test
    fun deleteRequested_failure_showsMessage() = runTest {
        val viewModel = viewModel()
        transactionRepository.failure = IllegalStateException("디스크 오류")

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.DeleteRequested(breakfast.id))

            assertEquals(HomeSideEffect.ShowMessage(R.string.home_delete_failed), awaitItem())
        }
    }

    private fun viewModel(
        repository: FakeTransactionRepository = transactionRepository,
        savedStateHandle: SavedStateHandle = SavedStateHandle()
    ) = HomeViewModel(
        savedStateHandle = savedStateHandle,
        getMonthlyTransactions = GetMonthlyTransactionsUseCase(repository, categoryRepository),
        getMonthlySummary = GetMonthlySummaryUseCase(repository),
        deleteTransaction = DeleteTransactionUseCase(repository),
        addTransaction = AddTransactionUseCase(repository),
        getInstallment = GetInstallmentUseCase(installmentRepository),
        deleteInstallment = DeleteInstallmentUseCase(installmentRepository),
        addInstallment = AddInstallmentUseCase(installmentRepository),
        getBudgetStatus = GetBudgetStatusUseCase(budgetRepository, repository),
        setMonthlyBudget = SetMonthlyBudgetUseCase(budgetRepository),
        shareMonthlyCsv = ShareMonthlyCsvUseCase(
            ExportMonthlyCsvUseCase(repository, categoryRepository),
            exportFileRepository
        ),
        observePendingPaymentCard = ObservePendingPaymentCardUseCase(
            recurringRepository,
            settingsRepository
        ),
        dismissPendingPaymentCard = DismissPendingPaymentCardUseCase(
            recurringRepository,
            settingsRepository
        ),
        observeCardPaymentCard = ObserveCardPaymentCardUseCase(
            cardPaymentRepository,
            settingsRepository
        ),
        dismissCardPaymentCard = DismissCardPaymentCardUseCase(
            cardPaymentRepository,
            settingsRepository
        ),
        observeLatestCancelNotice = ObserveLatestCancelNoticeUseCase(cardPaymentRepository),
        dismissCancelNotice = DismissCancelNoticeUseCase(cardPaymentRepository)
    )

    // 입력 대기 카드 (#187)

    private val gas = RecurringTransaction(
        id = 1,
        name = "가스비",
        amount = 0,
        type = TransactionType.EXPENSE,
        categoryId = food.id,
        paymentMethod = PaymentMethod.BANK_TRANSFER,
        dayOfMonth = 20,
        startDate = LocalDate.of(2026, 10, 1),
        amountVaries = true
    )

    @Test
    fun pendingCard_noPending_isHidden() {
        assertEquals(PendingPaymentCard(), viewModel().uiState.value.pendingCard)
    }

    @Test
    fun pendingCard_showsCountAndHidesAfterDismiss() = runTest {
        recurringRepository.items.value = listOf(gas)
        recurringRepository.pendingPayments.value = setOf(
            RecurringAmountRequest(gas.id, LocalDate.of(2026, 11, 20)),
            RecurringAmountRequest(gas.id, LocalDate.of(2026, 12, 20))
        )
        val viewModel = viewModel()
        assertEquals(PendingPaymentCard(2, isVisible = true), viewModel.uiState.value.pendingCard)

        viewModel.onIntent(HomeIntent.PendingCardDismissed)

        assertEquals(PendingPaymentCard(2, isVisible = false), viewModel.uiState.value.pendingCard)
        assertEquals(2L, settingsRepository.pendingCardDismissedId.value)
    }

    @Test
    fun pendingCard_staysAcrossMonths() {
        recurringRepository.items.value = listOf(gas)
        recurringRepository.pendingPayments.value =
            setOf(RecurringAmountRequest(gas.id, LocalDate.of(2026, 11, 20)))
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.NextMonthClicked)

        assertTrue(viewModel.uiState.value.pendingCard.isVisible)
    }

    @Test
    fun pendingCardClicked_navigatesToPendingList() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.PendingCardClicked)

            assertEquals(HomeSideEffect.NavigateToPendingList, awaitItem())
        }
    }

    // 카드 결제 대기 카드 (#130)

    private fun addCardPayment(amount: Long) = runBlocking {
        cardPaymentRepository.addPending(
            PendingCardPayment(
                company = CardCompany.SAMSUNG,
                amount = amount,
                postedAt = Instant.parse("2026-12-15T03:34:00Z"),
                source = CardNotificationSource.SMS
            )
        )
    }

    @Test
    fun cardPaymentCard_noPending_isHidden() {
        assertEquals(PendingPaymentCard(), viewModel().uiState.value.cardPaymentCard)
    }

    @Test
    fun cardPaymentCard_dismissedUntilNewPayment() = runTest {
        addCardPayment(12_000)
        addCardPayment(8_000)
        val viewModel = viewModel()
        assertEquals(
            PendingPaymentCard(2, isVisible = true),
            viewModel.uiState.value.cardPaymentCard
        )

        viewModel.onIntent(HomeIntent.CardPaymentCardDismissed)

        assertEquals(
            PendingPaymentCard(2, isVisible = false),
            viewModel.uiState.value.cardPaymentCard
        )
        assertEquals(2L, settingsRepository.cardPaymentCardDismissedId.value)
        // 반복 거래 입력 대기 카드의 닫힘과는 따로 저장한다
        assertNull(settingsRepository.pendingCardDismissedId.value)

        // 하나를 건너뛰고 새 결제가 오면 개수는 같아도 다시 보인다
        cardPaymentRepository.skipPending(1)
        addCardPayment(5_000)

        assertEquals(
            PendingPaymentCard(2, isVisible = true),
            viewModel.uiState.value.cardPaymentCard
        )
    }

    @Test
    fun cardPaymentCardClicked_navigatesToCardPaymentList() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.CardPaymentCardClicked)

            assertEquals(HomeSideEffect.NavigateToCardPaymentList, awaitItem())
        }
    }

    // 카드 결제 취소 안내 (#130)

    private fun noonOf(date: LocalDate) =
        date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant()

    private fun addCancelNotice(amount: Long, date: LocalDate) = runBlocking {
        cardPaymentRepository.addCancelNotice(
            CardCancelNotice(amount = amount, postedAt = noonOf(date))
        )
    }

    @Test
    fun cancelNotice_showsLatestAndNextAfterDismiss() = runTest {
        addCancelNotice(12_000, day2)
        addCancelNotice(8_000, day1)
        val viewModel = viewModel()
        assertEquals(12_000L, viewModel.uiState.value.cancelNotice?.amount)

        viewModel.onIntent(HomeIntent.CancelNoticeDismissed)

        assertEquals(8_000L, viewModel.uiState.value.cancelNotice?.amount)
        viewModel.onIntent(HomeIntent.CancelNoticeDismissed)
        assertNull(viewModel.uiState.value.cancelNotice)
    }

    @Test
    fun cancelNoticeClicked_fromOtherMonth_movesMonthThenScrolls() = runTest {
        addCancelNotice(12_000, day2)
        val viewModel = viewModel(savedStateHandle = savedMonth(nextMonth.toString()))

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.CancelNoticeClicked)

            assertEquals(HomeSideEffect.ScrollToDate(day2), awaitItem())
        }
        val state = viewModel.uiState.value
        assertEquals(thisMonth, state.month)
        // 스크롤을 보낼 때는 이미 그 달 목록이 들어와 있다
        assertEquals(listOf(day2, day1), state.dailyGroups.map { it.date })
        // 안내는 사용자가 닫을 때까지 남는다
        assertEquals(12_000L, state.cancelNotice?.amount)
    }

    @Test
    fun cancelNoticeClicked_inSameMonth_scrollsRightAway() = runTest {
        addCancelNotice(12_000, day1)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.CancelNoticeClicked)

            assertEquals(HomeSideEffect.ScrollToDate(day1), awaitItem())
        }
        assertEquals(thisMonth, viewModel.uiState.value.month)
    }

    @Test
    fun headerIndexOf_findsDateOrEarlierGroup() {
        val day5 = thisMonth.atDay(5)
        // 최신 날짜가 위: 5일(1건), 2일(2건), 1일(1건) → 머리글 위치 0, 2, 5
        val groups = listOf(
            DailyTransactions(day5, listOf(item(breakfast))),
            DailyTransactions(day2, listOf(item(lunch), item(dinner))),
            DailyTransactions(day1, listOf(item(breakfast)))
        )

        assertEquals(0, groups.headerIndexOf(day5))
        assertEquals(2, groups.headerIndexOf(day2))
        assertEquals(5, groups.headerIndexOf(day1))
        // 그날 내역이 없으면 바로 앞(더 이른) 날짜 묶음
        assertEquals(2, groups.headerIndexOf(thisMonth.atDay(3)))
        // 더 늦은 날이면 맨 위 묶음, 더 이른 묶음이 없으면 맨 위
        assertEquals(0, groups.headerIndexOf(thisMonth.atDay(20)))
        assertEquals(0, emptyList<DailyTransactions>().headerIndexOf(day1))
    }

    @Test
    fun itemIndexOf_countsHeadersBeforeRow() {
        val day5 = thisMonth.atDay(5)
        // 5일(1건), 2일(2건) → 줄 위치: 머리글 0, 아침 1, 머리글 2, 점심 3, 저녁 4
        val groups = listOf(
            DailyTransactions(day5, listOf(item(breakfast))),
            DailyTransactions(day2, listOf(item(lunch), item(dinner)))
        )

        assertEquals(1, groups.itemIndexOf(breakfast.id))
        assertEquals(4, groups.itemIndexOf(dinner.id))
        assertEquals(-1, groups.itemIndexOf(999))
        assertEquals(5, groups.rowCount())
    }

    private fun item(transaction: Transaction) = TransactionWithCategory(transaction, food)

    // CSV 내보내기

    @Test
    fun exportClicked_savesThisMonthAndSharesFile() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.ExportClicked)

            assertEquals(
                HomeSideEffect.ShareFile("content://test/pocketjangbu-$thisMonth.csv"),
                awaitItem()
            )
        }
        // 다른 달 거래는 빠지고 이번 달 3건만 저장한다
        assertEquals(3, exportFileRepository.saved.single().rowCount)
        assertFalse(viewModel.uiState.value.isExporting)
    }

    @Test
    fun exportClicked_followsDisplayedMonth() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(HomeIntent.NextMonthClicked)

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.ExportClicked)

            assertEquals(
                HomeSideEffect.ShareFile("content://test/pocketjangbu-$nextMonth.csv"),
                awaitItem()
            )
        }
        assertEquals(1, exportFileRepository.saved.single().rowCount)
    }

    @Test
    fun exportClicked_emptyMonth_showsMessageWithoutFile() = runTest {
        val viewModel = viewModel(FakeTransactionRepository())

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.ExportClicked)

            assertEquals(HomeSideEffect.ShowMessage(R.string.home_export_empty), awaitItem())
        }
        assertTrue(exportFileRepository.saved.isEmpty())
    }

    @Test
    fun exportClicked_saveFailure_showsMessage() = runTest {
        exportFileRepository.failure = IOException("disk full")
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.ExportClicked)

            assertEquals(HomeSideEffect.ShowMessage(R.string.home_export_failed), awaitItem())
        }
        assertFalse(viewModel.uiState.value.isExporting)
    }

    // 프로세스 복원처럼 이미 월이 저장된 상태를 만든다
    private fun savedMonth(month: String) =
        SavedStateHandle(mapOf(HomeViewModel.KEY_MONTH to month))

    private fun transaction(id: Long, date: LocalDate) = Transaction(
        id = id,
        amount = 10_000,
        type = TransactionType.EXPENSE,
        categoryId = food.id,
        date = date,
        createdAt = Instant.parse("2026-01-01T00:00:00Z")
    )

    // 할부 전체 삭제 (#307)

    /** [firstMonth]부터 3개월 할부를 저장하고, 이번 달 회차를 목록에 넣는다 */
    private fun addInstallment(firstMonth: YearMonth): InstallmentWithRounds {
        val whole = Installment(
            id = 5,
            totalAmount = 90_000,
            months = 3,
            interestRate = null,
            firstDate = firstMonth.atDay(3),
            createdAt = Instant.parse("2026-01-01T00:00:00Z")
        ).withRounds(listOf(30_000, 30_000, 30_000), food.id)
        val saved = whole.copy(
            rounds = whole.rounds.mapIndexed { index, round -> round.copy(id = 101L + index) }
        )
        installmentRepository.installments[5] = saved
        val current = saved.rounds.first { YearMonth.from(it.date) == thisMonth }
        runBlocking { transactionRepository.add(current) }
        return saved
    }

    @Test
    fun deleteInstallmentRound_asksFirstAndDismissKeepsAll() {
        addInstallment(firstMonth = thisMonth.minusMonths(1))
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.DeleteRequested(102))

        val target = viewModel.uiState.value.installmentToDelete
        assertEquals(102L, target?.transaction?.id)
        assertEquals(true, target?.hasPastRounds)

        viewModel.onIntent(HomeIntent.InstallmentDeleteDismissed)

        assertNull(viewModel.uiState.value.installmentToDelete)
        assertEquals(1, installmentRepository.installments.size)
        assertTrue(transactionRepository.deleted.isEmpty())
    }

    @Test
    fun deleteInstallment_startedThisMonth_hasNoPastRounds() {
        addInstallment(firstMonth = thisMonth)
        val viewModel = viewModel()

        viewModel.onIntent(HomeIntent.DeleteRequested(101))

        assertEquals(false, viewModel.uiState.value.installmentToDelete?.hasPastRounds)
    }

    @Test
    fun deleteInstallmentConfirmed_deletesAllAndUndoRestoresAll() = runTest {
        val saved = addInstallment(firstMonth = thisMonth.minusMonths(1))
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.DeleteRequested(102))
            viewModel.onIntent(HomeIntent.InstallmentDeleteConfirmed)
            assertEquals(
                HomeSideEffect.ShowDeleteUndo(R.string.home_installment_deleted_message),
                awaitItem()
            )
            assertNull(viewModel.uiState.value.installmentToDelete)
            assertTrue(installmentRepository.installments.isEmpty())

            viewModel.onIntent(HomeIntent.UndoDeleteClicked)
            // 사용자가 민 회차가 보이게 한다
            assertEquals(HomeSideEffect.RevealRestored(102, thisMonth.atDay(3)), awaitItem())
        }
        // 할부 id와 모든 회차 id까지 그대로 되돌린다
        assertEquals(saved, installmentRepository.installments[5])
        assertEquals(1, transactionRepository.added.size)
    }

    @Test
    fun deleteInstallmentConfirmed_failure_showsMessage() = runTest {
        addInstallment(firstMonth = thisMonth)
        installmentRepository.failure = IOException("disk")
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(HomeIntent.DeleteRequested(101))
            viewModel.onIntent(HomeIntent.InstallmentDeleteConfirmed)
            assertEquals(HomeSideEffect.ShowMessage(R.string.home_delete_failed), awaitItem())
        }
        assertEquals(1, installmentRepository.installments.size)
    }
}
