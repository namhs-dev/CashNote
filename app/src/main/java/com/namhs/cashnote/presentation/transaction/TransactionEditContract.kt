package com.namhs.cashnote.presentation.transaction

import androidx.annotation.StringRes
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.ExchangeRate
import com.namhs.cashnote.domain.model.ForeignAmount
import com.namhs.cashnote.domain.model.InstallmentCalculator
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.TransactionType
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

/** 거래 입력·수정 화면 상태 */
data class TransactionEditUiState(
    /** true면 기존 거래 수정, false면 새 거래 입력 */
    val isEditMode: Boolean = false,
    /** 수정할 거래를 불러오는 중 */
    val isLoading: Boolean = false,
    /** 금액 입력값. 원화는 숫자만, 외화는 소수점 둘째 자리까지 담는다 */
    val amountInput: String = "",
    /** 선택한 통화 코드. null이면 원화 */
    val currencyCode: String? = null,
    /** 저장된 환율 목록. 통화 선택지와 환산에 쓴다 */
    val exchangeRates: List<ExchangeRate> = emptyList(),
    /** 외화일 때 환산에 쓸 환율(외화 1단위당 원화). 환율 정보가 없으면 null */
    val appliedRate: BigDecimal? = null,
    /** [appliedRate]의 기준 영업일. 기존 거래의 환율을 그대로 쓰면 null */
    val rateDate: LocalDate? = null,
    /** [appliedRate]를 받아 저장한 시각. 기존 거래의 환율을 그대로 쓰면 null */
    val rateUpdatedAt: Instant? = null,
    /** 인터넷에 연결돼 있지 않다 */
    val isOffline: Boolean = false,
    val type: TransactionType = TransactionType.EXPENSE,
    /** 현재 유형에 해당하는 카테고리 목록 */
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    /** 거래일. 초기값은 ViewModel이 오늘 날짜로 정한다 */
    val date: LocalDate,
    val memo: String = "",
    /** 결제수단. 새 거래는 가장 흔한 카드로 시작하고, 수정할 때는 거래의 값을 쓴다 */
    val paymentMethod: PaymentMethod = PaymentMethod.CARD,
    /**
     * 금액 변동 반복 거래의 금액 입력 알림으로 열었을 때 그 반복 거래의 예상 금액(원). 없으면 null.
     * 값으로 채우지 않고 금액 칸 안내로만 보여 준다 (#104)
     */
    val expectedAmount: Long? = null,
    /** 카드 결제 대기에서 열었을 때 그 카드사. 메모 칸 안내에만 쓴다 (#130) */
    val cardCompany: CardCompany? = null,
    /** 저장 시 금액이 비었거나 0 이하였다 */
    val isAmountError: Boolean = false,
    /** 저장 시 카테고리를 고르지 않았다 */
    val isCategoryError: Boolean = false,
    /** 저장된 할부 회차를 열어 할부 전체를 고치는 중인지 (#307) */
    val isInstallmentEdit: Boolean = false,
    /** 할부 입력값. 할부를 고를 수 없는 조건이 되면 숨기기만 하고 값은 남겨 둔다 (#307) */
    val installment: InstallmentInput = InstallmentInput(),
    val isSaving: Boolean = false
) {
    /** 할부를 고를 수 있는 조건인지: 카드·지출·원화 */
    val isInstallmentAvailable: Boolean
        get() = installment.isSupported && paymentMethod == PaymentMethod.CARD &&
            type == TransactionType.EXPENSE && currencyCode == null

    /** 할부로 저장할지. 숨겨진 할부 입력은 저장에 쓰지 않는다 */
    val usesInstallment: Boolean
        get() = isInstallmentAvailable && installment.isSelected

    /** 저장할 때 금액 칸이 잘못됐는지. 숨겨진 할부의 오류는 보지 않는다 */
    val isAmountRejected: Boolean
        get() = isAmountError || (usesInstallment && installment.isTotalTooSmall)

    /** 총 금액·개월 수로 계산한 무이자 회차 금액. 입력이 모자라거나 잘못됐으면 null */
    val interestFreeAmounts: List<Long>?
        get() = calculateRoundAmounts(interestRate = null)

    /** 이자율까지 넣어 계산한 유이자 회차 예상 금액. 입력이 모자라거나 잘못됐으면 null */
    val estimatedAmounts: List<Long>?
        get() = installment.validInterestRate?.let(::calculateRoundAmounts)

    /** 고칠 수 있는 회차별 금액 목록이 보이는지 */
    val showsRoundAmounts: Boolean
        get() = usesInstallment && installment.hasInterest &&
            installment.roundAmountInputs.isNotEmpty()

    private fun calculateRoundAmounts(interestRate: BigDecimal?): List<Long>? {
        val total = amountInput.toLongOrNull() ?: return null
        val months = installment.months ?: return null
        if (!InstallmentCalculator.canSplit(total, months)) return null
        return InstallmentCalculator.payments(total, months, interestRate).map { it.amount }
    }

    /** 메모 칸 아래 "○○카드 결제 내용을 입력하세요" 안내의 카드사. 카드 결제 대기에서 열었고 메모가 비어 있을 때만 있다 (#130) */
    val memoHintCompany: CardCompany?
        get() = cardCompany?.takeIf { memo.isEmpty() }

    /** 불러오거나 저장하는 중에는 저장 버튼을 막는다 */
    val isSaveEnabled: Boolean
        get() = !isLoading && !isSaving

    /** 원화 외에 고를 수 있는 통화. 저장된 환율 통화에, 목록에 없는 현재 선택 통화를 더한다 */
    val foreignCurrencyOptions: List<String>
        get() = (exchangeRates.map { it.currencyCode } + listOfNotNull(currencyCode)).distinct()

    /** 외화를 골랐지만 환산할 환율이 없다 */
    val isRateUnavailable: Boolean
        get() = currencyCode != null && appliedRate == null

    /** 오프라인이라 새 환율을 받지 못하고, 전에 받아 둔 최신 환율로 환산한다. 기존 거래의 저장 당시 환율은 해당하지 않는다 */
    val isUsingCachedRateOffline: Boolean
        get() = isOffline && rateUpdatedAt != null

    /** 외화를 골랐는데 받아 둔 환율이 없고, 오프라인이라 받을 수도 없다 */
    val isRateUnavailableOffline: Boolean
        get() = isOffline && isRateUnavailable

    /** 외화 입력값을 원화로 환산한 금액. 원화이거나 입력·환율이 없으면 null */
    val convertedKrw: Long?
        get() {
            val code = currencyCode ?: return null
            val rate = appliedRate ?: return null
            val amount = amountInput.toBigDecimalOrNull() ?: return null
            return ForeignAmount(code, amount, rate).toKrw()
        }
}

