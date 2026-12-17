package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** 카드 결제 알림으로 내역 자동 입력을 켰는지 구독한다 (#130). 기본 꺼짐 */
class ObserveCardNotificationEnabledUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository
) {
    operator fun invoke(): Flow<Boolean> = settingsRepository.observeCardNotificationEnabled()
}
