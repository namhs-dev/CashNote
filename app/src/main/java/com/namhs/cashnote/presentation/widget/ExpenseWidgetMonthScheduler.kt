package com.namhs.cashnote.presentation.widget

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.YearMonth
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 앱이 꺼져 있어도 달이 바뀌면 위젯을 다시 그리도록 [ExpenseWidgetMonthWorker]를 예약한다 (#113).
 *
 * 앱이 켜져 있을 때는 [ExpenseWidgetRefresher]가 달 바뀜을 잡는다. 이 작업은 프로세스가 없을 때를 맡는다.
 * 위젯이 있는 동안만 예약하고, 마지막 위젯을 지우면 취소한다
 */
@Singleton
class ExpenseWidgetMonthScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock
) {
    /** 다음 달 1일 0시에 한 번 돌도록 예약한다. 이미 있으면 지금 시각으로 다시 계산해 바꾼다 */
    fun schedule() =
        enqueue(delayUntilNextMonth(ZonedDateTime.now(clock)), ExistingWorkPolicy.REPLACE)

    /** 기기 시계가 바뀌었을 때: 지금 바로 다시 그리고, 그 작업이 다음 달을 다시 예약한다 */
    fun refreshNow() = enqueue(Duration.ZERO, ExistingWorkPolicy.REPLACE)

    /**
     * [ExpenseWidgetMonthWorker]가 끝나면서 다음 달을 예약한다.
     * 실행 중인 자기 작업을 REPLACE로 바꾸면 취소되므로, 지금 작업 뒤에 이어 붙인다
     */
    fun scheduleNextFromWorker() =
        enqueue(delayUntilNextMonth(ZonedDateTime.now(clock)), ExistingWorkPolicy.APPEND_OR_REPLACE)

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    private fun enqueue(delay: Duration, policy: ExistingWorkPolicy) {
        val request = OneTimeWorkRequestBuilder<ExpenseWidgetMonthWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
    }

    companion object {
        const val WORK_NAME = "expense_widget_month"

        /** [now]부터 다음 달 1일 0시까지. 1일 0시 정각이면 그다음 달 1일까지다 */
        internal fun delayUntilNextMonth(now: ZonedDateTime): Duration {
            val nextMonthStart = YearMonth.from(now).plusMonths(1).atDay(1).atStartOfDay(now.zone)
            return Duration.between(now, nextMonthStart)
        }
    }
}