/** 할부 입력값 (#307) */
data class InstallmentInput(
    /**
     * 이 화면에서 할부를 다룰 수 있는지. 반복 거래·카드 결제 대기에서 열었으면 false다.
     */
    val isSupported: Boolean = true,
    /** true면 할부, false면 일시불 */
    val isSelected: Boolean = false,
    val monthsInput: String = "",
    /** true면 유이자, false면 무이자 */
    val hasInterest: Boolean = false,
    /** 연 이자율(%) 입력값 */
    val interestRateInput: String = "",
    /** 유이자 회차별 금액 입력값. 계산한 예상 금액으로 채우고 사용자가 고칠 수 있다 */
    val roundAmountInputs: List<String> = emptyList(),
    /** 회차 금액을 직접 고쳤는지 */
    val isRoundAmountEdited: Boolean = false,
    /** 저장 시 개월 수가 비었거나 범위를 벗어났다 */
    val isMonthsError: Boolean = false,
    /** 저장 시 이자율이 비었거나 범위를 벗어났다 */
    val isInterestRateError: Boolean = false,
    /** 저장 시 총 금액이 개월 수보다 작아 나눌 수 없었다 */
    val isTotalTooSmall: Boolean = false,
    /** 저장 시 금액이 비었거나 0이었던 회차 금액의 위치(0부터) */
    val roundAmountErrors: Set<Int> = emptySet()
) {
    /** 저장을 막는 오류가 있는지 */
    val hasError: Boolean
        get() = isMonthsError || isInterestRateError || isTotalTooSmall ||
            roundAmountErrors.isNotEmpty()

    val months: Int?
        get() = monthsInput.toIntOrNull()

    val isMonthsValid: Boolean
        get() = months in InstallmentCalculator.MIN_MONTHS..InstallmentCalculator.MAX_MONTHS

    /** 범위 안의 이자율. 비었거나 범위를 벗어나면 null */
    val validInterestRate: BigDecimal?
        get() = interestRateInput.toBigDecimalOrNull()
            ?.takeIf(InstallmentCalculator::isValidInterestRate)

    /** 상한을 넘으면 더 입력해도 맞아질 수 없으므로 저장 전에도 알린다 */
    val showsMonthsError: Boolean
        get() = isMonthsError || (months ?: 0) > InstallmentCalculator.MAX_MONTHS

    val showsInterestRateError: Boolean
        get() = isInterestRateError ||
            interestRateInput.toBigDecimalOrNull()
                ?.let { it > InstallmentCalculator.MAX_INTEREST_RATE } == true

    /** 회차 금액의 합계. 하나라도 비었거나 0이면 null */
    val roundAmountsTotal: Long?
        get() = validRoundAmounts?.sum()

    val validRoundAmounts: List<Long>?
        get() = roundAmountInputs.map { it.toLongOrNull()?.takeIf { amount -> amount > 0 } }
            .takeIf { it.isNotEmpty() && null !in it }
            ?.filterNotNull()
}

