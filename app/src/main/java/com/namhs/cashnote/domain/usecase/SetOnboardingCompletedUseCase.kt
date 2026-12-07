package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject

/** 첫 실행 안내를 봤다고 기록한다. [건너뛰기]나 [시작하기]를 눌렀을 때 부른다 */
class SetOnboardingCompletedUseCase @Inject constructor(
    private val repository: SettingsRepository
) {
    suspend operator fun invoke() = repository.setOnboardingCompleted()
}
