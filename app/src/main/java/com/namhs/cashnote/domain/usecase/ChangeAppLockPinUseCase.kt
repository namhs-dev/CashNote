package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.PinAttemptPolicy
import com.namhs.cashnote.domain.model.PinVerification
import com.namhs.cashnote.domain.repository.AppLockRepository
import javax.inject.Inject

/**
 * 현재 PIN을 확인하고 새 PIN으로 바꾼다 (#150). 확인은 틀린 횟수 제한을 함께 받는다.
 * 생체인식 사용 여부는 그대로 둔다.
 *
 * @return 현재 PIN 확인 결과. [PinVerification.Success]일 때만 바꿨다
 * @throws IllegalArgumentException 새 PIN이 숫자 4자리가 아닐 때. 이때는 현재 PIN을 확인하지 않는다
 */
class ChangeAppLockPinUseCase @Inject constructor(
    private val verifyPin: VerifyAppLockPinUseCase,
    private val repository: AppLockRepository
) {
    suspend operator fun invoke(currentPin: String, newPin: String): PinVerification {
        require(PinAttemptPolicy.isValidPin(newPin)) { "PIN은 숫자 4자리여야 합니다" }
        val result = verifyPin(currentPin)
        if (result == PinVerification.Success) repository.setPin(newPin)
        return result
    }
}
