package com.namhs.cashnote.presentation

import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.presentation.navigation.AppLaunchRequest

/**
 * MainActivity가 앱 전체에 적용할 상태.
 *
 * 두 값 모두 처음 읽기 전에는 null이고, MainActivity는 둘 다 정해질 때까지 첫 화면을 그리지 않는다.
 * 그래서 시스템 테마 화면이나 홈이 잠깐 보였다가 바뀌지 않는다.
 *
 * @property themeMode 저장된 화면 테마
 * @property showOnboarding 첫 실행 안내를 홈 대신 보여 줄지
 * @property showWhatsNew 업데이트 후 바뀐 점 안내를 보여 줄 차례인지. 실제로는 홈이 보일 때만 띄운다.
 * 첫 화면 그리기를 늦추지 않도록 [isLoaded]에는 넣지 않는다
 * @property isOpeningLaunchTarget 알림·바로가기·타일로 받은 화면으로 아직 이동하지 않았다.
 * 앱이 막 켜질 때 첫 화면이 잠깐 홈이라, 이동을 마칠 때까지 바뀐 점 안내를 띄우지 않는다
 */
data class MainUiState(
    val themeMode: ThemeMode? = null,
    val showOnboarding: Boolean? = null,
    val showWhatsNew: Boolean = false,
    val isOpeningLaunchTarget: Boolean = false
) {
    /** 첫 화면을 그릴 준비가 됐다 */
    val isLoaded: Boolean
        get() = themeMode != null && showOnboarding != null
}

sealed interface MainIntent {
    /** 알림 버튼 등 앱 밖에서 특정 화면을 열라는 Intent를 MainActivity가 받았다 */
    data class LaunchTargetReceived(val request: AppLaunchRequest) : MainIntent

    /** 첫 실행 안내를 끝까지 봤다(봤다고 저장한 뒤) */
    data object OnboardingFinished : MainIntent

    /** [MainSideEffect.OpenLaunchTarget]의 화면으로 이동을 마쳤다 */
    data object LaunchTargetOpened : MainIntent

    /** 바뀐 점 안내를 닫았다(확인·바깥·뒤로 가기). 이번 버전은 봤다고 저장한다 */
    data object WhatsNewDismissed : MainIntent
}

sealed interface MainSideEffect {
    /**
     * [request]의 화면으로 이동한다.
     * 일회성 이벤트라 한 번 처리하면 사라지므로, 화면 회전 뒤 같은 화면이 또 열리지 않는다
     */
    data class OpenLaunchTarget(val request: AppLaunchRequest) : MainSideEffect
}
