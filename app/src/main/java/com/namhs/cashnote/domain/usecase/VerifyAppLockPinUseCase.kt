package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.PinAttemptPolicy
import com.namhs.cashnote.domain.model.PinFailures
import com.namhs.cashnote.domain.model.PinVerification
import com.namhs.cashnote.domain.repository.AppLockRepository
import java.time.Clock
import javax.inject.Inject

/**
 * 입력한 PIN을 확인한다 (#150). 잠금 해제, PIN 변경, 잠금 끄기가 모두 이 확인을 거친다.
 *
 * 틀린 횟수 제한은 [PinAttemptPolicy]를 따른다. 대기 중에는 PIN을 비교하지 않고 거부한다.
 * 대기가 끝나면 다시 [PinAttemptPolicy.ATTEMPTS_PER_LOCKOUT]번 입력할 수 있고, 맞히면 기록을 지운다.
 */
class VerifyAppLockPinUseCase @Inject constructor(
    private val repository: AppLockRepository,
    private val clock: Clock
) {
    suspend operator fun invoke(pin: String): PinVerification {
        val now = clock.instant()
        val failures = repository.getPinFailures()

        failures.lockedUntil?.let { lockedUntil ->
            // 휴대폰 시계를 뒤로 돌리면 대기가 끝없이 길어지므로 가장 긴 대기까지만 남긴다
            val limited = minOf(lockedUntil, now.plus(PinAttemptPolicy.MAX_LOCKOUT))
            if (now.isBefore(limited)) {
                if (limited != lockedUntil) {
                    repository.setPinFailures(failures.copy(lockedUntil = limited))
                }
                return PinVerification.LockedOut(limited)
            }
        }

        if (repository.matchesPin(pin)) {
            if (failures != PinFailures()) repository.setPinFailures(PinFailures())
            return PinVerification.Success
        }

        val count = failures.count + 1
        val lockout = PinAttemptPolicy.lockoutFor(count)
        return if (lockout != null) {
            val until = now.plus(lockout)
            repository.setPinFailures(PinFailures(count, until))
            PinVerification.LockedOut(until)
        } else {
            repository.setPinFailures(PinFailures(count, lockedUntil = null))
            PinVerification.Wrong(
                remainingAttempts = PinAttemptPolicy.ATTEMPTS_PER_LOCKOUT -
                    count % PinAttemptPolicy.ATTEMPTS_PER_LOCKOUT
            )
        }
    }
}
