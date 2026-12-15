package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 기록을 기다리는 카드 결제를 먼저 온 순서로 구독한다 (#130).
 * 카드사를 모르는 대기(앞으로 항목을 뺀 경우)는 입력 화면을 채울 수 없으므로 뺀다
 */
class GetPendingCardPaymentsUseCase @Inject constructor(
    private val repository: CardPaymentRepository
) {
    operator fun invoke(): Flow<List<PendingCardPayment>> =
        repository.observePending().map { list -> list.filter { it.company != null } }
}
