package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.PinAttemptPolicy
import com.namhs.cashnote.domain.repository.AppLockRepository
import javax.inject.Inject

/**
 * 새 PIN을 저장하고 잠금을 켠다 (#150).
 *
 * 잠금을 처음 켤 때와, PIN을 잊어 휴대폰 잠금으로 본인 확인을 마친 뒤 새로 정할 때 쓴다.
 * 이미 켜져 있을 때 현재 PIN을 확인하고 바꾸려면 [ChangeAppLockPinUseCase]를 쓴다.
 *
 * @throws IllegalArgumentException 숫자 4자리가 아닐 때
 */
class SetAppLockPinUseCase @Inject constructor(private val repository: AppLockRepository) {
    suspend operator fun invoke(pin: String) {
        require(PinAttemptPolicy.isValidPin(pin)) { "PIN은 숫자 4자리여야 합니다" }
        repository.setPin(pin)
    }
}
