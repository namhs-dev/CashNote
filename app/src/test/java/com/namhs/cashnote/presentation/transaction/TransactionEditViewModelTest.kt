package com.namhs.cashnote.presentation.transaction

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.BudgetLevel
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.ExchangeRate
import com.namhs.cashnote.domain.model.ForeignAmount
import com.namhs.cashnote.domain.model.Installment
import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.model.RecurringAmountRequest
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.model.withRounds
import com.namhs.cashnote.domain.usecase.AddInstallmentUseCase
import com.namhs.cashnote.domain.usecase.AddTransactionUseCase
import com.namhs.cashnote.domain.usecase.CheckBudgetAlertUseCase
import com.namhs.cashnote.domain.usecase.ConvertInstallmentToTransactionUseCase
import com.namhs.cashnote.domain.usecase.ConvertTransactionToInstallmentUseCase
import com.namhs.cashnote.domain.usecase.GetBudgetStatusUseCase
import com.namhs.cashnote.domain.usecase.GetCategoriesUseCase
import com.namhs.cashnote.domain.usecase.GetDefaultCurrencyUseCase
import com.namhs.cashnote.domain.usecase.GetExchangeRatesUseCase
import com.namhs.cashnote.domain.usecase.GetInstallmentUseCase
import com.namhs.cashnote.domain.usecase.GetPendingCardPaymentUseCase
import com.namhs.cashnote.domain.usecase.GetRecurringTransactionUseCase
import com.namhs.cashnote.domain.usecase.GetTransactionUseCase
import com.namhs.cashnote.domain.usecase.ObserveNetworkStatusUseCase
import com.namhs.cashnote.domain.usecase.ObserveShouldHideAmountUseCase
import com.namhs.cashnote.domain.usecase.RecordCardPaymentUseCase
import com.namhs.cashnote.domain.usecase.RecordRecurringPaymentUseCase
import com.namhs.cashnote.domain.usecase.RefreshExchangeRatesUseCase
import com.namhs.cashnote.domain.usecase.ShouldHideAmountUseCase
import com.namhs.cashnote.domain.usecase.UpdateInstallmentUseCase
import com.namhs.cashnote.domain.usecase.UpdateTransactionUseCase
import com.namhs.cashnote.testing.FakeAppLockRepository
import com.namhs.cashnote.testing.FakeBudgetRepository
import com.namhs.cashnote.testing.FakeCardPaymentRepository
import com.namhs.cashnote.testing.FakeCategoryRepository
import com.namhs.cashnote.testing.FakeExchangeRateRepository
import com.namhs.cashnote.testing.FakeInstallmentRepository
import com.namhs.cashnote.testing.FakeNetworkMonitor
import com.namhs.cashnote.testing.FakeNotifier
import com.namhs.cashnote.testing.FakeRecurringTransactionRepository
import com.namhs.cashnote.testing.FakeSettingsRepository
import com.namhs.cashnote.testing.FakeTransactionRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import java.io.IOException
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TransactionEditViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)
    private val transport = Category(2, "교통", TransactionType.EXPENSE, "transport", 0xFF64B5F6)
    private val salary = Category(3, "급여", TransactionType.INCOME, "salary", 0xFF81C784)

    private val existing = Transaction(
        id = 7,
        amount = 12_500,
        type = TransactionType.EXPENSE,
        categoryId = food.id,
        memo = "점심",
        date = LocalDate.of(2026, 11, 9),
        createdAt = Instant.parse("2026-11-09T03:15:30Z")
    )

    private val friday = LocalDate.of(2026, 11, 13)
    private val updatedAt = Instant.parse("2026-11-13T03:00:00Z")
    private val usd = ExchangeRate("USD", "미국 달러", 1, BigDecimal("1450.5"), friday, updatedAt)
    private val jpy = ExchangeRate("JPY", "일본 옌", 100, BigDecimal("935.12"), friday, updatedAt)
    private val eur = ExchangeRate("EUR", "유로", 1, BigDecimal("1600"), friday, updatedAt)

    // 20유로를 1유로 = 1,500원으로 저장한 기존 외화 거래
    private val existingForeign = existing.copy(
        id = 8,
        amount = 30_000,
        foreign = ForeignAmount("EUR", BigDecimal("20.00"), BigDecimal("1500"))
    )

    private val transactionRepository = FakeTransactionRepository(listOf(existing, existingForeign))
    private val installmentRepository =
        FakeInstallmentRepository(transactions = transactionRepository)
    private val categoryRepository = FakeCategoryRepository(listOf(food, transport, salary))
    private val exchangeRateRepository = FakeExchangeRateRepository()
    private val networkMonitor = FakeNetworkMonitor()
    private val settingsRepository = FakeSettingsRepository()
    private val budgetRepository = FakeBudgetRepository()
    private val notifier = FakeNotifier()

    // 예상 금액을 넣어 둔 금액 변동 반복 거래 (#104)
    private val gasBill = RecurringTransaction(
        id = 9,
        name = "가스비",
        amount = 52_000,
        type = TransactionType.EXPENSE,
        categoryId = transport.id,
        paymentMethod = PaymentMethod.BANK_TRANSFER,
        dayOfMonth = 20,
        startDate = LocalDate.of(2026, 10, 1),
        amountVaries = true
    )
    private val recurringRepository = FakeRecurringTransactionRepository(listOf(gasBill))

    // 카드 결제 대기 (#130). 한국 시간 낮이라 어느 시간대에서도 날짜가 크게 어긋나지 않는다
    private val cardPaymentRepository = FakeCardPaymentRepository()
    private val cardPostedAt = Instant.parse("2026-12-15T03:34:00Z")

    // 반복 거래 금액 입력 알림으로 열기 (#104)

    @Test
    fun init_fromRecurring_fillsFormWithoutAmount() {
        // 기본 통화를 외화로 정해 두어도 반복 거래는 원화로 채운다
        settingsRepository.defaultCurrency.value = "USD"
        val dueDate = LocalDate.of(2026, 11, 20)

        val state = viewModel(recurringId = gasBill.id, recurringDueDate = dueDate).uiState.value

        assertFalse(state.isEditMode)
        assertFalse(state.isLoading)
        assertNull(state.currencyCode)
        assertEquals(TransactionType.EXPENSE, state.type)
        assertEquals(transport.id, state.selectedCategoryId)
        assertEquals("가스비", state.memo)
        assertEquals(PaymentMethod.BANK_TRANSFER, state.paymentMethod)
        assertEquals(dueDate, state.date)
        assertEquals("", state.amountInput)
        assertEquals(52_000L, state.expectedAmount)
    }

    @Test
    fun init_fromRecurringWithoutExpectedAmount_hasNoHint() {
        recurringRepository.items.value = listOf(gasBill.copy(amount = 0))

        val state = viewModel(
            recurringId = gasBill.id,
            recurringDueDate = LocalDate.of(2026, 11, 20)
        ).uiState.value

        assertNull(state.expectedAmount)
    }

    @Test
    fun init_fromDeletedRecurring_opensBlankFormWithMessage() = runTest {
        val viewModel = viewModel(recurringId = 99, recurringDueDate = LocalDate.of(2026, 11, 20))

        viewModel.sideEffect.test {
            assertEquals(
                TransactionEditSideEffect.ShowMessage(R.string.recurring_not_found),
                awaitItem()
            )
        }
        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.selectedCategoryId)
        assertEquals("", state.memo)
    }

    @Test
    fun saveFromRecurring_recordsEnteredAmountOnDueDate() = runTest {
        val dueDate = LocalDate.of(2026, 11, 20)
        val viewModel = viewModel(recurringId = gasBill.id, recurringDueDate = dueDate)
        viewModel.onIntent(TransactionEditIntent.AmountChanged("48300"))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            val savedId = recurringRepository.recordedTransactions.single().id
            assertEquals(SavedRecord(savedId, dueDate), awaitSaved())
        }
        // 반복 거래 결제는 대기 해소와 한 트랜잭션으로 저장한다 (#187)
        assertTrue(transactionRepository.added.isEmpty())
        val saved = recurringRepository.recordedTransactions.single()
        assertEquals(48_300L, saved.amount)
        assertEquals(dueDate, saved.date)
        assertEquals("가스비", saved.memo)
        assertEquals(transport.id, saved.categoryId)
        assertEquals(PaymentMethod.BANK_TRANSFER, saved.paymentMethod)
        assertNull(saved.foreign)
    }

    @Test
    fun saveFromRecurring_removesPendingAndClosesNotification() = runTest {
        val dueDate = LocalDate.of(2026, 11, 20)
        val other = RecurringAmountRequest(gasBill.id, LocalDate.of(2026, 10, 20))
        recurringRepository.pendingPayments.value =
            setOf(RecurringAmountRequest(gasBill.id, dueDate), other)
        val viewModel = viewModel(recurringId = gasBill.id, recurringDueDate = dueDate)
        viewModel.onIntent(TransactionEditIntent.AmountChanged("48300"))
        // 날짜를 바꿔 저장해도 연 결제일의 대기가 빠진다
        viewModel.onIntent(TransactionEditIntent.DateSelected(LocalDate.of(2026, 11, 21)))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        assertEquals(setOf(other), recurringRepository.pendingPayments.value)
        assertEquals(listOf(gasBill.id to dueDate), notifier.recurringAmountCanceled)
        assertEquals(
            LocalDate.of(2026, 11, 21),
            recurringRepository.recordedTransactions.single().date
        )
    }

    @Test
    fun saveFromRecurring_withoutPending_stillSaves() = runTest {
        val viewModel = viewModel(
            recurringId = gasBill.id,
            recurringDueDate = LocalDate.of(2026, 11, 20)
        )
        viewModel.onIntent(TransactionEditIntent.AmountChanged("48300"))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        assertEquals(48_300L, recurringRepository.recordedTransactions.single().amount)
    }

    @Test
    fun saveNewTransaction_doesNotTouchPending() = runTest {
        val pending = RecurringAmountRequest(gasBill.id, LocalDate.of(2026, 11, 20))
        recurringRepository.pendingPayments.value = setOf(pending)
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.AmountChanged("10000"))
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        assertEquals(1, transactionRepository.added.size)
        assertEquals(setOf(pending), recurringRepository.pendingPayments.value)
        assertTrue(notifier.recurringAmountCanceled.isEmpty())
    }

    // 카드 결제 대기에서 열기 (#130)

    @Test
    fun init_fromCardPayment_fillsAmountDateAndCard() {
        // 기본 통화를 외화로 정해 두어도 카드 결제 알림은 원화로 채운다
        settingsRepository.defaultCurrency.value = "USD"
        addCardPayment()

        val state = viewModel(cardPaymentId = 1).uiState.value

        assertFalse(state.isEditMode)
        assertFalse(state.isLoading)
        assertNull(state.currencyCode)
        assertEquals(TransactionType.EXPENSE, state.type)
        assertEquals("12000", state.amountInput)
        assertEquals(cardPostedAt.atZone(ZoneId.systemDefault()).toLocalDate(), state.date)
        assertEquals(PaymentMethod.CARD, state.paymentMethod)
        assertEquals(CardCompany.SAMSUNG, state.cardCompany)
        // 카테고리와 메모는 사용자가 채운다
        assertNull(state.selectedCategoryId)
        assertEquals("", state.memo)
    }

    @Test
    fun memoHint_fromCardPayment_showsOnlyWhileMemoEmpty() {
        addCardPayment()
        val viewModel = viewModel(cardPaymentId = 1)
        assertEquals(CardCompany.SAMSUNG, viewModel.uiState.value.memoHintCompany)

        viewModel.onIntent(TransactionEditIntent.MemoChanged("점"))
        assertNull(viewModel.uiState.value.memoHintCompany)

        // 메모를 다 지우면 다시 보인다
        viewModel.onIntent(TransactionEditIntent.MemoChanged(""))
        assertEquals(CardCompany.SAMSUNG, viewModel.uiState.value.memoHintCompany)
    }

    @Test
    fun memoHint_otherForms_neverShown() {
        // 새 거래, 수정, 반복 거래 결제는 카드사가 없으므로 메모 칸 아래 안내가 없다
        assertNull(viewModel().uiState.value.memoHintCompany)
        assertNull(viewModel(transactionId = existing.id).uiState.value.memoHintCompany)
        assertNull(
            viewModel(recurringId = gasBill.id, recurringDueDate = LocalDate.of(2026, 11, 20))
                .uiState.value.memoHintCompany
        )
    }

    @Test
    fun init_fromMissingCardPayment_showsMessageAndEmptyForm() = runTest {
        val viewModel = viewModel(cardPaymentId = 99)

        viewModel.sideEffect.test {
            assertEquals(
                TransactionEditSideEffect.ShowMessage(R.string.card_payment_not_found),
                awaitItem()
            )
        }
        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("", state.amountInput)
        assertNull(state.cardCompany)
    }

    @Test
    fun saveFromCardPayment_recordsAndRemovesPending() = runTest {
        addCardPayment()
        addCardPayment(amount = 8_000)
        val viewModel = viewModel(cardPaymentId = 1)
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))
        viewModel.onIntent(TransactionEditIntent.MemoChanged("점심"))
        // 날짜를 바꿔 저장해도 연 대기가 빠진다
        viewModel.onIntent(TransactionEditIntent.DateSelected(LocalDate.of(2026, 12, 14)))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            assertEquals(SavedRecord(1, LocalDate.of(2026, 12, 14)), awaitSaved())
        }
        // 대기 해소와 한 트랜잭션으로 저장한다
        assertTrue(transactionRepository.added.isEmpty())
        val saved = cardPaymentRepository.recorded.single()
        assertEquals(12_000L, saved.amount)
        assertEquals(LocalDate.of(2026, 12, 14), saved.date)
        assertEquals("점심", saved.memo)
        assertEquals(food.id, saved.categoryId)
        assertEquals(PaymentMethod.CARD, saved.paymentMethod)
        assertEquals(listOf(2L), cardPaymentRepository.pending.value.map { it.id })
    }

    @Test
    fun saveFromCardPayment_failure_keepsPendingAndShowsMessage() = runTest {
        addCardPayment()
        cardPaymentRepository.failRecord = true
        val viewModel = viewModel(cardPaymentId = 1)
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            assertEquals(
                TransactionEditSideEffect.ShowMessage(R.string.transaction_save_failed),
                awaitItem()
            )
        }
        assertEquals(1, cardPaymentRepository.pending.value.size)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    private fun addCardPayment(amount: Long = 12_000) = runBlocking {
        cardPaymentRepository.addPending(
            PendingCardPayment(
                company = CardCompany.SAMSUNG,
                amount = amount,
                postedAt = cardPostedAt,
                source = CardNotificationSource.SMS
            )
        )
    }

    // 초기 상태

    @Test
    fun init_newTransaction_startsAsExpenseWithExpenseCategories() {
        val state = viewModel().uiState.value

        assertFalse(state.isEditMode)
        assertEquals(TransactionType.EXPENSE, state.type)
        assertEquals(listOf(food, transport), state.categories)
    }

    @Test
    fun init_editMode_fillsFormWithTransaction() {
        val state = viewModel(transactionId = existing.id).uiState.value

        assertTrue(state.isEditMode)
        assertFalse(state.isLoading)
        assertEquals("12500", state.amountInput)
        assertEquals(food.id, state.selectedCategoryId)
        assertEquals(existing.date, state.date)
        assertEquals("점심", state.memo)
    }

    @Test
    fun backClicked_navigatesBackWithoutSaveCompleted() = runTest {
        // 저장하지 않고 돌아갈 때는 확인 진동이 울리지 않도록 NavigateBack을 보낸다 (#280)
        val viewModel = viewModel()
        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.BackClicked)
            assertEquals(TransactionEditSideEffect.NavigateBack, awaitItem())
        }
    }

    @Test
    fun init_missingTransaction_showsMessageAndNavigatesBack() = runTest {
        viewModel(transactionId = 99).sideEffect.test {
            assertEquals(
                TransactionEditSideEffect.ShowMessage(R.string.transaction_not_found),
                awaitItem()
            )
            assertEquals(TransactionEditSideEffect.NavigateBack, awaitItem())
        }
    }

    // 입력

    @Test
    fun amountChanged_keepsDigitsOnly() {
        val viewModel = viewModel()

        viewModel.onIntent(TransactionEditIntent.AmountChanged("1,2a3"))

        assertEquals("123", viewModel.uiState.value.amountInput)
    }

    @Test
    fun amountChanged_limitsTo12Digits() {
        val viewModel = viewModel()

        viewModel.onIntent(TransactionEditIntent.AmountChanged("1234567890123"))

        assertEquals("123456789012", viewModel.uiState.value.amountInput)
    }

    @Test
    fun typeChanged_resetsCategoryAndLoadsCategoriesOfNewType() {
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))

        viewModel.onIntent(TransactionEditIntent.TypeChanged(TransactionType.INCOME))

        val state = viewModel.uiState.value
        assertEquals(TransactionType.INCOME, state.type)
        assertNull(state.selectedCategoryId)
        assertEquals(listOf(salary), state.categories)
    }

    // 입력 검증

    @Test
    fun saveClicked_emptyAmount_showsAmountErrorAndDoesNotSave() {
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))

        viewModel.onIntent(TransactionEditIntent.SaveClicked)

        assertTrue(viewModel.uiState.value.isAmountError)
        assertFalse(viewModel.uiState.value.isCategoryError)
        assertTrue(transactionRepository.added.isEmpty())
    }

    @Test
    fun saveClicked_zeroAmount_showsAmountError() {
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.AmountChanged("0"))
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))

        viewModel.onIntent(TransactionEditIntent.SaveClicked)

        assertTrue(viewModel.uiState.value.isAmountError)
        assertTrue(transactionRepository.added.isEmpty())
    }

    @Test
    fun saveClicked_noCategory_showsCategoryErrorAndDoesNotSave() {
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.AmountChanged("5000"))

        viewModel.onIntent(TransactionEditIntent.SaveClicked)

        assertFalse(viewModel.uiState.value.isAmountError)
        assertTrue(viewModel.uiState.value.isCategoryError)
        assertTrue(transactionRepository.added.isEmpty())
    }

    // 오류가 남은 채 다시 눌러도 칸이 다시 흔들려야 한다 (#363)
    @Test
    fun saveClicked_invalidInput_notifiesEveryTime() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            repeat(2) {
                viewModel.onIntent(TransactionEditIntent.SaveClicked)
                assertEquals(TransactionEditSideEffect.InputRejected, awaitItem())
            }
            expectNoEvents()
        }
    }

    @Test
    fun inputChanged_clearsValidationErrors() {
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.SaveClicked)

        viewModel.onIntent(TransactionEditIntent.AmountChanged("5000"))
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))

        assertFalse(viewModel.uiState.value.isAmountError)
        assertFalse(viewModel.uiState.value.isCategoryError)
    }

    // 저장

    @Test
    fun saveClicked_newTransaction_addsAndNavigatesBack() = runTest {
        val viewModel = viewModel()
        val date = LocalDate.of(2026, 11, 3)

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.AmountChanged("5000"))
            viewModel.onIntent(TransactionEditIntent.CategorySelected(transport.id))
            viewModel.onIntent(TransactionEditIntent.DateSelected(date))
            viewModel.onIntent(TransactionEditIntent.MemoChanged("버스"))
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            // 새로 받은 id로 저장한 거래를 찾을 수 있어야 한다 (#332)
            val saved = awaitSaved()
            assertEquals("버스", transactionRepository.getTransaction(saved.id)?.memo)
            assertEquals(SavedRecord(saved.id, date), saved)
        }
        val added = transactionRepository.added.single()
        assertEquals(0L, added.id)
        assertEquals(5_000L, added.amount)
        assertEquals(TransactionType.EXPENSE, added.type)
        assertEquals(transport.id, added.categoryId)
        assertEquals(date, added.date)
        assertEquals("버스", added.memo)
    }

    @Test
    fun saveClicked_editMode_updatesKeepingIdAndCreatedAt() = runTest {
        val viewModel = viewModel(transactionId = existing.id)

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.AmountChanged("15000"))
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            assertEquals(SavedRecord(existing.id, existing.date), awaitSaved())
        }
        assertTrue(transactionRepository.added.isEmpty())
        assertEquals(existing.copy(amount = 15_000), transactionRepository.updated.single())
    }

    @Test
    fun saveClicked_failure_showsMessageAndStopsSaving() = runTest {
        val viewModel = viewModel()
        transactionRepository.failure = IllegalStateException("디스크 오류")

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.AmountChanged("5000"))
            viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            assertEquals(
                TransactionEditSideEffect.ShowMessage(R.string.transaction_save_failed),
                awaitItem()
            )
        }
        assertFalse(viewModel.uiState.value.isSaving)
    }

    // 외화

    @Test
    fun amountChanged_foreign_allowsTwoDecimalPlaces() {
        exchangeRateRepository.rates.value = listOf(usd)
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.CurrencySelected("USD"))

        viewModel.onIntent(TransactionEditIntent.AmountChanged("12.345"))
        assertEquals("12.34", viewModel.uiState.value.amountInput)

        viewModel.onIntent(TransactionEditIntent.AmountChanged("1.2.3"))
        assertEquals("1.23", viewModel.uiState.value.amountInput)
    }

    @Test
    fun currencySelected_setsRateAndPreview() {
        exchangeRateRepository.rates.value = listOf(usd, jpy)
        val viewModel = viewModel()

        viewModel.onIntent(TransactionEditIntent.CurrencySelected("JPY"))
        viewModel.onIntent(TransactionEditIntent.AmountChanged("1000"))

        val state = viewModel.uiState.value
        assertEquals(listOf("JPY", "USD"), state.foreignCurrencyOptions.sorted())
        assertEquals(0, BigDecimal("9.3512").compareTo(state.appliedRate))
        assertEquals(friday, state.rateDate)
        assertEquals(updatedAt, state.rateUpdatedAt)
        // 1,000엔 × 9.3512 = 9351.2 → 9351원
        assertEquals(9_351L, state.convertedKrw)
    }

    @Test
    fun currencySelected_backToKrw_dropsFractionAndRate() {
        exchangeRateRepository.rates.value = listOf(usd)
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.CurrencySelected("USD"))
        viewModel.onIntent(TransactionEditIntent.AmountChanged("12.5"))

        viewModel.onIntent(TransactionEditIntent.CurrencySelected(null))

        val state = viewModel.uiState.value
        assertEquals("12", state.amountInput)
        assertNull(state.appliedRate)
        assertNull(state.rateUpdatedAt)
        assertNull(state.convertedKrw)
    }

    @Test
    fun init_emptyRateCache_refreshesOnce() {
        exchangeRateRepository.refreshResult = listOf(usd)

        val viewModel = viewModel()

        assertEquals(1, exchangeRateRepository.refreshCount)
        assertEquals(listOf(usd), viewModel.uiState.value.exchangeRates)
    }

    @Test
    fun init_rateCacheExists_doesNotRefresh() {
        exchangeRateRepository.rates.value = listOf(usd)

        viewModel()

        assertEquals(0, exchangeRateRepository.refreshCount)
    }

    @Test
    fun init_refreshFailure_isIgnored() = runTest {
        exchangeRateRepository.failure = IOException("offline")

        val viewModel = viewModel()

        viewModel.sideEffect.test { expectNoEvents() }
        assertEquals(1, exchangeRateRepository.refreshCount)
        assertTrue(viewModel.uiState.value.exchangeRates.isEmpty())
    }

    @Test
    fun saveClicked_foreign_savesConvertedAmountAndForeignInfo() = runTest {
        exchangeRateRepository.rates.value = listOf(usd)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.CurrencySelected("USD"))
            viewModel.onIntent(TransactionEditIntent.AmountChanged("12.5"))
            viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        val added = transactionRepository.added.single()
        // 12.5 × 1450.5 = 18131.25 → 18131원
        assertEquals(18_131L, added.amount)
        assertEquals(ForeignAmount("USD", BigDecimal("12.5"), usd.ratePerUnit), added.foreign)
    }

    @Test
    fun saveClicked_foreignWithoutRate_showsMessageAndDoesNotSave() = runTest {
        // 기존 거래의 통화(EUR)는 캐시에 없어 바꾸면 환율이 없다
        val viewModel = viewModel(transactionId = existingForeign.id)
        viewModel.onIntent(TransactionEditIntent.CurrencySelected("USD"))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            assertEquals(
                TransactionEditSideEffect.ShowMessage(R.string.transaction_rate_unavailable),
                awaitItem()
            )
        }
        assertTrue(viewModel.uiState.value.isRateUnavailable)
        assertTrue(transactionRepository.updated.isEmpty())
    }

    @Test
    fun saveClicked_foreignRoundsToZero_showsAmountError() {
        exchangeRateRepository.rates.value = listOf(jpy)
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.CurrencySelected("JPY"))
        viewModel.onIntent(TransactionEditIntent.AmountChanged("0.01"))
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))

        viewModel.onIntent(TransactionEditIntent.SaveClicked)

        assertTrue(viewModel.uiState.value.isAmountError)
        assertTrue(transactionRepository.added.isEmpty())
    }

    @Test
    fun init_editForeign_fillsForeignAmountAndKeepsAppliedRate() {
        // 캐시에 더 최신 EUR 환율이 있어도 기존 거래의 적용 환율을 쓴다
        exchangeRateRepository.rates.value = listOf(eur)

        val state = viewModel(transactionId = existingForeign.id).uiState.value

        assertEquals("EUR", state.currencyCode)
        assertEquals("20.00", state.amountInput)
        assertEquals(BigDecimal("1500"), state.appliedRate)
        assertNull(state.rateDate)
        assertNull(state.rateUpdatedAt)
    }

    @Test
    fun saveClicked_editForeignSameCurrency_keepsOriginalRate() = runTest {
        exchangeRateRepository.rates.value = listOf(eur)
        val viewModel = viewModel(transactionId = existingForeign.id)

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.AmountChanged("30"))
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        val updated = transactionRepository.updated.single()
        assertEquals(45_000L, updated.amount)
        assertEquals(ForeignAmount("EUR", BigDecimal("30"), BigDecimal("1500")), updated.foreign)
    }

    @Test
    fun saveClicked_editForeignChangedCurrency_usesLatestRate() = runTest {
        exchangeRateRepository.rates.value = listOf(usd, eur)
        val viewModel = viewModel(transactionId = existingForeign.id)

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.CurrencySelected("USD"))
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        val updated = transactionRepository.updated.single()
        // 20.00 × 1450.5 = 29010원
        assertEquals(29_010L, updated.amount)
        assertEquals("USD", updated.foreign?.currencyCode)
        assertEquals(0, usd.ratePerUnit.compareTo(updated.foreign?.appliedRate))
    }

    @Test
    fun saveClicked_editForeignToKrw_clearsForeignInfo() = runTest {
        val viewModel = viewModel(transactionId = existingForeign.id)

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.CurrencySelected(null))
            viewModel.onIntent(TransactionEditIntent.AmountChanged("30000"))
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        val updated = transactionRepository.updated.single()
        assertEquals(30_000L, updated.amount)
        assertNull(updated.foreign)
    }

    @Test
    fun sanitizeAmount_krw_dropsFraction() {
        assertEquals("12", TransactionEditViewModel.sanitizeAmount("12.5", isForeign = false))
    }

    // 결제수단

    @Test
    fun init_newTransaction_startsWithCard() {
        assertEquals(PaymentMethod.CARD, viewModel().uiState.value.paymentMethod)
    }

    @Test
    fun init_editMode_loadsTransactionPaymentMethod() {
        val paidInCash = existing.copy(id = 9, paymentMethod = PaymentMethod.CASH)
        runBlocking { transactionRepository.add(paidInCash) }

        val state = viewModel(transactionId = paidInCash.id).uiState.value

        assertEquals(PaymentMethod.CASH, state.paymentMethod)
    }

    @Test
    fun init_editMode_oldTransactionLoadsAsOther() {
        // 결제수단을 기록하기 전에 저장한 거래(migration 기본값)는 기타로 연다
        assertEquals(
            PaymentMethod.OTHER,
            viewModel(transactionId = existing.id).uiState.value.paymentMethod
        )
    }

    @Test
    fun saveClicked_newTransaction_savesSelectedPaymentMethod() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.AmountChanged("5000"))
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))
        viewModel.onIntent(TransactionEditIntent.PaymentMethodSelected(PaymentMethod.OTHER))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        assertEquals(PaymentMethod.OTHER, transactionRepository.added.single().paymentMethod)
    }

    @Test
    fun saveClicked_newTransaction_savesBankTransfer() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.AmountChanged("3000000"))
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))
        viewModel.onIntent(
            TransactionEditIntent.PaymentMethodSelected(PaymentMethod.BANK_TRANSFER)
        )

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        assertEquals(
            PaymentMethod.BANK_TRANSFER,
            transactionRepository.added.single().paymentMethod
        )
    }

    @Test
    fun saveClicked_editMode_updatesPaymentMethod() = runTest {
        val viewModel = viewModel(transactionId = existing.id)
        viewModel.onIntent(TransactionEditIntent.PaymentMethodSelected(PaymentMethod.CASH))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        assertEquals(PaymentMethod.CASH, transactionRepository.updated.single().paymentMethod)
    }

    // 기본 통화

    @Test
    fun init_newTransaction_defaultKrw_startsWithKrw() {
        exchangeRateRepository.rates.value = listOf(usd)

        val state = viewModel().uiState.value

        assertNull(state.currencyCode)
        assertNull(state.appliedRate)
    }

    @Test
    fun init_newTransaction_startsWithDefaultCurrency() {
        exchangeRateRepository.rates.value = listOf(usd)
        settingsRepository.defaultCurrency.value = "USD"

        val state = viewModel().uiState.value

        assertEquals("USD", state.currencyCode)
        assertEquals(0, usd.ratePerUnit.compareTo(state.appliedRate))
        assertEquals(friday, state.rateDate)
    }

    @Test
    fun init_newTransaction_defaultCurrencyWithoutRate_isRateUnavailable() {
        // 기본 통화의 환율을 아직 못 받았으면 환율 없음 안내가 뜬다
        exchangeRateRepository.rates.value = listOf(usd)
        settingsRepository.defaultCurrency.value = "EUR"

        val state = viewModel().uiState.value

        assertEquals("EUR", state.currencyCode)
        assertTrue(state.isRateUnavailable)
    }

    @Test
    fun init_editMode_keepsTransactionCurrency() {
        settingsRepository.defaultCurrency.value = "USD"

        val state = viewModel(transactionId = existing.id).uiState.value

        // 원화로 저장한 거래는 기본 통화가 USD여도 원화로 연다
        assertNull(state.currencyCode)
        assertEquals("12500", state.amountInput)
    }

    @Test
    fun defaultCurrencyChangedLater_doesNotChangeInputCurrency() {
        exchangeRateRepository.rates.value = listOf(usd, jpy)
        settingsRepository.defaultCurrency.value = "USD"
        val viewModel = viewModel()

        settingsRepository.defaultCurrency.value = "JPY"

        assertEquals("USD", viewModel.uiState.value.currencyCode)
    }

    // 오프라인 안내

    @Test
    fun online_noOfflineNotice() {
        exchangeRateRepository.rates.value = listOf(usd)
        val viewModel = viewModel()

        viewModel.onIntent(TransactionEditIntent.CurrencySelected("USD"))

        val state = viewModel.uiState.value
        assertFalse(state.isOffline)
        assertFalse(state.isUsingCachedRateOffline)
    }

    @Test
    fun offline_foreignWithCachedRate_usesCachedRate() {
        exchangeRateRepository.rates.value = listOf(usd)
        networkMonitor.isOnline.value = false
        val viewModel = viewModel()

        viewModel.onIntent(TransactionEditIntent.CurrencySelected("USD"))

        val state = viewModel.uiState.value
        assertTrue(state.isOffline)
        assertTrue(state.isUsingCachedRateOffline)
        assertFalse(state.isRateUnavailableOffline)
    }

    @Test
    fun offline_krw_noCachedRateNotice() {
        exchangeRateRepository.rates.value = listOf(usd)
        networkMonitor.isOnline.value = false

        val state = viewModel().uiState.value

        assertTrue(state.isOffline)
        assertFalse(state.isUsingCachedRateOffline)
        assertFalse(state.isRateUnavailableOffline)
    }

    @Test
    fun offline_foreignWithoutRate_isRateUnavailableOffline() {
        exchangeRateRepository.rates.value = listOf(usd)
        networkMonitor.isOnline.value = false
        val viewModel = viewModel()

        viewModel.onIntent(TransactionEditIntent.CurrencySelected("EUR"))

        assertTrue(viewModel.uiState.value.isRateUnavailableOffline)
    }

    @Test
    fun offline_editForeignSameCurrency_noCachedRateNotice() {
        // 저장 당시 환율은 네트워크와 상관없으므로 오프라인 안내를 붙이지 않는다
        exchangeRateRepository.rates.value = listOf(eur)
        networkMonitor.isOnline.value = false

        val state = viewModel(transactionId = existingForeign.id).uiState.value

        assertTrue(state.isOffline)
        assertFalse(state.isUsingCachedRateOffline)
    }

    @Test
    fun networkRestored_clearsOffline() {
        exchangeRateRepository.rates.value = listOf(usd)
        networkMonitor.isOnline.value = false
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.CurrencySelected("USD"))

        networkMonitor.isOnline.value = true

        val state = viewModel.uiState.value
        assertFalse(state.isOffline)
        assertFalse(state.isUsingCachedRateOffline)
    }

    private fun viewModel(
        transactionId: Long = 0,
        recurringId: Long = 0,
        recurringDueDate: LocalDate? = null,
        cardPaymentId: Long = 0
    ) = TransactionEditViewModel(
        savedStateHandle = SavedStateHandle(
            buildMap {
                put(TransactionEditViewModel.ARG_TRANSACTION_ID, transactionId)
                put(TransactionEditViewModel.ARG_RECURRING_ID, recurringId)
                put(TransactionEditViewModel.ARG_CARD_PAYMENT_ID, cardPaymentId)
                recurringDueDate?.let {
                    put(TransactionEditViewModel.ARG_RECURRING_DUE_DATE, it.toEpochDay())
                }
            }
        ),
        getTransaction = GetTransactionUseCase(transactionRepository),
        getCategories = GetCategoriesUseCase(categoryRepository),
        addTransaction = AddTransactionUseCase(transactionRepository),
        updateTransaction = UpdateTransactionUseCase(transactionRepository),
        getExchangeRates = GetExchangeRatesUseCase(exchangeRateRepository),
        refreshExchangeRates = RefreshExchangeRatesUseCase(exchangeRateRepository),
        observeNetworkStatus = ObserveNetworkStatusUseCase(networkMonitor),
        getDefaultCurrency = GetDefaultCurrencyUseCase(settingsRepository),
        checkBudgetAlert = CheckBudgetAlertUseCase(
            settingsRepository,
            GetBudgetStatusUseCase(budgetRepository, transactionRepository),
            notifier,
            ShouldHideAmountUseCase(ObserveShouldHideAmountUseCase(FakeAppLockRepository()))
        ),
        getRecurringTransaction = GetRecurringTransactionUseCase(recurringRepository),
        recordRecurringPayment = RecordRecurringPaymentUseCase(recurringRepository, notifier),
        getPendingCardPayment = GetPendingCardPaymentUseCase(cardPaymentRepository),
        recordCardPayment = RecordCardPaymentUseCase(cardPaymentRepository),
        addInstallment = AddInstallmentUseCase(installmentRepository),
        convertToInstallment = ConvertTransactionToInstallmentUseCase(installmentRepository),
        getInstallment = GetInstallmentUseCase(installmentRepository),
        updateInstallment = UpdateInstallmentUseCase(installmentRepository),
        convertToTransaction = ConvertInstallmentToTransactionUseCase(installmentRepository)
    )

    // 예산 알림

    // 2026년 11월에는 기존 거래 두 건(12,500원 + 30,000원 = 42,500원)이 있다
    private val november20 = LocalDate.of(2026, 11, 20)

    private fun enableBudgetAlert(budget: Long) {
        settingsRepository.notificationSettings.value =
            NotificationSettings(budgetAlertEnabled = true)
        runBlocking { budgetRepository.setBudget(YearMonth.of(2026, 11), budget) }
    }

    @Test
    fun saveClicked_crossesBudget_sendsAlertForTransactionMonth() = runTest {
        enableBudgetAlert(50_000)
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.AmountChanged("10000"))
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))
        viewModel.onIntent(TransactionEditIntent.DateSelected(november20))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        // 42,500 + 10,000 = 52,500원으로 예산 50,000원을 넘었다
        assertEquals(
            listOf(Triple(BudgetLevel.EXCEEDED, 50_000L, 52_500L)),
            notifier.budgetAlerts
        )
    }

    @Test
    fun saveClicked_budgetAlertOff_sendsNothing() = runTest {
        runBlocking { budgetRepository.setBudget(YearMonth.of(2026, 11), 50_000) }
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.AmountChanged("10000"))
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))
        viewModel.onIntent(TransactionEditIntent.DateSelected(november20))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            awaitSaved()
        }
        assertTrue(notifier.budgetAlerts.isEmpty())
    }

    @Test
    fun saveClicked_saveFails_doesNotCheckBudget() = runTest {
        enableBudgetAlert(10_000)
        transactionRepository.failure = IOException("disk")
        val viewModel = viewModel()
        viewModel.onIntent(TransactionEditIntent.AmountChanged("10000"))
        viewModel.onIntent(TransactionEditIntent.CategorySelected(food.id))
        viewModel.onIntent(TransactionEditIntent.DateSelected(november20))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)

            assertEquals(
                TransactionEditSideEffect.ShowMessage(R.string.transaction_save_failed),
                awaitItem()
            )
        }
        assertTrue(notifier.budgetAlerts.isEmpty())
    }

    // 할부 (#307)

    private fun TransactionEditViewModel.enterInstallment(
        amount: String = "1000000",
        months: String = "3",
        rate: String? = null
    ) {
        onIntent(TransactionEditIntent.AmountChanged(amount))
        onIntent(TransactionEditIntent.CategorySelected(food.id))
        onIntent(TransactionEditIntent.DateSelected(LocalDate.of(2026, 12, 25)))
        onIntent(TransactionEditIntent.InstallmentSelected(true))
        onIntent(TransactionEditIntent.InstallmentMonthsChanged(months))
        if (rate != null) {
            onIntent(TransactionEditIntent.InstallmentInterestSelected(true))
            onIntent(TransactionEditIntent.InstallmentRateChanged(rate))
        }
    }

    private val recalculated =
        TransactionEditSideEffect.ShowMessage(R.string.installment_recalculated)

    @Test
    fun installment_availableOnlyForKrwCardExpense() {
        exchangeRateRepository.rates.value = listOf(usd)
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.isInstallmentAvailable)

        viewModel.onIntent(TransactionEditIntent.PaymentMethodSelected(PaymentMethod.CASH))
        assertFalse(viewModel.uiState.value.isInstallmentAvailable)
        viewModel.onIntent(TransactionEditIntent.PaymentMethodSelected(PaymentMethod.CARD))
        viewModel.onIntent(TransactionEditIntent.TypeChanged(TransactionType.INCOME))
        assertFalse(viewModel.uiState.value.isInstallmentAvailable)
        viewModel.onIntent(TransactionEditIntent.TypeChanged(TransactionType.EXPENSE))
        viewModel.onIntent(TransactionEditIntent.CurrencySelected("USD"))
        assertFalse(viewModel.uiState.value.isInstallmentAvailable)
        viewModel.onIntent(TransactionEditIntent.CurrencySelected(null))
        assertTrue(viewModel.uiState.value.isInstallmentAvailable)
    }

    @Test
    fun installment_notOfferedForRecurringAndCardPayment() {
        val fromRecurring = viewModel(
            recurringId = gasBill.id,
            recurringDueDate = LocalDate.of(2026, 11, 20)
        )
        fromRecurring.onIntent(TransactionEditIntent.PaymentMethodSelected(PaymentMethod.CARD))

        assertFalse(fromRecurring.uiState.value.isInstallmentAvailable)
        assertFalse(viewModel(cardPaymentId = 1).uiState.value.isInstallmentAvailable)
    }

    @Test
    fun installment_hiddenInputIsKeptButNotUsedForSaving() = runTest {
        val viewModel = viewModel()
        viewModel.enterInstallment()
        viewModel.onIntent(TransactionEditIntent.PaymentMethodSelected(PaymentMethod.CASH))
        assertEquals("3", viewModel.uiState.value.installment.monthsInput)

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)
            awaitSaved()
        }
        assertTrue(installmentRepository.installments.isEmpty())
        val saved = transactionRepository.added.single()
        assertEquals(1_000_000L, saved.amount)
        assertNull(saved.installment)
    }

    @Test
    fun saveInstallment_interestFree_splitsByMonth() = runTest {
        val viewModel = viewModel()
        viewModel.enterInstallment()

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)
            val (id, installment) = installmentRepository.installments.entries.single()
            assertEquals(
                SavedRecord(id, installment.installment.firstDate, isInstallment = true),
                awaitSaved()
            )
        }
        val saved = installmentRepository.installments.values.single()
        assertEquals(1_000_000L, saved.installment.totalAmount)
        assertNull(saved.installment.interestRate)
        assertEquals(listOf(333_334L, 333_333L, 333_333L), saved.rounds.map { it.amount })
        assertEquals(LocalDate.of(2027, 2, 25), saved.rounds.last().date)
        // 일반 거래로 따로 저장하지 않는다
        assertTrue(transactionRepository.added.isEmpty())
    }

    @Test
    fun saveInstallment_withInterest_usesEditedAmounts() = runTest {
        val viewModel = viewModel()
        viewModel.enterInstallment(rate = "15")
        val input = viewModel.uiState.value.installment
        assertEquals(listOf("345834", "341666", "337499"), input.roundAmountInputs)
        assertEquals(1_024_999L, input.roundAmountsTotal)

        viewModel.onIntent(TransactionEditIntent.InstallmentRoundAmountChanged(1, "341,700원"))
        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)
            awaitSaved()
        }
        val saved = installmentRepository.installments.values.single()
        assertEquals(BigDecimal("15"), saved.installment.interestRate)
        assertEquals(1_000_000L, saved.installment.totalAmount)
        assertEquals(listOf(345_834L, 341_700L, 337_499L), saved.rounds.map { it.amount })
    }

    @Test
    fun recalculation_afterEdit_notifiesOnce() = runTest {
        val viewModel = viewModel()
        viewModel.enterInstallment(rate = "15")
        viewModel.onIntent(TransactionEditIntent.InstallmentRoundAmountChanged(0, "350000"))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.AmountChanged("900000"))
            assertEquals(recalculated, awaitItem())
            viewModel.onIntent(TransactionEditIntent.AmountChanged("9000000"))
            expectNoEvents()
        }
        assertFalse(viewModel.uiState.value.installment.isRoundAmountEdited)
    }

    @Test
    fun recalculation_withoutEdit_isSilent() = runTest {
        val viewModel = viewModel()
        viewModel.enterInstallment(rate = "15")

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.InstallmentRateChanged("12"))
            viewModel.onIntent(TransactionEditIntent.InstallmentMonthsChanged("6"))
            expectNoEvents()
        }
        assertEquals(6, viewModel.uiState.value.installment.roundAmountInputs.size)
    }

    @Test
    fun recalculation_whileRetypingMonths_notifiesWhenNewAmountsAppear() = runTest {
        val viewModel = viewModel()
        viewModel.enterInstallment(rate = "15")
        viewModel.onIntent(TransactionEditIntent.InstallmentRoundAmountChanged(0, "350000"))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.InstallmentMonthsChanged(""))
            expectNoEvents()
            viewModel.onIntent(TransactionEditIntent.InstallmentMonthsChanged("6"))
            assertEquals(recalculated, awaitItem())
        }
    }

    @Test
    fun sameResult_keepsEditedAmounts() = runTest {
        val viewModel = viewModel()
        viewModel.enterInstallment(rate = "15")
        viewModel.onIntent(TransactionEditIntent.InstallmentRoundAmountChanged(0, "350000"))

        viewModel.sideEffect.test {
            // 계산에 쓰지 않는 날짜와, 값이 같은 이자율은 고친 금액을 지우지 않는다
            viewModel.onIntent(TransactionEditIntent.DateSelected(LocalDate.of(2026, 12, 1)))
            viewModel.onIntent(TransactionEditIntent.InstallmentRateChanged("15."))
            viewModel.onIntent(TransactionEditIntent.InstallmentInterestSelected(false))
            viewModel.onIntent(TransactionEditIntent.InstallmentInterestSelected(true))
            expectNoEvents()
        }
        assertEquals("350000", viewModel.uiState.value.installment.roundAmountInputs.first())
    }

    @Test
    fun saveInstallment_invalidInput_showsErrorsAndSavesNothing() {
        val viewModel = viewModel()
        viewModel.enterInstallment(months = "1", rate = "")
        viewModel.onIntent(TransactionEditIntent.SaveClicked)

        var input = viewModel.uiState.value.installment
        assertTrue(input.isMonthsError)
        assertTrue(input.isInterestRateError)

        // 고치면 오류가 사라진다
        viewModel.onIntent(TransactionEditIntent.InstallmentMonthsChanged("3"))
        viewModel.onIntent(TransactionEditIntent.InstallmentRateChanged("15"))
        viewModel.onIntent(TransactionEditIntent.InstallmentRoundAmountChanged(2, ""))
        assertFalse(viewModel.uiState.value.installment.hasError)
        assertNull(viewModel.uiState.value.installment.roundAmountsTotal)

        viewModel.onIntent(TransactionEditIntent.SaveClicked)
        input = viewModel.uiState.value.installment
        assertEquals(setOf(2), input.roundAmountErrors)

        viewModel.onIntent(TransactionEditIntent.AmountChanged("2"))
        viewModel.onIntent(TransactionEditIntent.SaveClicked)
        assertTrue(viewModel.uiState.value.installment.isTotalTooSmall)
        assertFalse(viewModel.uiState.value.isAmountError)
        assertTrue(installmentRepository.installments.isEmpty())
    }

    @Test
    fun overLimitInput_showsErrorBeforeSaving() {
        val viewModel = viewModel()
        viewModel.enterInstallment(months = "61", rate = "20.01")

        val input = viewModel.uiState.value.installment
        assertTrue(input.showsMonthsError)
        assertTrue(input.showsInterestRateError)

        viewModel.onIntent(TransactionEditIntent.InstallmentMonthsChanged("60"))
        viewModel.onIntent(TransactionEditIntent.InstallmentRateChanged("20"))
        assertFalse(viewModel.uiState.value.installment.showsMonthsError)
        assertFalse(viewModel.uiState.value.installment.showsInterestRateError)
    }

    @Test
    fun rateError_thenInterestFree_savesOnFirstClick() = runTest {
        val viewModel = viewModel()
        viewModel.enterInstallment(rate = "")
        viewModel.onIntent(TransactionEditIntent.SaveClicked)
        assertTrue(viewModel.uiState.value.installment.isInterestRateError)
        viewModel.onIntent(TransactionEditIntent.InstallmentInterestSelected(false))

        viewModel.sideEffect.test {
            // 앞에서 저장에 실패한 알림
            assertEquals(TransactionEditSideEffect.InputRejected, awaitItem())
            viewModel.onIntent(TransactionEditIntent.SaveClicked)
            awaitSaved()
        }
    }

    // 저장된 카드 지출을 할부로 바꾸기

    private val savedCard = existing.copy(id = 20, paymentMethod = PaymentMethod.CARD)

    @Test
    fun editPlainCardExpense_convertsToInstallmentFromOriginalDate() = runTest {
        runBlocking { transactionRepository.add(savedCard) }
        val viewModel = viewModel(transactionId = savedCard.id)
        assertTrue(viewModel.uiState.value.isInstallmentAvailable)
        viewModel.onIntent(TransactionEditIntent.InstallmentSelected(true))
        viewModel.onIntent(TransactionEditIntent.InstallmentMonthsChanged("2"))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)
            val id = installmentRepository.installments.keys.single()
            assertEquals(SavedRecord(id, savedCard.date, isInstallment = true), awaitSaved())
        }
        assertNull(transactionRepository.getTransaction(savedCard.id))
        val saved = installmentRepository.installments.values.single()
        assertEquals(savedCard.date, saved.installment.firstDate)
        assertEquals(savedCard.createdAt, saved.installment.createdAt)
        assertEquals(savedCard.date, saved.rounds.first().date)
        assertEquals("점심", saved.rounds.first().memo)
        assertTrue(transactionRepository.updated.isEmpty())
    }

    @Test
    fun editPlainCardExpense_deletedMeanwhile_showsMessageAndSavesNothing() = runTest {
        runBlocking { transactionRepository.add(savedCard) }
        val viewModel = viewModel(transactionId = savedCard.id)
        viewModel.onIntent(TransactionEditIntent.InstallmentSelected(true))
        viewModel.onIntent(TransactionEditIntent.InstallmentMonthsChanged("2"))
        runBlocking { transactionRepository.delete(savedCard) }

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)
            assertEquals(
                TransactionEditSideEffect.ShowMessage(R.string.transaction_not_found),
                awaitItem()
            )
        }
        assertTrue(installmentRepository.installments.isEmpty())
        assertTrue(viewModel.uiState.value.isSaveEnabled)
    }

    @Test
    fun saveInstallment_failure_showsMessageAndAllowsRetry() = runTest {
        installmentRepository.failure = IOException("disk")
        val viewModel = viewModel()
        viewModel.enterInstallment()

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)
            assertEquals(
                TransactionEditSideEffect.ShowMessage(R.string.transaction_save_failed),
                awaitItem()
            )
        }
        assertTrue(viewModel.uiState.value.isSaveEnabled)
    }

    // 할부 회차를 열어 전체 고치기

    private val boughtOn = LocalDate.of(2026, 12, 25)

    /** 100만 원 3개월 할부를 저장하고 2회차 거래를 목록에 넣는다. 2회차의 거래 id는 32다 */
    private fun saveInstallment(
        rate: String? = null,
        amounts: List<Long> = listOf(333_334, 333_333, 333_333)
    ): InstallmentWithRounds {
        val whole = Installment(
            id = 3,
            totalAmount = 1_000_000,
            months = 3,
            interestRate = rate?.let(::BigDecimal),
            firstDate = boughtOn,
            createdAt = existing.createdAt
        ).withRounds(amounts, food.id, "노트북")
        installmentRepository.installments[3] = whole
        runBlocking { transactionRepository.add(whole.rounds[1].copy(id = 32)) }
        return whole
    }

    @Test
    fun openRound_showsWholeInstallment() {
        saveInstallment()

        val state = viewModel(transactionId = 32).uiState.value

        assertTrue(state.isInstallmentEdit)
        assertTrue(state.usesInstallment)
        assertFalse(state.isLoading)
        assertEquals("1000000", state.amountInput)
        assertEquals(boughtOn, state.date)
        assertEquals("노트북", state.memo)
        assertEquals("3", state.installment.monthsInput)
        assertFalse(state.installment.hasInterest)
    }

    @Test
    fun openRound_withInterest_keepsSavedAmountsUntilRecalculated() = runTest {
        saveInstallment(rate = "15.00", amounts = listOf(345_834, 341_700, 337_499))
        val viewModel = viewModel(transactionId = 32)

        val input = viewModel.uiState.value.installment
        assertEquals("15", input.interestRateInput)
        assertEquals(listOf("345834", "341700", "337499"), input.roundAmountInputs)

        viewModel.sideEffect.test {
            // 저장된 금액이 계산과 달랐으므로, 다시 계산해 지워지면 알린다
            viewModel.onIntent(TransactionEditIntent.InstallmentMonthsChanged("2"))
            assertEquals(recalculated, awaitItem())
        }
    }

    @Test
    fun openRound_withCalculatedAmounts_recalculatesSilently() = runTest {
        saveInstallment(rate = "15", amounts = listOf(345_834, 341_666, 337_499))
        val viewModel = viewModel(transactionId = 32)

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.InstallmentMonthsChanged("2"))
            expectNoEvents()
        }
    }

    @Test
    fun saveRound_updatesWholeInstallment() = runTest {
        saveInstallment()
        val viewModel = viewModel(transactionId = 32)
        viewModel.onIntent(TransactionEditIntent.AmountChanged("600000"))
        viewModel.onIntent(TransactionEditIntent.InstallmentMonthsChanged("2"))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)
            assertEquals(SavedRecord(3, boughtOn, isInstallment = true), awaitSaved())
        }
        val saved = installmentRepository.installments.getValue(3)
        assertEquals(listOf(300_000L, 300_000L), saved.rounds.map { it.amount })
        assertEquals(boughtOn, saved.rounds.first().date)
        assertEquals(existing.createdAt, saved.installment.createdAt)
        assertEquals(1, installmentRepository.installments.size)
        assertTrue(transactionRepository.updated.isEmpty())
    }

    @Test
    fun saveRound_asLumpSum_replacesWithSingleTransaction() = runTest {
        saveInstallment(rate = "15", amounts = listOf(345_834, 341_666, 337_499))
        val viewModel = viewModel(transactionId = 32)
        viewModel.onIntent(TransactionEditIntent.InstallmentSelected(false))

        viewModel.sideEffect.test {
            viewModel.onIntent(TransactionEditIntent.SaveClicked)
            val saved = awaitSaved()
            assertEquals(SavedRecord(saved.id, boughtOn), saved)
            assertEquals(1_000_000L, transactionRepository.getTransaction(saved.id)?.amount)
        }
        assertTrue(installmentRepository.installments.isEmpty())
        val saved = transactionRepository.added.last()
        // 이자를 뺀 총 금액을 산 날에 기록한다
        assertEquals(1_000_000L, saved.amount)
        assertEquals(boughtOn, saved.date)
        assertEquals(existing.createdAt, saved.createdAt)
        assertNull(saved.installment)
    }

    @Test
    fun saveRound_deletedMeanwhile_showsMessage() = runTest {
        saveInstallment()
        val viewModel = viewModel(transactionId = 32)
        installmentRepository.installments.clear()

        viewModel.sideEffect.test {
            for (isInstallment in listOf(true, false)) {
                viewModel.onIntent(TransactionEditIntent.InstallmentSelected(isInstallment))
                viewModel.onIntent(TransactionEditIntent.SaveClicked)
                assertEquals(
                    TransactionEditSideEffect.ShowMessage(R.string.transaction_not_found),
                    awaitItem()
                )
            }
        }
        assertTrue(viewModel.uiState.value.isSaveEnabled)
    }

    // 저장을 마쳤다는 이벤트를 기다려 저장한 내역을 돌려준다
    private suspend fun ReceiveTurbine<TransactionEditSideEffect>.awaitSaved(): SavedRecord =
        (awaitItem() as TransactionEditSideEffect.SaveCompleted).saved
}
