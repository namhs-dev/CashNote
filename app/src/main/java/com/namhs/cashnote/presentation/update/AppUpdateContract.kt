package com.namhs.cashnote.presentation.update

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.install.model.AppUpdateType

/**
 * @property isUpdateRequired 지원이 끝난 버전이라 닫을 수 없는 업데이트 안내로 앱을 막는다.
 * 일회성이 아니라 업데이트할 때까지 계속 떠 있어야 해서 State로 둔다
 */
data class AppUpdateUiState(val isUpdateRequired: Boolean = false)

sealed interface AppUpdateIntent {
    /** 앱이 화면에 다시 보였다(시작, 다른 앱에서 복귀). 업데이트 상태를 확인한다 */
    data object Resumed : AppUpdateIntent

    /**
     * [AppUpdateSideEffect.StartUpdateFlow]를 받은 Route가 launcher를 붙여 돌려준다.
     * launcher는 Activity에 묶여 있어 ViewModel에 저장하지 않고 이 Intent를 처리하는 동안만 쓴다.
     */
    data class LaunchUpdateFlow(
        val info: AppUpdateInfo,
        @AppUpdateType val updateType: Int,
        val launcher: ActivityResultLauncher<IntentSenderRequest>
    ) : AppUpdateIntent

    /** 업데이트 창의 결과. 취소면 Activity.RESULT_CANCELED */
    data class UpdateFlowResult(val resultCode: Int) : AppUpdateIntent

    /** 강제 업데이트 안내의 "업데이트"를 눌렀다 */
    data object RequiredUpdateClicked : AppUpdateIntent

    /** 스낵바의 "다시 시작"을 눌렀다 */
    data object RestartClicked : AppUpdateIntent
}

sealed interface AppUpdateSideEffect {
    /** Play 업데이트 창을 띄운다. [updateType]은 AppUpdateType.FLEXIBLE 또는 IMMEDIATE */
    data class StartUpdateFlow(val info: AppUpdateInfo, @AppUpdateType val updateType: Int) :
        AppUpdateSideEffect

    /** 인앱 업데이트를 쓸 수 없어 Play 스토어의 앱 페이지를 연다 */
    data object OpenPlayStore : AppUpdateSideEffect

    /** 새 버전을 다 받았다. 다시 시작을 안내하는 스낵바를 띄운다 */
    data object ShowRestartSnackbar : AppUpdateSideEffect
}
