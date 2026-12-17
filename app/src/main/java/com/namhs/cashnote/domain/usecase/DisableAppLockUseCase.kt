package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.PinVerification
import com.namhs.cashnote.domain.repository.AppLockRepository
import javax.inject.Inject

/**
 * 현재 PIN을 확인하고 잠금을 끈다 (#150). PIN 해시, 생체인식 사용, 틀린 기록을 모두 지운다.
 *
 * @return 현재 PIN 확인 결과. [PinVerification.Success]일 때만 껐다
 */
class DisableAppLockUseCase @Inject constructor(
    private val verifyPin: VerifyAppLockPinUseCase,
    private val repository: AppLockRepository
) {
    suspend operator fun invoke(currentPin: String): PinVerification {
        val result = verifyPin(currentPin)
        if (result == PinVerification.Success) repository.clear()
        return result
    }
}
