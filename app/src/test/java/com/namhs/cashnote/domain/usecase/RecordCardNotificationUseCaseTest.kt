package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotification
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.testing.FakeCardPaymentRepository
import com.namhs.cashnote.testing.FakeSettingsRepository
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

// 실제 문구가 아닌 가짜 샘플. 1.3 내부 테스트에서 실제 알림으로 확인 필요

/**
 * 카드 결제 알림을 결제 대기·취소 안내로 남기고, 다른 출처의 중복과 다시 올라온 알림을 거른다 (#130).
 * 같은 UseCase 인스턴스를 다시 부르는 것은 앱이 다시 시작된 뒤 메모리 기록 없이 알림이 다시 올라온 경우와 같다
 */
class RecordCardNotificationUseCaseTest {
    private val at = Instant.parse("2026-12-15T03:34:00Z")
    private val settings = FakeSettingsRepository().apply { cardNotificationEnabled.value = true }
    private val repository = FakeCardPaymentRepository()
    private val record = RecordCardNotificationUseCase(
        settings,
        ParseCardNotificationUseCase(),
        repository,
        Clock.fixed(at, ZoneOffset.UTC)
    )

    private fun kakao(text: String, postedAt: Instant = at) =
        CardNotification(CardNotification.KAKAO_TALK_PACKAGE, "삼성카드", text, postedAt)

    private fun sms(text: String, postedAt: Instant = at) =
        CardNotification(SAMSUNG_MESSAGES, "15888900", "[Web발신]\n삼성0000승인 김*수\n$text", postedAt)

    private fun pending(amount: Long, source: CardNotificationSource, postedAt: Instant = at) =
        PendingCardPayment(0, CardCompany.SAMSUNG, amount, postedAt, source)

    private fun stored() = repository.pending.value.map { it.copy(id = 0) }

    @Test
    fun disabled_recordsNothing() = runTest {
        settings.cardNotificationEnabled.value = false

        record(kakao("금액: 12,000원 일시불"))

        assertEquals(emptyList<PendingCardPayment>(), repository.pending.value)
    }

    @Test
    fun payment_addsPending() = runTest {
        record(kakao("금액: 12,000원 일시불"))

        assertEquals(listOf(pending(12_000, CardNotificationSource.KAKAO_TALK)), stored())
    }

    @Test
    fun sameAmountFromOtherSourceWithinWindow_isDuplicate() = runTest {
        record(kakao("금액: 12,000원 일시불"))
        record(sms("12,000원 일시불", at.plus(Duration.ofMinutes(2))))

        assertEquals(listOf(pending(12_000, CardNotificationSource.KAKAO_TALK)), stored())
    }

    @Test
    fun otherSourceArrivingEarlier_isDuplicateToo() = runTest {
        // 문자가 알림톡보다 먼저 와도 같은 결제로 본다
        record(sms("12,000원 일시불", at.plus(Duration.ofMinutes(1))))
        record(kakao("금액: 12,000원 일시불"))

        assertEquals(
            listOf(pending(12_000, CardNotificationSource.SMS, at.plus(Duration.ofMinutes(1)))),
            stored()
        )
    }

    @Test
    fun sameAmountFromSameSource_isSeparatePayment() = runTest {
        record(kakao("금액: 12,000원 일시불"))
        record(kakao("금액: 12,000원 일시불", at.plusSeconds(30)))

        assertEquals(
            listOf(
                pending(12_000, CardNotificationSource.KAKAO_TALK),
                pending(12_000, CardNotificationSource.KAKAO_TALK, at.plusSeconds(30))
            ),
            stored()
        )
    }

    @Test
    fun otherSourceAfterWindow_isSeparatePayment() = runTest {
        val later = at.plus(Duration.ofMinutes(3)).plusSeconds(1)
        record(kakao("금액: 12,000원 일시불"))
        record(sms("12,000원 일시불", later))

        assertEquals(
            listOf(
                pending(12_000, CardNotificationSource.KAKAO_TALK),
                pending(12_000, CardNotificationSource.SMS, later)
            ),
            stored()
        )
    }

