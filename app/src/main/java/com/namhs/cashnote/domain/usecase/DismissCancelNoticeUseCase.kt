package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.CardPaymentRepository
import javax.inject.Inject

/** 홈의 카드 결제 취소 안내를 닫는다 (#130). 안내만 지우고 기록한 내역은 건드리지 않는다 */
class DismissCancelNoticeUseCase @Inject constructor(
    private val repository: CardPaymentRepository
) {
    suspend operator fun invoke(id: Long) {
        repository.deleteCancelNotice(id)
    }
}
