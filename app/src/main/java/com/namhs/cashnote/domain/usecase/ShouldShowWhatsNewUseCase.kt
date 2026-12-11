package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.CurrentVersionCode
import com.namhs.cashnote.domain.model.WhatsNewItems
import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject

/**
 * 업데이트 후 바뀐 점 안내를 보여 줄지 정한다. 앱을 시작할 때 한 번 부른다.
 *
 * - 이번 버전 문구가 비어 있으면(버그 수정만) 지금 versionCode를 저장하고 보여 주지 않는다.
 *   저장하지 않으면 다음 버전에서 업데이트인지 새 설치인지 다시 데이터로 판단해야 한다.
 * - 저장값이 있으면 지금 versionCode가 더 클 때만 보여 준다.
 * - 저장값이 없으면(새 설치이거나 이 기능이 없던 1.0·1.1에서 업데이트)
 *   - 기존 사용자(거래·예산 있음)이거나 온보딩 저장값이 있으면(1.1 사용자) 업데이트로 보고 보여 준다.
 *   - 둘 다 아니면 새 설치라 지금 versionCode만 저장하고 보여 주지 않는다.
 *
 * 보여 줄 때는 저장하지 않는다. 사용자가 닫을 때 [SetWhatsNewSeenUseCase]로 저장한다.
 */
class ShouldShowWhatsNewUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val isExistingUser: IsExistingUserUseCase,
    @CurrentVersionCode private val currentVersionCode: Int,
    @WhatsNewItems private val whatsNewItems: List<String>
) {
    suspend operator fun invoke(): Boolean {
        if (whatsNewItems.isEmpty()) {
            settingsRepository.setWhatsNewSeenVersionCode(currentVersionCode)
            return false
        }
        val seen = settingsRepository.getWhatsNewSeenVersionCode()
        if (seen != null) return currentVersionCode > seen
        if (isExistingUser() || settingsRepository.getOnboardingCompleted() != null) return true
        settingsRepository.setWhatsNewSeenVersionCode(currentVersionCode)
        return false
    }
}
