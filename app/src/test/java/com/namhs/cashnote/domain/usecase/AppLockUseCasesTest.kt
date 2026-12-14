package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.model.PinAttemptPolicy
import com.namhs.cashnote.domain.model.PinFailures
import com.namhs.cashnote.domain.model.PinVerification
import com.namhs.cashnote.testing.FakeAppLockRepository
import com.namhs.cashnote.testing.MutableClock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** 앱 잠금 PIN 설정·확인·변경·끄기와 틀린 횟수 제한 (#150) */
class AppLockUseCasesTest {
    private val start = Instant.parse("2026-12-14T10:00:00Z")
    private val clock = MutableClock(start)
    private val repository = FakeAppLockRepository()

    private val setPin = SetAppLockPinUseCase(repository)
    private val verifyPin = VerifyAppLockPinUseCase(repository, clock)
    private val changePin = ChangeAppLockPinUseCase(verifyPin, repository)
    private val disableLock = DisableAppLockUseCase(verifyPin, repository)
    private val setBiometric = SetAppLockBiometricEnabledUseCase(repository)
    private val observeSettings = ObserveAppLockSettingsUseCase(repository)
    private val getLockout = GetAppLockLockoutUseCase(repository, clock)

    private suspend fun failTimes(times: Int): PinVerification {
        var last: PinVerification = PinVerification.Success
        repeat(times) { last = verifyPin("0000") }
        return last
    }

    // PIN 설정

    @Test
    fun settings_initiallyOff() = runTest {
        assertEquals(AppLockSettings(), observeSettings().first())
    }

    @Test
    fun setPin_turnsLockOn() = runTest {
        setPin("1234")

        assertEquals(AppLockSettings(enabled = true), observeSettings().first())
        assertEquals("1234", repository.pin)
    }

    @Test
    fun setPin_rejectsNotFourDigits() = runTest {
        listOf("", "123", "12345", "12a4", "١٢٣٤").forEach { pin ->
            assertThrows(IllegalArgumentException::class.java) {
                kotlinx.coroutines.runBlocking { setPin(pin) }
            }
        }
        assertNull(repository.pin)
    }

    // PIN 확인

    @Test
    fun verify_correct_succeeds() = runTest {
        setPin("1234")

        assertEquals(PinVerification.Success, verifyPin("1234"))
    }

    @Test
    fun verify_wrong_countsRemaining() = runTest {
        setPin("1234")

        assertEquals(PinVerification.Wrong(remainingAttempts = 4), verifyPin("0000"))
        assertEquals(PinVerification.Wrong(remainingAttempts = 3), verifyPin("0000"))
    }

    @Test
    fun verify_fifthWrong_startsLockout() = runTest {
        setPin("1234")

        val result = failTimes(PinAttemptPolicy.ATTEMPTS_PER_LOCKOUT)

        assertEquals(PinVerification.LockedOut(start.plusSeconds(30)), result)
        assertEquals(PinFailures(5, start.plusSeconds(30)), repository.failures)
    }

    @Test
    fun verify_duringLockout_rejectsEvenCorrectPin() = runTest {
        setPin("1234")
        failTimes(5)
        clock.advance(Duration.ofSeconds(29))

        assertEquals(PinVerification.LockedOut(start.plusSeconds(30)), verifyPin("1234"))
        // 대기 중 시도는 틀린 횟수에 넣지 않는다
        assertEquals(5, repository.failures.count)
    }

    @Test
    fun verify_afterLockout_acceptsAgainWithFreshAttempts() = runTest {
        setPin("1234")
        failTimes(5)
        clock.advance(Duration.ofSeconds(30))

        assertEquals(PinVerification.Wrong(remainingAttempts = 4), verifyPin("0000"))
        assertNull(repository.failures.lockedUntil)
    }

    @Test
    fun verify_afterLockout_correctPinClearsFailures() = runTest {
        setPin("1234")
        failTimes(5)
        clock.advance(Duration.ofSeconds(30))

        assertEquals(PinVerification.Success, verifyPin("1234"))
        assertEquals(PinFailures(), repository.failures)
    }

    @Test
    fun verify_correctPin_clearsFailures() = runTest {
        setPin("1234")
        failTimes(3)

        verifyPin("1234")

        assertEquals(PinFailures(), repository.failures)
        assertEquals(PinVerification.Wrong(remainingAttempts = 4), verifyPin("0000"))
    }

    @Test
    fun verify_correctWithoutFailures_doesNotWrite() = runTest {
        setPin("1234")

        verifyPin("1234")

        assertEquals(0, repository.failureWrites)
    }

    @Test
    fun verify_repeatedLockouts_growUpToFifteenMinutes() = runTest {
        setPin("1234")
        val expected = listOf(
            Duration.ofSeconds(30),
            Duration.ofMinutes(1),
            Duration.ofMinutes(5),
            Duration.ofMinutes(15),
            Duration.ofMinutes(15)
        )

        expected.forEach { duration ->
            val result = failTimes(5) as PinVerification.LockedOut
            assertEquals(duration, Duration.between(clock.now, result.until))
            clock.now = result.until
        }
    }

    @Test
    fun verify_clockMovedBack_limitsLockoutToMaximum() = runTest {
        setPin("1234")
        failTimes(5)
        // 휴대폰 시계를 하루 뒤로 돌렸다
        clock.now = start.minus(Duration.ofDays(1))

        val result = verifyPin("1234")

        val limited = clock.now.plus(PinAttemptPolicy.MAX_LOCKOUT)
        assertEquals(PinVerification.LockedOut(limited), result)
        assertEquals(limited, repository.failures.lockedUntil)
    }

    // 대기 조회

    @Test
    fun lockout_noneWithoutLockout() = runTest {
        setPin("1234")
        failTimes(4)

        assertNull(getLockout())
    }

    @Test
    fun lockout_returnsEndWhileWaitingAndNullAfter() = runTest {
        setPin("1234")
        failTimes(5)

        assertEquals(start.plusSeconds(30), getLockout())

        clock.advance(Duration.ofSeconds(30))
        assertNull(getLockout())
    }

    @Test
    fun lockout_clockMovedBack_limitedWithoutSaving() = runTest {
        setPin("1234")
        failTimes(5)
        val saved = repository.failures
        clock.now = start.minus(Duration.ofDays(1))

        assertEquals(clock.now.plus(PinAttemptPolicy.MAX_LOCKOUT), getLockout())
        assertEquals(saved, repository.failures)
    }

    @Test
    fun verify_lockOff_isWrong() = runTest {
        assertEquals(PinVerification.Wrong(remainingAttempts = 4), verifyPin("1234"))
    }

    // PIN 변경

    @Test
    fun change_correctCurrent_savesNewPinAndKeepsBiometric() = runTest {
        setPin("1234")
        setBiometric(true)

        assertEquals(PinVerification.Success, changePin("1234", "5678"))

        assertEquals("5678", repository.pin)
        assertEquals(
            AppLockSettings(enabled = true, biometricEnabled = true),
            observeSettings().first()
        )
    }

    @Test
    fun change_wrongCurrent_keepsPinAndCountsFailure() = runTest {
        setPin("1234")

        assertEquals(PinVerification.Wrong(remainingAttempts = 4), changePin("0000", "5678"))

        assertEquals("1234", repository.pin)
        assertEquals(1, repository.failures.count)
    }

    @Test
    fun change_invalidNewPin_doesNotVerifyCurrent() = runTest {
        setPin("1234")

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { changePin("0000", "12") }
        }

        assertEquals(0, repository.failures.count)
    }

    // 잠금 끄기

    @Test
    fun disable_correctPin_clearsEverything() = runTest {
        setPin("1234")
        setBiometric(true)
        failTimes(2)

        assertEquals(PinVerification.Success, disableLock("1234"))

        assertEquals(AppLockSettings(), observeSettings().first())
        assertNull(repository.pin)
        assertEquals(PinFailures(), repository.failures)
    }

    @Test
    fun disable_wrongPin_keepsLock() = runTest {
        setPin("1234")

        assertEquals(PinVerification.Wrong(remainingAttempts = 4), disableLock("0000"))

        assertTrue(observeSettings().first().enabled)
    }

    // 생체인식

    @Test
    fun biometric_onlyWhileLockOn() = runTest {
        setBiometric(true)
        assertFalse(observeSettings().first().biometricEnabled)

        setPin("1234")
        setBiometric(true)
        assertTrue(observeSettings().first().biometricEnabled)

        setBiometric(false)
        assertFalse(observeSettings().first().biometricEnabled)
    }

    // 틀린 횟수 규칙

    @Test
    fun policy_lockoutOnlyEveryFifthFailure() {
        assertNull(PinAttemptPolicy.lockoutFor(0))
        assertNull(PinAttemptPolicy.lockoutFor(4))
        assertEquals(Duration.ofSeconds(30), PinAttemptPolicy.lockoutFor(5))
        assertNull(PinAttemptPolicy.lockoutFor(6))
        assertEquals(Duration.ofMinutes(1), PinAttemptPolicy.lockoutFor(10))
        assertEquals(Duration.ofMinutes(15), PinAttemptPolicy.lockoutFor(100))
    }
}
