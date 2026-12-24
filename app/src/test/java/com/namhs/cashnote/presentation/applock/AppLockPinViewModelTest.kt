package com.namhs.cashnote.presentation.applock

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.namhs.cashnote.domain.model.PinFailures
import com.namhs.cashnote.domain.usecase.ChangeAppLockPinUseCase
import com.namhs.cashnote.domain.usecase.DisableAppLockUseCase
import com.namhs.cashnote.domain.usecase.GetAppLockLockoutUseCase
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

/** 앱 잠금 켜기·PIN 변경·잠금 끄기의 PIN 입력 흐름과 틀린 횟수 대기 (#150) */
@OptIn(ExperimentalCoroutinesApi::class)
class AppLockPinViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val start = Instant.parse("2026-12-14T10:00:00Z")
    private val clock = MutableClock(start)
    private val repository = FakeAppLockRepository()

    private val verifyPin = VerifyAppLockPinUseCase(repository, clock)

    private fun viewModel(mode: Any?) = AppLockPinViewModel(
        savedStateHandle = SavedStateHandle(mapOf(AppLockPinViewModel.ARG_MODE to mode)),
        clock = clock,
        getLockout = GetAppLockLockoutUseCase(repository, clock),
        verifyPin = verifyPin,
        setPin = SetAppLockPinUseCase(repository),
        changePin = ChangeAppLockPinUseCase(verifyPin, repository),
        disableLock = DisableAppLockUseCase(verifyPin, repository)
    )

    private fun AppLockPinViewModel.type(pin: String) {
        pin.forEach { onIntent(AppLockPinIntent.DigitPressed(it)) }
    }

    /** 시계와 코루틴 시간을 함께 [seconds]초 옮긴다 */
    private fun TestScope.pass(seconds: Long) {
        clock.advance(Duration.ofSeconds(seconds))
        advanceTimeBy(seconds * 1000)
        runCurrent()
    }

    // 켜기

    @Test
    fun enable_startsWithNewPin() {
        val state = viewModel(AppLockPinMode.ENABLE).uiState.value

        assertEquals(AppLockPinStep.NEW, state.step)
        assertTrue(state.isInputEnabled)
    }

    @Test
    fun enable_matchingPins_savesAndFinishes() = runTest {
        val viewModel = viewModel(AppLockPinMode.ENABLE)

        viewModel.sideEffect.test {
            viewModel.type("1234")
            assertEquals(AppLockPinStep.CONFIRM, viewModel.uiState.value.step)
            assertEquals(0, viewModel.uiState.value.enteredCount)
            assertNull(repository.pin)

            viewModel.type("1234")

            assertEquals(AppLockPinSideEffect.Finished(AppLockPinResult.ENABLED), awaitItem())
        }
        assertEquals("1234", repository.pin)
    }

    @Test
    fun enable_mismatch_restartsFromNewPin() {
        val viewModel = viewModel(AppLockPinMode.ENABLE)

        viewModel.type("1234")
        viewModel.type("5678")

        val state = viewModel.uiState.value
        assertEquals(AppLockPinStep.NEW, state.step)
        assertEquals(AppLockPinMessage.Mismatch, state.message)
        assertNull(repository.pin)

        // 다시 입력하기 시작하면 안내는 사라지고, 처음 PIN이 아니라 새로 입력한 PIN으로 비교한다
        viewModel.type("2")
        assertNull(viewModel.uiState.value.message)
        viewModel.type("468")
        viewModel.type("2468")
        assertEquals("2468", repository.pin)
    }

    @Test
    fun delete_removesLastDigit() {
        val viewModel = viewModel(AppLockPinMode.ENABLE)

        viewModel.type("12")
        viewModel.onIntent(AppLockPinIntent.DeletePressed)
        assertEquals(1, viewModel.uiState.value.enteredCount)

        viewModel.type("345")
        viewModel.type("1345")
        assertEquals("1345", repository.pin)
    }

    @Test
    fun delete_whenEmpty_doesNothing() {
        val viewModel = viewModel(AppLockPinMode.ENABLE)

        viewModel.onIntent(AppLockPinIntent.DeletePressed)

        assertEquals(0, viewModel.uiState.value.enteredCount)
    }

    // 변경

    @Test
    fun change_wrongCurrent_showsRemainingAttempts() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel(AppLockPinMode.CHANGE)

        viewModel.type("0000")

        val state = viewModel.uiState.value
        assertEquals(AppLockPinStep.CURRENT, state.step)
        assertEquals(AppLockPinMessage.Wrong(remainingAttempts = 4), state.message)
        assertEquals(0, state.enteredCount)
        assertFalse(state.isWorking)
    }

    @Test
    fun change_fullFlow_savesNewPin() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel(AppLockPinMode.CHANGE)

        viewModel.sideEffect.test {
            viewModel.type("1234")
            assertEquals(AppLockPinStep.NEW, viewModel.uiState.value.step)
            viewModel.type("5678")
            assertEquals(AppLockPinStep.CONFIRM, viewModel.uiState.value.step)
            viewModel.type("5678")

            assertEquals(AppLockPinSideEffect.Finished(AppLockPinResult.CHANGED), awaitItem())
        }
        assertEquals("5678", repository.pin)
    }

    @Test
    fun change_mismatch_keepsVerifiedCurrentPin() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel(AppLockPinMode.CHANGE)

        viewModel.type("1234")
        viewModel.type("5678")
        viewModel.type("5679")

        assertEquals(AppLockPinStep.NEW, viewModel.uiState.value.step)
        assertEquals("1234", repository.pin)

        viewModel.type("1111")
        viewModel.type("1111")
        assertEquals("1111", repository.pin)
    }

    // 끄기

    @Test
    fun disable_correctPin_turnsOffAndFinishes() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel(AppLockPinMode.DISABLE)
        assertEquals(AppLockPinStep.CURRENT, viewModel.uiState.value.step)

        viewModel.sideEffect.test {
            viewModel.type("1234")

            assertEquals(AppLockPinSideEffect.Finished(AppLockPinResult.DISABLED), awaitItem())
        }
        assertNull(repository.pin)
        assertFalse(repository.settings.value.enabled)
    }

    @Test
    fun disable_wrongPin_sendsPinRejected() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel(AppLockPinMode.DISABLE)

        // 거절 진동을 울리도록 알린다 (#280)
        viewModel.sideEffect.test {
            viewModel.type("4321")
            assertEquals(AppLockPinSideEffect.PinRejected, awaitItem())
        }
    }

    @Test
    fun enable_mismatch_sendsPinRejected() = runTest {
        val viewModel = viewModel(AppLockPinMode.ENABLE)

        viewModel.sideEffect.test {
            viewModel.type("1234")
            viewModel.type("5678")
            assertEquals(AppLockPinSideEffect.PinRejected, awaitItem())
        }
    }

    @Test
    fun disable_wrongPin_keepsLock() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel(AppLockPinMode.DISABLE)

        viewModel.type("4321")

        assertEquals(
            AppLockPinMessage.Wrong(remainingAttempts = 4),
            viewModel.uiState.value.message
        )
        assertEquals("1234", repository.pin)
    }

    // 틀린 횟수 대기

    @Test
    fun fifthWrong_blocksInputAndCountsDown() = runTest {
        repository.setPin("1234")
        val viewModel = viewModel(AppLockPinMode.DISABLE)

        repeat(5) { viewModel.type("0000") }

        var state = viewModel.uiState.value
        assertEquals(30L, state.lockRemainingSeconds)
        assertFalse(state.isInputEnabled)
        assertNull(state.message)

        // 기다리는 동안은 눌러도 입력되지 않는다
        viewModel.type("1")
        assertEquals(0, viewModel.uiState.value.enteredCount)

        pass(1)
        assertEquals(29L, viewModel.uiState.value.lockRemainingSeconds)

        pass(29)
        state = viewModel.uiState.value
        assertEquals(0L, state.lockRemainingSeconds)
        assertTrue(state.isInputEnabled)

        viewModel.type("1234")
        assertNull(repository.pin)
    }

    @Test
    fun opening_duringLockout_showsRemainingAtOnce() = runTest {
        repository.setPin("1234")
        repository.failures = PinFailures(count = 5, lockedUntil = start.plusSeconds(90))

        val viewModel = viewModel(AppLockPinMode.CHANGE)

        assertEquals(90L, viewModel.uiState.value.lockRemainingSeconds)
        assertFalse(viewModel.uiState.value.isInputEnabled)

        pass(90)
        assertTrue(viewModel.uiState.value.isInputEnabled)
    }

    @Test
    fun enable_ignoresOldLockout() {
        repository.failures = PinFailures(count = 5, lockedUntil = start.plusSeconds(90))

        val state = viewModel(AppLockPinMode.ENABLE).uiState.value

        assertEquals(0L, state.lockRemainingSeconds)
        assertTrue(state.isInputEnabled)
    }

    // 그 밖

    @Test
    fun back_navigatesBack() = runTest {
        val viewModel = viewModel(AppLockPinMode.ENABLE)

        viewModel.sideEffect.test {
            viewModel.onIntent(AppLockPinIntent.BackClicked)

            assertEquals(AppLockPinSideEffect.NavigateBack, awaitItem())
        }
    }

    @Test
    fun mode_readsEnumName() {
        assertEquals(AppLockPinMode.DISABLE, viewModel("DISABLE").uiState.value.mode)
    }
}
