package com.namhs.cashnote.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.namhs.cashnote.data.local.database.CashNoteDatabase
import com.namhs.cashnote.data.local.database.DefaultCategoryCallback
import com.namhs.cashnote.domain.model.Installment
import com.namhs.cashnote.domain.model.InstallmentRound
import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** 실제 Room DB로 할부 전체 단위의 저장·교체·삭제를 확인한다 (#307) */
@RunWith(AndroidJUnit4::class)
class InstallmentRepositoryImplTest {
    private lateinit var database: CashNoteDatabase
    private lateinit var repository: InstallmentRepositoryImpl
    private lateinit var transactions: TransactionRepositoryImpl

    private val december = YearMonth.of(2026, 12)

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, CashNoteDatabase::class.java)
            .addCallback(DefaultCategoryCallback())
            .build()
        repository = InstallmentRepositoryImpl(database.installmentDao())
        transactions = TransactionRepositoryImpl(database.transactionDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun add_countsOnlyThatMonthsRound() = runBlocking {
        val id = repository.add(installment(333_334, 333_333, 333_333))

        assertEquals(333_334L, expenseOf(december))
        assertEquals(333_333L, expenseOf(december.plusMonths(1)))
        assertEquals(333_333L, expenseOf(december.plusMonths(2)))
        assertEquals(0L, expenseOf(december.plusMonths(3)))
        // 목록의 거래에 회차와 개월 수가 붙는다
        assertEquals(
            InstallmentRound(installmentId = id, round = 2, months = 3),
            transactions.observeTransactions(december.plusMonths(1)).first().single().installment
        )
    }

    @Test
    fun getInstallment_returnsInstallmentAndRoundsInOrder() = runBlocking {
        val original = installment(340_000, 337_000, 333_000, rate = BigDecimal("12.50"))

        val id = repository.add(original)
        val saved = repository.getInstallment(id)!!

        assertEquals(original.installment.copy(id = id), saved.installment)
        assertEquals(listOf(340_000L, 337_000L, 333_000L), saved.rounds.map { it.amount })
        assertEquals(listOf(1, 2, 3), saved.rounds.map { it.installment?.round })
        assertNull(repository.getInstallment(id + 1))
    }

    @Test
    fun replace_changesOnlyThatInstallment() = runBlocking {
        val id = repository.add(installment(300_000, 300_000, 300_000))
        val other = repository.add(installment(50_000, 50_000))
        val plain = transactions.add(transaction(1_000))

        val replaced = repository.replace(installment(450_000, 450_000, id = id))

        assertTrue(replaced)
        val saved = repository.getInstallment(id)!!
        assertEquals(2, saved.installment.months)
        assertEquals(listOf(450_000L, 450_000L), saved.rounds.map { it.amount })
        assertEquals(0L, expenseOf(december.plusMonths(2)))
        assertEquals(2, repository.getInstallment(other)!!.rounds.size)
        assertNotNull(transactions.getTransaction(plain))
    }

    @Test
    fun replace_deletedInstallment_insertsNothing() = runBlocking {
        val id = repository.add(installment(300_000, 300_000))
        repository.delete(id)

        assertFalse(repository.replace(installment(450_000, 450_000, id = id)))
        assertFalse(transactions.hasAny())
    }

    @Test
    fun replace_failure_keepsPreviousRounds() = runBlocking {
        val id = repository.add(installment(300_000, 300_000))
        val broken = installment(100_000, 100_000, id = id).let { value ->
            value.copy(rounds = value.rounds.map { it.copy(categoryId = 999) })
        }

        // 없는 카테고리라 외래 키 오류가 나고, 지운 회차까지 되돌아온다
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { repository.replace(broken) }
        }

        assertEquals(
            listOf(300_000L, 300_000L),
            repository.getInstallment(id)!!.rounds.map { it.amount }
        )
    }

    @Test
    fun delete_removesAllRoundsAndKeepsOthers() = runBlocking {
        val id = repository.add(installment(300_000, 300_000))
        val plain = transactions.add(transaction(1_000))

        repository.delete(id)

        assertNull(repository.getInstallment(id))
        assertEquals(1_000L, expenseOf(december))
        assertEquals(0L, expenseOf(december.plusMonths(1)))
        assertNotNull(transactions.getTransaction(plain))
    }

    @Test
    fun add_deletedInstallmentAgain_restoresSameContent() = runBlocking {
        val id = repository.add(installment(300_000, 300_000))
        val before = repository.getInstallment(id)!!
        repository.delete(id)

        // 삭제 실행 취소: 할부와 회차의 id까지 그대로 돌아온다
        repository.add(before)

        assertEquals(before, repository.getInstallment(id))
    }

    @Test
    fun replaceTransactionWithInstallment_movesTransaction() = runBlocking {
        val plain = transactions.add(transaction(600_000))

        val id = repository.replaceTransactionWithInstallment(plain, installment(300_000, 300_000))

        assertNotNull(id)
        assertNull(transactions.getTransaction(plain))
        assertEquals(300_000L, expenseOf(december))
        // 이미 지워진 거래면 할부를 또 만들지 않는다
        assertNull(
            repository.replaceTransactionWithInstallment(plain, installment(300_000, 300_000))
        )
        assertEquals(300_000L, expenseOf(december))
    }

    @Test
    fun replaceInstallmentWithTransaction_movesWholeInstallment() = runBlocking {
        val id = repository.add(installment(300_000, 300_000))
        // 회차를 열어 고친 거래에는 지울 할부 정보가 남아 있다
        val opened = repository.getInstallment(id)!!.rounds.first().copy(id = 0, amount = 600_000)

        val transactionId = repository.replaceInstallmentWithTransaction(id, opened)!!

        assertNull(repository.getInstallment(id))
        assertNull(transactions.getTransaction(transactionId)!!.installment)
        assertEquals(600_000L, expenseOf(december))
        assertEquals(0L, expenseOf(december.plusMonths(1)))
        assertNull(repository.replaceInstallmentWithTransaction(id, opened))
        assertEquals(600_000L, expenseOf(december))
    }

    private suspend fun expenseOf(month: YearMonth): Long =
        transactions.observeMonthlySummary(month).first().expense

    private fun installment(vararg amounts: Long, id: Long = 0, rate: BigDecimal? = null) =
        InstallmentWithRounds(
            installment = Installment(
                id = id,
                totalAmount = amounts.sum(),
                months = amounts.size,
                interestRate = rate,
                firstDate = LocalDate.of(2026, 12, 25),
                createdAt = Instant.parse("2026-12-25T03:00:00Z")
            ),
            rounds = amounts.mapIndexed { index, amount ->
                transaction(amount, LocalDate.of(2026, 12, 25).plusMonths(index.toLong()))
            }
        )

    private fun transaction(amount: Long, date: LocalDate = LocalDate.of(2026, 12, 25)) =
        Transaction(
            amount = amount,
            type = TransactionType.EXPENSE,
            categoryId = 1,
            date = date,
            createdAt = Instant.parse("2026-12-25T03:00:00Z"),
            paymentMethod = PaymentMethod.CARD
        )
}
