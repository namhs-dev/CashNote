package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.PendingPaymentCard
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 홈의 입력 대기 카드 상태를 구독한다 (#187).
 *
 * 대기가 없으면 숨는다. 사용자가 닫으면 그때 있던 가장 큰 대기 id보다 큰 대기가 생길 때까지 숨는다.
 * 개수로 비교하지 않는 것은, 하나를 건너뛰고 새 대기가 하나 생기면 개수가 같아 카드가 다시 보이지 않기 때문이다.
 */
class ObservePendingPaymentCardUseCase @Inject constructor(
    private val recurringRepository: RecurringTransactionRepository,
    private val settingsRepository: SettingsRepository
) {
    operator fun invoke(): Flow<PendingPaymentCard> = combine(
        recurringRepository.observePendingPaymentCount(),
        recurringRepository.observeLatestPendingPaymentId(),
        settingsRepository.observePendingCardDismissedId()
    ) { count, latestId, dismissedId ->
        val hasNew = latestId != null && (dismissedId == null || latestId > dismissedId)
        PendingPaymentCard(count = count, isVisible = count > 0 && hasNew)
    }.distinctUntilChanged()
}
