package com.namhs.cashnote.data.repository.mapper

import com.namhs.cashnote.domain.model.Installment
import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InstallmentMapperTest {
    private val createdAt = Instant.parse("2026-12-25T03:15:30.123Z")

    private val installment = Installment(
        id = 5,
        totalAmount = 1_000_000,
        months = 3,
        interestRate = BigDecimal("12.50"),
        firstDate = LocalDate.of(2026, 12, 25),
        createdAt = createdAt
    )

    @Test
    fun installment_roundTrip() {
        assertEquals(installment, installment.toEntity().toDomain())
    }

    @Test
    fun interestFreeInstallment_keepsNullRate() {
        val interestFree = installment.copy(interestRate = null)

        assertNull(interestFree.toEntity().interestRate)
        assertEquals(interestFree, interestFree.toEntity().toDomain())
    }

    @Test
    fun toRoundEntities_numbersRoundsInOrder() {
        val rounds = listOf(333_334L, 333_333L, 333_333L).mapIndexed { index, amount ->
            Transaction(
                amount = amount,
                type = TransactionType.EXPENSE,
                categoryId = 1,
                date = installment.firstDate.plusMonths(index.toLong()),
                createdAt = createdAt
            )
        }

        val entities = InstallmentWithRounds(installment, rounds).toRoundEntities()

        assertEquals(listOf(1, 2, 3), entities.map { it.installmentRound })
        assertEquals(listOf(5L, 5L, 5L), entities.map { it.installmentId })
        assertEquals(listOf(333_334L, 333_333L, 333_333L), entities.map { it.amount })
    }
}
