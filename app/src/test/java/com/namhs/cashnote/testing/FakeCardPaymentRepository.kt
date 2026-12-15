package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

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

    override fun observePendingCount(): Flow<Int> = pending.map { it.size }

    override fun observeLatestPendingId(): Flow<Long?> = pending.map { list ->
        list.maxOfOrNull { it.id }
    }

    /** true면 [skipPending]·[restorePending]이 실패한다 */
    var failSkip = false

    override suspend fun skipPending(id: Long) {
        if (failSkip) throw IOException("건너뛰기 실패")
        pending.value = pending.value.filterNot { it.id == id }
    }

    override suspend fun restorePending(payment: PendingCardPayment) {
        if (failSkip) throw IOException("되돌리기 실패")
        if (pending.value.any { it.id == payment.id }) return
        pending.value = (pending.value + payment).sortedWith(compareBy({ it.postedAt }, { it.id }))
    }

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

    /** [recordPending]로 저장한 거래 */
    val recorded = mutableListOf<Transaction>()

    /** true면 [recordPending]이 실패한다 */
    var failRecord = false

    override suspend fun getPending(id: Long): PendingCardPayment? =
        pending.value.firstOrNull { it.id == id && it.company != null }

    override suspend fun recordPending(transaction: Transaction, pendingId: Long): Long {
        if (failRecord) throw IOException("기록 실패")
        recorded += transaction
        pending.value = pending.value.filterNot { it.id == pendingId }
        return recorded.size.toLong()
    }

    override suspend fun addCancelNotice(notice: CardCancelNotice): Long {
        val id = nextId++
        cancelNotices.value += notice.copy(id = id)
        return id
    }

    override fun observeCancelNotices(): Flow<List<CardCancelNotice>> = cancelNotices

    override suspend fun deleteCancelNotice(id: Long) {
        cancelNotices.value = cancelNotices.value.filterNot { it.id == id }
    }
}
