package com.namhs.cashnote.presentation.navigation

/**
 * 앱 밖(알림 버튼, 앱 바로가기, 빠른 설정 타일)에서 바로 열 화면.
 *
 * URI 딥링크 대신 MainActivity에 보내는 Intent action으로 구분한다.
 * intent-filter를 등록하지 않으므로 외부에 공개된 주소가 생기지 않는다.
 * MainActivity는 런처라 exported여서 다른 앱도 명시적 Intent로 보낼 수는 있다.
 * Intent로 받는 값은 거래·반복 거래의 숫자 id와 날짜뿐이고([AppLaunchRequest]), 화면을 열어 보여 줄 뿐
 * 사용자가 저장하기 전에는 아무것도 바꾸지 않는다.
 *
 * @property action MainActivity Intent의 action. 바꾸면 이미 게시된 알림·바로가기가 동작하지 않는다
 */
enum class AppLaunchTarget(val action: String) {
    /** 새 내역 입력 화면. 지금 화면 위에 연다 */
    NEW_TRANSACTION("com.namhs.cashnote.action.NEW_TRANSACTION"),

    /** 이번 달 통계 화면 */
    STATISTICS("com.namhs.cashnote.action.VIEW_STATISTICS"),

    /** 기록한 거래의 수정 화면. 반복 거래 기록 알림에서 금액을 고칠 때 연다 (#104) */
    EDIT_TRANSACTION("com.namhs.cashnote.action.EDIT_TRANSACTION"),

    /** 반복 거래 내용으로 채운 새 내역 입력 화면. 금액 변동 반복 거래의 금액 입력 알림에서 연다 (#104) */
    RECORD_RECURRING("com.namhs.cashnote.action.RECORD_RECURRING");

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
