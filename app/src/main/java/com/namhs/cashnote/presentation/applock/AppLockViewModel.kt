package com.namhs.cashnote.presentation.applock

import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.domain.model.PinVerification
import com.namhs.cashnote.domain.usecase.GetAppLockLockoutUseCase
import com.namhs.cashnote.domain.usecase.ObserveAppLockSettingsUseCase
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
 * MainActivity 범위라 화면을 돌려도 상태가 유지된다.
 */
@HiltViewModel
class AppLockViewModel @Inject constructor(
    clock: Clock,
    private val elapsedRealtime: ElapsedRealtime,
    observeSettings: ObserveAppLockSettingsUseCase,
    private val getLockout: GetAppLockLockoutUseCase,
    private val verifyPin: VerifyAppLockPinUseCase
) : MviViewModel<AppLockUiState, AppLockIntent, AppLockSideEffect>(AppLockUiState()) {

    // 잠금이 켜져 있다면 잠가야 하는지. 앱을 새로 열면 잠가야 한다
    private var shouldLock = true

    private var isEnabled = false

    // 화면에서 사라진 시각(elapsedRealtime). 보이는 동안에는 null
    private var stoppedAt: Long? = null

    // 입력한 숫자는 화면 상태에 두지 않는다
    private var input = ""

    private val countdown = LockoutCountdown(clock, viewModelScope) { seconds ->
        setState { copy(lockRemainingSeconds = seconds) }
    }

    init {
        viewModelScope.launch {
            observeSettings().collect { settings ->
                isEnabled = settings.enabled
                // 잠금이 꺼져 있던 동안은 풀린 상태다. 이후 켜도 다음에 오래 비웠다 돌아올 때부터 잠근다
                if (!settings.enabled) shouldLock = false
                updateLocked()
                setState { copy(isLoaded = true, isLockEnabled = settings.enabled) }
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

            AppLockIntent.BackPressed -> postSideEffect(AppLockSideEffect.MoveTaskToBack)

            AppLockIntent.AppStopped -> stoppedAt = elapsedRealtime.millis()

            AppLockIntent.AppStarted -> {
                val stopped = stoppedAt ?: return
                stoppedAt = null
                if (elapsedRealtime.millis() - stopped >= RELOCK_AFTER_MILLIS) {
                    shouldLock = true
                    updateLocked()
                }
            }
        }
    }

    private fun updateLocked() {
        val wasLocked = currentState.isLocked
        val locked = isEnabled && shouldLock
        setState { copy(isLocked = locked) }
        if (locked && !wasLocked) onLocked()
    }

    /** 새로 잠길 때마다 입력을 비우고, 앞서 많이 틀려 기다리는 중이면 남은 시간을 바로 보여 준다 */
    private fun onLocked() {
        clearInput(message = null)
        viewModelScope.launch { getLockout()?.let(countdown::start) }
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
        setState { copy(isWorking = true) }
        viewModelScope.launch {
            try {
                when (val result = verifyPin(pin)) {
                    PinVerification.Success -> {
                        clearInput(message = null)
                        shouldLock = false
                        updateLocked()
                    }

                    is PinVerification.Wrong ->
                        clearInput(AppLockPinMessage.Wrong(result.remainingAttempts))

                    is PinVerification.LockedOut -> {
                        clearInput(message = null)
                        countdown.start(result.until)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 저장된 값을 읽지 못했다. 다시 입력하게 한다
                clearInput(message = null)
            } finally {
                setState { copy(isWorking = false) }
            }
        }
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
