package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.AppLockRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * 알림·위젯에서 금액을 숨겨야 하는지 구독한다 (#206, #113).
 *
 * 앱 잠금이 켜져 있으면 휴대폰을 푼 뒤의 알림창과 홈 화면에서도 금액이 보이지 않게 한다.
 * 잠금 설정을 읽지 못하면 금액이 새지 않도록 숨긴다
 */
class ObserveShouldHideAmountUseCase @Inject constructor(
    private val appLockRepository: AppLockRepository
) {
    operator fun invoke(): Flow<Boolean> = appLockRepository.observeSettings()
        .map { it.enabled }
        .catch { emit(true) }
        .distinctUntilChanged()
}