/** 거래 입력·수정 화면에서 발생하는 사용자 의도 */
sealed interface TransactionEditIntent {
    data class AmountChanged(val input: String) : TransactionEditIntent

    /** 통화 선택. null이면 원화 */
    data class CurrencySelected(val currencyCode: String?) : TransactionEditIntent

    data class TypeChanged(val type: TransactionType) : TransactionEditIntent

    data class CategorySelected(val categoryId: Long) : TransactionEditIntent

    data class DateSelected(val date: LocalDate) : TransactionEditIntent

    data class MemoChanged(val memo: String) : TransactionEditIntent

    data class PaymentMethodSelected(val paymentMethod: PaymentMethod) : TransactionEditIntent

    /** 일시불·할부 선택 (#307) */
    data class InstallmentSelected(val isInstallment: Boolean) : TransactionEditIntent

    data class InstallmentMonthsChanged(val input: String) : TransactionEditIntent

    /** 무이자·유이자 선택 */
    data class InstallmentInterestSelected(val hasInterest: Boolean) : TransactionEditIntent

    data class InstallmentRateChanged(val input: String) : TransactionEditIntent

    /** [index]번째(0부터) 회차 금액을 직접 고침 */
    data class InstallmentRoundAmountChanged(val index: Int, val input: String) :
        TransactionEditIntent

    data object SaveClicked : TransactionEditIntent

    data object BackClicked : TransactionEditIntent
}

/** 거래 입력·수정 화면의 일회성 이벤트 */
sealed interface TransactionEditSideEffect {
    /** 저장을 마쳤다. 확인 진동을 울리고 [saved]를 넘기며 이전 화면으로 돌아간다 (#280, #332) */
    data class SaveCompleted(val saved: SavedRecord) : TransactionEditSideEffect

    /** 뒤로 가기, 수정할 거래가 없을 때 이전 화면으로 돌아간다 */
    data object NavigateBack : TransactionEditSideEffect

    /** 빠뜨리거나 잘못 적은 칸이 있어 저장하지 않았다. 그 칸을 흔든다. 어느 칸인지는 상태의 오류로 안다 (#363) */
    data object InputRejected : TransactionEditSideEffect

    /** 저장 실패 등 사용자에게 알릴 메시지 */
    data class ShowMessage(@StringRes val messageRes: Int) : TransactionEditSideEffect
}
