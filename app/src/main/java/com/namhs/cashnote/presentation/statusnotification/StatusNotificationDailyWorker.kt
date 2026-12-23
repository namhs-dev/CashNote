package com.namhs.cashnote.presentation.statusnotification

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.coroutines.cancellation.CancellationException

/**
 * 다음 날 0시, 또는 재부팅·시계 변경·앱 업데이트 직후 알림창 지출 요약을 다시 띄운다 (#261).
 * [StatusNotificationDailyScheduler]가 예약한다.
 *
 * 스위치가 켜져 있으면 다음 날 0시로 다시 예약한다. 띄우기에 실패하면 몇 번 다시 시도한다
 */
@HiltWorker
class StatusNotificationDailyWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val reposter: StatusNotificationReposter,
    private val scheduler: StatusNotificationDailyScheduler
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        if (reposter.repost()) scheduler.scheduleNextFromWorker()
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (runAttemptCount < MAX_RETRY_COUNT) {
            Result.retry()
        } else {
            // 이번에는 못 띄워도 다음 날 예약은 남긴다. 실패로 끝나면 뒤에 붙인 작업도 함께 실패하므로 성공으로 끝낸다
            scheduler.scheduleNextFromWorker()
            Result.success()
        }
    }

    private companion object {
        const val MAX_RETRY_COUNT = 3
    }
}
