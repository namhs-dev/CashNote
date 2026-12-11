package com.namhs.cashnote.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.namhs.cashnote.data.local.entity.BudgetEntity
import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.data.local.entity.RecurringTransactionEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity

/**
 * 백업 파일 만들기·복원에 쓰는 전체 읽기와 교체 (#124).
 *
 * 환율(exchange_rates)은 다시 받으면 되는 캐시라 읽지도 지우지도 않는다.
 */
@Dao
interface BackupDao {
    @Query("SELECT * FROM categories ORDER BY id")
    suspend fun getCategories(): List<CategoryEntity>

    @Query("SELECT * FROM transactions ORDER BY id")
    suspend fun getTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM budgets ORDER BY start_month")
    suspend fun getBudgets(): List<BudgetEntity>

    @Query("SELECT * FROM recurring_transactions ORDER BY id")
    suspend fun getRecurringTransactions(): List<RecurringTransactionEntity>

    /** 거래·카테고리·예산·반복 거래를 같은 시점의 내용으로 읽는다 */
    @Transaction
    suspend fun snapshot(): BackupSnapshot = BackupSnapshot(
        categories = getCategories(),
        transactions = getTransactions(),
        budgets = getBudgets(),
        recurringTransactions = getRecurringTransactions()
    )

    @Query("DELETE FROM transactions")
    suspend fun deleteTransactions()

    @Query("DELETE FROM categories")
    suspend fun deleteCategories()

    @Query("DELETE FROM budgets")
    suspend fun deleteBudgets()

    @Query("DELETE FROM recurring_transactions")
    suspend fun deleteRecurringTransactions()

    @Insert
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Insert
    suspend fun insertBudgets(budgets: List<BudgetEntity>)

    @Insert
    suspend fun insertRecurringTransactions(recurringTransactions: List<RecurringTransactionEntity>)

    /**
     * 거래·카테고리·예산·반복 거래를 모두 지우고 주어진 내용으로 바꾼다. id는 주어진 값 그대로 넣는다.
     *
     * 한 트랜잭션이라 중간에 실패하면(외래 키 위반 등) 모두 롤백되어 기존 데이터가 그대로 남는다.
     * 거래와 반복 거래가 카테고리를 참조하므로(RESTRICT) 지울 때는 그 둘 먼저, 넣을 때는 카테고리 먼저 한다.
     */
    @Transaction
    suspend fun replaceAll(
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
        recurringTransactions: List<RecurringTransactionEntity>
    ) {
        deleteRecurringTransactions()
        deleteTransactions()
        deleteCategories()
        deleteBudgets()
        insertCategories(categories)
        insertTransactions(transactions)
        insertBudgets(budgets)
        insertRecurringTransactions(recurringTransactions)
    }
}

/** 한 시점의 거래·카테고리·예산·반복 거래 */
data class BackupSnapshot(
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val budgets: List<BudgetEntity>,
    val recurringTransactions: List<RecurringTransactionEntity> = emptyList()
)
