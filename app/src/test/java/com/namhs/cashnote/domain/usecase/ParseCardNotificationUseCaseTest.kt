package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotification
import com.namhs.cashnote.domain.model.CardNotificationResult
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.CardNotificationSource.CARD_APP
import com.namhs.cashnote.domain.model.CardNotificationSource.KAKAO_TALK
import com.namhs.cashnote.domain.model.CardNotificationSource.SMS
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// 실제 문구가 아닌 가짜 샘플. 1.3 내부 테스트에서 실제 알림으로 확인 필요.
// 알려진 카드 결제 알림 모양(머리 줄, 괄호, 줄바꿈, 쉼표)을 흉내 냈고, 이름·카드번호·가맹점·누적 금액은 지어낸 값이다

/** 카드 결제 알림의 출처 판정, 취소 판정, 금액 추출 (#130) */
class ParseCardNotificationUseCaseTest {
    private val parse = ParseCardNotificationUseCase()
    private val postedAt = Instant.parse("2026-12-15T03:34:00Z")

    private fun notification(packageName: String, title: String?, text: String?) =
        CardNotification(packageName, title, text, postedAt)

    private fun kakao(title: String?, text: String?) =
        notification(CardNotification.KAKAO_TALK_PACKAGE, title, text)

    private fun sms(sender: String?, text: String?) = notification(SAMSUNG_MESSAGES, sender, text)

    private fun payment(
        amount: Long,
        source: CardNotificationSource,
        company: CardCompany = CardCompany.SAMSUNG
    ) = CardNotificationResult.Payment(company, amount, postedAt, source)

    private fun cancellation(amount: Long, source: CardNotificationSource) =
        CardNotificationResult.Cancellation(CardCompany.SAMSUNG, amount, postedAt, source)

    // 삼성카드 카카오톡 알림톡 (제목 "삼성카드")

    @Test
    fun kakao_lumpSum_isPayment() {
        val text = """
            삼성카드 승인 안내
            김*수님
            카드: 삼성카드(0000)
            금액: 12,000원 일시불
            일시: 12/15 12:34
            가맹점: 가나다식당
            누적금액: 345,600원
        """.trimIndent()

        assertEquals(payment(12_000, KAKAO_TALK), parse(kakao("삼성카드", text)))
    }

    @Test
    fun kakao_installment_isFullAmount() {
        val text = """
            삼성카드 승인 안내
            김*수님
            카드: 삼성카드(0000)
            금액: 360,000원 3개월
            일시: 12/15 12:34
            가맹점: 라마바전자
            누적금액: 705,600원
        """.trimIndent()

        assertEquals(payment(360_000, KAKAO_TALK), parse(kakao("삼성카드", text)))
    }

    @Test
    fun kakao_cancel_isCancellation() {
        val text = """
            삼성카드 승인취소 안내
            김*수님
            카드: 삼성카드(0000)
            취소금액: 12,000원 일시불
            일시: 12/15 13:10
            가맹점: 가나다식당
        """.trimIndent()

        assertEquals(
            cancellation(12_000, CardNotificationSource.KAKAO_TALK),
            parse(kakao("삼성카드", text))
        )
    }

    // 삼성카드 문자: 보낸 사람이 "삼성카드" 또는 번호, 본문이 "[Web발신]" + "삼성1234승인" 또는 "[삼성카드]"

    @Test
    fun sms_numberSender_webHeaderAndShortName_isPayment() {
        val text = """
            [Web발신]
            삼성0000승인 김*수
            12,000원 일시불
            12/15 12:34 가나다식당
            누적345,600원
        """.trimIndent()

        assertEquals(payment(12_000, SMS), parse(sms("15888900", text)))
    }

    @Test
    fun sms_numberSender_bracketName_isPayment() {
        val text = """
            [Web발신]
            [삼성카드]
            김*수님 12,000원 일시불 승인
            12/15 12:34 가나다식당
        """.trimIndent()

        assertEquals(payment(12_000, SMS), parse(sms("15888900", text)))
    }

    @Test
    fun sms_bracketNameWithoutWebHeader_isPayment() {
        assertEquals(
            payment(12_000, SMS),
            parse(sms("15888900", "[삼성카드] 김*수님 12,000원 일시불 승인 12/15 12:34 가나다식당"))
        )
    }

    @Test
    fun sms_namedSender_isPaymentWithoutHeadName() {
        // 연락처에 "삼성카드"로 저장돼 있으면 본문 첫머리를 보지 않는다
        val text = """
            [Web발신]
            김*수님 12,000원 일시불 승인
        """.trimIndent()

        assertEquals(payment(12_000, SMS), parse(sms("삼성카드", text)))
    }

    @Test
    fun sms_installment_isFullAmount() {
        val text = """
            [Web발신]
            삼성0000승인 김*수
            2,350,000원 3개월
            12/15 12:34 라마바전자
            누적2,695,600원
        """.trimIndent()

        assertEquals(payment(2_350_000, SMS), parse(sms("15888900", text)))
    }

