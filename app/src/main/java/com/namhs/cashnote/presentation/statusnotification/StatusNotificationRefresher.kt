package com.namhs.cashnote.presentation.statusnotification

import com.namhs.cashnote.domain.usecase.GetNotificationSettingsUseCase
import com.namhs.cashnote.presentation.widget.ExpenseWidgetState
import com.namhs.cashnote.presentation.widget.ExpenseWidgetStateSource
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * 설정과 위젯 값이 바뀌면 알림창 지출 요약을 띄우거나 고친다 (#261). 앱 프로세스가 사는 동안 Application에서 돌린다.
 *
 * 값은 위젯과 같은 [ExpenseWidgetStateSource]에서 받는다. 사용자가 지운 알림은 되도록 되살리지 않고,
 * 같은 달 지출이 늘었을 때(새 지출 기록)만 다시 띄운다. 앱 잠금 중에는 금액을 구독하지 않으므로
 * 거래·예산이 바뀌어도 아무것도 하지 않는다. 다음 날·재부팅 뒤 다시 띄우기는 [StatusNotificationReposter]가 맡고,
 * 여기서는 스위치에 맞춰 그 예약만 켜고 끈다
 */
class StatusNotificationRefresher @Inject constructor(
    private val getNotificationSettings: GetNotificationSettingsUseCase,
    private val stateSource: ExpenseWidgetStateSource,
    private val poster: StatusNotificationPoster,
    private val scheduler: StatusNotificationDailyScheduler
) {
    // 이 프로세스에서 마지막으로 본 스위치 값과 위젯 값. null이면 아직 처음 값을 받기 전이다
    private var lastEnabled: Boolean? = null
    private var lastState: ExpenseWidgetState? = null

    suspend fun run() {
        val enabled = getNotificationSettings()
            .map { it.statusBarEnabled }
            .distinctUntilChanged()
        combine(enabled, stateSource.observe()) { isEnabled, state -> isEnabled to state }
            // 읽기에 실패하면 알림은 마지막 내용을 둔다. 앱이 죽지 않게 여기서 멈춘다
            .catch { }
            .collect { (isEnabled, state) -> onChange(isEnabled, state) }
    }

    private fun onChange(isEnabled: Boolean, state: ExpenseWidgetState) {
        val wasEnabled = lastEnabled
        val previous = lastState
        lastEnabled = isEnabled
        lastState = state
        try {
            // 스위치가 바뀌거나 프로세스가 새로 시작될 때만 다음 날 예약을 맞춘다. 이미 있는 예약은 그대로 둔다
            if (isEnabled != wasEnabled) {
                if (isEnabled) scheduler.ensureScheduled() else scheduler.cancel()
            }
            when {
                !isEnabled -> poster.cancel()

                // 꺼져 있다가 켰다(설정 화면, 백업 복원)
                wasEnabled == false -> poster.post(state)

                // 프로세스가 새로 시작됐다. 앱을 열 때마다 지운 알림이 되살아나지 않게 떠 있을 때만 고친다
                wasEnabled == null -> updateIfShowing(state)

                previous != null && isExpenseIncreased(previous, state) -> poster.post(state)

                else -> updateIfShowing(state)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 이번에 못 보내도 다음 변경 때 다시 보낸다
        }
    }

    private fun updateIfShowing(state: ExpenseWidgetState) {
        if (poster.isShowing()) poster.post(state)
    }

    /** 같은 달에 금액을 보이는 동안 지출 합계가 늘었다. 잠금을 풀거나 달이 바뀐 것은 늘어난 것으로 보지 않는다 */
    private fun isExpenseIncreased(
        previous: ExpenseWidgetState,
        current: ExpenseWidgetState
    ): Boolean = !previous.isAmountHidden &&
        !current.isAmountHidden &&
        previous.month == current.month &&
        current.expense > previous.expense
}
