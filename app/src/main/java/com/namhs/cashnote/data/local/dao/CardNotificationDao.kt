package com.namhs.cashnote.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.namhs.cashnote.data.local.entity.CardCancelNoticeEntity
import com.namhs.cashnote.data.local.entity.CardPaymentPendingEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity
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

    /** 결제 대기 수. 홈 카드에 쓴다 */
    @Query("SELECT COUNT(*) FROM card_payment_pending")
    fun observePendingCount(): Flow<Int>

    /**
     * 가장 최근에 생긴 결제 대기 id. 홈 카드를 닫은 뒤 새 대기가 생겼는지 비교한다.
     * id는 AUTOINCREMENT라 지운 번호를 다시 쓰지 않으므로, 새 대기는 항상 이보다 큰 id를 받는다
     */
    @Query("SELECT MAX(id) FROM card_payment_pending")
    fun observeLatestPendingId(): Flow<Long?>

    /** 건너뛴 대기를 같은 id로 되돌린다. 그새 같은 id가 있으면(이미 되돌림) 그대로 둔다 */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restorePending(payment: CardPaymentPendingEntity)

    @Query("SELECT * FROM card_payment_pending WHERE id = :id")
    suspend fun getPending(id: Long): CardPaymentPendingEntity?

    /** 결제 대기 하나를 지운다. 지운 행 수(0 또는 1)를 반환한다 */
    @Query("DELETE FROM card_payment_pending WHERE id = :id")
    suspend fun deletePending(id: Long): Int

    @Insert
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    /**
     * 결제 대기 [pendingId]를 [transaction]으로 기록하고 대기에서 지운다. 넣은 거래의 id를 반환한다.
     *
     * 대기가 이미 없어도(건너뛰었거나 다른 곳에서 처리함) 거래는 저장한다. 사용자가 확인한 입력을 버리지 않기 위해서다.
     * 저장과 삭제가 한 트랜잭션이라 거래만 남고 대기가 그대로 남는 일이 없다.
     */
    @Transaction
    suspend fun recordPending(transaction: TransactionEntity, pendingId: Long): Long {
        val id = insertTransaction(transaction)
        deletePending(pendingId)
        return id
    }

    @Insert
    suspend fun insertCancelNotice(notice: CardCancelNoticeEntity): Long

    /** 먼저 온 취소부터 */
    @Query("SELECT * FROM card_cancel_notices ORDER BY posted_at, id")
    fun observeCancelNotices(): Flow<List<CardCancelNoticeEntity>>

    @Query("DELETE FROM card_cancel_notices WHERE id = :id")
    suspend fun deleteCancelNotice(id: Long)
}
