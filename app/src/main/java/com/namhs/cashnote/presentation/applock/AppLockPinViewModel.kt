package com.namhs.cashnote.presentation.applock

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.PinVerification
import com.namhs.cashnote.domain.usecase.ChangeAppLockPinUseCase
import com.namhs.cashnote.domain.usecase.DisableAppLockUseCase
import com.namhs.cashnote.domain.usecase.GetAppLockLockoutUseCase
import com.namhs.cashnote.domain.usecase.SetAppLockPinUseCase
import com.namhs.cashnote.domain.usecase.VerifyAppLockPinUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 앱 잠금 켜기·PIN 변경·잠금 끄기에서 PIN을 입력받는다 (#150).
 *
 * - 켜기: 새 PIN → 한 번 더. 다르면 새 PIN부터 다시 받는다
 * - 변경: 현재 PIN → 새 PIN → 한 번 더
 * - 끄기: 현재 PIN
 *
 * 4자리를 채우면 바로 다음으로 넘어간다. 현재 PIN을 많이 틀리면 남은 대기를 1초마다 줄여 보여 주고 입력을 막는다.
 */
@HiltViewModel
class AppLockPinViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val clock: Clock,
    private val getLockout: GetAppLockLockoutUseCase,
    private val verifyPin: VerifyAppLockPinUseCase,
    private val setPin: SetAppLockPinUseCase,
    private val changePin: ChangeAppLockPinUseCase,
    private val disableLock: DisableAppLockUseCase
) : MviViewModel<AppLockPinUiState, AppLockPinIntent, AppLockPinSideEffect>(
    readMode(savedStateHandle).let { mode ->
        AppLockPinUiState(mode = mode, step = firstStep(mode))
    }
) {
    // 입력한 숫자는 화면 상태에 두지 않는다. 화면을 나가면 ViewModel과 함께 사라진다
    private var input = ""

    // 변경에서 확인을 마친 현재 PIN. 마지막에 새 PIN으로 바꿀 때 한 번 더 확인한다
    private var currentPin = ""

    // 처음 입력한 새 PIN. 한 번 더 입력한 값과 비교한다
    private var newPin = ""

    private var countdownJob: Job? = null

    init {
        // 앞서 많이 틀려 기다리는 중이면 화면을 열자마자 남은 시간을 보여 준다
        if (currentState.step == AppLockPinStep.CURRENT) {
            viewModelScope.launch { getLockout()?.let(::startCountdown) }
        }
    }

    override fun onIntent(intent: AppLockPinIntent) {
        when (intent) {
            is AppLockPinIntent.DigitPressed -> onDigit(intent.digit)

            AppLockPinIntent.DeletePressed -> {
                if (!currentState.isInputEnabled || input.isEmpty()) return
                input = input.dropLast(1)
                setState { copy(enteredCount = input.length) }
            }

            AppLockPinIntent.BackClicked -> postSideEffect(AppLockPinSideEffect.NavigateBack)
        }
    }

    private fun onDigit(digit: Char) {
        val state = currentState
        if (!state.isInputEnabled || digit !in '0'..'9' || input.length >= state.pinLength) return
        input += digit
        // 다시 입력하기 시작하면 앞의 안내는 지운다
        setState { copy(enteredCount = input.length, message = null) }
        if (input.length == state.pinLength) submit(input)
    }

    private fun submit(pin: String) {
        when (currentState.step) {
            AppLockPinStep.CURRENT -> checkCurrentPin(pin)

            AppLockPinStep.NEW -> {
                newPin = pin
                moveTo(AppLockPinStep.CONFIRM)
            }

            AppLockPinStep.CONFIRM ->
                if (pin == newPin) {
                    saveNewPin()
                } else {
                    newPin = ""
                    moveTo(AppLockPinStep.NEW, AppLockPinMessage.Mismatch)
                }
        }
    }

    private fun checkCurrentPin(pin: String) = runWork {
        if (currentState.mode == AppLockPinMode.DISABLE) {
            handleVerification(disableLock(pin)) {
                postSideEffect(AppLockPinSideEffect.Finished(AppLockPinResult.DISABLED))
            }
        } else {
            handleVerification(verifyPin(pin)) {
                currentPin = pin
                moveTo(AppLockPinStep.NEW)
            }
        }
    }

    private fun saveNewPin() = runWork {
        if (currentState.mode == AppLockPinMode.ENABLE) {
            setPin(newPin)
            postSideEffect(AppLockPinSideEffect.Finished(AppLockPinResult.ENABLED))
        } else {
            // 현재 PIN은 앞에서 확인했지만, 그사이 대기가 시작되는 등 결과가 다르면 현재 PIN부터 다시 받는다
            handleVerification(changePin(currentPin, newPin), onWrong = { resetToCurrent() }) {
                postSideEffect(AppLockPinSideEffect.Finished(AppLockPinResult.CHANGED))
            }
        }
    }

    private fun handleVerification(
        result: PinVerification,
        onWrong: () -> Unit = {},
        onSuccess: () -> Unit
    ) {
        when (result) {
            PinVerification.Success -> onSuccess()

            is PinVerification.Wrong -> {
                onWrong()
                clearInput(AppLockPinMessage.Wrong(result.remainingAttempts))
            }

            is PinVerification.LockedOut -> {
                onWrong()
                clearInput(message = null)
                startCountdown(result.until)
            }
        }
    }

    /** PIN 확인·저장을 하는 동안 입력을 막는다. 저장하지 못하면 알리고 지금 단계를 처음부터 다시 받는다 */
    private fun runWork(block: suspend () -> Unit) {
        setState { copy(isWorking = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (currentState.mode != AppLockPinMode.ENABLE &&
                    currentState.step == AppLockPinStep.CONFIRM
                ) {
                    resetToCurrent()
                } else {
                    clearInput(message = null)
                }
                postSideEffect(AppLockPinSideEffect.ShowMessage(R.string.app_lock_save_failed))
            } finally {
                setState { copy(isWorking = false) }
            }
        }
    }

    private fun moveTo(step: AppLockPinStep, message: AppLockPinMessage? = null) {
        input = ""
        setState { copy(step = step, enteredCount = 0, message = message) }
    }

    private fun resetToCurrent() {
        currentPin = ""
        newPin = ""
        moveTo(AppLockPinStep.CURRENT)
    }

    private fun clearInput(message: AppLockPinMessage?) {
        input = ""
        setState { copy(enteredCount = 0, message = message) }
    }

    /** [until]까지 남은 초를 1초마다 줄인다. 끝나면 다시 입력을 받는다 */
    private fun startCountdown(until: Instant) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (true) {
                val remainingMillis = Duration.between(clock.instant(), until).toMillis()
                if (remainingMillis <= 0) {
                    setState { copy(lockRemainingSeconds = 0) }
                    break
                }
                // 남은 시간은 올림해 "0초"가 보이지 않게 하고, 다음 초가 바뀌는 순간까지 기다린다
                setState { copy(lockRemainingSeconds = (remainingMillis + 999) / 1000) }
                delay((remainingMillis - 1) % 1000 + 1)
            }
        }
    }

    companion object {
        // CashNoteDestination.AppLockPin의 프로퍼티 이름. 바꾸면 같이 바꾼다
        internal const val ARG_MODE = "mode"

        // toRoute()는 JVM 단위 테스트에서 동작하지 않으므로 키로 직접 읽는다.
        // 내비게이션이 enum을 이름 문자열로 넘기는 경우도 받아 준다
        private fun readMode(savedStateHandle: SavedStateHandle): AppLockPinMode =
            when (val value = savedStateHandle.get<Any>(ARG_MODE)) {
                is AppLockPinMode -> value
                is String -> AppLockPinMode.valueOf(value)
                else -> AppLockPinMode.ENABLE
            }

        private fun firstStep(mode: AppLockPinMode): AppLockPinStep = when (mode) {
            AppLockPinMode.ENABLE -> AppLockPinStep.NEW
            AppLockPinMode.CHANGE, AppLockPinMode.DISABLE -> AppLockPinStep.CURRENT
        }
    }
}
