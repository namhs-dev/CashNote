package com.namhs.cashnote.presentation.applock

import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.domain.model.PinVerification
import com.namhs.cashnote.domain.usecase.GetAppLockLockoutUseCase
import com.namhs.cashnote.domain.usecase.ObserveAppLockSettingsUseCase
import com.namhs.cashnote.domain.usecase.SetAppLockPinUseCase
import com.namhs.cashnote.domain.usecase.VerifyAppLockPinUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * 앱을 열 때와 오래 비웠다 돌아올 때 앱 잠금을 건다 (#150).
 *
 * - 잠금이 켜져 있으면 ViewModel이 처음 만들어질 때(앱을 새로 열 때) 잠겨 있다
 * - 화면에서 사라진 뒤 [RELOCK_AFTER_MILLIS] 이상 지나 돌아오면 다시 잠근다. 짧게 다녀오면(파일 선택,
 *   알림 권한 창, 다른 앱 잠깐) 그대로 둔다
 * - 설정에서 잠금을 방금 켰을 때는 바로 잠그지 않는다. 잠금을 끄면 바로 풀린다
 *
 * 잠금은 PIN이나 지문으로 푼다. 지문을 켜 두었으면 잠길 때마다 지문 인증 창을 한 번 먼저 띄운다.
 * PIN을 잊으면 휴대폰 잠금으로 본인을 확인한 뒤 새 PIN을 두 번 입력받아 저장하고 푼다.
 *
 * MainActivity 범위라 화면을 돌려도 상태가 유지된다.
 */
@HiltViewModel
class AppLockViewModel @Inject constructor(
    clock: Clock,
    private val elapsedRealtime: ElapsedRealtime,
    observeSettings: ObserveAppLockSettingsUseCase,
    private val getLockout: GetAppLockLockoutUseCase,
    private val verifyPin: VerifyAppLockPinUseCase,
    private val setPin: SetAppLockPinUseCase
) : MviViewModel<AppLockUiState, AppLockIntent, AppLockSideEffect>(AppLockUiState()) {

    // 잠금이 켜져 있다면 잠가야 하는지. 앱을 새로 열면 잠가야 한다
    private var shouldLock = true

    private var isEnabled = false

    // 화면에서 사라진 시각(elapsedRealtime). 보이는 동안에는 null
    private var stoppedAt: Long? = null

    // 잠긴 뒤 지문 인증 창을 아직 띄우지 않았다. 지문 사용 가능 여부를 안 뒤 한 번만 띄운다
    private var isAutoBiometricPending = false

    // 입력한 숫자는 화면 상태에 두지 않는다
    private var input = ""

    // 처음 입력한 새 PIN. 한 번 더 입력한 값과 비교한다
    private var newPin = ""

    private val countdown = LockoutCountdown(clock, viewModelScope) { seconds ->
        setState { copy(lockRemainingSeconds = seconds) }
    }

    init {
        viewModelScope.launch {
            observeSettings().collect { settings ->
                isEnabled = settings.enabled
                // 잠금이 꺼져 있던 동안은 풀린 상태다. 이후 켜도 다음에 오래 비웠다 돌아올 때부터 잠근다
                if (!settings.enabled) shouldLock = false
                setState {
                    copy(
                        isLoaded = true,
                        isLockEnabled = settings.enabled,
                        isBiometricEnabled = settings.biometricEnabled
                    )
                }
                updateLocked()
            }
        }
    }

    override fun onIntent(intent: AppLockIntent) {
        when (intent) {
            is AppLockIntent.DigitPressed -> onDigit(intent.digit)

            AppLockIntent.DeletePressed -> {
                if (!currentState.isInputEnabled || input.isEmpty()) return
                input = input.dropLast(1)
                setState { copy(enteredCount = input.length) }
            }

            AppLockIntent.BackPressed ->
                if (currentState.step == AppLockStep.UNLOCK) {
                    postSideEffect(AppLockSideEffect.MoveTaskToBack)
                } else {
                    // 새 PIN 정하기를 그만두고 잠금 해제로 돌아간다. 저장된 PIN은 그대로다
                    moveTo(AppLockStep.UNLOCK)
                }

            AppLockIntent.AppStopped -> stoppedAt = elapsedRealtime.millis()

            AppLockIntent.AppStarted -> {
                val stopped = stoppedAt ?: return
                stoppedAt = null
                if (elapsedRealtime.millis() - stopped >= RELOCK_AFTER_MILLIS) {
                    shouldLock = true
                    updateLocked()
                }
            }

            is AppLockIntent.DeviceSecurityChecked -> {
                setState {
                    copy(
                        isDeviceSecure = intent.isDeviceSecure,
                        isBiometricAvailable = intent.isBiometricAvailable
                    )
                }
                launchAutoBiometricIfPending()
            }

            AppLockIntent.BiometricClicked ->
                if (currentState.isLocked && currentState.isBiometricButtonVisible) {
                    postSideEffect(AppLockSideEffect.LaunchBiometric)
                }

            // 취소·실패면 키패드로 PIN을 입력하면 된다. 지문 버튼으로 다시 시도할 수 있다
            is AppLockIntent.BiometricResult -> if (intent.succeeded) unlock()

            AppLockIntent.ForgotPinClicked ->
                if (currentState.isDeviceSecure) {
                    postSideEffect(AppLockSideEffect.LaunchDeviceCredential)
                } else {
                    setState { copy(isDeviceLockRequiredDialogVisible = true) }
                }

            is AppLockIntent.DeviceCredentialResult ->
                if (intent.succeeded && currentState.isLocked) moveTo(AppLockStep.NEW_PIN)

            AppLockIntent.OpenSecuritySettingsClicked -> {
                setState { copy(isDeviceLockRequiredDialogVisible = false) }
                postSideEffect(AppLockSideEffect.OpenSecuritySettings)
            }

            AppLockIntent.DeviceLockRequiredDialogDismissed ->
                setState { copy(isDeviceLockRequiredDialogVisible = false) }
        }
    }

    private fun updateLocked() {
        val wasLocked = currentState.isLocked
        val locked = isEnabled && shouldLock
        setState { copy(isLocked = locked) }
        if (locked && !wasLocked) onLocked()
    }

    /**
     * 새로 잠길 때마다 잠금 해제부터 다시 받고, 앞서 많이 틀려 기다리는 중이면 남은 시간을 바로 보여 준다.
     * 지문을 쓸 수 있으면 인증 창을 띄운다
     */
    private fun onLocked() {
        moveTo(AppLockStep.UNLOCK)
        isAutoBiometricPending = true
        launchAutoBiometricIfPending()
        viewModelScope.launch { getLockout()?.let(countdown::start) }
    }

    private fun launchAutoBiometricIfPending() {
        val state = currentState
        if (!isAutoBiometricPending || !state.isLocked || !state.isBiometricButtonVisible) return
        isAutoBiometricPending = false
        postSideEffect(AppLockSideEffect.LaunchBiometric)
    }

    private fun unlock() {
        if (!currentState.isLocked) return
        isAutoBiometricPending = false
        moveTo(AppLockStep.UNLOCK)
        shouldLock = false
        updateLocked()
    }

    private fun onDigit(digit: Char) {
        val state = currentState
        if (!state.isLocked || !state.isInputEnabled) return
        if (digit !in '0'..'9' || input.length >= state.pinLength) return
        input += digit
        setState { copy(enteredCount = input.length, message = null) }
        if (input.length == state.pinLength) submit(input)
    }

    private fun submit(pin: String) {
        when (currentState.step) {
            AppLockStep.UNLOCK -> runWork { checkPin(pin) }

            AppLockStep.NEW_PIN -> {
                newPin = pin
                moveTo(AppLockStep.CONFIRM_PIN)
            }

            AppLockStep.CONFIRM_PIN ->
                if (pin == newPin) {
                    runWork {
                        // 새 PIN을 저장하면 틀린 기록도 지워진다
                        setPin(newPin)
                        countdown.cancel()
                        unlock()
                    }
                } else {
                    moveTo(AppLockStep.NEW_PIN, AppLockPinMessage.Mismatch)
                    postSideEffect(AppLockSideEffect.PinRejected)
                }
        }
    }

    private suspend fun checkPin(pin: String) {
        when (val result = verifyPin(pin)) {
            PinVerification.Success -> unlock()

            is PinVerification.Wrong -> {
                clearInput(AppLockPinMessage.Wrong(result.remainingAttempts))
                postSideEffect(AppLockSideEffect.PinRejected)
            }

            is PinVerification.LockedOut -> {
                clearInput(message = null)
                countdown.start(result.until)
                postSideEffect(AppLockSideEffect.PinRejected)
            }
        }
    }

    /** PIN 확인·저장을 하는 동안 입력을 막는다. 저장된 값을 읽거나 쓰지 못하면 지금 단계를 다시 받는다 */
    private fun runWork(block: suspend () -> Unit) {
        setState { copy(isWorking = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                clearInput(message = null)
            } finally {
                setState { copy(isWorking = false) }
            }
        }
    }

    private fun moveTo(step: AppLockStep, message: AppLockPinMessage? = null) {
        if (step != AppLockStep.CONFIRM_PIN) newPin = ""
        input = ""
        setState { copy(step = step, enteredCount = 0, message = message) }
    }

    private fun clearInput(message: AppLockPinMessage?) {
        input = ""
        setState { copy(enteredCount = 0, message = message) }
    }

    companion object {
        /** 이만큼 비웠다 돌아오면 다시 잠근다 */
        const val RELOCK_AFTER_MILLIS = 60_000L
    }
}
