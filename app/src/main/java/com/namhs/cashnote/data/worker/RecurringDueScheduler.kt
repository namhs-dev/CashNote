package com.namhs.cashnote.data.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 결제일이 된 반복 거래를 처리하는 [RecurringDueWorker]를 예약한다 (#104).
 *
 * - 매일: 하루 1회 주기 작업. 첫 실행은 다음 [RUN_TIME]이라 한밤중에 알림이 가지 않는다.
 *   정확한 시각 알람은 쓰지 않으므로 실행 시각은 조금씩 늦어질 수 있다. 결제일은 날짜로 처리하므로 괜찮다.
 * - 앱 시작: 한 번 바로 실행해, 폰이 꺼져 있던 동안 빠진 결제일을 앱을 열자마자 처리한다.
 *
 * 둘이 겹쳐 돌아도 같은 결제일은 한 번만 처리된다(비교 후 갱신).
 */
@Singleton
class RecurringDueScheduler @Inject constructor(@ApplicationContext private val context: Context) {
    /**
     * 매일 실행을 예약한다. 이미 예약돼 있으면 그대로 둔다(KEEP).
     * 앱을 실행할 때마다 불러도 주기가 처음부터 다시 시작되지 않는다
     */
    fun schedule() {
        val request = PeriodicWorkRequestBuilder<RecurringDueWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(initialDelay(ZonedDateTime.now()).toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /** 지금 한 번 실행한다. 아직 끝나지 않은 같은 작업이 있으면 새로 넣지 않는다 */
    fun runNow() {
        val request = OneTimeWorkRequestBuilder<RecurringDueWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        const val PERIODIC_WORK_NAME = "recurring_due_daily"
        const val ONE_TIME_WORK_NAME = "recurring_due_now"

        /** 매일 실행을 시작하는 시각(기기 시간대) */
        val RUN_TIME: LocalTime = LocalTime.of(9, 0)

        /** [now]부터 다음 [RUN_TIME]까지. 오늘 그 시각이 지났거나 지금이면 내일 그 시각이다 */
        internal fun initialDelay(now: ZonedDateTime): Duration =
            WorkManagerReminderScheduler.delayUntilNext(now, RUN_TIME)
    }
}
