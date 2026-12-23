package com.namhs.cashnote.presentation.statusnotification

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 다음 날 0시에 알림창 지출 요약을 다시 띄우도록 [StatusNotificationDailyWorker]를 예약한다 (#261).
 * 테스트에서 바꿔 끼우려고 나눈다
 */
interface StatusNotificationDailyScheduler {
    /** 예약이 없을 때만 다음 날 0시로 예약한다. 이미 있으면 그대로 둔다(앱을 열 때마다 다시 계산하지 않는다) */
    fun ensureScheduled()

    /** 다음 날 0시로 예약한다. 이미 있으면 지금 시각으로 다시 계산해 바꾼다 */
    fun schedule()

    /** 재부팅·시계 변경·앱 업데이트 때: 지금 바로 다시 띄우고, 그 작업이 다음 날을 다시 예약한다 */
    fun refreshNow()

    /** [StatusNotificationDailyWorker]가 끝나면서 다음 날을 예약한다 */
    fun scheduleNextFromWorker()

    fun cancel()
}

/**
 * WorkManager로 예약한다. 홈 화면 위젯의 달 바뀜 예약([com.namhs.cashnote.presentation.widget.ExpenseWidgetMonthScheduler])과
 * 같은 구조를 하루 단위로 쓴다. 절전(Doze) 중이면 0시보다 조금 늦게 돌 수 있다
 */
@Singleton
class WorkStatusNotificationDailyScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock
) : StatusNotificationDailyScheduler {
    override fun ensureScheduled() =
        enqueue(delayUntilNextDay(ZonedDateTime.now(clock)), ExistingWorkPolicy.KEEP)

    override fun schedule() =
        enqueue(delayUntilNextDay(ZonedDateTime.now(clock)), ExistingWorkPolicy.REPLACE)

    override fun refreshNow() = enqueue(Duration.ZERO, ExistingWorkPolicy.REPLACE)

    // 실행 중인 자기 작업을 REPLACE로 바꾸면 취소되므로, 지금 작업 뒤에 이어 붙인다
    override fun scheduleNextFromWorker() = enqueue(
        delayUntilNextDay(ZonedDateTime.now(clock)),
        ExistingWorkPolicy.APPEND_OR_REPLACE
    )

    override fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    private fun enqueue(delay: Duration, policy: ExistingWorkPolicy) {
        val request = OneTimeWorkRequestBuilder<StatusNotificationDailyWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
    }

    companion object {
        const val WORK_NAME = "status_notification_daily"

        /** [now]부터 다음 날 0시까지. 0시 정각이면 그다음 날 0시까지다 */
        internal fun delayUntilNextDay(now: ZonedDateTime): Duration {
            val nextDayStart = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            return Duration.between(now, nextDayStart)
        }
    }
}
