package com.namhs.cashnote.domain.model

import java.time.Duration
import java.time.Instant

/**
 * 앱 잠금 설정 (#150). 기본은 꺼짐이다.
 *
 * @property enabled PIN을 설정해 앱을 열 때 잠금을 거는지
 * @property biometricEnabled 잠금 화면에서 지문·얼굴 인식을 먼저 띄우는지. 잠금이 꺼져 있으면 항상 false
 */
data class AppLockSettings(val enabled: Boolean = false, val biometricEnabled: Boolean = false)

/**
 * 틀린 PIN 기록. 앱을 껐다 켜도 남는다.
 *
 * @property count 마지막으로 맞힌 뒤 틀린 횟수. 대기가 끝나도 줄지 않아 다음 대기가 길어진다
 * @property lockedUntil 이 시각까지 PIN 입력을 받지 않는다. 대기 중이 아니면 null
 */
data class PinFailures(val count: Int = 0, val lockedUntil: Instant? = null)

/** PIN 확인 결과 */
sealed interface PinVerification {
    data object Success : PinVerification

    /** 틀렸다. [remainingAttempts]번 더 틀리면 대기가 시작된다 */
    data class Wrong(val remainingAttempts: Int) : PinVerification

    /** 너무 많이 틀려 [until]까지 입력을 받지 않는다. 이번 시도는 확인하지 않았다 */
    data class LockedOut(val until: Instant) : PinVerification
}

/**
 * 틀린 횟수 제한. 4자리 PIN은 1만 가지뿐이라 하나씩 대입하지 못하게 한다.
 *
 * [ATTEMPTS_PER_LOCKOUT]번 틀릴 때마다 대기하고, 대기는 30초 → 1분 → 5분 → 15분(이후 계속 15분)으로 늘어난다.
 */
object PinAttemptPolicy {
    const val PIN_LENGTH = 4
    const val ATTEMPTS_PER_LOCKOUT = 5

    private val LOCKOUT_DURATIONS = listOf(
        Duration.ofSeconds(30),
        Duration.ofMinutes(1),
        Duration.ofMinutes(5),
        Duration.ofMinutes(15)
    )

    /** 가장 긴 대기. 휴대폰 시계를 뒤로 돌려 대기가 이보다 길어지면 여기까지 줄인다 */
    val MAX_LOCKOUT: Duration = LOCKOUT_DURATIONS.last()

    /** [failedCount]번째로 틀렸을 때의 대기. 대기가 시작되지 않으면 null */
    fun lockoutFor(failedCount: Int): Duration? {
        if (failedCount <= 0 || failedCount % ATTEMPTS_PER_LOCKOUT != 0) return null
        val round = failedCount / ATTEMPTS_PER_LOCKOUT
        return LOCKOUT_DURATIONS[minOf(round, LOCKOUT_DURATIONS.size) - 1]
    }

    /** 숫자 4자리인지. 다른 언어의 숫자 문자는 받지 않는다 */
    fun isValidPin(pin: String): Boolean = pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }
}
