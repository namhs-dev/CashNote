package com.namhs.cashnote.data.worker

import androidx.work.ListenableWorker.Result
import com.namhs.cashnote.data.worker.RecurringDueScheduler.Companion.initialDelay
import com.namhs.cashnote.data.worker.RecurringDueWorker.Companion.MAX_RETRY_COUNT
import com.namhs.cashnote.data.worker.RecurringDueWorker.Companion.resultOnError
import java.time.Duration
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** 반복 거래 결제일 처리 예약과 실패 처리 (#104) */
class RecurringDueWorkerTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    private fun at(hour: Int, minute: Int) =
        ZonedDateTime.of(2026, 12, 11, hour, minute, 0, 0, seoul)

    @Test
    fun runTime_isNineInTheMorning() {
        assertEquals(LocalTime.of(9, 0), RecurringDueScheduler.RUN_TIME)
    }

    @Test
    fun initialDelay_beforeNine_waitsUntilTodayNine() {
        assertEquals(Duration.ofMinutes(150), initialDelay(at(6, 30)))
    }

    @Test
    fun initialDelay_afterNine_waitsUntilTomorrowNine() {
        assertEquals(Duration.ofHours(23), initialDelay(at(10, 0)))
    }

    @Test
    fun initialDelay_atNine_waitsUntilTomorrow() {
        assertEquals(Duration.ofDays(1), initialDelay(at(9, 0)))
    }

    @Test
    fun error_retriesUntilMaxRetryCount() {
        assertEquals(Result.retry(), resultOnError(runAttemptCount = 0))
        assertEquals(Result.retry(), resultOnError(runAttemptCount = MAX_RETRY_COUNT - 1))
        assertEquals(Result.failure(), resultOnError(runAttemptCount = MAX_RETRY_COUNT))
    }
}
