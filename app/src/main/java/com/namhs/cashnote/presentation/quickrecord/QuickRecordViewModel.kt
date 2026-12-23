package com.namhs.cashnote.presentation.quickrecord

import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * 설정 > 빠른 기록 방법 (#247).
 *
 * 앱을 열지 않고 기록하는 방법(홈 화면 위젯·빠른 설정 타일·앱 아이콘 바로가기·카드 결제 알림)을 소개한다.
 * 앱 안에서는 이 기능들을 알릴 곳이 없어 FAQ를 찾아본 사람만 알았다
 */
@HiltViewModel
class QuickRecordViewModel @Inject constructor() :
    MviViewModel<QuickRecordUiState, QuickRecordIntent, QuickRecordSideEffect>(QuickRecordUiState) {

    override fun onIntent(intent: QuickRecordIntent) {
        when (intent) {
            QuickRecordIntent.BackClicked -> postSideEffect(QuickRecordSideEffect.NavigateBack)

            QuickRecordIntent.CardNotificationClicked ->
                postSideEffect(QuickRecordSideEffect.NavigateToCardNotification)
        }
    }
}
