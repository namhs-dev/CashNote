package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.AppLockRepository
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first

/**
 * 알림 본문에서 금액을 뺄지 정한다 (#206).
 *
 * 앱 잠금이 켜져 있으면 휴대폰 잠금을 푼 뒤의 알림창에서도 금액이 보이지 않게 한다.
 * 잠금 설정을 읽지 못하면 금액이 새지 않도록 숨긴다. 알림을 보낼 때의 상태로 정한다
 */
class ShouldHideNotificationAmountUseCase @Inject constructor(
    private val appLockRepository: AppLockRepository
) {
    suspend operator fun invoke(): Boolean = try {
        appLockRepository.observeSettings().first().enabled
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        true
    }
}
