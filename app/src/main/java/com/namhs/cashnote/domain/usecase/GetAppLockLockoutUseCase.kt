package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.PinAttemptPolicy
import com.namhs.cashnote.domain.repository.AppLockRepository
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/**
 * 틀린 PIN이 많아 기다리는 중이면 입력을 다시 받는 시각을 알려 준다 (#150).
 *
 * PIN 입력 화면을 열 때 남은 대기를 바로 보여 주는 데 쓴다. 저장값은 바꾸지 않는다.
 * 휴대폰 시계를 뒤로 돌린 경우 [VerifyAppLockPinUseCase]와 같이 가장 긴 대기까지만 남긴다.
 *
 * @return 대기가 끝나는 시각. 기다리는 중이 아니면 null
 */
class GetAppLockLockoutUseCase @Inject constructor(
    private val repository: AppLockRepository,
    private val clock: Clock
) {
    suspend operator fun invoke(): Instant? {
        val lockedUntil = repository.getPinFailures().lockedUntil ?: return null
        val now = clock.instant()
        val limited = minOf(lockedUntil, now.plus(PinAttemptPolicy.MAX_LOCKOUT))
        return limited.takeIf { now.isBefore(it) }
    }
}
