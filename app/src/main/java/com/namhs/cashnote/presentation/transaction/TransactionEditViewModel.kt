package com.namhs.cashnote.presentation.transaction

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.ForeignAmount
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.usecase.AddTransactionUseCase
import com.namhs.cashnote.domain.usecase.CheckBudgetAlertUseCase
import com.namhs.cashnote.domain.usecase.GetCategoriesUseCase
import com.namhs.cashnote.domain.usecase.GetDefaultCurrencyUseCase
import com.namhs.cashnote.domain.usecase.GetExchangeRatesUseCase
import com.namhs.cashnote.domain.usecase.GetPendingCardPaymentUseCase
import com.namhs.cashnote.domain.usecase.GetRecurringTransactionUseCase
import com.namhs.cashnote.domain.usecase.GetTransactionUseCase
import com.namhs.cashnote.domain.usecase.ObserveNetworkStatusUseCase
import com.namhs.cashnote.domain.usecase.RecordCardPaymentUseCase
import com.namhs.cashnote.domain.usecase.RecordRecurringPaymentUseCase
import com.namhs.cashnote.domain.usecase.RefreshExchangeRatesUseCase
import com.namhs.cashnote.domain.usecase.UpdateTransactionUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltViewModel
class TransactionEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getTransaction: GetTransactionUseCase,
    private val getCategories: GetCategoriesUseCase,
    private val addTransaction: AddTransactionUseCase,
    private val updateTransaction: UpdateTransactionUseCase,
    private val getExchangeRates: GetExchangeRatesUseCase,
    private val refreshExchangeRates: RefreshExchangeRatesUseCase,
    private val observeNetworkStatus: ObserveNetworkStatusUseCase,
    private val getDefaultCurrency: GetDefaultCurrencyUseCase,
    private val checkBudgetAlert: CheckBudgetAlertUseCase,
    private val getRecurringTransaction: GetRecurringTransactionUseCase,
    private val recordRecurringPayment: RecordRecurringPaymentUseCase,
    private val getPendingCardPayment: GetPendingCardPaymentUseCase,
    private val recordCardPayment: RecordCardPaymentUseCase
) : MviViewModel<TransactionEditUiState, TransactionEditIntent, TransactionEditSideEffect>(
    TransactionEditUiState(date = LocalDate.now())
) {
    // toRoute()는 내부에서 Android Bundle을 써서 JVM 단위 테스트에서 동작하지 않으므로 키로 직접 읽는다
    private val transactionId: Long = savedStateHandle.get<Long>(ARG_TRANSACTION_ID) ?: 0L

    // 금액 변동 반복 거래의 금액 입력 알림으로 열었을 때 채울 반복 거래와 결제일 (#104)
    private val recurringId: Long = savedStateHandle.get<Long>(ARG_RECURRING_ID) ?: 0L
    private val recurringDueDate: Long = savedStateHandle.get<Long>(ARG_RECURRING_DUE_DATE) ?: 0L

    // 카드 결제 알림으로 감지한 결제 대기에서 열었을 때 채울 대기 (#130)
    private val cardPaymentId: Long = savedStateHandle.get<Long>(ARG_CARD_PAYMENT_ID) ?: 0L

    // 수정 모드에서 불러온 원본. 저장 시 id와 createdAt, 같은 통화의 적용 환율을 유지하는 데 쓴다
    private var original: Transaction? = null

    // 사용자가 통화를 직접 골랐으면 늦게 읽힌 기본 통화로 덮어쓰지 않는다
    private var isCurrencySelectedByUser = false

    init {
        observeCategories()
        observeExchangeRates()
        observeNetwork()
        when {
            transactionId != 0L -> loadTransaction(transactionId)

            recurringId != 0L -> fillFromRecurring(
                recurringId,
                LocalDate.ofEpochDay(recurringDueDate)
            )

            cardPaymentId != 0L -> fillFromCardPayment(cardPaymentId)

            else -> applyDefaultCurrency()
        }
    }

    override fun onIntent(intent: TransactionEditIntent) {
        when (intent) {
            is TransactionEditIntent.AmountChanged -> {
                val isForeign = currentState.currencyCode != null
                val amount = sanitizeAmount(intent.input, isForeign)
                setState { copy(amountInput = amount, isAmountError = false) }
            }

            is TransactionEditIntent.CurrencySelected -> {
                isCurrencySelectedByUser = true
                if (intent.currencyCode == currentState.currencyCode) return
                setState {
                    copy(
                        currencyCode = intent.currencyCode,
                        // 외화 → 원화로 바꾸면 소수 부분은 버린다
                        amountInput = sanitizeAmount(amountInput, intent.currencyCode != null),
                        isAmountError = false
                    ).withResolvedRate()
                }
            }

            is TransactionEditIntent.TypeChanged -> {
                if (intent.type == currentState.type) return
                // 카테고리는 유형별로 다르므로 선택을 초기화한다
                setState {
                    copy(type = intent.type, selectedCategoryId = null, isCategoryError = false)
                }
            }

            is TransactionEditIntent.CategorySelected ->
                setState { copy(selectedCategoryId = intent.categoryId, isCategoryError = false) }

            is TransactionEditIntent.DateSelected -> setState { copy(date = intent.date) }

            is TransactionEditIntent.MemoChanged -> setState { copy(memo = intent.memo) }

            is TransactionEditIntent.PaymentMethodSelected ->
                setState { copy(paymentMethod = intent.paymentMethod) }

            TransactionEditIntent.SaveClicked -> save()

            TransactionEditIntent.BackClicked ->
                postSideEffect(TransactionEditSideEffect.NavigateBack)
        }
    }

    // 유형이 바뀔 때마다 해당 유형의 카테고리를 다시 구독한다
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeCategories() {
        viewModelScope.launch {
            uiState.map { it.type }
                .distinctUntilChanged()
                .flatMapLatest { type -> getCategories(type) }
                .collect { categories -> setState { copy(categories = categories) } }
        }
    }

    // 환율 캐시를 구독한다. 처음 화면에 들어왔을 때 비어 있으면 한 번 받아 온다(실패는 무시)
    private fun observeExchangeRates() {
        viewModelScope.launch {
            var refreshTried = false
            getExchangeRates().collect { rates ->
                setState { copy(exchangeRates = rates).withResolvedRate() }
                if (rates.isEmpty() && !refreshTried) {
                    refreshTried = true
                    launch { refreshExchangeRatesQuietly() }
                }
            }
        }
    }

    // 새 거래는 설정의 기본 통화로 시작한다. 이후 설정이 바뀌어도 입력 중인 통화는 바꾸지 않도록 한 번만 읽는다
    private fun applyDefaultCurrency() {
        viewModelScope.launch {
            val code = getDefaultCurrency().first() ?: return@launch
            if (isCurrencySelectedByUser) return@launch
            setState { copy(currencyCode = code).withResolvedRate() }
        }
    }

    // 오프라인이면 환율 안내에 그 사실을 함께 보여 준다
    private fun observeNetwork() {
        viewModelScope.launch {
            observeNetworkStatus().collect { isOnline -> setState { copy(isOffline = !isOnline) } }
        }
    }

    private suspend fun refreshExchangeRatesQuietly() {
        try {
            refreshExchangeRates()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 환율을 못 받아도 원화 입력은 할 수 있으므로 알리지 않는다
        }
    }

    /**
     * 선택한 통화에 맞는 적용 환율을 정한다.
     * 수정 중인 거래와 같은 통화면 그때 적용한 환율을 그대로 쓰고, 아니면 저장된 최신 환율을 쓴다.
     */
    private fun TransactionEditUiState.withResolvedRate(): TransactionEditUiState {
        val code = currencyCode
            ?: return copy(appliedRate = null, rateDate = null, rateUpdatedAt = null)
        original?.foreign?.takeIf { it.currencyCode == code }?.let {
            return copy(appliedRate = it.appliedRate, rateDate = null, rateUpdatedAt = null)
        }
        val rate = exchangeRates.find { it.currencyCode == code }
        return copy(
            appliedRate = rate?.ratePerUnit,
            rateDate = rate?.rateDate,
            rateUpdatedAt = rate?.updatedAt
        )
    }

    private fun loadTransaction(id: Long) {
        setState { copy(isEditMode = true, isLoading = true) }
        viewModelScope.launch {
            val transaction = getTransaction(id)
            if (transaction == null) {
                showMessage(R.string.transaction_not_found)
                postSideEffect(TransactionEditSideEffect.NavigateBack)
                return@launch
            }
            original = transaction
            val foreign = transaction.foreign
            setState {
                copy(
                    isLoading = false,
                    amountInput = foreign?.amount?.toPlainString() ?: transaction.amount.toString(),
                    currencyCode = foreign?.currencyCode,
                    type = transaction.type,
                    selectedCategoryId = transaction.categoryId,
                    date = transaction.date,
                    memo = transaction.memo,
                    paymentMethod = transaction.paymentMethod
                ).withResolvedRate()
            }
        }
    }

    /**
     * 반복 거래 내용과 결제일로 새 거래 입력을 채운다. 반복 거래는 원화만 다루므로 기본 통화 대신 원화로 둔다.
     * 금액은 사용자가 실제 금액을 넣어야 하므로 채우지 않고, 예상 금액이 있으면 안내로만 보여 준다.
     * 반복 거래가 지워졌으면 빈 입력 화면으로 두고 알린다
     */
    private fun fillFromRecurring(id: Long, dueDate: LocalDate) {
        setState { copy(isLoading = true) }
        viewModelScope.launch {
            val recurring = getRecurringTransaction(id)
            if (recurring == null) {
                setState { copy(isLoading = false) }
                showMessage(R.string.recurring_not_found)
                applyDefaultCurrency()
                return@launch
            }
            setState {
                copy(
                    isLoading = false,
                    currencyCode = null,
                    type = recurring.type,
                    selectedCategoryId = recurring.categoryId,
                    date = dueDate,
                    memo = recurring.name,
                    paymentMethod = recurring.paymentMethod,
                    expectedAmount = recurring.amount.takeIf { it > 0 }
                ).withResolvedRate()
            }
        }
    }

    /**
     * 카드 결제 대기로 새 지출 입력을 채운다: 원화, 카드, 알림의 금액, 알림 시각의 날짜.
     * 카테고리와 메모는 사용자가 채우도록 비워 두고, 메모 칸에 카드사 이름으로 안내만 한다.
     * 대기가 이미 없으면(건너뛰었거나 기록함) 빈 입력 화면으로 두고 알린다
     */
    private fun fillFromCardPayment(id: Long) {
        setState { copy(isLoading = true) }
        viewModelScope.launch {
            val payment = getPendingCardPayment(id)
            if (payment == null) {
                setState { copy(isLoading = false) }
                showMessage(R.string.card_payment_not_found)
                applyDefaultCurrency()
                return@launch
            }
            setState {
                copy(
                    isLoading = false,
                    currencyCode = null,
                    type = TransactionType.EXPENSE,
                    amountInput = payment.amount.toString(),
                    date = payment.postedAt.atZone(ZoneId.systemDefault()).toLocalDate(),
                    paymentMethod = PaymentMethod.CARD,
                    cardCompany = payment.company
                ).withResolvedRate()
            }
        }
    }

    private fun save() {
        val state = currentState
        if (!state.isSaveEnabled) return

        val code = state.currencyCode
        val rate = state.appliedRate
        if (code != null && rate == null) {
            showMessage(R.string.transaction_rate_unavailable)
            return
        }

        // 외화는 원금액과 적용 환율을 함께 남기고, 원화 금액은 저장 시점 환율로 환산한다
        val foreign = if (code != null && rate != null) {
            state.amountInput.toBigDecimalOrNull()
                ?.takeIf { it.signum() > 0 }
                ?.let { ForeignAmount(code, it, rate) }
        } else {
            null
        }
        val amount = if (code == null) state.amountInput.toLongOrNull() else foreign?.toKrw()
        val validAmount = amount?.takeIf { it > 0 }
        val categoryId = state.selectedCategoryId
        if (validAmount == null || categoryId == null) {
            setState {
                copy(isAmountError = validAmount == null, isCategoryError = categoryId == null)
            }
            return
        }

        setState { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val base = original
                if (base == null) {
                    val transaction = Transaction(
                        amount = validAmount,
                        type = state.type,
                        categoryId = categoryId,
                        memo = state.memo,
                        date = state.date,
                        createdAt = Instant.now(),
                        foreign = foreign,
                        paymentMethod = state.paymentMethod
                    )
                    if (cardPaymentId != 0L) {
                        // 카드 결제 대기에서 열었으면 저장하면서 대기에서 뺀다 (#130)
                        recordCardPayment(transaction, cardPaymentId)
                    } else if (recurringId != 0L) {
                        // 반복 거래 결제로 열었으면 저장하면서 입력 대기에서 뺀다(#187). 날짜를 바꿔도 연 결제일로 찾는다
                        recordRecurringPayment(
                            transaction,
                            recurringId,
                            LocalDate.ofEpochDay(recurringDueDate)
                        )
                    } else {
                        addTransaction(transaction)
                    }
                } else {
                    updateTransaction(
                        base.copy(
                            amount = validAmount,
                            type = state.type,
                            categoryId = categoryId,
                            memo = state.memo,
                            date = state.date,
                            foreign = foreign,
                            paymentMethod = state.paymentMethod
                        )
                    )
                }
                checkBudgetAlertQuietly(YearMonth.from(state.date))
                postSideEffect(TransactionEditSideEffect.SaveCompleted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setState { copy(isSaving = false) }
                showMessage(R.string.transaction_save_failed)
            }
        }
    }

    // 저장은 이미 끝났으므로 알림 확인이 실패해도 저장 실패로 알리지 않는다
    private suspend fun checkBudgetAlertQuietly(month: YearMonth) {
        try {
            checkBudgetAlert(month)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 알림을 못 보내도 다음 저장 때 다시 확인한다
        }
    }

    private fun showMessage(@StringRes messageRes: Int) {
        postSideEffect(TransactionEditSideEffect.ShowMessage(messageRes))
    }

    companion object {
        /** 이동 인자 키. CashNoteDestination.TransactionEdit의 프로퍼티 이름과 같아야 한다 */
        internal const val ARG_TRANSACTION_ID = "transactionId"

        /** CashNoteDestination.TransactionEdit.recurringId */
        internal const val ARG_RECURRING_ID = "recurringId"

        /** CashNoteDestination.TransactionEdit.recurringDueDate (epochDay) */
        internal const val ARG_RECURRING_DUE_DATE = "recurringDueDate"

        /** CashNoteDestination.TransactionEdit.cardPaymentId */
        internal const val ARG_CARD_PAYMENT_ID = "cardPaymentId"

        // 999,999,999,999원까지 입력할 수 있다
        private const val MAX_AMOUNT_DIGITS = 12

        // 외화는 정수 10자리, 소수 2자리까지 입력할 수 있다
        private const val MAX_FOREIGN_INTEGER_DIGITS = 10
        private const val MAX_FOREIGN_FRACTION_DIGITS = 2

        /**
         * 금액 입력값을 정리한다.
         * 원화는 숫자만 남겨 Long 범위를 넘지 않게 자르고, 외화는 소수점 하나와 소수 둘째 자리까지 허용한다.
         */
        internal fun sanitizeAmount(input: String, isForeign: Boolean): String {
            if (!isForeign) {
                return input.substringBefore('.').filter { it.isDigit() }.take(MAX_AMOUNT_DIGITS)
            }
            val integer = input.substringBefore('.').filter { it.isDigit() }
                .take(MAX_FOREIGN_INTEGER_DIGITS)
            if ('.' !in input) return integer
            val fraction = input.substringAfter('.').filter { it.isDigit() }
                .take(MAX_FOREIGN_FRACTION_DIGITS)
            return "$integer.$fraction"
        }
    }
}
