package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * 홈 위에 한 줄로 보여 줄 가장 최근의 카드 결제 취소 안내 (#130). 없으면 null.
 * 여러 건이면 최근 1건만 보이고, 닫으면 다음 건이 보인다
 */
class ObserveLatestCancelNoticeUseCase @Inject constructor(
    private val repository: CardPaymentRepository
) {
    operator fun invoke(): Flow<CardCancelNotice?> = repository.observeCancelNotices()
        .map { notices -> notices.maxWithOrNull(compareBy({ it.postedAt }, { it.id })) }
        .distinctUntilChanged()
}
