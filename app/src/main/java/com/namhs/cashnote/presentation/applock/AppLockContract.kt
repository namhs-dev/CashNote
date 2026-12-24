package com.namhs.cashnote.presentation.applock

import com.namhs.cashnote.domain.model.PinAttemptPolicy

/** 잠금 화면에서 지금 무엇을 입력받는지 */
enum class AppLockStep {
    /** 잠금을 풀 PIN */
    UNLOCK,

    /** PIN을 잊어 휴대폰 잠금으로 본인 확인을 마친 뒤 정할 새 PIN */
    NEW_PIN,

    /** 새 PIN을 한 번 더 */
    CONFIRM_PIN
}

/**
 * 앱 잠금 화면 상태 (#150). MainActivity 범위라 화면을 돌려도 유지된다.
 *
 * 입력한 숫자는 화면 상태에 두지 않고 자릿수만 둔다.
 *
 * @property isLoaded 저장된 잠금 설정을 읽었다. 읽기 전에는 첫 화면을 그리지 않는다
 * @property isLockEnabled 설정에서 앱 잠금을 켜 두었다. 최근 앱 화면에서 내용을 가리는 데 쓴다
 * @property isLocked 잠금 화면을 보여 준다. 그동안 앱 화면은 그리지 않는다
 * @property isBiometricEnabled 설정에서 지문으로 잠금 해제를 켜 두었다
 * @property isBiometricAvailable 기기가 지문을 지원하고 등록돼 있다. 잠금 화면이 보일 때마다 Route가 확인한다
 * @property isDeviceSecure 휴대폰 화면 잠금이 있다. PIN을 잊었을 때 본인 확인에 필요하다
 * @property isDeviceLockRequiredDialogVisible 휴대폰 화면 잠금이 없어 PIN을 다시 정할 수 없다는 안내
 */
data class AppLockUiState(
    val isLoaded: Boolean = false,
    val isLockEnabled: Boolean = false,
    val isLocked: Boolean = false,
    val step: AppLockStep = AppLockStep.UNLOCK,
    val enteredCount: Int = 0,
    val message: AppLockPinMessage? = null,
    /** 틀린 횟수가 많아 기다려야 하는 남은 초. 0이면 기다리지 않는다 */
    val lockRemainingSeconds: Long = 0,
    /** PIN을 확인하거나 저장하는 중이다. 그동안 입력을 막는다 */
    val isWorking: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val isBiometricAvailable: Boolean = false,
    val isDeviceSecure: Boolean = true,
    val isDeviceLockRequiredDialogVisible: Boolean = false
) {
    val pinLength: Int
        get() = PinAttemptPolicy.PIN_LENGTH

    /** 틀린 횟수 대기는 잠금을 풀 때만 막는다. 본인 확인을 마치고 새 PIN을 정할 때는 막지 않는다 */
    val isLockedOut: Boolean
        get() = step == AppLockStep.UNLOCK && lockRemainingSeconds > 0

    val isInputEnabled: Boolean
        get() = !isWorking && !isLockedOut

    /** 지문 버튼. 잠금을 풀 때 지문을 켜 두었고 지금 쓸 수 있으면 보인다. PIN 대기 중에도 쓸 수 있다 */
    val isBiometricButtonVisible: Boolean
        get() = step == AppLockStep.UNLOCK && isBiometricEnabled && isBiometricAvailable

    val isForgotPinVisible: Boolean
        get() = step == AppLockStep.UNLOCK
}

sealed interface AppLockIntent {
    data class DigitPressed(val digit: Char) : AppLockIntent

    data object DeletePressed : AppLockIntent

    /** 뒤로 가기. 새 PIN을 정하는 중이면 잠금 해제로 돌아가고, 아니면 앱을 닫지 않고 뒤로 보낸다 */
    data object BackPressed : AppLockIntent

    /** MainActivity가 화면에 보이기 시작했다(onStart) */
    data object AppStarted : AppLockIntent

    /** MainActivity가 화면에서 사라졌다(onStop). 홈 버튼, 다른 앱, 파일 선택 창 등 */
    data object AppStopped : AppLockIntent

    /** 잠금 화면이 보일 때마다 Route가 확인한 휴대폰 화면 잠금과 지문 사용 가능 여부 */
    data class DeviceSecurityChecked(
        val isDeviceSecure: Boolean,
        val isBiometricAvailable: Boolean
    ) : AppLockIntent

    /** 지문 버튼 */
    data object BiometricClicked : AppLockIntent

    /** 지문 인증 결과. 취소·실패면 PIN으로 푼다 */
    data class BiometricResult(val succeeded: Boolean) : AppLockIntent

    /** "PIN을 잊으셨나요?" */
    data object ForgotPinClicked : AppLockIntent

    /** 휴대폰 잠금 본인 확인 결과 */
    data class DeviceCredentialResult(val succeeded: Boolean) : AppLockIntent

    /** 휴대폰 화면 잠금이 필요하다는 안내의 "화면 잠금 설정" */
    data object OpenSecuritySettingsClicked : AppLockIntent

    /** 휴대폰 화면 잠금이 필요하다는 안내를 닫았다 */
    data object DeviceLockRequiredDialogDismissed : AppLockIntent
}

sealed interface AppLockSideEffect {
    /** 앱을 뒤로 보낸다. 잠금 화면 아래의 앱 화면이 드러나지 않게 Activity를 끝내지 않는다 */
    data object MoveTaskToBack : AppLockSideEffect

    /** 시스템 지문 인증 창을 띄운다 */
    data object LaunchBiometric : AppLockSideEffect

    /** 휴대폰 잠금(PIN·패턴·비밀번호)으로 본인을 확인하는 창을 띄운다 */
    data object LaunchDeviceCredential : AppLockSideEffect

    /** 휴대폰의 보안(화면 잠금) 설정 화면을 연다 */
    data object OpenSecuritySettings : AppLockSideEffect

    /** PIN이 틀렸거나 두 번 입력한 PIN이 다르다. 거절 진동을 울린다 (#280) */
    data object PinRejected : AppLockSideEffect
}
