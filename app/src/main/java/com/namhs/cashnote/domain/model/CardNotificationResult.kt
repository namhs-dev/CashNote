package com.namhs.cashnote.domain.model

import java.time.Instant

/** 알림 하나를 판정한 결과 (#130). 원문은 담지 않는다 */
sealed interface CardNotificationResult {
    /** 카드 결제. 사용자가 확인한 뒤에만 지출로 기록한다. [source]는 중복을 가릴 때 쓴다 */
    data class Payment(
        val company: CardCompany,
        val amount: Long,
        val postedAt: Instant,
        val source: CardNotificationSource
    ) : CardNotificationResult

    /** 승인 취소·환불. 기록한 내역을 지우라는 홈 안내에만 쓴다. 내역을 자동으로 지우지 않는다 */
    // company·source는 같은 알림이 다시 올라온 것인지 가릴 때만 쓰고 저장하지 않는다
    data class Cancellation(
        val company: CardCompany,
        val amount: Long,
        val postedAt: Instant,
        val source: CardNotificationSource
    ) : CardNotificationResult

    /** 카드사 알림이 아니거나 금액을 찾지 못했다. 아무것도 남기지 않는다 */
    data object Ignored : CardNotificationResult
}
