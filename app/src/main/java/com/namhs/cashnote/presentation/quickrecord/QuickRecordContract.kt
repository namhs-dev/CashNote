package com.namhs.cashnote.presentation.quickrecord

/**
 * 빠른 기록 방법 안내 화면 상태 (#247).
 * 지금은 설명만 보여 주어 담을 값이 없다. 위젯·타일 바로 추가를 지원하는지 같은 값이 생기면 data class로 바꾼다
 */
data object QuickRecordUiState

/** 빠른 기록 방법 안내 화면에서 발생하는 사용자 의도 */
sealed interface QuickRecordIntent {
    data object BackClicked : QuickRecordIntent

    /** 카드 결제 알림 항목. 기존 설정 화면에서 켜고 끈다 */
    data object CardNotificationClicked : QuickRecordIntent
}

/** 빠른 기록 방법 안내 화면의 일회성 이벤트 */
sealed interface QuickRecordSideEffect {
    data object NavigateBack : QuickRecordSideEffect

    /** 카드 결제 알림 설정 화면 */
    data object NavigateToCardNotification : QuickRecordSideEffect
}
