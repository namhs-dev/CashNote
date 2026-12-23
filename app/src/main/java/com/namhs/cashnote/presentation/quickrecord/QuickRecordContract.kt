package com.namhs.cashnote.presentation.quickrecord

import com.namhs.cashnote.presentation.tile.TileAddResult

/**
 * 빠른 기록 방법 안내 화면 상태 (#247).
 *
 * 두 값은 기기·홈 앱에 따라 다르고, Route가 화면이 보일 때 확인해 알려 준다.
 * null이면 아직 확인하지 않았다. 확인 전에는 버튼도 안내도 그리지 않아, 안내가 잠깐 보였다가
 * 버튼으로 바뀌는 깜빡임이 없다 (#240과 같은 방식)
 */
data class QuickRecordUiState(
    /** 홈 앱이 위젯 바로 추가를 지원한다. 아니면 버튼 대신 직접 추가하는 방법을 안내한다 */
    val isWidgetPinSupported: Boolean? = null,
    /** 앱에서 빠른 설정 타일 추가를 요청할 수 있다(Android 13+). 아니면 직접 추가하는 방법을 안내한다 */
    val isTileRequestSupported: Boolean? = null
)

/** 빠른 기록 방법 안내 화면에서 발생하는 사용자 의도 */
sealed interface QuickRecordIntent {
    data object BackClicked : QuickRecordIntent

    /** 카드 결제 알림 항목. 기존 설정 화면에서 켜고 끈다 */
    data object CardNotificationClicked : QuickRecordIntent

    /** 화면이 보일 때 Route가 확인한 지원 여부 */
    data class CapabilitiesChecked(
        val isWidgetPinSupported: Boolean,
        val isTileRequestSupported: Boolean
    ) : QuickRecordIntent

    /** [위젯 추가] 버튼 */
    data object AddWidgetClicked : QuickRecordIntent

    /** 홈 앱에 위젯 추가를 요청한 결과. false면 홈 앱이 요청을 받지 않았다 */
    data class WidgetRequested(val accepted: Boolean) : QuickRecordIntent

    /** [타일 추가] 버튼 */
    data object AddTileClicked : QuickRecordIntent

    /** 시스템의 타일 추가 창이 닫힌 결과 */
    data class TileRequestFinished(val result: TileAddResult) : QuickRecordIntent
}

/** 빠른 기록 방법 안내 화면의 일회성 이벤트 */
sealed interface QuickRecordSideEffect {
    data object NavigateBack : QuickRecordSideEffect

    /** 카드 결제 알림 설정 화면 */
    data object NavigateToCardNotification : QuickRecordSideEffect

    /** 홈 앱에 위젯 추가를 요청한다 */
    data object RequestPinWidget : QuickRecordSideEffect

    /** 시스템에 빠른 설정 타일 추가를 요청한다 */
    data object RequestAddTile : QuickRecordSideEffect

    /** 위젯을 추가하지 못했다. 다시 시도하거나 직접 추가하도록 안내한다 */
    data object ShowWidgetFailed : QuickRecordSideEffect

    /** 타일이 이미 빠른 설정에 있다 */
    data object ShowTileAlreadyAdded : QuickRecordSideEffect

    /** 타일을 추가하지 못했다. 다시 시도하거나 직접 추가하도록 안내한다 */
    data object ShowTileFailed : QuickRecordSideEffect
}
