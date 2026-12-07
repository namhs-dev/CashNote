package com.namhs.cashnote.presentation

import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget

/**
 * MainActivity가 앱 전체에 적용할 상태.
 *
 * @property themeMode 저장된 화면 테마. 처음 읽기 전에는 null이고,
 * MainActivity는 null인 동안 첫 화면을 그리지 않아 시스템 테마 화면이 잠깐 보이지 않게 한다
 */
data class MainUiState(val themeMode: ThemeMode? = null)

sealed interface MainIntent {
    /** 알림 버튼 등 앱 밖에서 특정 화면을 열라는 Intent를 MainActivity가 받았다 */
    data class LaunchTargetReceived(val target: AppLaunchTarget) : MainIntent
}

sealed interface MainSideEffect {
    /**
     * [target] 화면으로 이동한다.
     * 일회성 이벤트라 한 번 처리하면 사라지므로, 화면 회전 뒤 같은 화면이 또 열리지 않는다
     */
    data class OpenLaunchTarget(val target: AppLaunchTarget) : MainSideEffect
}
