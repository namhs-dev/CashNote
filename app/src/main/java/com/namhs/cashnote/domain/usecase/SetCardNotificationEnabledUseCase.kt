package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject

/**
 * 카드 결제 알림으로 내역 자동 입력을 켜거나 끈다 (#130).
 * 켜기는 사용자가 앱 안의 안내를 읽고 동의한 뒤에만 부른다
 */
class SetCardNotificationEnabledUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(enabled: Boolean) {
        settingsRepository.setCardNotificationEnabled(enabled)
    }
}
