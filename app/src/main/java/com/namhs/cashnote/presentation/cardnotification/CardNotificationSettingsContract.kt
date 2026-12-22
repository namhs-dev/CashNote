package com.namhs.cashnote.presentation.cardnotification

import androidx.annotation.StringRes

/** 카드 결제 알림으로 입력 설정 화면 상태 (#130) */
data class CardNotificationSettingsUiState(
    /**
     * 앱에서 자동 입력을 켰다. null이면 저장된 값을 아직 읽지 않았다.
     * 꺼짐으로 먼저 그리면 켜 둔 사람에게 스위치가 꺼짐 → 켜짐으로 움직이는 게 보이므로 따로 둔다 (#240)
     */
    val enabled: Boolean? = null,
    /**
     * 시스템 설정에서 이 앱의 알림 접근을 허용했다. 화면이 보일 때마다 Route가 확인해 알려 준다.
     * null이면 아직 확인하지 않았다. 없음으로 먼저 그리면 빨간 안내가 잠깐 보였다 사라진다 (#240)
     */
    val hasNotificationAccess: Boolean? = null,
    /** 켜기 전에 무엇을 읽고 저장하는지 알리고 동의를 받는 다이얼로그 */
    val isDisclosureVisible: Boolean = false
) {
    /** 켜 두었지만 알림 접근이 없어 알림을 읽지 못한다. 둘 다 확인한 뒤에만 참이다 */
    val needsNotificationAccess: Boolean
        get() = enabled == true && hasNotificationAccess == false
}

/** 카드 결제 알림으로 입력 설정 화면에서 발생하는 사용자 의도 */
sealed interface CardNotificationSettingsIntent {
    data object BackClicked : CardNotificationSettingsIntent

    /** 켜기/끄기. 켜기는 동의 다이얼로그를 먼저 띄운다 */
    data class Toggled(val enabled: Boolean) : CardNotificationSettingsIntent

    /** 동의 다이얼로그의 "동의하고 계속" */
    data object DisclosureAccepted : CardNotificationSettingsIntent

    data object DisclosureDismissed : CardNotificationSettingsIntent

    /** 화면이 다시 보일 때 Route가 확인한 알림 접근 허용 여부 */
    data class NotificationAccessChecked(val granted: Boolean) : CardNotificationSettingsIntent

    /** 알림 접근 설정 열기(허용하거나, 다 쓴 뒤 직접 거두기) */
    data object OpenNotificationAccessClicked : CardNotificationSettingsIntent
}

/** 카드 결제 알림으로 입력 설정 화면의 일회성 이벤트 */
sealed interface CardNotificationSettingsSideEffect {
    data object NavigateBack : CardNotificationSettingsSideEffect

    /** 시스템의 알림 접근 설정 화면을 연다 */
    data object OpenNotificationAccessSettings : CardNotificationSettingsSideEffect

    data class ShowMessage(@StringRes val messageRes: Int) : CardNotificationSettingsSideEffect
}
