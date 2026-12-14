package com.namhs.cashnote.presentation.applock

import app.cash.turbine.test
import com.namhs.cashnote.domain.model.PinFailures
import com.namhs.cashnote.domain.usecase.GetAppLockLockoutUseCase
import com.namhs.cashnote.domain.usecase.ObserveAppLockSettingsUseCase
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
        verifyPin = VerifyAppLockPinUseCase(repository, clock)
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
}
