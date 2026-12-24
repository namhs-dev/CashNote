package com.namhs.cashnote.presentation.onboarding

/**
 * 첫 실행 안내 화면 상태.
 *
 * 지금 보고 있는 장은 화면 안에서만 쓰는 UI 상태라 PagerState에 둔다.
 *
 * @property isSaving 저장하는 동안 [건너뛰기]·[시작하기]를 두 번 누르지 않게 막는다.
 * 닫히는 동안 버튼이 회색으로 바뀌지 않게 버튼을 비활성으로 만들지는 않는다
 */
data class OnboardingUiState(val isSaving: Boolean = false)

sealed interface OnboardingIntent {
    data object SkipClicked : OnboardingIntent

    /** 마지막 장의 [시작하기] */
    data object StartClicked : OnboardingIntent
}

sealed interface OnboardingSideEffect {
    /** 봤다고 저장했다. 처음 실행이면 홈으로, 설정에서 다시 봤으면 설정으로 돌아간다 */
    data object Finished : OnboardingSideEffect
}
