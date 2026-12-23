package com.namhs.cashnote.presentation.statusnotification

import com.namhs.cashnote.domain.usecase.GetNotificationSettingsUseCase
import com.namhs.cashnote.presentation.widget.ExpenseWidgetStateSource
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 다음 날 0시·재부팅·시계 변경·앱 업데이트 때 알림창 지출 요약을 다시 띄운다 (#261).
 *
 * 하루에 한 번은 사용자가 지운 알림도 되살린다. 앱 잠금 중이면 "잠금 중"으로 띄운다.
 * 스위치가 꺼져 있으면 띄우지 않고 예약도 지운다
 */
class StatusNotificationReposter @Inject constructor(
    private val getNotificationSettings: GetNotificationSettingsUseCase,
    private val stateSource: ExpenseWidgetStateSource,
    private val poster: StatusNotificationPoster,
    private val scheduler: StatusNotificationDailyScheduler
) {
    /** @return 스위치가 켜져 있어 다시 띄웠으면 true. 이때 다음 날 예약은 부른 쪽이 한다 */
    suspend fun repost(): Boolean {
        if (!getNotificationSettings().first().statusBarEnabled) {
            scheduler.cancel()
            return false
        }
        poster.post(stateSource.observe().first())
        return true
    }
}
