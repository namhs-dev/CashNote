package com.namhs.cashnote.presentation.pending

import androidx.annotation.StringRes
import com.namhs.cashnote.domain.model.PendingRecurringPaymentWithCategory
import java.time.LocalDate

/** 금액 입력 대기 목록 화면 상태 (#187) */
data class PendingPaymentListUiState(
    /** 처음 목록을 불러오는 중. 이때는 빈 목록 안내를 보여 주지 않는다 */
    val isLoading: Boolean = true,
    /** 결제일이 오래된 순서의 입력 대기 결제 */
    val items: List<PendingRecurringPaymentWithCategory> = emptyList()
)

/** 입력 대기 목록 화면에서 발생하는 사용자 의도 */
sealed interface PendingPaymentListIntent {
    data object BackClicked : PendingPaymentListIntent

    /** 줄을 눌러 금액을 입력한다 */
    data class ItemClicked(val recurringId: Long, val dueDate: LocalDate) :
        PendingPaymentListIntent

    /** 기록하지 않고 대기에서 뺀다 */
    data class SkipClicked(val recurringId: Long, val dueDate: LocalDate) :
        PendingPaymentListIntent

    /** 스낵바의 실행 취소. 마지막으로 건너뛴 결제를 되돌린다 */
    data object UndoSkipClicked : PendingPaymentListIntent
}

/** 입력 대기 목록 화면의 일회성 이벤트 */
sealed interface PendingPaymentListSideEffect {
    data object NavigateBack : PendingPaymentListSideEffect

    /** 반복 거래 내용과 결제일로 채운 입력 화면으로 간다. 알림을 눌렀을 때와 같은 화면이다 */
    data class NavigateToRecord(val recurringId: Long, val dueDate: LocalDate) :
        PendingPaymentListSideEffect

    /** 건너뛰었다. [name] 결제를 건너뛰었다는 실행 취소 스낵바를 띄운다 */
    data class ShowSkipUndo(val name: String) : PendingPaymentListSideEffect

    /** 건너뛰기 실패 등 사용자에게 알릴 메시지 */
    data class ShowMessage(@StringRes val messageRes: Int) : PendingPaymentListSideEffect
}
