package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import javax.inject.Inject

/**
 * 카드 결제 대기 [pendingId]를 사용자가 확인한 [transaction]으로 기록하고 대기에서 뺀다 (#130).
 * 저장한 거래의 id를 반환한다. 대기가 이미 없어도(건너뜀 등) 거래는 저장한다
 */
class RecordCardPaymentUseCase @Inject constructor(private val repository: CardPaymentRepository) {
    suspend operator fun invoke(transaction: Transaction, pendingId: Long): Long =
        repository.recordPending(transaction, pendingId)
}
