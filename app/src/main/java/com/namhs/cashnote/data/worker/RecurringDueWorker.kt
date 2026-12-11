package com.namhs.cashnote.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.namhs.cashnote.domain.usecase.ProcessDueRecurringTransactionsUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.coroutines.cancellation.CancellationException

/**
 * 결제일이 된 반복 거래를 기록하고 알린다 (#104). [RecurringDueScheduler]가 매일, 그리고 앱 시작 때 실행한다.
 *
 * 실패하면(DB 오류 등) 몇 번 다시 시도하고, 그래도 안 되면 다음 실행에 맡긴다.
 * 빠진 결제일은 다음 실행에서 모두 처리되므로 놓치지 않는다.
 */
@HiltWorker
class RecurringDueWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val processDueRecurringTransactions: ProcessDueRecurringTransactionsUseCase
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        processDueRecurringTransactions()
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        resultOnError(runAttemptCount)
    }

    companion object {
        /** 같은 실행 안에서 다시 시도하는 최대 횟수 */
        const val MAX_RETRY_COUNT = 3

        /** @param runAttemptCount 이번 실행 전까지 시도한 횟수 (첫 실행은 0) */
        internal fun resultOnError(runAttemptCount: Int): Result =
            if (runAttemptCount < MAX_RETRY_COUNT) Result.retry() else Result.failure()
    }
}
