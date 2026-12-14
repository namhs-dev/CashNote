package com.namhs.cashnote.domain.model

/**
 * 홈의 "금액 입력이 필요한 결제 N건" 카드 (#187).
 *
 * @property count 입력 대기 결제 수
 * @property isVisible 카드를 보일지. 대기가 있고, 닫은 뒤 새 대기가 생겼을 때(또는 닫은 적이 없을 때) true
 */
data class PendingPaymentCard(val count: Int = 0, val isVisible: Boolean = false)
