package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotification
import com.namhs.cashnote.domain.model.CardNotificationResult
import com.namhs.cashnote.domain.model.CardNotificationSource
import javax.inject.Inject

/**
 * 알림 하나가 카드 결제·취소인지 판정하고 금액을 찾는다 (#130).
 *
 * 카드사마다 문구가 달라 가맹점·할부 같은 내용은 해석하지 않고 금액만 찾는다. 판정 순서:
 * 1. 출처: 어느 카드사의 알림인지 정한다. 카드사 알림이 아니면 본문을 읽기 전에 버린다
 * 2. 취소: 본문에 "취소"가 있으면 결제가 아니라 취소로 본다
 * 3. 금액: "12,000원" 모양의 금액을 찾는다. 못 찾으면 버린다
 *
 * 할부 결제도 전액을 금액으로 낸다. 원문은 결과에 담지 않고 로그에도 남기지 않는다
 */
class ParseCardNotificationUseCase @Inject constructor() {
    operator fun invoke(notification: CardNotification): CardNotificationResult {
        val company = findCardCompany(notification) ?: return CardNotificationResult.Ignored
        val text = notification.text ?: return CardNotificationResult.Ignored
        val amount = extractCardAmount(text) ?: return CardNotificationResult.Ignored
        return if (CANCEL_WORD in text) {
            CardNotificationResult.Cancellation(amount, notification.postedAt)
        } else {
            CardNotificationResult.Payment(
                company = company,
                amount = amount,
                postedAt = notification.postedAt,
                source = sourceOf(notification.packageName)
            )
        }
    }

    /** 출처가 확정된 알림이 온 곳. 카카오톡·문자 앱이 아니면 카드사 앱이다 */
    private fun sourceOf(packageName: String): CardNotificationSource = when (packageName) {
        CardNotification.KAKAO_TALK_PACKAGE -> CardNotificationSource.KAKAO_TALK
        in CardNotification.SMS_PACKAGES -> CardNotificationSource.SMS
        else -> CardNotificationSource.CARD_APP
    }

    /** 1단계: 출처. 패키지로 먼저 거르고, 카카오톡·문자는 제목이나 본문 첫머리의 카드사 이름을 본다 */
    private fun findCardCompany(notification: CardNotification): CardCompany? {
        val packageName = notification.packageName
        CardCompany.entries.firstOrNull { packageName in it.appPackages }?.let { return it }
        return when (packageName) {
            CardNotification.KAKAO_TALK_PACKAGE -> companyByName(notification.title)

            in CardNotification.SMS_PACKAGES ->
                companyByName(notification.title) ?: companyByHeadLine(notification.text)

            else -> null
        }
    }

    /** 알림톡 채널 이름·문자 보낸 사람이 카드사 이름과 정확히 같을 때만. 번호나 다른 채널은 null */
    private fun companyByName(title: String?): CardCompany? {
        val name = title?.trim() ?: return null
        return CardCompany.entries.firstOrNull { name in it.names }
    }

    /**
     * 문자 본문 첫 줄이 카드사 이름으로 시작할 때만. "[Web발신]" 같은 머리는 건너뛴다.
     * "[삼성카드]", "삼성카드(1234)", "삼성1234승인"처럼 이름 뒤가 끊기거나 숫자가 오는 모양만 인정하고,
     * "삼성카드로 냈어"처럼 문장으로 이어지거나 본문 중간에만 나오는 이름은 인정하지 않는다
     */
    private fun companyByHeadLine(text: String?): CardCompany? {
        val head = headLine(text ?: return null).removePrefix("[")
        return CardCompany.entries.firstOrNull { company ->
            company.names.any { name ->
                head.startsWith(name) && head.getOrNull(name.length).isNameEnd()
            } || company.names.any { name ->
                // 이름에서 "카드"를 뺀 짧은 이름은 바로 뒤에 카드번호가 올 때만 인정한다
                val short = name.removeSuffix(CARD_SUFFIX)
                short != name && head.startsWith(short) &&
                    head.getOrNull(short.length)?.isDigit() == true
            }
        }
    }

    /** 앞쪽 "[Web발신]"·"[국외발신]" 같은 머리와 빈 줄을 건너뛴 첫 줄 */
    private fun headLine(text: String): String {
        var rest = text.trimStart()
        while (true) {
            val header = SENDER_HEADER.matchAt(rest, 0) ?: break
            rest = rest.substring(header.range.last + 1).trimStart()
        }
        return rest.lineSequence().first().trim()
    }

    private fun Char?.isNameEnd(): Boolean =
        this == null || this == ']' || this == '(' || isWhitespace() || isDigit()

    private companion object {
        const val CANCEL_WORD = "취소"
        const val CARD_SUFFIX = "카드"
        val SENDER_HEADER = Regex("""\[[^\]\n]*발신\]""")
    }
}

/**
 * 결제 알림 본문에서 금액을 찾는다 (#130). 못 찾으면 null.
 *
 * "12,000원", "12000원", "12,000 원" 모양만 본다. 여러 개면 첫 번째를 쓰되,
 * 바로 앞에 누적·잔여·한도·남은이 붙은 금액은 결제 금액이 아니므로 건너뛴다.
 * 할부 개월("3개월")은 "원"이 아니라 걸리지 않는다. 0원이나 입력 상한(12자리)을 넘으면 null
 */
internal fun extractCardAmount(text: String): Long? {
    val amount = AMOUNT.findAll(text).firstOrNull { match ->
        val before = text.substring(0, match.range.first).trimEnd(' ', ':')
        NOT_PAYMENT_LABELS.none { it in before.takeLast(LABEL_WINDOW) }
    } ?: return null
    val digits = amount.groupValues[1].replace(",", "")
    if (digits.length > MAX_AMOUNT_DIGITS) return null
    return digits.toLong().takeIf { it > 0 }
}

private val AMOUNT = Regex("""(?<![0-9,])([0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?![0-9,])\s?원""")
private val NOT_PAYMENT_LABELS = listOf("누적", "잔여", "한도", "남은")

/** 금액 바로 앞에서 이름표를 찾는 글자 수. "누적금액", "사용가능한도"까지 잡는다 */
private const val LABEL_WINDOW = 6

/** 입력 화면 금액 상한과 같다 */
private const val MAX_AMOUNT_DIGITS = 12
