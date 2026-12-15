package com.namhs.cashnote.domain.repository

import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment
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

    suspend fun addCancelNotice(notice: CardCancelNotice): Long

    /** 먼저 온 취소부터 */
    fun observeCancelNotices(): Flow<List<CardCancelNotice>>
}
