package com.namhs.cashnote.presentation.recurring

import app.cash.turbine.test
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.RecurringAmountRequest
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.usecase.GetRecurringTransactionsUseCase
import com.namhs.cashnote.domain.usecase.ObservePendingRecurringPaymentCountUseCase
import com.namhs.cashnote.domain.usecase.SetRecurringTransactionEnabledUseCase
import com.namhs.cashnote.testing.FakeCategoryRepository
import com.namhs.cashnote.testing.FakeRecurringTransactionRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RecurringListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = Clock.fixed(Instant.parse("2026-12-11T01:00:00Z"), ZoneId.of("Asia/Seoul"))

    private val home = Category(4, "주거·통신", TransactionType.EXPENSE, "home", 0xFF9575CD)
    private val salary = Category(8, "급여", TransactionType.INCOME, "salary", 0xFF81C784)

    private val rent = recurring(id = 1, name = "월세", category = home, dayOfMonth = 25)
    private val pay = recurring(id = 2, name = "급여", category = salary, dayOfMonth = 10)

    private val categoryRepository = FakeCategoryRepository(listOf(home, salary))
    private val recurringRepository = FakeRecurringTransactionRepository(listOf(rent, pay))

    private fun recurring(id: Long, name: String, category: Category, dayOfMonth: Int) =
        RecurringTransaction(
            id = id,
            name = name,
            amount = 100_000,
            type = category.type,
            categoryId = category.id,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            dayOfMonth = dayOfMonth,
            startDate = LocalDate.of(2026, 10, 1)
        )

    private fun viewModel() = RecurringListViewModel(
        getRecurringTransactions = GetRecurringTransactionsUseCase(
            recurringRepository,
            categoryRepository
        ),
        setRecurringTransactionEnabled = SetRecurringTransactionEnabledUseCase(
            recurringRepository,
            clock
        ),
        observePendingCount = ObservePendingRecurringPaymentCountUseCase(recurringRepository)
    )

    @Test
    fun init_loadsItemsInDayOrderWithCategory() {
        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals(listOf(2L, 1L), state.items.map { it.recurring.id })
        assertEquals(listOf(salary, home), state.items.map { it.category })
    }

    @Test
    fun init_empty_isLoadedAndEmpty() {
        recurringRepository.items.value = emptyList()

        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertTrue(state.items.isEmpty())
    }

    @Test
    fun repositoryChange_updatesList() {
        val viewModel = viewModel()

        recurringRepository.items.value = listOf(rent)

        assertEquals(listOf(1L), viewModel.uiState.value.items.map { it.recurring.id })
    }

    @Test
    fun enabledChanged_off_updatesListFromRepository() {
        val viewModel = viewModel()

        viewModel.onIntent(RecurringListIntent.EnabledChanged(id = 1, enabled = false))

        val item = viewModel.uiState.value.items.single { it.recurring.id == 1L }
        assertFalse(item.recurring.enabled)
    }

    @Test
    fun enabledChanged_on_doesNotBackfill() {
        // 9월까지만 기록하고 꺼 둔 반복 거래를 12월 11일에 다시 켠다
        recurringRepository.items.value = listOf(
            rent.copy(enabled = false, lastRecordedDate = LocalDate.of(2026, 9, 25))
        )
        val viewModel = viewModel()

        viewModel.onIntent(RecurringListIntent.EnabledChanged(id = 1, enabled = true))

        val item = viewModel.uiState.value.items.single().recurring
        assertTrue(item.enabled)
        assertEquals(LocalDate.of(2026, 11, 25), item.lastRecordedDate)
    }

    @Test
    fun enabledChanged_failure_showsMessage() = runTest {
        recurringRepository.failure = IOException("disk")
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringListIntent.EnabledChanged(id = 1, enabled = false))

            assertEquals(
                RecurringListSideEffect.ShowMessage(R.string.recurring_toggle_failed),
                awaitItem()
            )
        }
        assertTrue(viewModel.uiState.value.items.single { it.recurring.id == 1L }.recurring.enabled)
    }

    @Test
    fun addClicked_navigatesToNewEdit() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringListIntent.AddClicked)

            assertEquals(RecurringListSideEffect.NavigateToEdit(0), awaitItem())
        }
    }

    @Test
    fun itemClicked_navigatesToEditWithId() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringListIntent.ItemClicked(2))

            assertEquals(RecurringListSideEffect.NavigateToEdit(2), awaitItem())
        }
    }

    @Test
    fun backClicked_navigatesBack() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringListIntent.BackClicked)

            assertEquals(RecurringListSideEffect.NavigateBack, awaitItem())
        }
    }

    // 입력 대기 진입 줄 (#187)

    @Test
    fun pendingCount_followsPendingPayments() {
        val viewModel = viewModel()
        assertEquals(0, viewModel.uiState.value.pendingCount)

        recurringRepository.pendingPayments.value = setOf(
            RecurringAmountRequest(rent.id, LocalDate.of(2026, 11, 25)),
            RecurringAmountRequest(rent.id, LocalDate.of(2026, 12, 25))
        )

        assertEquals(2, viewModel.uiState.value.pendingCount)
    }

    @Test
    fun pendingEntryClicked_navigatesToPendingList() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(RecurringListIntent.PendingEntryClicked)

            assertEquals(RecurringListSideEffect.NavigateToPendingList, awaitItem())
        }
    }
}
