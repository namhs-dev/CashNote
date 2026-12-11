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
 */
data class MainUiState(val themeMode: ThemeMode? = null, val showOnboarding: Boolean? = null) {
    /** 첫 화면을 그릴 준비가 됐다 */
    val isLoaded: Boolean
        get() = themeMode != null && showOnboarding != null
}

sealed interface MainIntent {
    /** 알림 버튼 등 앱 밖에서 특정 화면을 열라는 Intent를 MainActivity가 받았다 */
    data class LaunchTargetReceived(val request: AppLaunchRequest) : MainIntent

    /** 첫 실행 안내를 끝까지 봤다(봤다고 저장한 뒤) */
    data object OnboardingFinished : MainIntent
}

sealed interface MainSideEffect {
    /**
     * [request]의 화면으로 이동한다.
     * 일회성 이벤트라 한 번 처리하면 사라지므로, 화면 회전 뒤 같은 화면이 또 열리지 않는다
     */
    data class OpenLaunchTarget(val request: AppLaunchRequest) : MainSideEffect
}
