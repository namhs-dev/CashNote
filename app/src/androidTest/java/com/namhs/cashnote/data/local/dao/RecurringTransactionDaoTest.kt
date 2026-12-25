package com.namhs.cashnote.data.local.dao

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.namhs.cashnote.data.local.database.CashNoteDatabase
import com.namhs.cashnote.data.local.database.DefaultCategories
import com.namhs.cashnote.data.local.database.DefaultCategoryCallback
import com.namhs.cashnote.data.local.entity.RecurringPendingPaymentEntity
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

    /** 입력 대기 행을 (반복 거래 id, 결제일)로 결제일 순서대로 읽는다 */
    private fun pendingRows(): List<Pair<Long, LocalDate>> = database.openHelper.readableDatabase
        .query("SELECT recurring_id, due_date FROM recurring_pending_payments ORDER BY due_date")
        .use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursor.getLong(0) to LocalDate.ofEpochDay(cursor.getLong(1)))
                }
            }
        }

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
        assertEquals(nov25, database.transactionDao().getById(ids[0])?.transaction?.date)
        assertEquals(dec25, database.transactionDao().getById(ids[1])?.transaction?.date)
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
        // 두 번째 처리는 거절됐으므로 대기도 하나뿐이다 (#187)
        assertEquals(listOf(id to dec25), pendingRows())
    }

    @Test
    fun markProcessed_missedMonths_leavesPendingPerDueDate() = runBlocking {
        val repository = RecurringTransactionRepositoryImpl(dao)
        val id = dao.insert(recurring().copy(amountVaries = true))

        assertTrue(repository.markProcessed(repository.get(id)!!, listOf(dec25, nov25)))

        assertEquals(dec25, dao.getById(id)?.lastRecordedDate)
        assertEquals(listOf(id to nov25, id to dec25), pendingRows())
    }

    @Test
    fun markProcessed_disabled_returnsFalse() = runBlocking {
        val repository = RecurringTransactionRepositoryImpl(dao)
        val id = dao.insert(recurring(enabled = false).copy(amountVaries = true))

        assertFalse(repository.markProcessed(repository.get(id)!!, listOf(dec25)))
        assertNull(dao.getById(id)?.lastRecordedDate)
        assertTrue(pendingRows().isEmpty())
    }

    @Test
    fun insertPending_sameDueDate_isIgnored() = runBlocking {
        val id = dao.insert(recurring().copy(amountVaries = true))

        dao.insertPending(listOf(RecurringPendingPaymentEntity(recurringId = id, dueDate = dec25)))
        dao.insertPending(listOf(RecurringPendingPaymentEntity(recurringId = id, dueDate = dec25)))

        assertEquals(listOf(id to dec25), pendingRows())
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

    // 입력 대기 해소 (#187)

    /** 금액 변동 반복 거래를 넣고 11·12월 25일 결제를 대기로 남긴다. 반복 거래 id를 반환한다 */
    private suspend fun insertWithPending(): Long {
        val id = dao.insert(recurring().copy(amountVaries = true))
        dao.insertPending(
            listOf(
                RecurringPendingPaymentEntity(recurringId = id, dueDate = nov25),
                RecurringPendingPaymentEntity(recurringId = id, dueDate = dec25)
            )
        )
        return id
    }

    @Test
    fun recordPending_insertsTransactionAndRemovesThatPending() = runBlocking {
        val id = insertWithPending()

        val transactionId = dao.recordPending(transaction(nov25), id, nov25)

        assertEquals(nov25, database.transactionDao().getById(transactionId)?.transaction?.date)
        assertEquals(listOf(id to dec25), pendingRows())
    }

    @Test
    fun recordPending_withoutPending_stillInsertsTransaction() = runBlocking {
        val id = insertWithPending()
        assertEquals(1, dao.deletePending(id, nov25))

        val transactionId = dao.recordPending(transaction(nov25), id, nov25)

        assertNotNull(database.transactionDao().getById(transactionId))
        assertEquals(listOf(id to dec25), pendingRows())
    }

    @Test
    fun deleteRecurring_cascadesPending() = runBlocking {
        val id = insertWithPending()

        dao.delete(dao.getById(id)!!)

        assertTrue(pendingRows().isEmpty())
    }

    @Test
    fun disableOrFixedAmount_keepsPending() = runBlocking {
        val id = insertWithPending()
        val repository = RecurringTransactionRepositoryImpl(dao)

        repository.setEnabled(id, false)
        repository.update(repository.get(id)!!.copy(amountVaries = false))

        assertEquals(listOf(id to nov25, id to dec25), pendingRows())
    }

    @Test
    fun observePending_ordersByDueDateWithRecurring() = runBlocking {
        val gas = insertWithPending()
        val power = dao.insert(recurring(dayOfMonth = 1).copy(name = "전기세", amountVaries = true))
        val nov1 = LocalDate.of(2026, 11, 1)
        dao.insertPending(
            listOf(
                RecurringPendingPaymentEntity(recurringId = power, dueDate = dec25),
                RecurringPendingPaymentEntity(recurringId = power, dueDate = nov1)
            )
        )

        val pending = RecurringTransactionRepositoryImpl(dao).observePendingPayments().first()

        // 결제일이 오래된 순, 같은 날이면 먼저 등록한 반복 거래 순
        assertEquals(
            listOf(power to nov1, gas to nov25, gas to dec25, power to dec25),
            pending.map { it.recurring.id to it.dueDate }
        )
        assertEquals("전기세", pending.first().recurring.name)
        assertEquals(4, dao.observePendingCount().first())
    }

    @Test
    fun observePendingCount_followsRecordAndDelete() = runBlocking {
        val id = insertWithPending()
        assertEquals(2, dao.observePendingCount().first())

        dao.recordPending(transaction(nov25), id, nov25)
        assertEquals(1, dao.observePendingCount().first())

        dao.delete(dao.getById(id)!!)
        assertEquals(0, dao.observePendingCount().first())
    }

    @Test
    fun restorePending_reinsertsOnceAndIgnoresDeletedRecurring() = runBlocking {
        val id = insertWithPending()
        dao.deletePending(id, nov25)

        dao.restorePending(id, nov25)
        // 이미 있으면 그대로 하나다
        dao.restorePending(id, nov25)
        assertEquals(listOf(id to nov25, id to dec25), pendingRows())

        // 반복 거래가 지워졌으면 외래 키 오류 없이 아무것도 넣지 않는다
        dao.delete(dao.getById(id)!!)
        dao.restorePending(id, nov25)
        assertTrue(pendingRows().isEmpty())
    }

    @Test
    fun latestPendingId_growsAndIsNotReused() = runBlocking {
        assertNull(dao.observeLatestPendingId().first())
        val id = insertWithPending()
        val latest = dao.observeLatestPendingId().first()!!

        // 가장 최근 대기를 지우고 다시 넣어도 이전보다 큰 id를 받는다(AUTOINCREMENT)
        dao.deletePending(id, dec25)
        dao.restorePending(id, dec25)

        assertTrue(dao.observeLatestPendingId().first()!! > latest)
    }

    @Test
    fun countPending_countsOnlyThatRecurring() = runBlocking {
        val gas = insertWithPending()
        val power = dao.insert(recurring().copy(name = "전기세", amountVaries = true))
        dao.insertPending(
            listOf(RecurringPendingPaymentEntity(recurringId = power, dueDate = dec25))
        )

        assertEquals(2, dao.countPending(gas))
        assertEquals(1, dao.countPending(power))
        assertEquals(0, dao.countPending(99))
    }

    @Test
    fun insertPending_unknownRecurring_isRejected() = runBlocking {
        // IGNORE는 유니크 충돌에만 적용되고, 없는 반복 거래를 가리키는 외래 키 위반은 그대로 실패한다
        val orphan = RecurringPendingPaymentEntity(recurringId = 99, dueDate = dec25)
        val result = runCatching { dao.insertPending(listOf(orphan)) }

        assertTrue(result.exceptionOrNull() is SQLiteConstraintException)
        assertTrue(pendingRows().isEmpty())
    }
}
