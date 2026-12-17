package com.namhs.cashnote.domain.usecase

import java.time.Clock
import java.time.Duration
import java.time.YearMonth
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/**
 * 이번 달을 구독한다 (#113). 지금 달을 바로 내고, 다음 달 1일 0시가 지나면 새 달을 낸다.
 *
 * 기다리는 시간은 기기가 깊이 잠든 동안 흐르지 않고 시계를 바꿔도 따라가지 않으므로,
 * 다음 달까지 한 번에 기다리지 않고 [MAX_WAIT]마다 달을 다시 확인한다. 달이 같으면 내지 않는다
 */
class ObserveCurrentMonthUseCase @Inject constructor(private val clock: Clock) {
    operator fun invoke(): Flow<YearMonth> = flow {
        while (true) {
            val now = ZonedDateTime.now(clock)
            val month = YearMonth.from(now)
            emit(month)
            val nextMonthStart = month.plusMonths(1).atDay(1).atStartOfDay(clock.zone)
            val wait = minOf(Duration.between(now, nextMonthStart), MAX_WAIT)
            delay(wait.toMillis().coerceAtLeast(1))
        }
    }.distinctUntilChanged()

    private companion object {
        val MAX_WAIT: Duration = Duration.ofMinutes(15)
    }
}
