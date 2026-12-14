package com.namhs.cashnote.testing

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.test.TestCoroutineScheduler

/**
 * runTest의 가상 시간과 함께 흐르는 시계 (#113). delay로 기다린 만큼 시각도 지난다.
 * [jump]로 사용자가 기기 시계를 바꾼 것처럼 시각만 옮길 수 있다
 */
class VirtualTimeClock(
    private val start: ZonedDateTime,
    private val scheduler: TestCoroutineScheduler
) : Clock() {
    var jump: Duration = Duration.ZERO

    override fun instant(): Instant = start.toInstant().plusMillis(scheduler.currentTime).plus(jump)

    override fun getZone(): ZoneId = start.zone

    override fun withZone(zone: ZoneId?): Clock = this
}
