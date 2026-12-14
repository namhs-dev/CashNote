package com.namhs.cashnote.domain.usecase

import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 지금 알림·위젯에서 금액을 숨겨야 하는지 한 번 읽는다 (#206, #113).
 *
 * 규칙(앱 잠금이 켜져 있거나 잠금 설정을 읽지 못하면 숨긴다)은 [ObserveShouldHideAmountUseCase]에 있다.
 * 알림은 보낼 때의 상태로 정한다
 */
class ShouldHideAmountUseCase @Inject constructor(
    private val observeShouldHideAmount: ObserveShouldHideAmountUseCase
) {
    suspend operator fun invoke(): Boolean = observeShouldHideAmount().first()
}
