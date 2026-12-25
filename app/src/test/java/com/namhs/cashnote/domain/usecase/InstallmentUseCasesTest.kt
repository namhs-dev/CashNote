package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.Installment
import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.model.withRounds
import com.namhs.cashnote.testing.FakeInstallmentRepository
import com.namhs.cashnote.testing.FakeTransactionRepository
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallmentUseCasesTest {
    private val plain = Transaction(
        id = 7,
        amount = 600_000,
        type = TransactionType.EXPENSE,
        categoryId = 1,
        date = LocalDate.of(2026, 12, 25),
        createdAt = Instant.parse("2026-12-25T03:00:00Z"),
        paymentMethod = PaymentMethod.CARD
    )
    private val transactions = FakeTransactionRepository(listOf(plain))
    private val repository = FakeInstallmentRepository(transactions = transactions)

    private val get = GetInstallmentUseCase(repository)
    private val add = AddInstallmentUseCase(repository)
    private val update = UpdateInstallmentUseCase(repository)
    private val delete = DeleteInstallmentUseCase(repository)
    private val toInstallment = ConvertTransactionToInstallmentUseCase(repository)
    private val toTransaction = ConvertInstallmentToTransactionUseCase(repository)

    @Test
    fun add_thenGet_returnsWholeInstallment() = runBlocking {
        val id = add(installment(300_000, 300_000))

        val saved = get(id)!!
        assertEquals(id, saved.installment.id)
        assertEquals(listOf(300_000L, 300_000L), saved.rounds.map { it.amount })
        assertNull(get(id + 1))
    }

    @Test
    fun update_replacesAllRounds() = runBlocking {
        val id = add(installment(300_000, 300_000))

        assertTrue(update(installment(200_000, 200_000, 200_000, id = id)))

        assertEquals(3, get(id)!!.rounds.size)
    }

    @Test
    fun update_deletedInstallment_returnsFalse() = runBlocking {
        assertFalse(update(installment(300_000, 300_000, id = 99)))
        assertNull(get(99))
    }

    @Test
    fun delete_thenAddAgain_restores() = runBlocking {
        val id = add(installment(300_000, 300_000))
        val before = get(id)!!

        delete(id)
        assertNull(get(id))

        add(before)
        assertEquals(before, get(id))
    }

    @Test
    fun convertToInstallment_removesTransaction() = runBlocking {
        val id = toInstallment(plain.id, installment(300_000, 300_000))!!

        assertNull(transactions.getTransaction(plain.id))
        assertEquals(2, get(id)!!.rounds.size)
        // 이미 바뀐 거래면 또 만들지 않는다
        assertNull(toInstallment(plain.id, installment(300_000, 300_000)))
    }

    @Test
    fun convertToTransaction_savesAsNewPlainTransaction() = runBlocking {
        val id = add(installment(300_000, 300_000))
        // 회차를 열어 고친 거래에는 회차의 id와 할부 정보가 남아 있다
        val opened = get(id)!!.rounds.first().copy(id = 42, amount = 600_000)

        val transactionId = toTransaction(id, opened)!!

        assertNull(get(id))
        assertEquals(0L, transactions.added.single().id)
        val saved = transactions.getTransaction(transactionId)!!
        assertEquals(600_000L, saved.amount)
        assertNull(saved.installment)
        assertNull(toTransaction(id, opened))
    }

    private fun installment(vararg amounts: Long, id: Long = 0): InstallmentWithRounds =
        Installment(
            id = id,
            totalAmount = amounts.sum(),
            months = amounts.size,
            firstDate = plain.date,
            createdAt = plain.createdAt
        ).withRounds(amounts.toList(), categoryId = 1)
}
