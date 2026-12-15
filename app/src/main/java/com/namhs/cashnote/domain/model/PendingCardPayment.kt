package com.namhs.cashnote.domain.model

import java.time.Instant

/**
 * 카드 결제 알림으로 감지해 기록을 기다리는 결제 하나 (#130).
 * 사용자가 확인해 기록하거나 건너뛸 때까지 남는다. 알림 원문·가맹점·카드번호는 담지 않는다
 *
 * @property company 카드사. 저장된 이름을 알 수 없으면(앞으로 카드사를 뺀 경우) null
 * @property postedAt 알림이 온 시각
 */
data class PendingCardPayment(
    val id: Long = 0,
    val company: CardCompany?,
    val amount: Long,
    val postedAt: Instant,
    val source: CardNotificationSource?
)

/**
 * 카드 결제 취소 알림이 있었다는 안내 하나 (#130). 기록한 내역을 지우라고 홈에 알린다.
 * 원래 거래를 자동으로 지우지 않는다
 */
data class CardCancelNotice(val id: Long = 0, val amount: Long, val postedAt: Instant)
