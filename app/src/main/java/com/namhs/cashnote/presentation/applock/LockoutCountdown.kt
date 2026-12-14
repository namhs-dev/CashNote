package com.namhs.cashnote.presentation.applock

import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * PIN을 많이 틀려 기다리는 동안 남은 초를 1초마다 알려 준다 (#150).
 * PIN 설정·변경·끄기 화면과 잠금 화면이 함께 쓴다.
 *
 * 남은 시간은 올림해 "0초"가 보이지 않게 하고, 끝나면 0을 한 번 알린 뒤 멈춘다.
 */
class LockoutCountdown(
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val onTick: (remainingSeconds: Long) -> Unit
) {
    private var job: Job? = null

    /** [until]까지 센다. 이미 세고 있으면 처음부터 다시 센다 */
    fun start(until: Instant) {
        job?.cancel()
        job = scope.launch {
            while (true) {
                val remainingMillis = Duration.between(clock.instant(), until).toMillis()
                if (remainingMillis <= 0) {
                    onTick(0)
                    break
                }
                onTick((remainingMillis + 999) / 1000)
                // 다음 초가 바뀌는 순간까지 기다린다
                delay((remainingMillis - 1) % 1000 + 1)
            }
        }
    }

    /** 세던 것을 멈추고 0을 알린다. 틀린 기록을 지워 대기가 없어졌을 때 쓴다 */
    fun cancel() {
        job?.cancel()
        job = null
        onTick(0)
    }
}
