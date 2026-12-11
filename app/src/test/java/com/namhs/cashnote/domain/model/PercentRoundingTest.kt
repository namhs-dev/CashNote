package com.namhs.cashnote.domain.model

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PercentRoundingTest {
    private fun percents(vararg amounts: Long) = PercentRounding.largestRemainder(amounts.toList())

    @Test
    fun sixtyTwoPointFiveAndThirtySevenPointFive_sumTo100() {
        // 각각 반올림하면 63 + 38 = 101. 나머지가 같아 앞(금액이 큰) 항목이 1을 받는다
        assertEquals(listOf(63, 37), percents(5_000, 3_000))
    }

    @Test
    fun threeEqualThirds_are34_33_33() {
        assertEquals(listOf(34, 33, 33), percents(10_000, 10_000, 10_000))
    }

    @Test
    fun singleItem_is100() {
        assertEquals(listOf(100), percents(12_345))
    }

    @Test
    fun zeroItem_staysZero() {
        assertEquals(listOf(67, 33, 0), percents(20_000, 10_000, 0))
    }

    @Test
    fun tinyItem_belowOnePercent() {
        // 99.6 / 0.4: 내림 99 + 0, 모자란 1은 나머지가 큰(0.6) 첫 항목이 받는다
        assertEquals(listOf(100, 0), percents(996, 4))
        // 99.4 / 0.6: 이번에는 작은 항목의 나머지(0.6)가 커서 1%가 된다
        assertEquals(listOf(99, 1), percents(994, 6))
    }

    @Test
    fun largerRemainderWins_evenIfLaterInList() {
        // 45.4 / 30.3 / 24.3 → 내림 45 + 30 + 24 = 99, 나머지 0.4가 가장 큰 첫 항목
        assertEquals(listOf(46, 30, 24), percents(454, 303, 243))
        // 40.2 / 30.7 / 29.1 → 나머지 0.7인 두 번째 항목이 받는다
        assertEquals(listOf(40, 31, 29), percents(402, 307, 291))
    }

    @Test
    fun zeroSumOrEmpty_isAllZero() {
        assertEquals(listOf(0, 0), percents(0, 0))
        assertEquals(emptyList<Int>(), PercentRounding.largestRemainder(emptyList()))
    }

    @Test
    fun largestAmounts_doNotOverflow() {
        assertEquals(listOf(50, 50), percents(999_999_999_999, 999_999_999_999))
    }

    @Test
    fun twelveVariedItems_sumTo100() {
        val cases = listOf(
            listOf(
                412_000L, 350_000, 186_300, 98_000, 84_000, 32_000,
                22_000, 9_900, 4_500, 3_000, 1_200, 700
            ),
            listOf(1L, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12),
            listOf(33_333L, 33_333, 33_333, 1, 1, 1, 1, 1, 1, 1, 1, 1),
            listOf(100_000L, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1)
        )
        cases.forEach { amounts -> assertSumIs100AndCloseToExact(amounts) }
    }

    @Test
    fun randomAmounts_alwaysSumTo100() {
        // 시드를 고정해 실패해도 같은 입력으로 다시 볼 수 있게 한다
        val random = Random(174)
        repeat(500) {
            val size = random.nextInt(1, 16)
            val amounts = List(size) { random.nextLong(0, 5_000_000) }
            if (amounts.sum() > 0) assertSumIs100AndCloseToExact(amounts)
        }
    }

    /** 합이 100이고, 각 값이 정확한 퍼센트를 내림한 값 또는 그 값 + 1인지 */
    private fun assertSumIs100AndCloseToExact(amounts: List<Long>) {
        val result = PercentRounding.largestRemainder(amounts)
        val sum = amounts.sum()
        assertEquals(amounts.toString(), 100, result.sum())
        amounts.forEachIndexed { index, amount ->
            val floor = (amount * 100 / sum).toInt()
            assertTrue(amounts.toString(), result[index] == floor || result[index] == floor + 1)
        }
    }
}
