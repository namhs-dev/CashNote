package com.namhs.cashnote.presentation.pending

import app.cash.turbine.test
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.RecurringAmountRequest
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.usecase.GetPendingRecurringPaymentsUseCase
import com.namhs.cashnote.domain.usecase.RestoreRecurringPaymentUseCase
import com.namhs.cashnote.domain.usecase.SkipRecurringPaymentUseCase
import com.namhs.cashnote.testing.FakeCategoryRepository
import com.namhs.cashnote.testing.FakeNotifier
import com.namhs.cashnote.testing.FakeRecurringTransactionRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 금액 입력 대기 목록의 표시·이동·건너뛰기와 실행 취소 (#187) */
class PendingPaymentListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val home = Category(4, "주거·통신", TransactionType.EXPENSE, "home", 0xFF9575CD)

    private val gas = recurring(id = 1, name = "가스비", dayOfMonth = 20)
    private val power = recurring(id = 2, name = "전기세", dayOfMonth = 10)

    private val nov20 = LocalDate.of(2026, 11, 20)
    private val dec10 = LocalDate.of(2026, 12, 10)
    private val dec20 = LocalDate.of(2026, 12, 20)

    private val categoryRepository = FakeCategoryRepository(listOf(home))
    private val recurringRepository = FakeRecurringTransactionRepository(listOf(gas, power)).apply {
        pendingPayments.value = setOf(
            RecurringAmountRequest(gas.id, dec20),
            RecurringAmountRequest(power.id, dec10),
            RecurringAmountRequest(gas.id, nov20)
        )
    }
    private val notifier = FakeNotifier()

    private fun recurring(id: Long, name: String, dayOfMonth: Int) = RecurringTransaction(
        id = id,
        name = name,
        amount = 52_000,
        type = TransactionType.EXPENSE,
        categoryId = home.id,
        paymentMethod = PaymentMethod.BANK_TRANSFER,
        dayOfMonth = dayOfMonth,
        startDate = LocalDate.of(2026, 10, 1),
        amountVaries = true
    )

    private fun viewModel() = PendingPaymentListViewModel(
        getPendingPayments = GetPendingRecurringPaymentsUseCase(
            recurringRepository,
            categoryRepository
        ),
        skipPayment = SkipRecurringPaymentUseCase(recurringRepository, notifier),
        restorePayment = RestoreRecurringPaymentUseCase(recurringRepository)
    )

    private fun PendingPaymentListUiState.keys() =
        items.map { it.payment.recurring.id to it.payment.dueDate }

    @Test
    fun init_loadsOldestFirstWithCategory() {
        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals(listOf(gas.id to nov20, power.id to dec10, gas.id to dec20), state.keys())
        assertTrue(state.items.all { it.category == home })
    }

    @Test
    fun init_noPending_isLoadedAndEmpty() {
        recurringRepository.pendingPayments.value = emptySet()

        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertTrue(state.items.isEmpty())
    }

    @Test
    fun itemClicked_navigatesToRecordWithDueDate() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(PendingPaymentListIntent.ItemClicked(gas.id, nov20))

            assertEquals(PendingPaymentListSideEffect.NavigateToRecord(gas.id, nov20), awaitItem())
        }
    }

    @Test
    fun backClicked_navigatesBack() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(PendingPaymentListIntent.BackClicked)

            assertEquals(PendingPaymentListSideEffect.NavigateBack, awaitItem())
        }
    }

    @Test
    fun skipClicked_removesRowAndOffersUndo() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(PendingPaymentListIntent.SkipClicked(gas.id, nov20))

            assertEquals(PendingPaymentListSideEffect.ShowSkipUndo("가스비"), awaitItem())
        }
        assertEquals(listOf(power.id to dec10, gas.id to dec20), viewModel.uiState.value.keys())
        assertEquals(listOf(gas.id to nov20), notifier.recurringAmountCanceled)
    }

    @Test
    fun undoSkip_bringsRowBack() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(PendingPaymentListIntent.SkipClicked(gas.id, nov20))

        viewModel.onIntent(PendingPaymentListIntent.UndoSkipClicked)

        assertEquals(
            listOf(gas.id to nov20, power.id to dec10, gas.id to dec20),
            viewModel.uiState.value.keys()
        )
    }

    @Test
    fun undoSkip_restoresOnlyLastSkippedOnce() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(PendingPaymentListIntent.SkipClicked(gas.id, nov20))
        viewModel.onIntent(PendingPaymentListIntent.SkipClicked(power.id, dec10))

        // 실행 취소는 마지막에 건너뛴 것만 되돌리고, 두 번째 실행 취소는 무시한다
        viewModel.onIntent(PendingPaymentListIntent.UndoSkipClicked)
        viewModel.onIntent(PendingPaymentListIntent.UndoSkipClicked)

        assertEquals(listOf(power.id to dec10, gas.id to dec20), viewModel.uiState.value.keys())
    }

    @Test
    fun undoSkip_recurringDeletedMeanwhile_doesNothing() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(PendingPaymentListIntent.SkipClicked(gas.id, nov20))
        recurringRepository.delete(gas)

        viewModel.onIntent(PendingPaymentListIntent.UndoSkipClicked)

        assertEquals(listOf(power.id to dec10), viewModel.uiState.value.keys())
    }

    @Test
    fun skip_failure_showsMessageAndKeepsRow() = runTest {
        val viewModel = viewModel()
        recurringRepository.failure = IOException("disk")

        viewModel.sideEffect.test {
            viewModel.onIntent(PendingPaymentListIntent.SkipClicked(gas.id, nov20))

            assertEquals(
                PendingPaymentListSideEffect.ShowMessage(R.string.pending_skip_failed),
                awaitItem()
            )
        }
        assertEquals(3, viewModel.uiState.value.items.size)
    }
}
