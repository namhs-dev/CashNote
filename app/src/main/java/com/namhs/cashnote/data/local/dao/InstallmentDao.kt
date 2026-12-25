package com.namhs.cashnote.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.namhs.cashnote.data.local.entity.InstallmentEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity

/**
 * 카드 할부와 회차 거래 저장 (#307).
 *
 * 쓰기는 모두 할부 전체 단위이고 한 트랜잭션이다. 할부만 남거나 회차가 일부만 남는 일이 없다.
 */
@Dao
interface InstallmentDao {
    @Query("SELECT * FROM installments WHERE id = :id")
    suspend fun getById(id: Long): InstallmentEntity?

    /** 할부의 회차 거래를 회차 순서로 조회한다 */
    @Query(
        "SELECT * FROM transactions WHERE installment_id = :installmentId ORDER BY installment_round"
    )
    suspend fun getRounds(installmentId: Long): List<TransactionEntity>

    /** 할부와 회차를 같은 시점의 내용으로 읽는다. 할부가 없으면 null */
    @Transaction
    suspend fun getWithRounds(id: Long): Pair<InstallmentEntity, List<TransactionEntity>>? =
        getById(id)?.let { it to getRounds(id) }

    @Insert
    suspend fun insertInstallment(installment: InstallmentEntity): Long

    /** 바꾼 행 수(0 또는 1)를 반환한다 */
    @Update
    suspend fun updateInstallment(installment: InstallmentEntity): Int

    /** 할부를 지운다. 회차 거래는 CASCADE로 함께 지워진다. 지운 할부 수(0 또는 1)를 반환한다 */
    @Query("DELETE FROM installments WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Insert
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Insert
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Query("DELETE FROM transactions WHERE installment_id = :installmentId")
    suspend fun deleteRounds(installmentId: Long)

    /** 지운 행 수(0 또는 1)를 반환한다 */
    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: Long): Int

    /**
     * 할부와 회차를 추가하고 할부 id를 반환한다. 회차의 할부 id는 새로 만든 id로 채운다.
     * id가 0이 아니면 그 id로 넣는다(삭제 실행 취소 시 사용).
     */
    @Transaction
    suspend fun add(installment: InstallmentEntity, rounds: List<TransactionEntity>): Long {
        val id = insertInstallment(installment)
        insertTransactions(rounds.map { it.copy(installmentId = id) })
        return id
    }

    /**
     * 할부 내용을 바꾸고 회차를 모두 지운 뒤 다시 넣는다.
     * 그사이 할부가 지워졌으면 아무것도 넣지 않고 false를 반환한다.
     */
    @Transaction
    suspend fun replace(installment: InstallmentEntity, rounds: List<TransactionEntity>): Boolean {
        if (updateInstallment(installment) == 0) return false
        deleteRounds(installment.id)
        insertTransactions(rounds.map { it.copy(installmentId = installment.id) })
        return true
    }

    /**
     * 할부가 아닌 거래 [transactionId]를 지우고 할부로 다시 넣는다. 할부 id를 반환한다.
     * 그사이 거래가 지워졌으면 아무것도 넣지 않고 null을 반환한다.
     */
    @Transaction
    suspend fun replaceTransactionWithInstallment(
        transactionId: Long,
        installment: InstallmentEntity,
        rounds: List<TransactionEntity>
    ): Long? {
        if (deleteTransaction(transactionId) == 0) return null
        return add(installment, rounds)
    }

    /**
     * 할부 [installmentId]를 회차까지 지우고 할부가 아닌 거래 하나로 다시 넣는다. 거래 id를 반환한다.
     * 그사이 할부가 지워졌으면 아무것도 넣지 않고 null을 반환한다.
     */
    @Transaction
    suspend fun replaceInstallmentWithTransaction(
        installmentId: Long,
        transaction: TransactionEntity
    ): Long? {
        if (deleteById(installmentId) == 0) return null
        return insertTransaction(transaction)
    }
}
