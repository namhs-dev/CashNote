package com.namhs.cashnote.presentation.quickrecord

import com.namhs.cashnote.presentation.base.MviViewModel
import com.namhs.cashnote.presentation.tile.TileAddResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * 설정 > 빠른 기록 방법 (#247).
 *
 * 앱을 열지 않고 기록하는 방법(홈 화면 위젯·빠른 설정 타일·앱 아이콘 바로가기·카드 결제 알림)을 소개한다.
 * 앱 안에서는 이 기능들을 알릴 곳이 없어 FAQ를 찾아본 사람만 알았다.
 * 지원하는 기기에서는 위젯과 타일을 버튼으로 바로 추가하게 한다. 시스템 호출은 Route가 맡고,
 * 여기서는 언제 요청하고 결과를 어떻게 알릴지만 정한다
 */
@HiltViewModel
class QuickRecordViewModel @Inject constructor() :
    MviViewModel<QuickRecordUiState, QuickRecordIntent, QuickRecordSideEffect>(
        QuickRecordUiState()
    ) {

    override fun onIntent(intent: QuickRecordIntent) {
        when (intent) {
            QuickRecordIntent.BackClicked -> postSideEffect(QuickRecordSideEffect.NavigateBack)

            QuickRecordIntent.CardNotificationClicked ->
                postSideEffect(QuickRecordSideEffect.NavigateToCardNotification)

            is QuickRecordIntent.CapabilitiesChecked -> setState {
                copy(
                    isWidgetPinSupported = intent.isWidgetPinSupported,
                    isTileRequestSupported = intent.isTileRequestSupported
                )
            }

            QuickRecordIntent.AddWidgetClicked ->
                postSideEffect(QuickRecordSideEffect.RequestPinWidget)

            // 받아들였으면 홈 앱의 확인 창이 추가와 취소를 처리하므로 따로 알리지 않는다
            is QuickRecordIntent.WidgetRequested -> if (!intent.accepted) {
                postSideEffect(QuickRecordSideEffect.ShowWidgetFailed)
            }

            QuickRecordIntent.AddTileClicked -> postSideEffect(QuickRecordSideEffect.RequestAddTile)

            is QuickRecordIntent.TileRequestFinished -> when (intent.result) {
                TileAddResult.ALREADY_ADDED ->
                    postSideEffect(QuickRecordSideEffect.ShowTileAlreadyAdded)

                TileAddResult.FAILED -> postSideEffect(QuickRecordSideEffect.ShowTileFailed)

                // 추가됨은 시스템 창이 보여 주었고, 추가 안 함은 사용자가 직접 골랐다
                TileAddResult.ADDED, TileAddResult.NOT_ADDED -> Unit
            }
        }
    }
}
