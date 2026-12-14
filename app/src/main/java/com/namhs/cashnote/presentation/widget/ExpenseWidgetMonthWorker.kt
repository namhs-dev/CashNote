package com.namhs.cashnote.presentation.widget

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.coroutines.cancellation.CancellationException

/**
 * 달이 바뀌었거나 기기 시계가 바뀌었을 때 위젯을 다시 그린다 (#113). [ExpenseWidgetMonthScheduler]가 예약한다.
 *
 * 위젯이 남아 있으면 다음 달 1일 0시로 다시 예약한다. 그리기에 실패하면 몇 번 다시 시도한다
 */
@HiltWorker
class ExpenseWidgetMonthWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val updater: ExpenseWidgetUpdater,
    private val scheduler: ExpenseWidgetMonthScheduler
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        if (updater.hasWidgets()) {
            updater.updateAll()
            scheduler.scheduleNextFromWorker()
        }
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (runAttemptCount < MAX_RETRY_COUNT) {
            Result.retry()
        } else {
            // 이번에는 못 그려도 다음 달 예약은 남긴다. 실패로 끝나면 뒤에 붙인 작업도 함께 실패하므로 성공으로 끝낸다
            scheduler.scheduleNextFromWorker()
            Result.success()
        }
    }

    private companion object {
        const val MAX_RETRY_COUNT = 3
    }
}
