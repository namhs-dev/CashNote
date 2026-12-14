package com.namhs.cashnote.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.namhs.cashnote.data.local.entity.RecurringPendingPaymentEntity
import com.namhs.cashnote.data.local.entity.RecurringPendingPaymentWithRecurring
import com.namhs.cashnote.data.local.entity.RecurringTransactionEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.TransactionType
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** 반복 거래 저장과 결제일 거래 기록 (#104) */
@Dao
interface RecurringTransactionDao {
    /** 결제일 순서로, 같으면 id 순서로 구독한다 */
    @Query("SELECT * FROM recurring_transactions ORDER BY day_of_month, id")
    fun observeAll(): Flow<List<RecurringTransactionEntity>>

    @Query("SELECT * FROM recurring_transactions WHERE id = :id")
    suspend fun getById(id: Long): RecurringTransactionEntity?

    @Query("SELECT * FROM recurring_transactions WHERE enabled = 1 ORDER BY id")
    suspend fun getEnabled(): List<RecurringTransactionEntity>

    /** 추가하고 생성된 id를 반환한다 */
    @Insert
    suspend fun insert(recurring: RecurringTransactionEntity): Long

    @Delete
    suspend fun delete(recurring: RecurringTransactionEntity)

    /** 내용만 바꾼다. 켜짐 여부와 마지막 기록일은 따로 바꾸므로 건드리지 않는다 */
    @Query(
        """
        UPDATE recurring_transactions SET
            name = :name, amount = :amount, type = :type, category_id = :categoryId,
            payment_method = :paymentMethod, day_of_month = :dayOfMonth, start_date = :startDate,
            amount_varies = :amountVaries
        WHERE id = :id
        """
    )
    suspend fun updateDetails(
        id: Long,
        name: String,
        amount: Long,
        type: TransactionType,
        categoryId: Long,
        paymentMethod: PaymentMethod,
        dayOfMonth: Int,
        startDate: LocalDate,
        amountVaries: Boolean
    )

    @Query("UPDATE recurring_transactions SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    /** [date]까지 처리한 것으로 표시한다. 이미 그보다 뒤까지 처리했으면 그대로 둔다 */
    @Query(
        """
        UPDATE recurring_transactions SET last_recorded_date = :date
        WHERE id = :id AND (last_recorded_date IS NULL OR last_recorded_date < :date)
        """
    )
    suspend fun skipThrough(id: Long, date: LocalDate)

    /** 카테고리를 쓰는 반복 거래 수. 카테고리 삭제 전에 확인한다 */
    @Query("SELECT COUNT(*) FROM recurring_transactions WHERE category_id = :categoryId")
    suspend fun countByCategory(categoryId: Long): Int

    @Insert
    suspend fun insertTransactions(transactions: List<TransactionEntity>): List<Long>

    /**
     * 마지막 기록일이 [expectedLast]이고 켜져 있을 때만 [newLast]로 바꾼다. 바꾼 행 수를 반환한다.
     * `IS`는 null끼리도 같다고 본다
     */
    @Query(
        """
        UPDATE recurring_transactions SET last_recorded_date = :newLast
        WHERE id = :id AND enabled = 1 AND last_recorded_date IS :expectedLast
        """
    )
    suspend fun advanceLastRecorded(id: Long, expectedLast: LocalDate?, newLast: LocalDate): Int

    /**
     * 결제일 거래를 넣고 마지막 기록일을 [newLast]로 바꾼다. 넣은 거래의 id를 반환한다.
     *
     * 마지막 기록일이 계산할 때 본 값([expectedLast])과 다르면 다른 실행이 먼저 기록한 것이므로
     * 아무것도 넣지 않고 빈 목록을 반환한다. 꺼졌거나 지워졌을 때도 같다.
     * 갱신과 추가가 한 트랜잭션이라 같은 결제일이 두 번 기록되지 않는다.
     */
    @Transaction
    suspend fun record(
        id: Long,
        expectedLast: LocalDate?,
        newLast: LocalDate,
        transactions: List<TransactionEntity>
    ): List<Long> {
        if (advanceLastRecorded(id, expectedLast, newLast) == 0) return emptyList()
        return insertTransactions(transactions)
    }

    /** 입력 대기 결제를 넣는다. 같은 (반복 거래, 결제일)이 이미 있으면 넣지 않는다 (#187) */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPending(pending: List<RecurringPendingPaymentEntity>)

    /**
     * 금액 변동 반복 거래를 [newLast]까지 처리한 것으로 표시하고 [pending]을 입력 대기로 남긴다 (#187).
     * 처리했으면 true를 반환한다.
     *
     * [record]와 같이 마지막 기록일이 [expectedLast]와 다르거나 꺼졌으면 아무것도 바꾸지 않고 false다.
     * 갱신과 대기 추가가 한 트랜잭션이라, 처리일만 오르고 대기가 빠지거나 대기가 두 번 생기지 않는다.
     */
    @Transaction
    suspend fun markProcessedWithPending(
        id: Long,
        expectedLast: LocalDate?,
        newLast: LocalDate,
        pending: List<RecurringPendingPaymentEntity>
    ): Boolean {
        if (advanceLastRecorded(id, expectedLast, newLast) == 0) return false
        insertPending(pending)
        return true
    }

    /** 입력 대기 결제를 반복 거래와 함께 결제일이 오래된 순서로, 같으면 반복 거래 순서로 구독한다 (#187) */
    @Transaction
    @Query("SELECT * FROM recurring_pending_payments ORDER BY due_date, recurring_id")
    fun observePending(): Flow<List<RecurringPendingPaymentWithRecurring>>

    /** 입력 대기 결제 수 (#187) */
    @Query("SELECT COUNT(*) FROM recurring_pending_payments")
    fun observePendingCount(): Flow<Int>

    /**
     * 가장 최근에 생긴 입력 대기의 id. 없으면 null (#187).
     * id는 AUTOINCREMENT라 지운 번호를 다시 쓰지 않으므로, 새 대기는 항상 이보다 큰 id를 받는다
     */
    @Query("SELECT MAX(id) FROM recurring_pending_payments")
    fun observeLatestPendingId(): Flow<Long?>

    /** 반복 거래 [recurringId]의 입력 대기 결제 수 (#187) */
    @Query("SELECT COUNT(*) FROM recurring_pending_payments WHERE recurring_id = :recurringId")
    suspend fun countPending(recurringId: Long): Int

    /**
     * 건너뛴 입력 대기를 되돌린다 (#187).
     *
     * 같은 대기가 이미 있으면(IGNORE) 넣지 않는다. 그사이 반복 거래가 지워졌으면
     * 외래 키 오류 없이 아무것도 넣지 않도록 반복 거래가 있을 때만 넣는다.
     */
    @Query(
        """
        INSERT OR IGNORE INTO recurring_pending_payments (recurring_id, due_date)
        SELECT :recurringId, :dueDate
        WHERE EXISTS (SELECT 1 FROM recurring_transactions WHERE id = :recurringId)
        """
    )
    suspend fun restorePending(recurringId: Long, dueDate: LocalDate)

    /** 입력 대기 결제 하나를 지운다. 지운 행 수(0 또는 1)를 반환한다 */
    @Query(
        "DELETE FROM recurring_pending_payments WHERE recurring_id = :recurringId AND due_date = :dueDate"
    )
    suspend fun deletePending(recurringId: Long, dueDate: LocalDate): Int

    @Insert
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    /**
     * 입력 대기 결제를 [transaction]으로 기록하고 대기에서 지운다 (#187). 넣은 거래의 id를 반환한다.
     *
     * 대기가 이미 없어도(다른 곳에서 처리함) 거래는 저장한다. 사용자가 입력한 금액을 버리지 않기 위해서다.
     * 저장과 삭제가 한 트랜잭션이라 거래만 남고 대기가 그대로 남는 일이 없다.
     */
    @Transaction
    suspend fun recordPending(
        transaction: TransactionEntity,
        recurringId: Long,
        dueDate: LocalDate
    ): Long {
        val id = insertTransaction(transaction)
        deletePending(recurringId, dueDate)
        return id
    }
}
