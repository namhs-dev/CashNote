package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotification
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.testing.FakeCardPaymentRepository
import com.namhs.cashnote.testing.FakeSettingsRepository
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

// 실제 문구가 아닌 가짜 샘플. 1.3 내부 테스트에서 실제 알림으로 확인 필요

/** 카드 결제 알림을 결제 대기·취소 안내로 남기고 다른 출처의 중복을 거른다 (#130) */
class RecordCardNotificationUseCaseTest {
    private val settings = FakeSettingsRepository().apply { cardNotificationEnabled.value = true }
    private val repository = FakeCardPaymentRepository()
    private val record = RecordCardNotificationUseCase(
        settings,
        ParseCardNotificationUseCase(),
        repository
    )
    private val at = Instant.parse("2026-12-15T03:34:00Z")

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

    private companion object {
        const val SAMSUNG_MESSAGES = "com.samsung.android.messaging"
    }
}