    @Test
    fun otherSourceDifferentAmount_isSeparatePayment() = runTest {
        record(kakao("금액: 12,000원 일시불"))
        record(sms("8,000원 일시불", at.plusSeconds(10)))

        assertEquals(2, repository.pending.value.size)
    }

    @Test
    fun cancel_addsNoticeOnly() = runTest {
        record(kakao("승인취소 안내\n취소금액: 12,000원"))

        assertEquals(emptyList<PendingCardPayment>(), repository.pending.value)
        assertEquals(listOf(CardCancelNotice(1, 12_000, at)), repository.cancelNotices.value)
    }

    @Test
    fun ignored_recordsNothing() = runTest {
        record(CardNotification(CardNotification.KAKAO_TALK_PACKAGE, "이*희", "12,000원 보냈어", at))

        assertEquals(emptyList<PendingCardPayment>(), repository.pending.value)
        assertEquals(emptyList<CardCancelNotice>(), repository.cancelNotices.value)
    }

    // 다시 올라온 알림 거르기: 받는 곳마다 마지막 처리 시각

    @Test
    fun repostedWithSameTime_isIgnored() = runTest {
        // 앱이 다시 시작돼 메모리 기록이 빈 뒤, 기기를 다시 켜 같은 메시지가 다시 올라옴
        record(kakao("금액: 12,000원 일시불"))
        record(kakao("금액: 12,000원 일시불"))

        assertEquals(listOf(pending(12_000, CardNotificationSource.KAKAO_TALK)), stored())
    }

    @Test
    fun repostedAfterSaved_isIgnored() = runTest {
        record(sms("12,000원 일시불"))
        repository.recordPending(transaction(12_000), repository.pending.value.single().id)

        record(sms("12,000원 일시불"))

        assertEquals(emptyList<PendingCardPayment>(), repository.pending.value)
    }

    @Test
    fun repostedAfterSkipped_isIgnored() = runTest {
        record(sms("12,000원 일시불"))
        repository.skipPending(repository.pending.value.single().id)

        record(sms("12,000원 일시불"))

        assertEquals(emptyList<PendingCardPayment>(), repository.pending.value)
    }

    @Test
    fun newerMessageAfterSkipped_isRecorded() = runTest {
        record(sms("12,000원 일시불"))
        repository.skipPending(repository.pending.value.single().id)

        record(sms("8,000원 일시불", at.plusSeconds(1)))

        assertEquals(
            listOf(pending(8_000, CardNotificationSource.SMS, at.plusSeconds(1))),
            stored()
        )
    }

    @Test
    fun earlierOrSameTimeFromOtherSource_isNotAffected() = runTest {
        // 문자로 늦은 시각의 결제를 처리해도 알림톡의 더 이른 다른 결제는 따로 비교한다
        record(sms("12,000원 일시불", at.plus(Duration.ofMinutes(5))))
        record(kakao("금액: 8,000원 일시불"))

        assertEquals(
            listOf(
                pending(12_000, CardNotificationSource.SMS, at.plus(Duration.ofMinutes(5))),
                pending(8_000, CardNotificationSource.KAKAO_TALK)
            ),
            stored()
        )
    }

    @Test
    fun earlierFromOtherCardCompanySameSource_isNotAffected() = runTest {
        // 삼성카드 문자 뒤에 조금 늦게 도착한 현대카드 문자가 더 이른 시각이어도 버리지 않는다
        record(sms("12,000원 일시불", at.plusSeconds(30)))
        record(CardNotification(SAMSUNG_MESSAGES, "현대카드", "8,000원 일시불 승인", at))

        assertEquals(
            listOf(
                pending(12_000, CardNotificationSource.SMS, at.plusSeconds(30)),
                PendingCardPayment(0, CardCompany.HYUNDAI, 8_000, at, CardNotificationSource.SMS)
            ),
            stored()
        )
    }

