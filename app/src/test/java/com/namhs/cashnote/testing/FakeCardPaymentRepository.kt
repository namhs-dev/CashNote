package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 메모리에 카드 결제 대기·취소 안내를 두는 가짜 Repository (#130). 중복 조회는 DB 쿼리와 같은 조건이다 */
class FakeCardPaymentRepository : CardPaymentRepository {
    val pending = MutableStateFlow<List<PendingCardPayment>>(emptyList())
    val cancelNotices = MutableStateFlow<List<CardCancelNotice>>(emptyList())
    private var nextId = 1L

    override suspend fun addPending(payment: PendingCardPayment): Long {
        val id = nextId++
        pending.value += payment.copy(id = id)
        return id
    }

    override fun observePending(): Flow<List<PendingCardPayment>> = pending

    override suspend fun hasPendingFromOtherSource(
        company: CardCompany,
        amount: Long,
        source: CardNotificationSource,
        from: Instant,
        to: Instant
    ): Boolean = pending.value.any {
        it.company == company &&
            it.amount == amount &&
            it.source != source &&
            it.postedAt >= from &&
            it.postedAt <= to
    }

    override suspend fun addCancelNotice(notice: CardCancelNotice): Long {
        val id = nextId++
        cancelNotices.value += notice.copy(id = id)
        return id
    }

    override fun observeCancelNotices(): Flow<List<CardCancelNotice>> = cancelNotices
}
