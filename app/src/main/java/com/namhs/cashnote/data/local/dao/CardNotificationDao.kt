package com.namhs.cashnote.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.namhs.cashnote.data.local.entity.CardCancelNoticeEntity
import com.namhs.cashnote.data.local.entity.CardPaymentPendingEntity
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** 카드 결제 알림으로 감지한 결제 대기와 취소 안내 (#130) */
@Dao
interface CardNotificationDao {
    @Insert
    suspend fun insertPending(payment: CardPaymentPendingEntity): Long

    /** 먼저 온 결제부터 */
    @Query("SELECT * FROM card_payment_pending ORDER BY posted_at, id")
    fun observePending(): Flow<List<CardPaymentPendingEntity>>

    /** [from]부터 [to]까지 같은 카드사·금액으로 [source]가 아닌 곳에서 온 결제 대기가 있는지 */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM card_payment_pending
            WHERE card_company = :cardCompany AND amount = :amount AND source != :source
                AND posted_at BETWEEN :from AND :to
        )
        """
    )
    suspend fun existsFromOtherSource(
        cardCompany: String,
        amount: Long,
        source: String,
        from: Instant,
        to: Instant
    ): Boolean

    @Insert
    suspend fun insertCancelNotice(notice: CardCancelNoticeEntity): Long

    /** 먼저 온 취소부터 */
    @Query("SELECT * FROM card_cancel_notices ORDER BY posted_at, id")
    fun observeCancelNotices(): Flow<List<CardCancelNoticeEntity>>
}
