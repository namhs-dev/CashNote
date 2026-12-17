package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.AppLockRepository
import javax.inject.Inject

/**
 * 잠금 화면에서 지문·얼굴 인식을 쓸지 정한다 (#150). 잠금이 꺼져 있으면 아무것도 하지 않는다.
 * 기기가 생체인식을 지원하는지는 화면에서 확인한다.
 */
class SetAppLockBiometricEnabledUseCase @Inject constructor(
    private val repository: AppLockRepository
) {
    suspend operator fun invoke(enabled: Boolean) {
        repository.setBiometricEnabled(enabled)
    }
}
