package com.namhs.cashnote.domain.model

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringScheduleTest {
    private fun recurring(
        dayOfMonth: Int,
        startDate: LocalDate = date(2026, 1, 1),
        enabled: Boolean = true,
        lastRecordedDate: LocalDate? = null
    ) = RecurringTransaction(
        name = "월세",
        amount = 500_000,
        type = TransactionType.EXPENSE,
        categoryId = 1,
        paymentMethod = PaymentMethod.BANK_TRANSFER,
        dayOfMonth = dayOfMonth,
        startDate = startDate,
        enabled = enabled,
        lastRecordedDate = lastRecordedDate
    )

    private fun date(year: Int, month: Int, day: Int) = LocalDate.of(year, month, day)

    private fun latestBefore(r: RecurringTransaction, today: LocalDate) =
        RecurringSchedule.latestDueDateBefore(r, today)

    // dueDates

    @Test
    fun day31_inFebruaryOfCommonYear_isFeb28() {
        val r = recurring(31, lastRecordedDate = date(2027, 1, 31))

        assertEquals(listOf(date(2027, 2, 28)), RecurringSchedule.dueDates(r, date(2027, 2, 28)))
    }

    @Test
    fun day31_inFebruaryOfLeapYear_isFeb29() {
        val r = recurring(31, lastRecordedDate = date(2028, 1, 31))

        assertTrue(RecurringSchedule.dueDates(r, date(2028, 2, 28)).isEmpty())
        assertEquals(listOf(date(2028, 2, 29)), RecurringSchedule.dueDates(r, date(2028, 2, 29)))
    }

    @Test
    fun day29_inFebruaryOfCommonYear_isFeb28() {
        val r = recurring(29, lastRecordedDate = date(2027, 1, 29))

        assertEquals(listOf(date(2027, 2, 28)), RecurringSchedule.dueDates(r, date(2027, 3, 1)))
    }

    @Test
    fun day31_inThirtyDayMonth_isThe30th() {
        val r = recurring(31, lastRecordedDate = date(2026, 3, 31))

        assertTrue(RecurringSchedule.dueDates(r, date(2026, 4, 29)).isEmpty())
        assertEquals(listOf(date(2026, 4, 30)), RecurringSchedule.dueDates(r, date(2026, 4, 30)))
    }

    @Test
    fun startDateIsDueDate_recordsToday() {
        val today = date(2026, 12, 11)
        val r = recurring(11, startDate = today)

        assertEquals(listOf(today), RecurringSchedule.dueDates(r, today))
    }

    @Test
    fun dueDateBeforeStartDate_isExcluded() {
        // 12월 11일에 등록한 5일 결제는 12월 5일을 소급하지 않고 1월 5일부터 기록한다
        val r = recurring(5, startDate = date(2026, 12, 11))

        assertTrue(RecurringSchedule.dueDates(r, date(2026, 12, 31)).isEmpty())
        assertEquals(listOf(date(2027, 1, 5)), RecurringSchedule.dueDates(r, date(2027, 1, 5)))
    }

    @Test
    fun startDateInFuture_hasNoDueDates() {
        val r = recurring(1, startDate = date(2027, 1, 1))

        assertTrue(RecurringSchedule.dueDates(r, date(2026, 12, 31)).isEmpty())
    }

    @Test
    fun threeMissedMonths_recordsOnePerMonth() {
        val r = recurring(25, lastRecordedDate = date(2026, 9, 25))

        assertEquals(
            listOf(date(2026, 10, 25), date(2026, 11, 25), date(2026, 12, 25)),
            RecurringSchedule.dueDates(r, date(2026, 12, 25))
        )
    }

    @Test
    fun beforeDueDateThisMonth_recordsOnlyPastMonths() {
        val r = recurring(25, lastRecordedDate = date(2026, 10, 25))

        assertEquals(listOf(date(2026, 11, 25)), RecurringSchedule.dueDates(r, date(2026, 12, 24)))
    }

    @Test
    fun alreadyRecordedMonth_isExcluded() {
        val r = recurring(25, lastRecordedDate = date(2026, 12, 25))

        assertTrue(RecurringSchedule.dueDates(r, date(2026, 12, 31)).isEmpty())
    }

    @Test
    fun alreadyRecordedMonth_isExcludedEvenAfterDayChanged() {
        // 12월 5일에 기록한 뒤 결제일을 28일로 바꿔도 12월에 다시 기록하지 않는다
        val r = recurring(28, lastRecordedDate = date(2026, 12, 5))

        assertTrue(RecurringSchedule.dueDates(r, date(2026, 12, 31)).isEmpty())
        assertEquals(listOf(date(2027, 1, 28)), RecurringSchedule.dueDates(r, date(2027, 1, 28)))
    }

    @Test
    fun disabled_hasNoDueDates() {
        val r = recurring(25, enabled = false, lastRecordedDate = date(2026, 9, 25))

        assertTrue(RecurringSchedule.dueDates(r, date(2026, 12, 25)).isEmpty())
    }

    @Test
    fun yearEndToNewYear() {
        val r = recurring(31, lastRecordedDate = date(2026, 11, 30))

        assertEquals(
            listOf(date(2026, 12, 31), date(2027, 1, 31)),
            RecurringSchedule.dueDates(r, date(2027, 1, 31))
        )
    }

    @Test
    fun neverRecorded_startsFromStartMonth() {
        val r = recurring(10, startDate = date(2026, 10, 1))

        assertEquals(
            listOf(date(2026, 10, 10), date(2026, 11, 10), date(2026, 12, 10)),
            RecurringSchedule.dueDates(r, date(2026, 12, 11))
        )
    }

    // latestDueDateBefore

    @Test
    fun latestDueDateBefore_todayIsDueDate_returnsPreviousMonth() {
        val r = recurring(11)

        assertEquals(date(2026, 11, 11), latestBefore(r, date(2026, 12, 11)))
    }

    @Test
    fun latestDueDateBefore_dueDatePassedThisMonth_returnsThisMonth() {
        val r = recurring(10)

        assertEquals(date(2026, 12, 10), latestBefore(r, date(2026, 12, 11)))
    }

    @Test
    fun latestDueDateBefore_dueDateLaterThisMonth_returnsPreviousMonth() {
        val r = recurring(25)

        assertEquals(date(2026, 11, 25), latestBefore(r, date(2026, 12, 11)))
    }

    @Test
    fun latestDueDateBefore_usesLastDayOfShortMonth() {
        val r = recurring(31)

        assertEquals(date(2027, 2, 28), latestBefore(r, date(2027, 3, 1)))
    }

    @Test
    fun latestDueDateBefore_beforeStartDate_isNull() {
        val r = recurring(10, startDate = date(2026, 12, 11))

        assertNull(latestBefore(r, date(2026, 12, 11)))
    }

    @Test
    fun latestDueDateBefore_yearBoundary() {
        val r = recurring(15)

        assertEquals(date(2026, 12, 15), latestBefore(r, date(2027, 1, 10)))
    }

    // 모델

    @Test(expected = IllegalArgumentException::class)
    fun dayOfMonthOutOfRange_throws() {
        recurring(32)
    }

    @Test
    fun toTransaction_usesNameAsMemoAndDueDate() {
        val r = recurring(25)
        val createdAt = Instant.parse("2026-12-25T00:10:00Z")

        val transaction = r.toTransaction(date(2026, 12, 25), createdAt)

        assertEquals(
            Transaction(
                amount = 500_000,
                type = TransactionType.EXPENSE,
                categoryId = 1,
                memo = "월세",
                date = date(2026, 12, 25),
                createdAt = createdAt,
                paymentMethod = PaymentMethod.BANK_TRANSFER
            ),
            transaction
        )
    }
}
