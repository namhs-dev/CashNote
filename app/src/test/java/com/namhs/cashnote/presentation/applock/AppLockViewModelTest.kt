package com.namhs.cashnote.presentation.applock

import app.cash.turbine.test
import com.namhs.cashnote.domain.model.PinFailures
import com.namhs.cashnote.domain.usecase.GetAppLockLockoutUseCase
import com.namhs.cashnote.domain.usecase.ObserveAppLockSettingsUseCase
import com.namhs.cashnote.domain.usecase.SetAppLockPinUseCase
import com.namhs.cashnote.domain.usecase.VerifyAppLockPinUseCase
import com.namhs.cashnote.testing.FakeAppLockRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import com.namhs.cashnote.testing.MutableClock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 앱을 열 때·오래 비웠다 돌아올 때의 잠금과 잠금 화면 PIN 입력 (#150) */
@OptIn(ExperimentalCoroutinesApi::class)
class AppLockViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val start = Instant.parse("2026-12-14T10:00:00Z")
    private val clock = MutableClock(start)
    private var elapsed = 1_000_000L
    private val repository = FakeAppLockRepository()

    private fun viewModel() = AppLockViewModel(
        clock = clock,
        elapsedRealtime = { elapsed },
        observeSettings = ObserveAppLockSettingsUseCase(repository),
        getLockout = GetAppLockLockoutUseCase(repository, clock),
        verifyPin = VerifyAppLockPinUseCase(repository, clock),
        setPin = SetAppLockPinUseCase(repository)
    )

    private fun AppLockViewModel.type(pin: String) {
        pin.forEach { onIntent(AppLockIntent.DigitPressed(it)) }
    }

    /** 앱을 [millis]만큼 비웠다 돌아온다 */
    private fun AppLockViewModel.leaveFor(millis: Long) {
        onIntent(AppLockIntent.AppStopped)
        elapsed += millis
        onIntent(AppLockIntent.AppStarted)
    }

    /** 시계와 코루틴 시간을 함께 [seconds]초 옮긴다 */
    private fun TestScope.pass(seconds: Long) {
        clock.advance(Duration.ofSeconds(seconds))
        advanceTimeBy(seconds * 1000)
        runCurrent()
    }

    // 잠그는 때

    @Test
    fun lockOff_neverLocked() {
        val viewModel = viewModel()

        assertTrue(viewModel.uiState.value.isLoaded)
        assertFalse(viewModel.uiState.value.isLocked)

        viewModel.leaveFor(10 * 60_000L)
        assertFalse(viewModel.uiState.value.isLocked)
    }

    @Test
    fun lockOn_lockedWhenAppOpens() = runTest {
        repository.setPin("1234")

        val state = viewModel().uiState.value

        assertTrue(state.isLoaded)
        assertTrue(state.isLockEnabled)
        assertTrue(state.isLocked)
        assertTrue(state.isInputEnabled)
    }

    @Test
    fun shortLeave_staysUnlocked() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()
        viewModel.type("1234")
        assertFalse(viewModel.uiState.value.isLocked)

        viewModel.leaveFor(AppLockViewModel.RELOCK_AFTER_MILLIS - 1)

        assertFalse(viewModel.uiState.value.isLocked)
    }

    @Test
    fun leaveForOneMinute_locksAgain() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()
        viewModel.type("1234")

        viewModel.leaveFor(AppLockViewModel.RELOCK_AFTER_MILLIS)

        assertTrue(viewModel.uiState.value.isLocked)
    }

    @Test
    fun startWithoutStop_doesNotLock() = runTest {
        // 처음 화면이 보일 때는 onStop 없이 onStart만 온다
        repository.setPin("1234")
        val viewModel = viewModel()
        viewModel.type("1234")

        viewModel.onIntent(AppLockIntent.AppStarted)

        assertFalse(viewModel.uiState.value.isLocked)
    }

    @Test
    fun enablingLock_doesNotLockUntilLongLeave() = runTest {
        val viewModel = viewModel()

        repository.setPin("1234")
        assertFalse(viewModel.uiState.value.isLocked)

        viewModel.leaveFor(AppLockViewModel.RELOCK_AFTER_MILLIS)
        assertTrue(viewModel.uiState.value.isLocked)
    }

    @Test
    fun disablingLock_unlocks() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.isLocked)

        repository.clear()

        assertFalse(viewModel.uiState.value.isLocked)
        assertFalse(viewModel.uiState.value.isLockEnabled)
    }

    // PIN 입력

    @Test
    fun wrongPin_sendsPinRejected() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()

        // 거절 진동을 울리도록 알린다 (#280)
        viewModel.sideEffect.test {
            viewModel.type("0000")
            assertEquals(AppLockSideEffect.PinRejected, awaitItem())
        }
    }

    @Test
    fun wrongPin_showsRemainingAndStaysLocked() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()

        viewModel.type("0000")

        val state = viewModel.uiState.value
        assertTrue(state.isLocked)
        assertEquals(AppLockPinMessage.Wrong(remainingAttempts = 4), state.message)
        assertEquals(0, state.enteredCount)
        assertFalse(state.isWorking)
    }

    @Test
    fun delete_removesLastDigit() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()

        viewModel.type("12")
        viewModel.onIntent(AppLockIntent.DeletePressed)
        assertEquals(1, viewModel.uiState.value.enteredCount)

        viewModel.type("234")
        assertFalse(viewModel.uiState.value.isLocked)
    }

    @Test
    fun relock_clearsPreviousInputAndMessage() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()
        viewModel.type("0000")
        viewModel.type("1234")

        viewModel.leaveFor(AppLockViewModel.RELOCK_AFTER_MILLIS)

        val state = viewModel.uiState.value
        assertTrue(state.isLocked)
        assertNull(state.message)
        assertEquals(0, state.enteredCount)
    }

    @Test
    fun fifthWrong_blocksInputUntilLockoutEnds() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()

        repeat(5) { viewModel.type("0000") }
        assertEquals(30L, viewModel.uiState.value.lockRemainingSeconds)
        assertFalse(viewModel.uiState.value.isInputEnabled)

        viewModel.type("1234")
        assertTrue(viewModel.uiState.value.isLocked)

        pass(30)
        assertTrue(viewModel.uiState.value.isInputEnabled)
        viewModel.type("1234")
        assertFalse(viewModel.uiState.value.isLocked)
    }

    @Test
    fun opening_duringLockout_showsRemainingAtOnce() = runTest {
        repository.setPin("1234")
        repository.failures = PinFailures(count = 5, lockedUntil = start.plusSeconds(45))

        val state = viewModel().uiState.value

        assertTrue(state.isLocked)
        assertEquals(45L, state.lockRemainingSeconds)
        assertFalse(state.isInputEnabled)
        pass(45)
    }

    @Test
    fun digits_ignoredWhileUnlocked() {
        val viewModel = viewModel()

        viewModel.type("12")

        assertEquals(0, viewModel.uiState.value.enteredCount)
    }

    @Test
    fun back_movesTaskToBack() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppLockIntent.BackPressed)

            assertEquals(AppLockSideEffect.MoveTaskToBack, awaitItem())
        }
    }

    // 지문

    private fun AppLockViewModel.checkDevice(secure: Boolean = true, biometric: Boolean = true) {
        onIntent(AppLockIntent.DeviceSecurityChecked(secure, biometric))
    }

    @Test
    fun biometricOn_launchesOnceWhenLocked() = runTest {
        repository.setPin("1234")
        repository.setBiometricEnabled(true)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.checkDevice()
            assertEquals(AppLockSideEffect.LaunchBiometric, awaitItem())

            // 화면을 다시 볼 때마다 확인하지만 창은 잠길 때 한 번만 띄운다
            viewModel.checkDevice()
            expectNoEvents()

            // 오래 비웠다 돌아와 다시 잠기면 또 띄운다
            viewModel.type("1234")
            viewModel.leaveFor(RELOCK)
            assertEquals(AppLockSideEffect.LaunchBiometric, awaitItem())
        }
    }

    @Test
    fun biometricUnavailable_noLaunchAndNoButton() = runTest {
        repository.setPin("1234")
        repository.setBiometricEnabled(true)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.checkDevice(biometric = false)
            viewModel.onIntent(AppLockIntent.BiometricClicked)
            expectNoEvents()
        }
        assertFalse(viewModel.uiState.value.isBiometricButtonVisible)
    }

    @Test
    fun biometricOff_noLaunch() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.checkDevice()
            expectNoEvents()
        }
        assertFalse(viewModel.uiState.value.isBiometricButtonVisible)
    }

    @Test
    fun biometricResult_successUnlocks_failureKeepsLocked() = runTest {
        repository.setPin("1234")
        repository.setBiometricEnabled(true)
        val viewModel = viewModel()
        viewModel.checkDevice()

        viewModel.onIntent(AppLockIntent.BiometricResult(succeeded = false))
        assertTrue(viewModel.uiState.value.isLocked)

        // 취소한 뒤 지문 버튼으로 다시 시도할 수 있다
        viewModel.sideEffect.test {
            // 잠길 때 자동으로 띄운 이벤트가 먼저 남아 있다
            assertEquals(AppLockSideEffect.LaunchBiometric, awaitItem())

            viewModel.onIntent(AppLockIntent.BiometricClicked)
            assertEquals(AppLockSideEffect.LaunchBiometric, awaitItem())
        }

        viewModel.onIntent(AppLockIntent.BiometricResult(succeeded = true))
        assertFalse(viewModel.uiState.value.isLocked)
    }

    @Test
    fun biometric_allowedDuringLockout() = runTest {
        repository.setPin("1234")
        repository.setBiometricEnabled(true)
        repository.failures = PinFailures(count = 5, lockedUntil = start.plusSeconds(45))
        val viewModel = viewModel()
        viewModel.checkDevice()

        assertFalse(viewModel.uiState.value.isInputEnabled)
        assertTrue(viewModel.uiState.value.isBiometricButtonVisible)

        viewModel.onIntent(AppLockIntent.BiometricResult(succeeded = true))
        assertFalse(viewModel.uiState.value.isLocked)
        pass(45)
    }

    // PIN을 잊었을 때

    /** 휴대폰 잠금으로 본인 확인을 마치고 새 PIN 입력으로 넘어간다 */
    private fun AppLockViewModel.confirmDevice() {
        checkDevice(biometric = false)
        onIntent(AppLockIntent.ForgotPinClicked)
        onIntent(AppLockIntent.DeviceCredentialResult(succeeded = true))
    }

    @Test
    fun forgotPin_launchesDeviceCredential() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()
        viewModel.checkDevice(biometric = false)

        viewModel.sideEffect.test {
            viewModel.onIntent(AppLockIntent.ForgotPinClicked)
            assertEquals(AppLockSideEffect.LaunchDeviceCredential, awaitItem())
        }
    }

    @Test
    fun deviceCredentialFailed_staysOnUnlock() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()
        viewModel.checkDevice(biometric = false)

        viewModel.onIntent(AppLockIntent.ForgotPinClicked)
        viewModel.onIntent(AppLockIntent.DeviceCredentialResult(succeeded = false))

        assertEquals(AppLockStep.UNLOCK, viewModel.uiState.value.step)
        assertTrue(viewModel.uiState.value.isLocked)
    }

    @Test
    fun newPin_twice_savesAndUnlocks() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()
        viewModel.confirmDevice()

        assertEquals(AppLockStep.NEW_PIN, viewModel.uiState.value.step)
        assertFalse(viewModel.uiState.value.isForgotPinVisible)
        viewModel.type("5678")
        assertEquals(AppLockStep.CONFIRM_PIN, viewModel.uiState.value.step)
        viewModel.type("5678")

        assertFalse(viewModel.uiState.value.isLocked)
        assertTrue(repository.matchesPin("5678"))
        assertFalse(repository.matchesPin("1234"))

        // 다음에 잠기면 새 PIN으로 푼다
        viewModel.leaveFor(RELOCK)
        assertEquals(AppLockStep.UNLOCK, viewModel.uiState.value.step)
        viewModel.type("5678")
        assertFalse(viewModel.uiState.value.isLocked)
    }

    @Test
    fun newPin_mismatch_startsOver() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()
        viewModel.confirmDevice()

        viewModel.type("5678")
        viewModel.type("5679")

        val state = viewModel.uiState.value
        assertEquals(AppLockStep.NEW_PIN, state.step)
        assertEquals(AppLockPinMessage.Mismatch, state.message)
        assertEquals(0, state.enteredCount)
        assertTrue(state.isLocked)
        assertTrue(repository.matchesPin("1234"))
    }

    @Test
    fun newPin_duringLockout_allowedAndClearsWait() = runTest {
        repository.setPin("1234")
        repository.failures = PinFailures(count = 5, lockedUntil = start.plusSeconds(45))
        val viewModel = viewModel()
        viewModel.confirmDevice()

        // 본인 확인을 마쳤으니 틀린 횟수 대기와 상관없이 새 PIN을 받는다
        assertTrue(viewModel.uiState.value.isInputEnabled)
        viewModel.type("5678")
        viewModel.type("5678")

        assertFalse(viewModel.uiState.value.isLocked)
        assertEquals(0L, viewModel.uiState.value.lockRemainingSeconds)
        assertEquals(PinFailures(), repository.failures)
    }

    @Test
    fun back_duringNewPin_returnsToUnlockAndKeepsPin() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()
        viewModel.confirmDevice()
        viewModel.type("56")

        viewModel.sideEffect.test {
            // 본인 확인 창을 띄운 이벤트가 먼저 남아 있다
            assertEquals(AppLockSideEffect.LaunchDeviceCredential, awaitItem())

            viewModel.onIntent(AppLockIntent.BackPressed)
            expectNoEvents()
        }

        val state = viewModel.uiState.value
        assertEquals(AppLockStep.UNLOCK, state.step)
        assertEquals(0, state.enteredCount)
        assertTrue(repository.matchesPin("1234"))
    }

    @Test
    fun deviceNotSecure_showsDialog_thenOpensSettings() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()
        viewModel.checkDevice(secure = false, biometric = false)

        viewModel.sideEffect.test {
            viewModel.onIntent(AppLockIntent.ForgotPinClicked)
            expectNoEvents()
            assertTrue(viewModel.uiState.value.isDeviceLockRequiredDialogVisible)

            viewModel.onIntent(AppLockIntent.OpenSecuritySettingsClicked)
            assertEquals(AppLockSideEffect.OpenSecuritySettings, awaitItem())
        }
        assertFalse(viewModel.uiState.value.isDeviceLockRequiredDialogVisible)
    }

    @Test
    fun deviceNotSecure_dialogDismissed() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel()
        viewModel.checkDevice(secure = false, biometric = false)
        viewModel.onIntent(AppLockIntent.ForgotPinClicked)

        viewModel.onIntent(AppLockIntent.DeviceLockRequiredDialogDismissed)

        assertFalse(viewModel.uiState.value.isDeviceLockRequiredDialogVisible)
    }

    private companion object {
        const val RELOCK = AppLockViewModel.RELOCK_AFTER_MILLIS
    }
}
