package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.CurrentVersionCode
import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject

/** 이번 버전의 바뀐 점 안내를 봤다고 기록한다. 안내를 닫을 때(확인·바깥·뒤로 가기) 부른다 */
class SetWhatsNewSeenUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    @CurrentVersionCode private val currentVersionCode: Int
) {
    suspend operator fun invoke() =
        settingsRepository.setWhatsNewSeenVersionCode(currentVersionCode)
}
