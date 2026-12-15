package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardNotification
import com.namhs.cashnote.domain.model.CardNotificationResult
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import com.namhs.cashnote.domain.repository.SettingsRepository
import java.time.Duration
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 알림 하나를 판정해 카드 결제 대기나 취소 안내로 남긴다 (#130).
 *
 * - 자동 입력이 꺼져 있으면 판정하지 않는다
 * - 결제: 기록 대기에 넣는다. 같은 결제가 알림톡·문자·카드사 앱 중 **다른 곳**으로 함께 오는 경우만
 *   중복으로 본다(같은 카드사·금액이 [DUPLICATE_WINDOW] 안에 다른 출처로 이미 있으면 넣지 않는다).
 *   같은 곳에서 온 같은 금액은 별개 결제로 넣는다. 놓친 결제는 사용자가 알 수 없지만 중복은 목록에서 건너뛸 수 있다
 * - 취소: 홈 안내에 쓸 금액·시각만 남긴다. 기록한 내역을 자동으로 지우지 않는다
 * - 나머지: 아무것도 남기지 않는다
 *
 * 알림 원문은 판정에만 쓰고 저장하지 않는다
 */
class RecordCardNotificationUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val parseCardNotification: ParseCardNotificationUseCase,
    private val cardPaymentRepository: CardPaymentRepository
) {
    suspend operator fun invoke(notification: CardNotification) {
        if (!settingsRepository.observeCardNotificationEnabled().first()) return

        when (val result = parseCardNotification(notification)) {
            is CardNotificationResult.Payment -> recordPayment(result)

            is CardNotificationResult.Cancellation -> cardPaymentRepository.addCancelNotice(
                CardCancelNotice(amount = result.amount, postedAt = result.postedAt)
            )

            CardNotificationResult.Ignored -> Unit
        }
    }

    private suspend fun recordPayment(payment: CardNotificationResult.Payment) {
        val isDuplicate = cardPaymentRepository.hasPendingFromOtherSource(
            company = payment.company,
            amount = payment.amount,
            source = payment.source,
            from = payment.postedAt.minus(DUPLICATE_WINDOW),
            to = payment.postedAt.plus(DUPLICATE_WINDOW)
        )
        if (isDuplicate) return
        cardPaymentRepository.addPending(
            PendingCardPayment(
                company = payment.company,
                amount = payment.amount,
                postedAt = payment.postedAt,
                source = payment.source
            )
        )
    }

    private companion object {
        /** 같은 결제가 다른 출처로 오는 시간 차. 알림톡이 늦으면 문자로 대신 오는 경우를 넉넉히 덮는다 */
        val DUPLICATE_WINDOW: Duration = Duration.ofMinutes(3)
    }
}
