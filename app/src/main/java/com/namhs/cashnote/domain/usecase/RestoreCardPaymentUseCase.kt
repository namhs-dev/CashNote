package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import javax.inject.Inject

/**
 * 건너뛴 카드 결제 대기를 되돌린다 (#130). 같은 id로 다시 넣어, 홈 카드를 닫은 기준이 흐트러지지 않게 한다
 */
class RestoreCardPaymentUseCase @Inject constructor(private val repository: CardPaymentRepository) {
    suspend operator fun invoke(payment: PendingCardPayment) {
        repository.restorePending(payment)
    }
}
