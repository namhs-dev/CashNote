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
import com.namhs.cashnote.data.local.entity.TransactionEntity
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

    @Test
    fun snapshot_readsAllRowsInIdOrder() = runBlocking {
        val snapshot = dao.snapshot()

        assertEquals(DefaultCategories.all.sortedBy { it.id }, snapshot.categories)
        assertTrue(snapshot.transactions.isEmpty())
        assertTrue(snapshot.budgets.isEmpty())
    }

    @Test
    fun replaceAll_replacesEverything() = runBlocking {
        database.transactionDao().insert(transaction(id = 0, categoryId = 1))
        val budgets = listOf(BudgetEntity(YearMonth.of(2026, 12), 500_000))

        val transactions = listOf(transaction(id = 7, categoryId = gift.id))

        dao.replaceAll(listOf(gift), transactions, budgets)

        assertEquals(BackupSnapshot(listOf(gift), transactions, budgets), dao.snapshot())
    }

    @Test
    fun replaceAll_failure_rollsBackAll() = runBlocking {
        database.transactionDao().insert(transaction(id = 0, categoryId = 1))
        val before = dao.snapshot()

        // 거래가 넣지 않은 카테고리(99)를 가리켜 외래 키 위반이 난다. 지우기는 이미 끝난 뒤다
        val result = runCatching {
            dao.replaceAll(listOf(gift), listOf(transaction(id = 7, categoryId = 99)), emptyList())
        }

        assertTrue(result.exceptionOrNull() is SQLiteConstraintException)
        assertEquals(before, dao.snapshot())
    }
}
