package com.namhs.cashnote.presentation.cardpayment

import androidx.annotation.StringRes
import com.namhs.cashnote.domain.model.PendingCardPayment

/** 카드 결제 기록 대기 목록 화면 상태 (#130) */
data class CardPaymentListUiState(
    /** 처음 목록을 불러오는 중. 이때는 빈 목록 안내를 보여 주지 않는다 */
    val isLoading: Boolean = true,
    /** 먼저 온 순서의 카드 결제 대기. 카드사가 있는 것만 담는다 */
    val items: List<PendingCardPayment> = emptyList()
)

/** 카드 결제 기록 대기 목록 화면에서 발생하는 사용자 의도 */
sealed interface CardPaymentListIntent {
    data object BackClicked : CardPaymentListIntent

    /** 줄을 눌러 채워진 입력 화면에서 기록한다 */
    data class ItemClicked(val id: Long) : CardPaymentListIntent

    /** 기록하지 않고 대기에서 뺀다 */
    data class SkipClicked(val id: Long) : CardPaymentListIntent

    /** 스낵바의 실행 취소. 마지막으로 건너뛴 결제를 되돌린다 */
    data object UndoSkipClicked : CardPaymentListIntent
}

/** 카드 결제 기록 대기 목록 화면의 일회성 이벤트 */
sealed interface CardPaymentListSideEffect {
    data object NavigateBack : CardPaymentListSideEffect

    /** 이 대기로 채운 입력 화면으로 간다 */
    data class NavigateToRecord(val id: Long) : CardPaymentListSideEffect

    /** 건너뛰었다. 어떤 결제인지 알리는 실행 취소 스낵바를 띄운다 */
    data class ShowSkipUndo(val payment: PendingCardPayment) : CardPaymentListSideEffect

    /** 건너뛰기 실패 등 사용자에게 알릴 메시지 */
    data class ShowMessage(@StringRes val messageRes: Int) : CardPaymentListSideEffect
}
