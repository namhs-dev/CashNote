package com.namhs.cashnote.domain.usecase

import app.cash.turbine.test
import com.namhs.cashnote.testing.VirtualTimeClock
import java.time.Duration
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** 다음 달 1일 0시가 지나면 새 달을 낸다 (#113) */
class ObserveCurrentMonthUseCaseTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    private fun TestScope.clockAt(dateTime: LocalDateTime) =
        VirtualTimeClock(dateTime.atZone(seoul), testScheduler)

    @Test
    fun newYearMidnight_emitsJanuary() = runTest {
        val clock = clockAt(LocalDateTime.of(2026, 12, 31, 23, 50))

        ObserveCurrentMonthUseCase(clock)().test {
            assertEquals(YearMonth.of(2026, 12), awaitItem())

            advanceTimeBy(Duration.ofMinutes(10).toMillis() - 1)
            expectNoEvents()

            advanceTimeBy(2)
            assertEquals(YearMonth.of(2027, 1), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun sameMonth_rechecksWithoutEmitting() = runTest {
        val clock = clockAt(LocalDateTime.of(2026, 12, 15, 10, 0))

        ObserveCurrentMonthUseCase(clock)().test {
            assertEquals(YearMonth.of(2026, 12), awaitItem())

            advanceTimeBy(Duration.ofHours(2).toMillis())
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun clockMovedToNextMonth_emitsWithinRecheck() = runTest {
        val clock = clockAt(LocalDateTime.of(2026, 12, 15, 10, 0))

        ObserveCurrentMonthUseCase(clock)().test {
            assertEquals(YearMonth.of(2026, 12), awaitItem())

            // 사용자가 기기 날짜를 다음 달로 바꾸면 다음 확인(15분 안)에 새 달을 낸다
            clock.jump = Duration.ofDays(20)
            advanceTimeBy(Duration.ofMinutes(15).toMillis() + 1)
            assertEquals(YearMonth.of(2027, 1), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
