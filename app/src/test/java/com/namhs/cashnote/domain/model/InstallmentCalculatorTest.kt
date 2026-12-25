package com.namhs.cashnote.domain.model

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallmentCalculatorTest {
    // 무이자

    @Test
    fun interestFree_divisible_splitsEvenly() {
        assertEquals(listOf(300_000L, 300_000L, 300_000L), amounts(900_000, 3))
    }

    @Test
    fun interestFree_notDivisible_addsRemainderToFirstRound() {
        assertEquals(listOf(333_334L, 333_333L, 333_333L), amounts(1_000_000, 3))
        // 끝전이 1원보다 커도 모두 1회차에 더한다
        assertEquals(listOf(16L, 14L, 14L, 14L, 14L, 14L, 14L), amounts(100, 7))
    }

    // 유이자

    @Test
    fun interest_isChargedOnRemainingPrincipal() {
        val payments = InstallmentCalculator.payments(1_000_000, 3, BigDecimal("15"))

        assertEquals(listOf(333_334L, 333_333L, 333_333L), payments.map { it.principal })
        // 1,000,000 / 666,666 / 333,333 × 15% ÷ 12, 원 미만 버림
        assertEquals(listOf(12_500L, 8_333L, 4_166L), payments.map { it.interest })
        assertEquals(listOf(345_834L, 341_666L, 337_499L), payments.map { it.amount })
    }

    @Test
    fun interest_acceptsDecimalRate() {
        val payments = InstallmentCalculator.payments(900_000, 3, BigDecimal("19.9"))

        assertEquals(listOf(14_925L, 9_950L, 4_975L), payments.map { it.interest })
    }

    @Test
    fun interest_zeroRate_isSameAsInterestFree() {
        assertEquals(amounts(1_000_000, 3), amounts(1_000_000, 3, BigDecimal.ZERO))
    }

    @Test
    fun principal_alwaysSumsToTotal() {
        val totals = listOf(60L, 12_345L, 1_000_000L, 999_999_999_999L)
        totals.forEach { total ->
            for (months in InstallmentCalculator.MIN_MONTHS..InstallmentCalculator.MAX_MONTHS) {
                val payments = InstallmentCalculator.payments(total, months, BigDecimal("19.9"))

                assertEquals(months, payments.size)
                assertEquals(total, payments.sumOf { it.principal })
                assertTrue(payments.all { it.principal > 0 && it.interest >= 0 })
            }
        }
    }

    // 잘못된 입력

    @Test
    fun canSplit_checksMonthsAndMinimumAmount() {
        assertFalse(InstallmentCalculator.canSplit(1_000, 1))
        assertTrue(InstallmentCalculator.canSplit(1_000, 2))
        assertTrue(InstallmentCalculator.canSplit(1_000, 60))
        assertFalse(InstallmentCalculator.canSplit(1_000, 61))
        // 회차 금액이 0원이 되면 나눌 수 없다
        assertFalse(InstallmentCalculator.canSplit(2, 3))
        assertTrue(InstallmentCalculator.canSplit(3, 3))
    }

    @Test
    fun payments_rejectsInvalidInput() {
        assertThrows(IllegalArgumentException::class.java) { amounts(2, 3) }
        assertThrows(IllegalArgumentException::class.java) { amounts(1_000, 61) }
        assertThrows(IllegalArgumentException::class.java) {
            amounts(1_000, 3, BigDecimal("-1"))
        }
    }

    @Test
    fun isValidInterestRate_acceptsAboveZeroUpTo20() {
        assertFalse(InstallmentCalculator.isValidInterestRate(BigDecimal("0")))
        assertTrue(InstallmentCalculator.isValidInterestRate(BigDecimal("0.01")))
        assertTrue(InstallmentCalculator.isValidInterestRate(BigDecimal("20.00")))
        assertFalse(InstallmentCalculator.isValidInterestRate(BigDecimal("20.01")))
    }

    // 날짜

    @Test
    fun roundDate_missingDay_usesLastDayOfMonth() {
        val bought = LocalDate.of(2027, 1, 31)

        assertEquals(
            listOf(
                LocalDate.of(2027, 1, 31),
                LocalDate.of(2027, 2, 28),
                // 2월에 줄어든 날짜가 이어지지 않고 산 날로 돌아온다
                LocalDate.of(2027, 3, 31),
                LocalDate.of(2027, 4, 30)
            ),
            (1..4).map { InstallmentCalculator.roundDate(bought, it) }
        )
    }

    @Test
    fun roundDate_leapYearAndYearEnd() {
        assertEquals(
            LocalDate.of(2028, 2, 29),
            InstallmentCalculator.roundDate(LocalDate.of(2027, 12, 31), 3)
        )
    }

    // 회차 거래 만들기

    private val installment = Installment(
        id = 5,
        totalAmount = 1_000_000,
        months = 3,
        firstDate = LocalDate.of(2026, 12, 25),
        createdAt = Instant.parse("2026-12-25T03:00:00Z")
    )

    @Test
    fun withRounds_createsCardExpensePerMonth() {
        // 사용자가 고친 금액을 그대로 쓴다
        val rounds = installment
            .withRounds(listOf(340_000, 335_000, 334_000), categoryId = 3, memo = "노트북")
            .rounds

        assertEquals(listOf(340_000L, 335_000L, 334_000L), rounds.map { it.amount })
        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 25),
                LocalDate.of(2027, 1, 25),
                LocalDate.of(2027, 2, 25)
            ),
            rounds.map { it.date }
        )
        assertEquals(
            (1..3).map { InstallmentRound(installmentId = 5, round = it, months = 3) },
            rounds.map { it.installment }
        )
        rounds.forEach {
            assertEquals(TransactionType.EXPENSE, it.type)
            assertEquals(PaymentMethod.CARD, it.paymentMethod)
            assertEquals(3L, it.categoryId)
            assertEquals("노트북", it.memo)
            assertEquals(installment.createdAt, it.createdAt)
        }
    }

    @Test
    fun withRounds_rejectsWrongAmounts() {
        assertThrows(IllegalArgumentException::class.java) {
            installment.withRounds(listOf(500_000, 500_000), categoryId = 3)
        }
        assertThrows(IllegalArgumentException::class.java) {
            installment.withRounds(listOf(500_000, 500_000, 0), categoryId = 3)
        }
    }

    private fun amounts(total: Long, months: Int, rate: BigDecimal? = null): List<Long> =
        InstallmentCalculator.payments(total, months, rate).map { it.amount }
}
