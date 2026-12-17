package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotification
import com.namhs.cashnote.domain.model.CardNotificationResult
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import com.namhs.cashnote.domain.repository.SettingsRepository
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
 * **다시 올라온 알림 거르기**: 기기를 다시 켜면 문자 앱 등이 읽지 않은 알림을 다시 올린다. 앱도 새로 시작돼
 * 메모리 기록이 비어 있으므로, 결제·취소를 받는 곳([channelOf])마다 마지막으로 처리한 메시지 시각을 저장하고
 * 그보다 이르거나 같은 메시지는 버린다. 사용자가 대기를 저장하거나 건너뛴 뒤에도 다시 생기지 않는다.
 * 무시 판정은 시각을 올리지 않는다. 다시 와도 또 무시되고, 개인 대화의 보낸 사람을 저장하지 않기 위해서다.
 *
 * 한계: 같은 곳·같은 카드사의 메시지가 시각 순서와 다르게 도착하면(오프라인이던 폰이 한꺼번에 받는 경우 등)
 * 늦게 도착한 더 이른 메시지는 버려진다. 같은 카드사 결제가 몇 초 사이에 거꾸로 오는 일은 드물어 받아들인다.
 *
 * 알림이 동시에 여러 개 와도 비교와 저장이 엇갈리지 않게 한 번에 하나씩 처리한다(앱에 하나만 둔다).
 * 알림 원문은 판정에만 쓰고 저장하지 않는다
 */
@Singleton
class RecordCardNotificationUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val parseCardNotification: ParseCardNotificationUseCase,
    private val cardPaymentRepository: CardPaymentRepository,
    private val clock: Clock
) {
    private val mutex = Mutex()

    suspend operator fun invoke(notification: CardNotification) {
        if (!settingsRepository.observeCardNotificationEnabled().first()) return

        val result = parseCardNotification(notification)
        val channel = when (result) {
            is CardNotificationResult.Payment ->
                channelOf(notification.packageName, result.source, result.company)

            is CardNotificationResult.Cancellation ->
                channelOf(notification.packageName, result.source, result.company)

            CardNotificationResult.Ignored -> return
        }

        mutex.withLock {
            val postedAt = notification.postedAt
            val processedAt = lastProcessedAt(channel)
            if (processedAt != null && postedAt <= processedAt) return

            when (result) {
                is CardNotificationResult.Payment -> recordPayment(result)

                is CardNotificationResult.Cancellation -> cardPaymentRepository.addCancelNotice(
                    CardCancelNotice(amount = result.amount, postedAt = result.postedAt)
                )

                CardNotificationResult.Ignored -> Unit
            }
            // 남긴 뒤에 올린다. 그 사이 앱이 죽으면 놓치는 대신 한 번 더 잡히고, 중복은 사용자가 건너뛸 수 있다
            settingsRepository.setCardNotificationProcessedAt(channel, postedAt)
        }
    }

    /**
     * 저장된 마지막 처리 시각. 지금보다 [CLOCK_ROLLBACK_TOLERANCE] 넘게 미래면 휴대폰 시계를 뒤로 돌린 것으로 보고
     * 없는 것으로 친다. 그대로 두면 그 시각까지 오는 결제를 모두 버리게 된다
     */
    private suspend fun lastProcessedAt(channel: String): Instant? {
        val processedAt = settingsRepository.getCardNotificationProcessedAt(channel) ?: return null
        val latestAllowed = clock.instant().plus(CLOCK_ROLLBACK_TOLERANCE)
        return processedAt.takeUnless { it.isAfter(latestAllowed) }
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

        /** 메시지 시각이 서버 시각이라 기기 시계보다 조금 앞설 수 있어 넉넉히 둔다 */
        val CLOCK_ROLLBACK_TOLERANCE: Duration = Duration.ofMinutes(5)
    }
}

/**
 * 마지막 처리 시각을 따로 두는 단위 (#130). 카드사 앱은 앱 패키지마다, 알림톡·문자는 (출처, 카드사)마다 둔다.
 * 예: "CARD_APP:com.hyundaicard.appcard", "SMS:SAMSUNG".
 * 카드사를 나누지 않으면 조금 늦게 도착한 다른 카드사의 더 이른 결제를 버리게 된다
 */
internal fun channelOf(
    packageName: String,
    source: CardNotificationSource,
    company: CardCompany
): String = when (source) {
    CardNotificationSource.CARD_APP -> "${source.name}:$packageName"

    CardNotificationSource.KAKAO_TALK,
    CardNotificationSource.SMS -> "${source.name}:${company.name}"
}
