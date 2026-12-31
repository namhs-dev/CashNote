package com.namhs.cashnote.presentation.recurring

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.RecurringAmountRequest
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.usecase.AddRecurringTransactionUseCase
import com.namhs.cashnote.domain.usecase.CountRecurringPendingPaymentsUseCase
import com.namhs.cashnote.domain.usecase.DeleteRecurringTransactionUseCase
import com.namhs.cashnote.domain.usecase.GetCategoriesUseCase
import com.namhs.cashnote.domain.usecase.GetRecurringTransactionUseCase
import com.namhs.cashnote.domain.usecase.UpdateRecurringTransactionUseCase
import com.namhs.cashnote.testing.FakeCategoryRepository
import com.namhs.cashnote.testing.FakeRecurringTransactionRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RecurringEditViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** 2026-12-11 10:00 (Asia/Seoul) */
    private val clock = Clock.fixed(Instant.parse("2026-12-11T01:00:00Z"), ZoneId.of("Asia/Seoul"))
    private val today = LocalDate.of(2026, 12, 11)

    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFFF8A65)
    private val home = Category(4, "주거·통신", TransactionType.EXPENSE, "home", 0xFF9575CD)
    private val salary = Category(8, "급여", TransactionType.INCOME, "salary", 0xFF81C784)

    private val stored = RecurringTransaction(
        id = 7,
        name = "통신비",
        amount = 55_000,
        type = TransactionType.EXPENSE,
        categoryId = home.id,
        paymentMethod = PaymentMethod.BANK_TRANSFER,
        dayOfMonth = 25,
        startDate = LocalDate.of(2026, 10, 1),
        enabled = false,
        lastRecordedDate = LocalDate.of(2026, 9, 25)
    )

    private val categoryRepository = FakeCategoryRepository(listOf(food, home, salary))
    private val recurringRepository = FakeRecurringTransactionRepository(listOf(stored))

    private fun viewModel(recurringId: Long = 0) = RecurringEditViewModel(
        savedStateHandle = SavedStateHandle(
            mapOf(RecurringEditViewModel.ARG_RECURRING_ID to recurringId)
        ),
        clock = clock,
        getRecurringTransaction = GetRecurringTransactionUseCase(recurringRepository),
        getCategories = GetCategoriesUseCase(categoryRepository),
        addRecurringTransaction = AddRecurringTransactionUseCase(recurringRepository, clock),
        updateRecurringTransaction = UpdateRecurringTransactionUseCase(recurringRepository, clock),
        deleteRecurringTransaction = DeleteRecurringTransactionUseCase(recurringRepository),
        countPendingPayments = CountRecurringPendingPaymentsUseCase(recurringRepository)
    )

    private fun RecurringEditViewModel.fillValidForm() {
        onIntent(RecurringEditIntent.AmountChanged("17000"))
        onIntent(RecurringEditIntent.CategorySelected(food.id))
        onIntent(RecurringEditIntent.NameChanged("  넷플릭스 "))
    }

    // 새로 추가

    @Test
    fun new_startsWithTodayAndExpenseCategories() {
        val state = viewModel().uiState.value

        assertFalse(state.isEditMode)
        assertEquals(11, state.dayOfMonth)
        assertEquals(today, state.startDate)
        assertEquals(PaymentMethod.CARD, state.paymentMethod)
        assertEquals(listOf(food, home), state.categories)
    }

    @Test
    fun save_new_addsEnabledRecurringAndNavigatesBack() = runTest {
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onIntent(RecurringEditIntent.DayOfMonthSelected(31))

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringEditIntent.SaveClicked)

            assertEquals(RecurringEditSideEffect.NavigateBack, awaitItem())
        }
        val added = recurringRepository.items.value.single { it.id != stored.id }
        assertEquals("넷플릭스", added.name)
        assertEquals(17_000L, added.amount)
        assertEquals(food.id, added.categoryId)
        assertEquals(31, added.dayOfMonth)
        assertEquals(today, added.startDate)
        assertTrue(added.enabled)
        // 오늘(11일) 등록한 31일 결제는 소급할 결제일(11월 30일)이 시작일보다 앞이라 비어 있다
        assertNull(added.lastRecordedDate)
    }

    @Test
    fun save_invalid_showsAllErrorsAndDoesNotSave() {
        val viewModel = viewModel()
        viewModel.onIntent(RecurringEditIntent.NameChanged("   "))

        viewModel.onIntent(RecurringEditIntent.SaveClicked)

        val state = viewModel.uiState.value
        assertTrue(state.isAmountError)
        assertTrue(state.isCategoryError)
        assertTrue(state.isNameError)
        assertEquals(listOf(stored), recurringRepository.items.value)
    }

    // 오류가 남은 채 다시 눌러도 칸이 다시 흔들려야 한다 (#363)
    @Test
    fun save_invalid_notifiesEveryTime() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            repeat(2) {
                viewModel.onIntent(RecurringEditIntent.SaveClicked)
                assertEquals(RecurringEditSideEffect.InputRejected, awaitItem())
            }
            expectNoEvents()
        }
    }

    @Test
    fun save_zeroAmount_isError() {
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onIntent(RecurringEditIntent.AmountChanged("0"))

        viewModel.onIntent(RecurringEditIntent.SaveClicked)

        assertTrue(viewModel.uiState.value.isAmountError)
    }

    @Test
    fun editing_clearsErrors() {
        val viewModel = viewModel()
        viewModel.onIntent(RecurringEditIntent.SaveClicked)

        viewModel.fillValidForm()

        val state = viewModel.uiState.value
        assertFalse(state.isAmountError)
        assertFalse(state.isCategoryError)
        assertFalse(state.isNameError)
    }

    @Test
    fun amountChanged_keepsDigitsOnly() {
        val viewModel = viewModel()

        viewModel.onIntent(RecurringEditIntent.AmountChanged("1,7000.5원"))

        assertEquals("17000", viewModel.uiState.value.amountInput)
    }

    @Test
    fun typeChanged_resetsCategoryAndLoadsIncomeCategories() {
        val viewModel = viewModel()
        viewModel.onIntent(RecurringEditIntent.CategorySelected(food.id))

        viewModel.onIntent(RecurringEditIntent.TypeChanged(TransactionType.INCOME))

        val state = viewModel.uiState.value
        assertNull(state.selectedCategoryId)
        assertEquals(listOf(salary), state.categories)
    }

    @Test
    fun monthEndHint_onlyFor29To31() {
        val viewModel = viewModel()

        viewModel.onIntent(RecurringEditIntent.DayOfMonthSelected(28))
        assertFalse(viewModel.uiState.value.showsMonthEndHint)

        viewModel.onIntent(RecurringEditIntent.DayOfMonthSelected(29))
        assertTrue(viewModel.uiState.value.showsMonthEndHint)
    }

    @Test
    fun save_failure_showsMessageAndAllowsRetry() = runTest {
        recurringRepository.failure = IOException("disk")
        val viewModel = viewModel()
        viewModel.fillValidForm()

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringEditIntent.SaveClicked)

            assertEquals(
                RecurringEditSideEffect.ShowMessage(R.string.recurring_save_failed),
                awaitItem()
            )
        }
        assertFalse(viewModel.uiState.value.isSaving)
    }

    // 금액 변동

    @Test
    fun save_amountVaries_withoutAmount_savesZero() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(RecurringEditIntent.AmountVariesChanged(true))
        viewModel.onIntent(RecurringEditIntent.CategorySelected(food.id))
        viewModel.onIntent(RecurringEditIntent.NameChanged("가스비"))

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringEditIntent.SaveClicked)

            assertEquals(RecurringEditSideEffect.NavigateBack, awaitItem())
        }
        val added = recurringRepository.items.value.single { it.id != stored.id }
        assertTrue(added.amountVaries)
        assertEquals(0L, added.amount)
    }

    @Test
    fun save_amountVaries_zeroTyped_savesZeroWithoutError() = runTest {
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onIntent(RecurringEditIntent.AmountVariesChanged(true))
        viewModel.onIntent(RecurringEditIntent.AmountChanged("0"))

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringEditIntent.SaveClicked)

            assertEquals(RecurringEditSideEffect.NavigateBack, awaitItem())
        }
        assertEquals(0L, recurringRepository.items.value.single { it.id != stored.id }.amount)
    }

    @Test
    fun save_amountVaries_withExpectedAmount_keepsIt() = runTest {
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onIntent(RecurringEditIntent.AmountVariesChanged(true))

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringEditIntent.SaveClicked)

            assertEquals(RecurringEditSideEffect.NavigateBack, awaitItem())
        }
        val added = recurringRepository.items.value.single { it.id != stored.id }
        assertTrue(added.amountVaries)
        assertEquals(17_000L, added.amount)
    }

    @Test
    fun save_fixedAfterTurningOff_requiresAmount() {
        val viewModel = viewModel()
        viewModel.onIntent(RecurringEditIntent.AmountVariesChanged(true))
        viewModel.onIntent(RecurringEditIntent.CategorySelected(food.id))
        viewModel.onIntent(RecurringEditIntent.NameChanged("가스비"))
        viewModel.onIntent(RecurringEditIntent.AmountVariesChanged(false))

        viewModel.onIntent(RecurringEditIntent.SaveClicked)

        assertTrue(viewModel.uiState.value.isAmountError)
        assertEquals(listOf(stored), recurringRepository.items.value)
    }

    @Test
    fun amountVariesChanged_clearsAmountError() {
        val viewModel = viewModel()
        viewModel.onIntent(RecurringEditIntent.SaveClicked)
        assertTrue(viewModel.uiState.value.isAmountError)

        viewModel.onIntent(RecurringEditIntent.AmountVariesChanged(true))

        assertTrue(viewModel.uiState.value.amountVaries)
        assertFalse(viewModel.uiState.value.isAmountError)
    }

    @Test
    fun edit_amountVariesWithoutAmount_loadsEmptyAmount() {
        recurringRepository.items.value = listOf(stored.copy(amountVaries = true, amount = 0))

        val state = viewModel(recurringId = stored.id).uiState.value

        assertTrue(state.amountVaries)
        assertEquals("", state.amountInput)
    }

    @Test
    fun edit_turnOnAmountVaries_isSavedAndReloaded() = runTest {
        val viewModel = viewModel(recurringId = stored.id)
        viewModel.onIntent(RecurringEditIntent.AmountVariesChanged(true))

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringEditIntent.SaveClicked)

            assertEquals(RecurringEditSideEffect.NavigateBack, awaitItem())
        }
        val reloaded = viewModel(recurringId = stored.id).uiState.value
        assertTrue(reloaded.amountVaries)
        assertEquals("55000", reloaded.amountInput)
    }

    // 수정

    @Test
    fun edit_loadsStoredValues() {
        val state = viewModel(recurringId = stored.id).uiState.value

        assertTrue(state.isEditMode)
        assertFalse(state.isLoading)
        assertEquals("통신비", state.name)
        assertEquals("55000", state.amountInput)
        assertEquals(home.id, state.selectedCategoryId)
        assertEquals(PaymentMethod.BANK_TRANSFER, state.paymentMethod)
        assertEquals(25, state.dayOfMonth)
        assertEquals(LocalDate.of(2026, 10, 1), state.startDate)
    }

    @Test
    fun edit_missing_showsMessageAndNavigatesBack() = runTest {
        val viewModel = viewModel(recurringId = 99)

        viewModel.sideEffect.test {
            assertEquals(
                RecurringEditSideEffect.ShowMessage(R.string.recurring_not_found),
                awaitItem()
            )
            assertEquals(RecurringEditSideEffect.NavigateBack, awaitItem())
        }
    }

    @Test
    fun save_edit_updatesAndKeepsEnabled() = runTest {
        val viewModel = viewModel(recurringId = stored.id)
        viewModel.onIntent(RecurringEditIntent.AmountChanged("60000"))

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringEditIntent.SaveClicked)

            assertEquals(RecurringEditSideEffect.NavigateBack, awaitItem())
        }
        val updated = recurringRepository.items.value.single()
        assertEquals(60_000L, updated.amount)
        assertFalse(updated.enabled)
        // 금액만 바꿨으므로 마지막 기록일은 그대로다
        assertEquals(LocalDate.of(2026, 9, 25), updated.lastRecordedDate)
    }

    @Test
    fun save_edit_dayChanged_doesNotBackfill() = runTest {
        val viewModel = viewModel(recurringId = stored.id)
        viewModel.onIntent(RecurringEditIntent.DayOfMonthSelected(5))

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringEditIntent.SaveClicked)

            assertEquals(RecurringEditSideEffect.NavigateBack, awaitItem())
        }
        val updated = recurringRepository.items.value.single()
        assertEquals(LocalDate.of(2026, 12, 5), updated.lastRecordedDate)
    }

    // 삭제

    @Test
    fun deleteClicked_new_doesNothing() {
        val viewModel = viewModel()

        viewModel.onIntent(RecurringEditIntent.DeleteClicked)

        assertFalse(viewModel.uiState.value.isConfirmingDelete)
    }

    @Test
    fun deleteConfirmed_deletesAndNavigatesBack() = runTest {
        val viewModel = viewModel(recurringId = stored.id)
        viewModel.onIntent(RecurringEditIntent.DeleteClicked)
        assertTrue(viewModel.uiState.value.isConfirmingDelete)

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringEditIntent.DeleteConfirmed)

            assertEquals(RecurringEditSideEffect.NavigateBack, awaitItem())
        }
        assertTrue(recurringRepository.items.value.isEmpty())
    }

    @Test
    fun deleteClicked_noPending_countIsZero() {
        val viewModel = viewModel(recurringId = stored.id)

        viewModel.onIntent(RecurringEditIntent.DeleteClicked)

        assertTrue(viewModel.uiState.value.isConfirmingDelete)
        assertEquals(0, viewModel.uiState.value.pendingPaymentCount)
    }

    @Test
    fun deleteClicked_countsPendingOfThisRecurringOnly() {
        recurringRepository.items.value = listOf(stored, stored.copy(id = 8, name = "가스비"))
        recurringRepository.pendingPayments.value = setOf(
            RecurringAmountRequest(stored.id, LocalDate.of(2026, 10, 25)),
            RecurringAmountRequest(stored.id, LocalDate.of(2026, 11, 25)),
            RecurringAmountRequest(8, LocalDate.of(2026, 11, 25))
        )
        val viewModel = viewModel(recurringId = stored.id)

        viewModel.onIntent(RecurringEditIntent.DeleteClicked)

        assertTrue(viewModel.uiState.value.isConfirmingDelete)
        assertEquals(2, viewModel.uiState.value.pendingPaymentCount)
    }

    @Test
    fun deleteCancelled_closesDialog() {
        val viewModel = viewModel(recurringId = stored.id)
        viewModel.onIntent(RecurringEditIntent.DeleteClicked)

        viewModel.onIntent(RecurringEditIntent.DeleteCancelled)

        assertFalse(viewModel.uiState.value.isConfirmingDelete)
        assertEquals(listOf(stored), recurringRepository.items.value)
    }

    @Test
    fun delete_failure_showsMessageAndKeepsData() = runTest {
        val viewModel = viewModel(recurringId = stored.id)
        recurringRepository.failure = IOException("disk")
        viewModel.onIntent(RecurringEditIntent.DeleteClicked)

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringEditIntent.DeleteConfirmed)

            assertEquals(
                RecurringEditSideEffect.ShowMessage(R.string.recurring_delete_failed),
                awaitItem()
            )
        }
        val state = viewModel.uiState.value
        assertFalse(state.isSaving)
        assertFalse(state.isConfirmingDelete)
        assertEquals(listOf(stored), recurringRepository.items.value)
    }

    // 저장 중 중복 방지

    @Test
    fun saving_blocksSecondSave() = runTest {
        val gate = CompletableDeferred<Unit>()
        recurringRepository.addGate = gate
        val viewModel = viewModel()
        viewModel.fillValidForm()

        viewModel.onIntent(RecurringEditIntent.SaveClicked)
        assertTrue(viewModel.uiState.value.isSaving)
        assertFalse(viewModel.uiState.value.isSaveEnabled)
        viewModel.onIntent(RecurringEditIntent.SaveClicked)
        gate.complete(Unit)

        assertEquals(1, recurringRepository.addCount)
        assertEquals(2, recurringRepository.items.value.size)
    }

    @Test
    fun deleteConfirmed_withoutDialog_isIgnored() = runTest {
        val viewModel = viewModel(recurringId = stored.id)
        viewModel.onIntent(RecurringEditIntent.DeleteClicked)
        // 첫 삭제가 실패하면 확인 창이 닫히므로, 그 뒤에 들어온 확인은 무시한다
        recurringRepository.failure = IOException("disk")

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringEditIntent.DeleteConfirmed)
            viewModel.onIntent(RecurringEditIntent.DeleteConfirmed)

            // 두 번 눌러도 실패 안내는 한 번뿐이다
            assertEquals(
                RecurringEditSideEffect.ShowMessage(R.string.recurring_delete_failed),
                awaitItem()
            )
            expectNoEvents()
        }
    }
}