    @Test
    fun sms_cancel_isCancellation() {
        val text = """
            [Web발신]
            삼성0000취소 김*수
            12,000원 일시불
            12/15 13:10 가나다식당
        """.trimIndent()

        assertEquals(
            cancellation(12_000, CardNotificationSource.SMS),
            parse(sms("15888900", text))
        )
    }

    @Test
    fun sms_otherCardNames_areRecognized() {
        assertEquals(
            payment(8_500, SMS, CardCompany.KB),
            parse(sms("15881688", "[Web발신]\n[KB국민카드]0000승인\n김*수님\n8,500원 일시불"))
        )
        assertEquals(
            payment(8_500, SMS, CardCompany.SHINHAN),
            parse(sms("15447200", "[Web발신]\n신한카드(0000)승인 김*수 8,500원(일시불)"))
        )
    }

    // 카드사 앱 푸시

    @Test
    fun cardApp_isPaymentByPackage() {
        assertEquals(
            payment(45_000, CARD_APP, CardCompany.HYUNDAI),
            parse(notification("com.hyundaicard.appcard", "결제 알림", "45,000원 결제가 승인되었습니다"))
        )
    }

    @Test
    fun cardApp_withoutAmount_isIgnored() {
        assertEquals(
            CardNotificationResult.Ignored,
            parse(notification("com.hyundaicard.appcard", "이벤트", "이번 주 혜택을 확인하세요"))
        )
    }

    @Test
    fun cancelWithoutAmount_isIgnored() {
        assertEquals(
            CardNotificationResult.Ignored,
            parse(kakao("삼성카드", "결제가 취소되었습니다"))
        )
    }

    // 카드사 알림이 아니면 무시

    @Test
    fun kakao_friendChat_isIgnored() {
        assertEquals(
            CardNotificationResult.Ignored,
            parse(kakao("이*희", "삼성카드로 12,000원 냈어"))
        )
    }

    @Test
    fun kakao_adChannel_isIgnored() {
        assertEquals(
            CardNotificationResult.Ignored,
            parse(kakao("가나다쇼핑", "[광고] 오늘만 12,000원 할인 쿠폰"))
        )
    }

    @Test
    fun sms_ordinary_isIgnored() {
        assertEquals(
            CardNotificationResult.Ignored,
            parse(sms("01000000000", "[Web발신]\n택배가 도착했습니다. 착불 3,000원"))
        )
    }

    @Test
    fun sms_cardNameOnlyInMiddle_isIgnored() {
        assertEquals(
            CardNotificationResult.Ignored,
            parse(sms("01000000000", "오늘 점심 삼성카드로 12,000원 냈어"))
        )
    }

    @Test
    fun sms_cardNameStartingSentence_isIgnored() {
        // 첫머리에 이름이 있어도 문장으로 이어지면 카드사 문자로 보지 않는다
        assertEquals(
            CardNotificationResult.Ignored,
            parse(sms("01000000000", "삼성카드로 12,000원 냈어"))
        )
    }

    @Test
    fun otherApp_isIgnored() {
        assertEquals(
            CardNotificationResult.Ignored,
            parse(notification("com.example.shopping", "삼성카드", "12,000원 결제 완료"))
        )
    }

    @Test
    fun missingTitleOrText_isIgnored() {
        assertEquals(CardNotificationResult.Ignored, parse(kakao(null, "12,000원")))
        assertEquals(CardNotificationResult.Ignored, parse(kakao("삼성카드", null)))
        assertEquals(CardNotificationResult.Ignored, parse(sms("15888900", null)))
    }

    // 금액 추출

    @Test
    fun amount_withAndWithoutComma() {
        assertEquals(12_000L, extractCardAmount("12,000원"))
        assertEquals(12_000L, extractCardAmount("12000원"))
        assertEquals(12_000L, extractCardAmount("금액 12,000 원"))
    }

    @Test
    fun amount_large() {
        assertEquals(3_450_000L, extractCardAmount("3,450,000원 일시불"))
    }

    @Test
    fun amount_severalNumbers_takesFirstPaymentAmount() {
        // 카드번호·시각·할부 개월은 "원"이 아니고, 누적·한도 금액은 건너뛴다
        assertEquals(
            59_000L,
            extractCardAmount("삼성0000승인 12/15 12:34\n누적 1,234,000원\n59,000원 6개월\n잔여한도 800,000원")
        )
    }

    @Test
    fun amount_none_isNull() {
        assertNull(extractCardAmount("결제가 승인되었습니다"))
        assertNull(extractCardAmount("USD 12.00 해외승인"))
        assertNull(extractCardAmount("누적 345,600원"))
    }

    @Test
    fun amount_zeroOrOverLimit_isNull() {
        assertNull(extractCardAmount("0원"))
        assertNull(extractCardAmount("1,000,000,000,000원"))
    }

    private companion object {
        const val SAMSUNG_MESSAGES = "com.samsung.android.messaging"
    }
}
