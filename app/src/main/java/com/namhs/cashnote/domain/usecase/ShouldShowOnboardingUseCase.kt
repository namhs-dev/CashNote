package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject

/**
 * 첫 실행 안내(온보딩)를 보여 줄지 정한다. 앱을 시작할 때 한 번 부른다.
 *
 * - 봤다고 저장돼 있으면 보여 주지 않는다.
 * - 저장값이 없는데 기존 사용자면(1.0에서 업데이트) 봤다고 저장하고 보여 주지 않는다.
 *   다음 실행부터는 데이터를 다시 조회하지 않는다.
 * - 저장값도 없고 기존 사용자도 아니면(새 설치) 보여 준다. 저장은 사용자가 끝까지 봤을 때 한다.
 */
class ShouldShowOnboardingUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val isExistingUser: IsExistingUserUseCase
) {
    suspend operator fun invoke(): Boolean {
        settingsRepository.getOnboardingCompleted()?.let { completed -> return !completed }
        if (isExistingUser()) {
            settingsRepository.setOnboardingCompleted()
            return false
        }
        return true
    }
}
