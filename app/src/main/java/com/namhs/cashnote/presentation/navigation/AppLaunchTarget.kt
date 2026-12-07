package com.namhs.cashnote.presentation.navigation

/**
 * 앱 밖(알림 버튼, 앱 바로가기, 빠른 설정 타일)에서 바로 열 화면.
 *
 * URI 딥링크 대신 MainActivity에 보내는 Intent action으로 구분한다.
 * intent-filter를 등록하지 않으므로 외부에 공개된 주소가 생기지 않는다.
 * MainActivity는 런처라 exported여서 다른 앱도 명시적 Intent로 보낼 수는 있지만,
 * 빈 입력 화면이나 통계 화면을 여는 것뿐이고 Intent로 데이터를 받지 않는다.
 *
 * @property action MainActivity Intent의 action. 바꾸면 이미 게시된 알림·바로가기가 동작하지 않는다
 */
enum class AppLaunchTarget(val action: String) {
    /** 새 내역 입력 화면. 지금 화면 위에 연다 */
    NEW_TRANSACTION("com.namhs.cashnote.action.NEW_TRANSACTION"),

    /** 이번 달 통계 화면 */
    STATISTICS("com.namhs.cashnote.action.VIEW_STATISTICS");

    companion object {
        /**
         * Intent의 action으로 열 화면을 정한다. 해당하는 화면이 없으면 null.
         *
         * @param launchedFromHistory 최근 앱 목록에서 다시 열어 예전 Intent가 다시 전달된 경우.
         * 이미 처리한 Intent이므로 무시한다
         */
        fun fromAction(action: String?, launchedFromHistory: Boolean): AppLaunchTarget? {
            if (launchedFromHistory) return null
            return entries.firstOrNull { it.action == action }
        }
    }
}
