package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 홈의 입력 대기 카드를 닫는다 (#187). 지금 있는 가장 큰 대기 id를 저장해, 그보다 새 대기가 생길 때까지 숨긴다.
 * 대기 목록 자체는 그대로 남는다. 대기가 없으면 아무것도 저장하지 않는다.
 */
class DismissPendingPaymentCardUseCase @Inject constructor(
    private val recurringRepository: RecurringTransactionRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke() {
        val latestId = recurringRepository.observeLatestPendingPaymentId().first() ?: return
        settingsRepository.setPendingCardDismissedId(latestId)
    }
}
