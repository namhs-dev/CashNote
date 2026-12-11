package com.namhs.cashnote.data.local.dao

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.namhs.cashnote.data.local.database.CashNoteDatabase
import com.namhs.cashnote.data.local.database.DefaultCategories
import com.namhs.cashnote.data.local.database.DefaultCategoryCallback
import com.namhs.cashnote.data.local.entity.RecurringTransactionEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.data.repository.RecurringTransactionRepositoryImpl
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecurringTransactionDaoTest {
    private lateinit var database: CashNoteDatabase
    private lateinit var dao: RecurringTransactionDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, CashNoteDatabase::class.java)
            .addCallback(DefaultCategoryCallback())
            .build()
        dao = database.recurringTransactionDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    /** 기본 카테고리 1(식비, 지출)을 쓰는 반복 거래 */
    private fun recurring(
        dayOfMonth: Int = 25,
        enabled: Boolean = true,
        lastRecordedDate: LocalDate? = null
    ) = RecurringTransactionEntity(
        name = "넷플릭스",
        amount = 17_000,
        type = TransactionType.EXPENSE,
        categoryId = 1,
        paymentMethod = PaymentMethod.CARD,
        dayOfMonth = dayOfMonth,
        startDate = LocalDate.of(2026, 1, 1),
        enabled = enabled,
        lastRecordedDate = lastRecordedDate
    )

    private fun transaction(date: LocalDate) = TransactionEntity(
        amount = 17_000,
        type = TransactionType.EXPENSE,
        categoryId = 1,
        memo = "넷플릭스",
        date = date,
        createdAt = Instant.parse("2026-12-11T03:00:00Z"),
        paymentMethod = PaymentMethod.CARD
    )

    private val nov25 = LocalDate.of(2026, 11, 25)
    private val dec25 = LocalDate.of(2026, 12, 25)

    @Test
    fun observeAll_ordersByDayOfMonthThenId() = runBlocking {
        val late = dao.insert(recurring(dayOfMonth = 25))
        val early = dao.insert(recurring(dayOfMonth = 5))
        val lateSameDay = dao.insert(recurring(dayOfMonth = 25))

        assertEquals(listOf(early, late, lateSameDay), dao.observeAll().first().map { it.id })
    }

    @Test
    fun getEnabled_excludesDisabled() = runBlocking {
        val on = dao.insert(recurring())
        dao.insert(recurring(enabled = false))

        assertEquals(listOf(on), dao.getEnabled().map { it.id })
    }

    @Test
    fun updateDetails_keepsEnabledAndLastRecorded() = runBlocking {
        val id = dao.insert(recurring(enabled = false, lastRecordedDate = nov25))

        dao.updateDetails(
            id = id,
            name = "월세",
            amount = 500_000,
            type = TransactionType.EXPENSE,
            categoryId = 2,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            dayOfMonth = 1,
            startDate = LocalDate.of(2026, 12, 1),
            amountVaries = true
        )

        val updated = dao.getById(id)!!
        assertEquals(true, updated.amountVaries)
        assertEquals("월세", updated.name)
        assertEquals(500_000L, updated.amount)
        assertEquals(2L, updated.categoryId)
        assertEquals(PaymentMethod.BANK_TRANSFER, updated.paymentMethod)
        assertEquals(1, updated.dayOfMonth)
        assertEquals(LocalDate.of(2026, 12, 1), updated.startDate)
        assertEquals(false, updated.enabled)
        assertEquals(nov25, updated.lastRecordedDate)
    }

    @Test
    fun skipThrough_onlyMovesForward() = runBlocking {
        val id = dao.insert(recurring())

        dao.skipThrough(id, nov25)
        assertEquals(nov25, dao.getById(id)?.lastRecordedDate)

        dao.skipThrough(id, LocalDate.of(2026, 10, 25))
        assertEquals(nov25, dao.getById(id)?.lastRecordedDate)

        dao.skipThrough(id, dec25)
        assertEquals(dec25, dao.getById(id)?.lastRecordedDate)
    }

    @Test
    fun record_insertsTransactionsAndAdvancesLastRecorded() = runBlocking {
        val id = dao.insert(recurring())

        val ids = dao.record(id, null, dec25, listOf(transaction(nov25), transaction(dec25)))

        assertEquals(2, ids.size)
        assertEquals(dec25, dao.getById(id)?.lastRecordedDate)
        assertEquals(nov25, database.transactionDao().getById(ids[0])?.date)
        assertEquals(dec25, database.transactionDao().getById(ids[1])?.date)
    }

    @Test
    fun record_staleExpected_insertsNothing() = runBlocking {
        val id = dao.insert(recurring())
        dao.record(id, null, nov25, listOf(transaction(nov25)))

        // 다른 실행이 먼저 11월을 기록했으므로, null을 보고 계산한 두 번째 실행은 아무것도 넣지 않는다
        val second = dao.record(id, null, nov25, listOf(transaction(nov25)))

        assertTrue(second.isEmpty())
        assertEquals(nov25, dao.getById(id)?.lastRecordedDate)
        assertEquals(1, database.transactionDao().countByCategory(1))
    }

    @Test
    fun record_disabled_insertsNothing() = runBlocking {
        val id = dao.insert(recurring(enabled = false))

        val ids = dao.record(id, null, dec25, listOf(transaction(dec25)))

        assertTrue(ids.isEmpty())
        assertNull(dao.getById(id)?.lastRecordedDate)
        assertEquals(0, database.transactionDao().countByCategory(1))
    }

    @Test
    fun markProcessed_advancesWithoutTransactions_onlyOnce() = runBlocking {
        val repository = RecurringTransactionRepositoryImpl(dao)
        val id = dao.insert(recurring(lastRecordedDate = nov25).copy(amountVaries = true))
        val stale = repository.get(id)!!

        assertTrue(repository.markProcessed(stale, listOf(dec25)))
        // 같은 옛 값으로 다시 처리하려 하면 다른 실행이 먼저 처리한 것이라 거절된다
        assertFalse(repository.markProcessed(stale, listOf(dec25)))

        assertEquals(dec25, dao.getById(id)?.lastRecordedDate)
        assertEquals(0, database.transactionDao().countByCategory(1))
    }

    @Test
    fun markProcessed_disabled_returnsFalse() = runBlocking {
        val repository = RecurringTransactionRepositoryImpl(dao)
        val id = dao.insert(recurring(enabled = false).copy(amountVaries = true))

        assertFalse(repository.markProcessed(repository.get(id)!!, listOf(dec25)))
        assertNull(dao.getById(id)?.lastRecordedDate)
    }

    @Test
    fun deleteCategory_usedByRecurring_isRestricted() = runBlocking {
        dao.insert(recurring())
        val food = DefaultCategories.all.first { it.id == 1L }

        val result = runCatching { database.categoryDao().delete(food) }

        assertTrue(result.exceptionOrNull() is SQLiteConstraintException)
        assertEquals(1, dao.countByCategory(1))
    }

    @Test
    fun deleteRecurring_keepsRecordedTransactions() = runBlocking {
        val id = dao.insert(recurring())
        val recorded = dao.record(id, null, dec25, listOf(transaction(dec25))).single()

        dao.delete(dao.getById(id)!!)

        assertNull(dao.getById(id))
        assertNotNull(database.transactionDao().getById(recorded))
    }
}
