package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.PendingPaymentCard
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 홈의 "카드 결제 N건 기록 대기" 카드 상태를 구독한다 (#130).
 *
 * 대기가 없으면 숨는다. 사용자가 닫으면 그때 있던 가장 큰 대기 id보다 큰 대기가 생길 때까지 숨는다.
 * 반복 거래 입력 대기 카드(#187)와 같은 규칙이고, 닫은 id는 따로 저장한다
 */
class ObserveCardPaymentCardUseCase @Inject constructor(
    private val cardPaymentRepository: CardPaymentRepository,
    private val settingsRepository: SettingsRepository
) {
    operator fun invoke(): Flow<PendingPaymentCard> = combine(
        cardPaymentRepository.observePendingCount(),
        cardPaymentRepository.observeLatestPendingId(),
        settingsRepository.observeCardPaymentCardDismissedId()
    ) { count, latestId, dismissedId ->
        val hasNew = latestId != null && (dismissedId == null || latestId > dismissedId)
        PendingPaymentCard(count = count, isVisible = count > 0 && hasNew)
    }.distinctUntilChanged()
}
