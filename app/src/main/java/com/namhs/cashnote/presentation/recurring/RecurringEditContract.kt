package com.namhs.cashnote.presentation.recurring

import androidx.annotation.StringRes
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.TransactionType
import java.time.LocalDate

/** 반복 거래 추가·수정 화면 상태 (#104) */
data class RecurringEditUiState(
    /** true면 기존 반복 거래 수정, false면 새로 추가 */
    val isEditMode: Boolean = false,
    /** 수정할 반복 거래를 불러오는 중 */
    val isLoading: Boolean = false,
    val type: TransactionType = TransactionType.EXPENSE,
    /** 결제수단. 새 반복 거래는 거래 입력과 같이 카드로 시작한다 */
    val paymentMethod: PaymentMethod = PaymentMethod.CARD,
    /**
     * 금액이 매달 바뀌는지. 켜면 결제일에 기록하지 않고 금액 입력을 요청하며,
     * 금액 칸은 비워도 되는 예상 금액이 된다
     */
    val amountVaries: Boolean = false,
    /** 금액 입력값. 원화만 다루므로 숫자만 담는다. 금액 변동이면 예상 금액이고 비워도 된다 */
    val amountInput: String = "",
    /** 현재 유형에 해당하는 카테고리 목록 */
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    /** 이름. 기록되는 내역의 메모로 들어간다 */
    val name: String = "",
    /** 결제일(1~31). 새 반복 거래는 오늘 날짜로 시작한다 */
    val dayOfMonth: Int,
    /** 시작일. 새 반복 거래는 오늘로 시작한다 */
    val startDate: LocalDate,
    val isAmountError: Boolean = false,
    val isCategoryError: Boolean = false,
    val isNameError: Boolean = false,
    /** 저장 또는 삭제 중. 이때는 버튼을 막는다 */
    val isSaving: Boolean = false,
    /** 삭제 확인 다이얼로그를 띄웠다 */
    val isConfirmingDelete: Boolean = false,
    /** 삭제하면 함께 지워지는 입력 대기 결제 수 (#187). 삭제 확인을 띄울 때 센다 */
    val pendingPaymentCount: Int = 0
) {
    /** 불러오거나 저장·삭제하는 중에는 버튼을 막는다 */
    val isSaveEnabled: Boolean
        get() = !isLoading && !isSaving

    /** 29~31일은 그 날짜가 없는 달이 있어 마지막 날에 기록된다고 알린다 */
    val showsMonthEndHint: Boolean
        get() = dayOfMonth > MIN_MONTH_LENGTH

    private companion object {
        /** 가장 짧은 달(평년 2월)의 일 수 */
        const val MIN_MONTH_LENGTH = 28
    }
}

/** 반복 거래 추가·수정 화면에서 발생하는 사용자 의도 */
sealed interface RecurringEditIntent {
    data class TypeChanged(val type: TransactionType) : RecurringEditIntent

    data class PaymentMethodSelected(val paymentMethod: PaymentMethod) : RecurringEditIntent

    /** "금액이 매번 달라요" 스위치 */
    data class AmountVariesChanged(val amountVaries: Boolean) : RecurringEditIntent

    data class AmountChanged(val input: String) : RecurringEditIntent

    data class CategorySelected(val categoryId: Long) : RecurringEditIntent

    data class NameChanged(val name: String) : RecurringEditIntent

    data class DayOfMonthSelected(val dayOfMonth: Int) : RecurringEditIntent

    data class StartDateSelected(val date: LocalDate) : RecurringEditIntent

    data object SaveClicked : RecurringEditIntent

    data object BackClicked : RecurringEditIntent

    /** 상단 삭제 버튼. 확인 다이얼로그를 띄운다 */
    data object DeleteClicked : RecurringEditIntent

    data object DeleteConfirmed : RecurringEditIntent

    data object DeleteCancelled : RecurringEditIntent
}

/** 반복 거래 추가·수정 화면의 일회성 이벤트 */
sealed interface RecurringEditSideEffect {
    /** 저장·삭제 완료, 뒤로 가기, 수정할 반복 거래가 없을 때 이전 화면으로 돌아간다 */
    data object NavigateBack : RecurringEditSideEffect

    /** 빠뜨리거나 잘못 적은 칸이 있어 저장하지 않았다. 그 칸을 흔든다. 어느 칸인지는 상태의 오류로 안다 (#363) */
    data object InputRejected : RecurringEditSideEffect

    /** 저장 실패 등 사용자에게 알릴 메시지 */
    data class ShowMessage(@StringRes val messageRes: Int) : RecurringEditSideEffect
}