    @Test
    fun cardApps_areKeptPerPackage() = runTest {
        // 같은 카드사라도 앱(삼성카드·모니모)이 다르면 따로 비교한다
        record(CardNotification(SAMSUNG_CARD_APP, null, "12,000원 승인", at.plusSeconds(30)))
        record(CardNotification(MONIMO_APP, null, "8,000원 승인", at))

        assertEquals(2, repository.pending.value.size)
        assertEquals(
            setOf("CARD_APP:$SAMSUNG_CARD_APP", "CARD_APP:$MONIMO_APP"),
            settings.cardNotificationProcessedAt.keys
        )
    }

    @Test
    fun repostedCancel_isIgnored() = runTest {
        record(kakao("승인취소 안내\n취소금액: 12,000원"))
        record(kakao("승인취소 안내\n취소금액: 12,000원"))

        assertEquals(listOf(CardCancelNotice(1, 12_000, at)), repository.cancelNotices.value)
    }

    @Test
    fun cancel_advancesProcessedTimeOfSameChannel() = runTest {
        // 결제·취소는 같은 곳에서 오므로 같은 시각을 함께 쓴다
        record(kakao("승인취소 안내\n취소금액: 12,000원", at.plusSeconds(10)))
        record(kakao("금액: 8,000원 일시불"))

        assertEquals(emptyList<PendingCardPayment>(), repository.pending.value)
    }

    @Test
    fun ignored_doesNotAdvanceProcessedTime() = runTest {
        // 늦은 시각의 친구 대화가 먼저 처리돼도 알림톡 결제를 버리지 않는다
        record(
            CardNotification(
                CardNotification.KAKAO_TALK_PACKAGE,
                "이*희",
                "12,000원 보냈어",
                at.plus(Duration.ofMinutes(2))
            )
        )
        record(kakao("금액: 8,000원 일시불"))

        assertEquals(listOf(pending(8_000, CardNotificationSource.KAKAO_TALK)), stored())
        assertEquals(setOf("KAKAO_TALK:SAMSUNG"), settings.cardNotificationProcessedAt.keys)
    }

    @Test
    fun processedTimeFarInFuture_isReset() = runTest {
        // 휴대폰 시계를 뒤로 돌린 경우. 저장된 시각이 지금보다 5분 넘게 미래면 없는 것으로 본다
        settings.cardNotificationProcessedAt["KAKAO_TALK:SAMSUNG"] = at.plus(Duration.ofDays(1))

        record(kakao("금액: 12,000원 일시불"))

        assertEquals(listOf(pending(12_000, CardNotificationSource.KAKAO_TALK)), stored())
        assertEquals(at, settings.cardNotificationProcessedAt["KAKAO_TALK:SAMSUNG"])
    }

    @Test
    fun processedTimeSlightlyAhead_isKept() = runTest {
        // 서버 시각이 기기보다 조금 앞선 정도(5분 이내)는 그대로 비교한다
        settings.cardNotificationProcessedAt["KAKAO_TALK:SAMSUNG"] = at.plus(Duration.ofMinutes(4))

        record(kakao("금액: 12,000원 일시불"))

        assertEquals(emptyList<PendingCardPayment>(), repository.pending.value)
    }

    private fun transaction(amount: Long) = Transaction(
        amount = amount,
        type = TransactionType.EXPENSE,
        categoryId = 1,
        date = LocalDate.of(2026, 12, 15),
        createdAt = at,
        paymentMethod = PaymentMethod.CARD
    )

    private companion object {
        const val SAMSUNG_MESSAGES = "com.samsung.android.messaging"
        const val SAMSUNG_CARD_APP = "kr.co.samsungcard.mpocket"
        const val MONIMO_APP = "net.ib.android.smcard"
    }
}
