package com.namhs.cashnote.presentation.applock

import androidx.annotation.Keep
import androidx.annotation.StringRes
import com.namhs.cashnote.domain.model.PinAttemptPolicy

/** PIN 입력 화면을 여는 목적. 설정의 앱 잠금 항목에서 고른다 (#150) */
// 내비게이션 경로 인자(AppLockPin.mode)라 Navigation이 클래스 이름으로 찾는다. R8이 이름을 바꾸면 release에서 앱이 꺼진다
@Keep
enum class AppLockPinMode {
    /** 새 PIN을 두 번 입력해 잠금을 켠다 */
    ENABLE,

    /** 현재 PIN을 확인하고 새 PIN을 두 번 입력한다 */
    CHANGE,

    /** 현재 PIN을 확인하고 잠금을 끈다 */
    DISABLE
}

/** 지금 무엇을 입력받는지 */
enum class AppLockPinStep {
    /** 현재 PIN */
    CURRENT,

    /** 새 PIN */
    NEW,

    /** 새 PIN을 한 번 더 */
    CONFIRM
}

/** 마친 뒤 설정 화면에 알릴 결과 */
enum class AppLockPinResult { ENABLED, CHANGED, DISABLED }

/** 입력 아래에 보여 줄 안내. 대기 중 안내는 [AppLockPinUiState.lockRemainingSeconds]로 따로 보여 준다 */
sealed interface AppLockPinMessage {
    /** 한 번 더 입력한 PIN이 처음과 다르다. 새 PIN부터 다시 받는다 */
    data object Mismatch : AppLockPinMessage

    /** 현재 PIN이 틀렸다. [remainingAttempts]번 더 틀리면 기다려야 한다 */
    data class Wrong(val remainingAttempts: Int) : AppLockPinMessage
}

/**
 * PIN 입력 화면 상태.
 *
 * 입력한 숫자는 화면에 보여 주지 않으므로 상태에는 자릿수만 둔다. 숫자는 ViewModel 안에만 있다.
 */
data class AppLockPinUiState(
    val mode: AppLockPinMode = AppLockPinMode.ENABLE,
    val step: AppLockPinStep = AppLockPinStep.NEW,
    /** 지금 단계에서 입력한 자릿수 */
    val enteredCount: Int = 0,
    val message: AppLockPinMessage? = null,
    /** 틀린 횟수가 많아 기다려야 하는 남은 초. 0이면 기다리지 않는다 */
    val lockRemainingSeconds: Long = 0,
    /** PIN을 확인하거나 저장하는 중이다. 해시 계산에 시간이 걸려 그동안 입력을 막는다 */
    val isWorking: Boolean = false
) {
    val pinLength: Int
        get() = PinAttemptPolicy.PIN_LENGTH

    val isLockedOut: Boolean
        get() = lockRemainingSeconds > 0

    val isInputEnabled: Boolean
        get() = !isWorking && !isLockedOut
}

/** PIN 입력 화면에서 발생하는 사용자 의도 */
sealed interface AppLockPinIntent {
    data class DigitPressed(val digit: Char) : AppLockPinIntent

    data object DeletePressed : AppLockPinIntent

    data object BackClicked : AppLockPinIntent
}

/** PIN 입력 화면의 일회성 이벤트 */
sealed interface AppLockPinSideEffect {
    /** 켜기·변경·끄기를 마쳤다. 설정 화면으로 돌아가 [result]를 알린다 */
    data class Finished(val result: AppLockPinResult) : AppLockPinSideEffect

    data object NavigateBack : AppLockPinSideEffect

    /** PIN이 틀렸거나 두 번 입력한 PIN이 다르다. 거절 진동을 울린다 (#280) */
    data object PinRejected : AppLockPinSideEffect

    data class ShowMessage(@StringRes val messageRes: Int) : AppLockPinSideEffect
}
