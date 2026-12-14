package com.namhs.cashnote.presentation.applock

import com.namhs.cashnote.domain.model.PinAttemptPolicy

/**
 * 앱 잠금 화면 상태 (#150). MainActivity 범위라 화면을 돌려도 유지된다.
 *
 * 입력한 숫자는 화면 상태에 두지 않고 자릿수만 둔다.
 *
 * @property isLoaded 저장된 잠금 설정을 읽었다. 읽기 전에는 첫 화면을 그리지 않는다
 * @property isLockEnabled 설정에서 앱 잠금을 켜 두었다. 최근 앱 화면에서 내용을 가리는 데 쓴다
 * @property isLocked 잠금 화면을 보여 준다. 그동안 앱 화면은 그리지 않는다
 */
data class AppLockUiState(
    val isLoaded: Boolean = false,
    val isLockEnabled: Boolean = false,
    val isLocked: Boolean = false,
    val enteredCount: Int = 0,
    val message: AppLockPinMessage? = null,
    /** 틀린 횟수가 많아 기다려야 하는 남은 초. 0이면 기다리지 않는다 */
    val lockRemainingSeconds: Long = 0,
    /** PIN을 확인하는 중이다. 그동안 입력을 막는다 */
    val isWorking: Boolean = false
) {
    val pinLength: Int
        get() = PinAttemptPolicy.PIN_LENGTH

    val isInputEnabled: Boolean
        get() = !isWorking && lockRemainingSeconds == 0L
}

sealed interface AppLockIntent {
    data class DigitPressed(val digit: Char) : AppLockIntent

    data object DeletePressed : AppLockIntent

    /** 잠금 화면에서 뒤로 가기. 앱을 닫지 않고 뒤로 보낸다 */
    data object BackPressed : AppLockIntent

    /** MainActivity가 화면에 보이기 시작했다(onStart) */
    data object AppStarted : AppLockIntent

    /** MainActivity가 화면에서 사라졌다(onStop). 홈 버튼, 다른 앱, 파일 선택 창 등 */
    data object AppStopped : AppLockIntent
}

sealed interface AppLockSideEffect {
    /** 앱을 뒤로 보낸다. 잠금 화면 아래의 앱 화면이 드러나지 않게 Activity를 끝내지 않는다 */
    data object MoveTaskToBack : AppLockSideEffect
}
