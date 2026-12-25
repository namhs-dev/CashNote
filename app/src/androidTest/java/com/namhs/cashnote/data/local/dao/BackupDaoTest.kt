package com.namhs.cashnote.data.local.dao

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.namhs.cashnote.data.local.database.CashNoteDatabase
import com.namhs.cashnote.data.local.database.DefaultCategories
import com.namhs.cashnote.data.local.database.DefaultCategoryCallback
import com.namhs.cashnote.data.local.entity.BudgetEntity
import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.data.local.entity.InstallmentEntity
import com.namhs.cashnote.data.local.entity.RecurringPendingPaymentEntity
import com.namhs.cashnote.data.local.entity.RecurringTransactionEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupDaoTest {
    private lateinit var database: CashNoteDatabase
    private lateinit var dao: BackupDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, CashNoteDatabase::class.java)
            .addCallback(DefaultCategoryCallback())
            .build()
        dao = database.backupDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private val gift = CategoryEntity(20, "선물", TransactionType.EXPENSE, "etc", 0xFFF06292, 0)

    private fun transaction(id: Long, categoryId: Long) = TransactionEntity(
        id = id,
        amount = 10_000,
        type = TransactionType.EXPENSE,
        categoryId = categoryId,
        date = LocalDate.of(2026, 12, 11),
        createdAt = Instant.parse("2026-12-11T03:00:00Z")
    )

    private fun recurring(id: Long, categoryId: Long) = RecurringTransactionEntity(
        id = id,
        name = "구독",
        amount = 9_900,
        type = TransactionType.EXPENSE,
        categoryId = categoryId,
        paymentMethod = PaymentMethod.CARD,
        dayOfMonth = 31,
        startDate = LocalDate.of(2026, 12, 1),
        enabled = true,
        lastRecordedDate = LocalDate.of(2026, 11, 30)
    )

    private val nov30 = LocalDate.of(2026, 11, 30)
    private val dec31 = LocalDate.of(2026, 12, 31)

    @Test
    fun snapshot_readsAllRowsInIdOrder() = runBlocking {
        val snapshot = dao.snapshot()

        assertEquals(DefaultCategories.all.sortedBy { it.id }, snapshot.categories)
        assertTrue(snapshot.transactions.isEmpty())
        assertTrue(snapshot.budgets.isEmpty())
        assertTrue(snapshot.recurringTransactions.isEmpty())
        assertTrue(snapshot.recurringPendingPayments.isEmpty())
    }

    @Test
    fun replaceAll_replacesEverything() = runBlocking {
        database.transactionDao().insert(transaction(id = 0, categoryId = 1))
        val budgets = listOf(BudgetEntity(YearMonth.of(2026, 12), 500_000))

        val transactions = listOf(transaction(id = 7, categoryId = gift.id))
        // 기존 반복 거래는 기본 카테고리(1)를 쓰므로, 카테고리보다 먼저 지워져야 한다
        database.recurringTransactionDao().insert(recurring(id = 0, categoryId = 1))
        val recurringTransactions = listOf(recurring(id = 3, categoryId = gift.id))

        dao.replaceAll(listOf(gift), transactions, budgets, recurringTransactions)

        assertEquals(
            BackupSnapshot(listOf(gift), transactions, budgets, recurringTransactions),
            dao.snapshot()
        )
    }

    @Test
    fun replaceAll_failure_rollsBackAll() = runBlocking {
        database.transactionDao().insert(transaction(id = 0, categoryId = 1))
        val before = dao.snapshot()

        // 거래가 넣지 않은 카테고리(99)를 가리켜 외래 키 위반이 난다. 지우기는 이미 끝난 뒤다
        val result = runCatching {
            dao.replaceAll(
                listOf(gift),
                listOf(transaction(id = 7, categoryId = 99)),
                emptyList(),
                emptyList()
            )
        }

        assertTrue(result.exceptionOrNull() is SQLiteConstraintException)
        assertEquals(before, dao.snapshot())
    }

    @Test
    fun replaceAll_recurringFailure_rollsBackAll() = runBlocking {
        database.transactionDao().insert(transaction(id = 0, categoryId = 1))
        database.recurringTransactionDao().insert(recurring(id = 0, categoryId = 1))
        val before = dao.snapshot()

        // 마지막에 넣는 반복 거래가 없는 카테고리(99)를 가리켜, 거래까지 모두 넣은 뒤에 실패한다
        val result = runCatching {
            dao.replaceAll(
                listOf(gift),
                listOf(transaction(id = 7, categoryId = gift.id)),
                emptyList(),
                listOf(recurring(id = 3, categoryId = 99))
            )
        }

        assertTrue(result.exceptionOrNull() is SQLiteConstraintException)
        assertEquals(before, dao.snapshot())
        assertEquals(1, before.recurringTransactions.size)
    }

    @Test
    fun replaceAll_replacesPendingAndKeepsRecurringLink() = runBlocking {
        // 기존 대기는 지워지고, 새 대기는 파일의 반복 거래 id(3)를 그대로 가리킨다 (#187)
        val oldRecurring = database.recurringTransactionDao().insert(
            recurring(id = 0, categoryId = 1)
        )
        database.recurringTransactionDao().insertPending(
            listOf(RecurringPendingPaymentEntity(recurringId = oldRecurring, dueDate = dec31))
        )
        val pending = listOf(RecurringPendingPaymentEntity(recurringId = 3, dueDate = nov30))

        dao.replaceAll(
            listOf(gift),
            emptyList(),
            emptyList(),
            listOf(recurring(id = 3, categoryId = gift.id)),
            pending
        )

        val restored = dao.snapshot().recurringPendingPayments
        assertEquals(listOf(3L to nov30), restored.map { it.recurringId to it.dueDate })
    }

    @Test
    fun replaceAll_pendingFailure_rollsBackAll() = runBlocking {
        database.recurringTransactionDao().insert(recurring(id = 0, categoryId = 1))
        val before = dao.snapshot()

        // 마지막에 넣는 대기가 없는 반복 거래(99)를 가리켜, 반복 거래까지 넣은 뒤에 실패한다
        val result = runCatching {
            dao.replaceAll(
                listOf(gift),
                emptyList(),
                emptyList(),
                listOf(recurring(id = 3, categoryId = gift.id)),
                listOf(RecurringPendingPaymentEntity(recurringId = 99, dueDate = nov30))
            )
        }

        assertTrue(result.exceptionOrNull() is SQLiteConstraintException)
        assertEquals(before, dao.snapshot())
    }

    // 할부 (#307)

    private fun installment(id: Long) = InstallmentEntity(
        id = id,
        totalAmount = 20_000,
        months = 2,
        firstDate = nov30,
        createdAt = Instant.parse("2026-11-30T03:00:00Z")
    )

    private fun rounds(installmentId: Long, categoryId: Long) = (1..2).map { round ->
        transaction(id = 30L + round, categoryId = categoryId)
            .copy(installmentId = installmentId, installmentRound = round)
    }

    @Test
    fun replaceAll_replacesInstallmentsWithRounds() = runBlocking {
        database.installmentDao().add(installment(id = 4), rounds(4, categoryId = 1))
        val rounds = rounds(installmentId = 9, categoryId = gift.id)

        dao.replaceAll(
            categories = listOf(gift),
            transactions = rounds,
            budgets = emptyList(),
            recurringTransactions = emptyList(),
            installments = listOf(installment(id = 9))
        )

        val restored = dao.snapshot()
        assertEquals(listOf(installment(id = 9)), restored.installments)
        assertEquals(rounds, restored.transactions)
    }

    @Test
    fun replaceAll_unknownInstallment_rollsBackAll() = runBlocking {
        database.installmentDao().add(installment(id = 4), rounds(4, categoryId = 1))
        val before = dao.snapshot()

        // 회차가 넣지 않은 할부(99)를 가리켜 외래 키 위반이 난다
        val result = runCatching {
            dao.replaceAll(
                categories = listOf(gift),
                transactions = rounds(installmentId = 99, categoryId = gift.id),
                budgets = emptyList(),
                recurringTransactions = emptyList()
            )
        }

        assertTrue(result.exceptionOrNull() is SQLiteConstraintException)
        assertEquals(before, dao.snapshot())
        assertEquals(1, before.installments.size)
    }
}
