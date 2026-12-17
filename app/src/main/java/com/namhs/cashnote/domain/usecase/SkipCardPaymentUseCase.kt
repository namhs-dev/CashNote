package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.CardPaymentRepository
import javax.inject.Inject

/** 카드 결제 대기를 기록하지 않고 뺀다 (#130). 중복으로 잡혔거나 기록할 필요가 없는 결제에 쓴다 */
class SkipCardPaymentUseCase @Inject constructor(private val repository: CardPaymentRepository) {
    suspend operator fun invoke(id: Long) {
        repository.skipPending(id)
    }
}
