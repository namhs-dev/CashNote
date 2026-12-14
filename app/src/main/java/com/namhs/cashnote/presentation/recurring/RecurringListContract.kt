package com.namhs.cashnote.presentation.recurring

import androidx.annotation.StringRes
import com.namhs.cashnote.domain.model.RecurringTransactionWithCategory

/** 반복 거래 목록 화면 상태 (#104) */
data class RecurringListUiState(
    /** 처음 목록을 불러오는 중. 이때는 빈 목록 안내를 보여 주지 않는다 */
    val isLoading: Boolean = true,
    /** 결제일 순서의 반복 거래 */
    val items: List<RecurringTransactionWithCategory> = emptyList(),
    /** 금액 입력 대기 결제 수 (#187). 1 이상이면 목록 맨 위에 대기 목록으로 가는 줄을 둔다 */
    val pendingCount: Int = 0
)

/** 반복 거래 목록 화면에서 발생하는 사용자 의도 */
sealed interface RecurringListIntent {
    data object BackClicked : RecurringListIntent

    /** 새 반복 거래 추가 버튼 */
    data object AddClicked : RecurringListIntent

    /** 목록의 반복 거래를 눌러 수정 */
    data class ItemClicked(val id: Long) : RecurringListIntent

    /** 스위치로 켜거나 껐다 */
    data class EnabledChanged(val id: Long, val enabled: Boolean) : RecurringListIntent

    /** 맨 위 "입력 대기 중인 결제 N건" 줄 (#187) */
    data object PendingEntryClicked : RecurringListIntent
}

/** 반복 거래 목록 화면의 일회성 이벤트 */
sealed interface RecurringListSideEffect {
    data object NavigateBack : RecurringListSideEffect

    /** 추가·수정 화면으로 간다. [id]가 0이면 새 반복 거래 */
    data class NavigateToEdit(val id: Long) : RecurringListSideEffect

    /** 금액 입력 대기 목록으로 간다 (#187) */
    data object NavigateToPendingList : RecurringListSideEffect

    /** 켜고 끄기 실패 등 사용자에게 알릴 메시지 */
    data class ShowMessage(@StringRes val messageRes: Int) : RecurringListSideEffect
}
