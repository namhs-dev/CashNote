package com.namhs.cashnote.presentation.statusnotification

import com.namhs.cashnote.presentation.statusnotification.WorkStatusNotificationDailyScheduler.Companion.delayUntilNextDay
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/** 알림창 지출 요약을 다음 날 0시(Asia/Seoul)에 다시 띄우도록 맞춘다 (#261) */
class StatusNotificationDailySchedulerTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    private fun delayFrom(dateTime: LocalDateTime) = delayUntilNextDay(dateTime.atZone(seoul))

    @Test
    fun daytime_untilNextMidnight() {
        assertEquals(
            Duration.ofHours(14),
            delayFrom(LocalDateTime.of(2026, 12, 15, 10, 0))
        )
    }

    @Test
    fun justBeforeMidnight_oneMinute() {
        assertEquals(Duration.ofMinutes(1), delayFrom(LocalDateTime.of(2026, 12, 15, 23, 59)))
    }

    @Test
    fun exactlyMidnight_waitsWholeDay() {
        assertEquals(Duration.ofDays(1), delayFrom(LocalDateTime.of(2026, 12, 15, 0, 0)))
    }

    @Test
    fun endOfMonthAndYear_untilFirstOfNext() {
        assertEquals(Duration.ofHours(1), delayFrom(LocalDateTime.of(2026, 11, 30, 23, 0)))
        assertEquals(Duration.ofMinutes(30), delayFrom(LocalDateTime.of(2026, 12, 31, 23, 30)))
    }
}
