package com.namhs.cashnote.presentation.transaction

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.ForeignAmount
import com.namhs.cashnote.domain.model.Installment
import com.namhs.cashnote.domain.model.InstallmentCalculator
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.model.withRounds
import com.namhs.cashnote.domain.usecase.AddInstallmentUseCase
import com.namhs.cashnote.domain.usecase.AddTransactionUseCase
import com.namhs.cashnote.domain.usecase.CheckBudgetAlertUseCase
import com.namhs.cashnote.domain.usecase.ConvertInstallmentToTransactionUseCase
import com.namhs.cashnote.domain.usecase.ConvertTransactionToInstallmentUseCase
import com.namhs.cashnote.domain.usecase.GetCategoriesUseCase
import com.namhs.cashnote.domain.usecase.GetDefaultCurrencyUseCase
import com.namhs.cashnote.domain.usecase.GetExchangeRatesUseCase
import com.namhs.cashnote.domain.usecase.GetInstallmentUseCase
import com.namhs.cashnote.domain.usecase.GetPendingCardPaymentUseCase
import com.namhs.cashnote.domain.usecase.GetRecurringTransactionUseCase
import com.namhs.cashnote.domain.usecase.GetTransactionUseCase
import com.namhs.cashnote.domain.usecase.ObserveNetworkStatusUseCase
import com.namhs.cashnote.domain.usecase.RecordCardPaymentUseCase
import com.namhs.cashnote.domain.usecase.RecordRecurringPaymentUseCase
import com.namhs.cashnote.domain.usecase.RefreshExchangeRatesUseCase
import com.namhs.cashnote.domain.usecase.UpdateInstallmentUseCase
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
    private val recordCardPayment: RecordCardPaymentUseCase,
    private val addInstallment: AddInstallmentUseCase,
    private val convertToInstallment: ConvertTransactionToInstallmentUseCase,
    private val getInstallment: GetInstallmentUseCase,
    private val updateInstallment: UpdateInstallmentUseCase,
    private val convertToTransaction: ConvertInstallmentToTransactionUseCase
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

    // 할부 회차를 열었을 때의 할부. 이때 original은 null이다 (#307)
    private var originalInstallment: Installment? = null

    // 사용자가 통화를 직접 골랐으면 늦게 읽힌 기본 통화로 덮어쓰지 않는다
    private var isCurrencySelectedByUser = false

    // 다시 계산하면서 직접 고친 회차 금액을 지웠지만 아직 알리지 않았다 (#307)
    private var hasUnnotifiedRecalculation = false

    init {
        observeCategories()
        observeExchangeRates()
        observeNetwork()
        // 반복 거래와 카드 결제 대기는 전액으로 저장한다. 저장한 뒤 수정 화면에서 할부로 바꿀 수 있다 (#307)
        if (recurringId != 0L || cardPaymentId != 0L) {
            setState { copy(installment = installment.copy(isSupported = false)) }
        }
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
                changeInstallmentBasis {
                    copy(
                        amountInput = amount,
                        isAmountError = false,
                        installment = installment.copy(isTotalTooSmall = false)
                    )
                }
            }

            is TransactionEditIntent.CurrencySelected -> {
                isCurrencySelectedByUser = true
                if (intent.currencyCode == currentState.currencyCode) return
                changeInstallmentBasis {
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

            is TransactionEditIntent.InstallmentSelected ->
                changeInstallment { copy(isSelected = intent.isInstallment) }

            is TransactionEditIntent.InstallmentMonthsChanged -> changeInstallmentBasis {
                val months = intent.input.filter { it.isDigit() }.take(MAX_MONTHS_DIGITS)
                copy(
                    installment = installment.copy(
                        monthsInput = months,
                        isMonthsError = false,
                        isTotalTooSmall = false
                    )
                )
            }

            is TransactionEditIntent.InstallmentInterestSelected ->
                changeInstallment { copy(hasInterest = intent.hasInterest) }

            is TransactionEditIntent.InstallmentRateChanged -> changeInstallmentBasis {
                val rate = sanitizeDecimal(
                    intent.input,
                    MAX_RATE_INTEGER_DIGITS,
                    MAX_RATE_FRACTION_DIGITS
                )
                copy(
                    installment = installment.copy(
                        interestRateInput = rate,
                        isInterestRateError = false
                    )
                )
            }

            is TransactionEditIntent.InstallmentRoundAmountChanged ->
                changeRoundAmount(intent.index, intent.input)

            TransactionEditIntent.SaveClicked -> save()

            TransactionEditIntent.BackClicked ->
                postSideEffect(TransactionEditSideEffect.NavigateBack)
        }
        notifyRecalculationIfVisible()
    }

    private fun changeInstallment(reduce: InstallmentInput.() -> InstallmentInput) {
        setState { copy(installment = installment.reduce()) }
    }

    /**
     * 회차 금액 계산에 쓰는 값(총 금액·개월 수·이자율)을 바꾼다 (#307).
     * 계산 결과가 달라지면 회차 금액을 새로 채우고 직접 고친 금액은 지운다. "15"와 "15."처럼 결과가 같으면 그대로 둔다
     */
    private fun changeInstallmentBasis(
        reduce: TransactionEditUiState.() -> TransactionEditUiState
    ) {
        val wasEdited = currentState.installment.isRoundAmountEdited
        setState {
            val next = reduce()
            val amounts = next.estimatedAmounts
            if (amounts == estimatedAmounts) {
                next
            } else {
                next.copy(
                    installment = next.installment.copy(
                        roundAmountInputs = amounts.orEmpty().map { it.toString() },
                        isRoundAmountEdited = false,
                        roundAmountErrors = emptySet()
                    )
                )
            }
        }
        if (wasEdited && !currentState.installment.isRoundAmountEdited) {
            hasUnnotifiedRecalculation = true
        }
    }

    private fun changeRoundAmount(index: Int, input: String) {
        if (index !in currentState.installment.roundAmountInputs.indices) return
        val amount = sanitizeAmount(input, isForeign = false)
        changeInstallment {
            copy(
                roundAmountInputs = roundAmountInputs.mapIndexed { i, old ->
                    if (i == index) amount else old
                },
                isRoundAmountEdited = true,
                roundAmountErrors = roundAmountErrors - index
            )
        }
    }

    // 직접 고친 금액이 새 계산으로 바뀌었으면 알린다. 개월 수를 지우고 다시 쓰는 동안처럼
    // 목록이 비어 있거나 숨겨져 있으면 새 금액이 보일 때까지 미룬다
    private fun notifyRecalculationIfVisible() {
        if (!hasUnnotifiedRecalculation || !currentState.showsRoundAmounts) return
        hasUnnotifiedRecalculation = false
        showMessage(R.string.installment_recalculated)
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
            transaction.installment?.let { round ->
                loadInstallment(round.installmentId)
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

    /** 어느 회차를 열어도 할부 전체를 채운다. 유이자 회차 금액은 저장된 값을 그대로 보여 준다 (#307) */
    private suspend fun loadInstallment(id: Long) {
        val saved = getInstallment(id)
        val firstRound = saved?.rounds?.firstOrNull()
        if (saved == null || firstRound == null) {
            showMessage(R.string.transaction_not_found)
            postSideEffect(TransactionEditSideEffect.NavigateBack)
            return
        }
        originalInstallment = saved.installment
        val amounts = saved.rounds.map { it.amount }
        val rate = saved.installment.interestRate
        setState {
            val loaded = copy(
                isLoading = false,
                isInstallmentEdit = true,
                amountInput = saved.installment.totalAmount.toString(),
                currencyCode = null,
                type = firstRound.type,
                selectedCategoryId = firstRound.categoryId,
                date = saved.installment.firstDate,
                memo = firstRound.memo,
                paymentMethod = firstRound.paymentMethod,
                installment = InstallmentInput(
                    isSelected = true,
                    monthsInput = saved.installment.months.toString(),
                    hasInterest = rate != null,
                    interestRateInput = rate?.stripTrailingZeros()?.toPlainString().orEmpty(),
                    roundAmountInputs = if (rate == null) {
                        emptyList()
                    } else {
                        amounts.map { it.toString() }
                    }
                )
            )
            // 저장할 때 고쳐 둔 금액이면, 다시 계산해 지워질 때 알리도록 표시한다
            val isEdited = rate != null && amounts != loaded.estimatedAmounts
            loaded.copy(installment = loaded.installment.copy(isRoundAmountEdited = isEdited))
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
        val checkedInstallment = state.checkedInstallment(validAmount)
        val hasInstallmentError = state.usesInstallment && checkedInstallment.hasError
        if (validAmount == null || categoryId == null || hasInstallmentError) {
            setState {
                copy(
                    isAmountError = validAmount == null,
                    isCategoryError = categoryId == null,
                    installment = checkedInstallment
                )
            }
            postSideEffect(TransactionEditSideEffect.InputRejected)
            return
        }

        setState { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val base = original
                val savedInstallment = originalInstallment
                // 저장한 거래의 id. 할부로 저장했으면 할부 id. 그사이 지워져 저장하지 못했으면 null
                val savedId: Long? = if (state.usesInstallment) {
                    saveInstallment(state, validAmount, categoryId)
                } else if (savedInstallment != null) {
                    // 할부가 아니게 바꿨으면 회차를 모두 지우고 산 날의 거래 하나로 남긴다 (#307)
                    val transaction = Transaction(
                        amount = validAmount,
                        type = state.type,
                        categoryId = categoryId,
                        memo = state.memo,
                        date = state.date,
                        createdAt = savedInstallment.createdAt,
                        foreign = foreign,
                        paymentMethod = state.paymentMethod
                    )
                    convertToTransaction(savedInstallment.id, transaction)
                } else if (base == null) {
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
                    base.id
                }
                if (savedId == null) {
                    notifyNotFound()
                    return@launch
                }
                checkBudgetAlertQuietly(YearMonth.from(state.date))
                postSideEffect(
                    TransactionEditSideEffect.SaveCompleted(
                        SavedRecord(savedId, state.date, isInstallment = state.usesInstallment)
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setState { copy(isSaving = false) }
                showMessage(R.string.transaction_save_failed)
            }
        }
    }

    // 그사이 고치던 내역이 지워져 저장하지 못했다
    private fun notifyNotFound() {
        setState { copy(isSaving = false) }
        showMessage(R.string.transaction_not_found)
    }

    /**
     * 할부 입력을 검사해 오류를 표시한 값을 돌려준다. 할부로 저장하지 않거나 오류가 없으면 그대로다 (#307).
     * 총 금액이 비었으면 금액 칸에서 따로 알리므로 여기서는 보지 않는다
     */
    private fun TransactionEditUiState.checkedInstallment(totalAmount: Long?): InstallmentInput {
        if (!usesInstallment) return installment
        val months = installment.months
        val isMonthsValid = installment.isMonthsValid
        return installment.copy(
            isMonthsError = !isMonthsValid,
            isInterestRateError = installment.hasInterest && installment.validInterestRate == null,
            isTotalTooSmall = isMonthsValid && months != null && totalAmount != null &&
                !InstallmentCalculator.canSplit(totalAmount, months),
            roundAmountErrors = if (installment.hasInterest) {
                installment.roundAmountInputs.indices.filterTo(mutableSetOf()) { index ->
                    (installment.roundAmountInputs[index].toLongOrNull() ?: 0) <= 0
                }
            } else {
                emptySet()
            }
        )
    }

    /**
     * 할부로 저장한다. 할부를 열었으면 모든 회차를 바꾸고, 저장된 일반 거래를 열었으면 그 거래를 지우고 할부를 넣는 일을 한 번에 한다 (#307).
     * 할부 id를 반환한다. 그사이 원래 내역이 지워졌으면 아무것도 저장하지 않고 null을 반환한다
     */
    private suspend fun saveInstallment(
        state: TransactionEditUiState,
        totalAmount: Long,
        categoryId: Long
    ): Long? {
        val input = state.installment
        val amounts = if (input.hasInterest) input.validRoundAmounts else state.interestFreeAmounts
        val base = original
        val saved = originalInstallment
        val installment = Installment(
            id = saved?.id ?: 0,
            totalAmount = totalAmount,
            months = checkNotNull(input.months),
            interestRate = input.validInterestRate?.takeIf { input.hasInterest },
            firstDate = state.date,
            createdAt = saved?.createdAt ?: base?.createdAt ?: Instant.now()
        ).withRounds(checkNotNull(amounts), categoryId, state.memo)
        if (saved != null) return saved.id.takeIf { updateInstallment(installment) }
        if (base == null) return addInstallment(installment)
        return convertToInstallment(base.id, installment)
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

        private const val MAX_MONTHS_DIGITS = 2
        private const val MAX_RATE_INTEGER_DIGITS = 2
        private const val MAX_RATE_FRACTION_DIGITS = 2

        /**
         * 금액 입력값을 정리한다.
         * 원화는 숫자만 남겨 Long 범위를 넘지 않게 자르고, 외화는 소수점 하나와 소수 둘째 자리까지 허용한다.
         */
        internal fun sanitizeAmount(input: String, isForeign: Boolean): String {
            if (!isForeign) {
                return input.substringBefore('.').filter { it.isDigit() }.take(MAX_AMOUNT_DIGITS)
            }
            return sanitizeDecimal(
                input,
                MAX_FOREIGN_INTEGER_DIGITS,
                MAX_FOREIGN_FRACTION_DIGITS
            )
        }

        /** 숫자와 소수점 하나만 남기고, 정수·소수 자릿수를 넘는 부분은 자른다 */
        private fun sanitizeDecimal(
            input: String,
            integerDigits: Int,
            fractionDigits: Int
        ): String {
            val integer = input.substringBefore('.').filter { it.isDigit() }.take(integerDigits)
            if ('.' !in input) return integer
            val fraction = input.substringAfter('.').filter { it.isDigit() }.take(fractionDigits)
            return "$integer.$fraction"
        }
    }
}
