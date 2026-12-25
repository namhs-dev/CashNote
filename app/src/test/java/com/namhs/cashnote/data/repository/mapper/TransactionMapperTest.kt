package com.namhs.cashnote.data.repository.mapper

import com.namhs.cashnote.data.local.dao.TransactionWithInstallmentMonths
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.domain.model.ForeignAmount
import com.namhs.cashnote.domain.model.InstallmentRound
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransactionMapperTest {
    // 필드가 뒤바뀌면 잡히도록 모든 값을 서로 다르게 둔다.
    private val entity = TransactionEntity(
        id = 7,
        amount = 12_500,
        type = TransactionType.EXPENSE,
        categoryId = 3,
        memo = "점심",
        date = LocalDate.of(2026, 11, 9),
        createdAt = Instant.parse("2026-11-09T03:15:30.123Z"),
        // 기본값(OTHER)이 아닌 값을 둬야 변환에서 빠뜨렸을 때 잡힌다
        paymentMethod = PaymentMethod.CARD
    )

    private val domain = Transaction(
        id = 7,
        amount = 12_500,
        type = TransactionType.EXPENSE,
        categoryId = 3,
        memo = "점심",
        date = LocalDate.of(2026, 11, 9),
        createdAt = Instant.parse("2026-11-09T03:15:30.123Z"),
        paymentMethod = PaymentMethod.CARD
    )

    @Test
    fun paymentMethod_roundTripsEveryValue() {
        PaymentMethod.entries.forEach { method ->
            val restored = domain.copy(paymentMethod = method).toEntity().toDomain()

            assertEquals(method, restored.paymentMethod)
        }
    }

    @Test
    fun toDomain_mapsAllFields() {
        assertEquals(domain, entity.toDomain())
    }

    @Test
    fun toEntity_mapsAllFields() {
        assertEquals(entity, domain.toEntity())
    }

    @Test
    fun domain_roundTrip() {
        assertEquals(domain, domain.toEntity().toDomain())
    }

    @Test
    fun toEntity_keepsZeroIdForNewTransaction() {
        // id 0은 Room autoGenerate에서 새 행으로 처리된다
        val newTransaction = domain.copy(id = 0)

        assertEquals(0L, newTransaction.toEntity().id)
    }

    // 외화 거래

    private val usd = ForeignAmount("USD", BigDecimal("12.50"), BigDecimal("1450.5"))

    @Test
    fun krwTransaction_hasNoForeignColumns() {
        val converted = domain.toEntity()

        assertNull(converted.currencyCode)
        assertNull(converted.foreignAmount)
        assertNull(converted.appliedRate)
    }

    @Test
    fun foreignTransaction_roundTrip() {
        val foreignTransaction = domain.copy(amount = 18_131, foreign = usd)

        val converted = foreignTransaction.toEntity()

        assertEquals("USD", converted.currencyCode)
        assertEquals(BigDecimal("12.50"), converted.foreignAmount)
        assertEquals(BigDecimal("1450.5"), converted.appliedRate)
        assertEquals(foreignTransaction, converted.toDomain())
    }

    @Test
    fun partialForeignColumns_treatedAsKrw() {
        val partial = entity.copy(currencyCode = "USD", foreignAmount = null, appliedRate = null)

        assertNull(partial.toDomain().foreign)
    }

    // 할부 회차 (#307)

    @Test
    fun installmentRound_roundTrip() {
        val round = InstallmentRound(installmentId = 5, round = 2, months = 3)
        val second = domain.copy(installment = round)

        val converted = second.toEntity()

        assertEquals(5L, converted.installmentId)
        assertEquals(2, converted.installmentRound)
        assertEquals(second, TransactionWithInstallmentMonths(converted, 3).toDomain())
    }

    @Test
    fun transactionWithoutInstallment_hasNoInstallmentColumns() {
        val converted = domain.toEntity()

        assertNull(converted.installmentId)
        assertNull(converted.installmentRound)
        assertNull(TransactionWithInstallmentMonths(converted, null).toDomain().installment)
    }
}
