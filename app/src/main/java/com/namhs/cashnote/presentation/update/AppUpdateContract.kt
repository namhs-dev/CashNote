package com.namhs.cashnote.presentation.update

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo

/** 화면에 그릴 상태가 아직 없다. 안내는 모두 일회성 이벤트(SideEffect)로 보낸다 */
data object AppUpdateUiState

sealed interface AppUpdateIntent {
    /** 앱이 화면에 다시 보였다(시작, 다른 앱에서 복귀). 업데이트 상태를 확인한다 */
    data object Resumed : AppUpdateIntent

    /**
     * [AppUpdateSideEffect.StartFlexibleUpdate]를 받은 Route가 launcher를 붙여 돌려준다.
     * launcher는 Activity에 묶여 있어 ViewModel에 저장하지 않고 이 Intent를 처리하는 동안만 쓴다.
     */
    data class LaunchUpdateFlow(
        val info: AppUpdateInfo,
        val launcher: ActivityResultLauncher<IntentSenderRequest>
    ) : AppUpdateIntent

    /** 업데이트 안내 창의 결과. 취소면 Activity.RESULT_CANCELED */
    data class UpdateFlowResult(val resultCode: Int) : AppUpdateIntent

    /** 스낵바의 "다시 시작"을 눌렀다 */
    data object RestartClicked : AppUpdateIntent
}

sealed interface AppUpdateSideEffect {
    /** 유연한 업데이트 안내 창을 띄운다 */
    data class StartFlexibleUpdate(val info: AppUpdateInfo) : AppUpdateSideEffect

    /** 새 버전을 다 받았다. 다시 시작을 안내하는 스낵바를 띄운다 */
    data object ShowRestartSnackbar : AppUpdateSideEffect
}
