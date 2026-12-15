package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import javax.inject.Inject

/** 입력 화면을 채울 카드 결제 대기 하나 (#130). 이미 없으면 null */
class GetPendingCardPaymentUseCase @Inject constructor(
    private val repository: CardPaymentRepository
) {
    suspend operator fun invoke(id: Long): PendingCardPayment? = repository.getPending(id)
}
