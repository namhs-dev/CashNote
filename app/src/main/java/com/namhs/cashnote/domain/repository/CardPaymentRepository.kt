package com.namhs.cashnote.domain.repository

import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.model.Transaction
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** 카드 결제 알림으로 감지한 결제 대기와 취소 안내 (#130). 알림 원문은 다루지 않는다 */
interface CardPaymentRepository {
    /** @return 새 결제 대기의 id */
    suspend fun addPending(payment: PendingCardPayment): Long

    /** 먼저 온 결제부터 */
    fun observePending(): Flow<List<PendingCardPayment>>

    /** [from]부터 [to]까지 같은 카드사·금액으로 [source]가 아닌 곳에서 온 결제 대기가 있는지 */
    suspend fun hasPendingFromOtherSource(
        company: CardCompany,
        amount: Long,
        source: CardNotificationSource,
        from: Instant,
        to: Instant
    ): Boolean

    /** 결제 대기 수 */
    fun observePendingCount(): Flow<Int>

    /** 가장 최근에 생긴 결제 대기 id. 없으면 null. 새 대기는 항상 이보다 큰 id를 받는다 */
    fun observeLatestPendingId(): Flow<Long?>

    /** 기록하지 않고 대기에서 뺀다 */
    suspend fun skipPending(id: Long)

    /** 건너뛴 대기를 같은 id로 되돌린다 */
    suspend fun restorePending(payment: PendingCardPayment)

    /** 없거나(건너뛰었거나 이미 기록함) 카드사·출처를 모르면 null */
    suspend fun getPending(id: Long): PendingCardPayment?

    /**
     * 결제 대기 [pendingId]를 [transaction]으로 기록하고 대기에서 뺀다. 저장한 거래의 id를 반환한다.
     * 대기가 이미 없어도 거래는 저장한다
     */
    suspend fun recordPending(transaction: Transaction, pendingId: Long): Long

    suspend fun addCancelNotice(notice: CardCancelNotice): Long

    /** 먼저 온 취소부터 */
    fun observeCancelNotices(): Flow<List<CardCancelNotice>>

    /** 홈에서 닫은 취소 안내를 지운다 */
    suspend fun deleteCancelNotice(id: Long)
}
