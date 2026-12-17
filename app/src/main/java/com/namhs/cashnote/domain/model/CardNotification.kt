package com.namhs.cashnote.domain.model

import java.time.Instant

/**
 * 카드 결제인지 판정할 알림 하나 (#130). 시스템 알림을 이 모양으로 바꿔 넘긴다.
 *
 * 알림 원문은 판정하는 동안만 메모리에 두고 어디에도 저장하지 않는다.
 * 로그에 원문이 남지 않도록 [toString]에는 패키지와 시각만 넣는다.
 *
 * @property title 알림 제목. 카카오톡은 채널 이름, 문자는 보낸 사람(연락처 이름 또는 번호)
 * @property text 알림 본문
 * @property postedAt 알림이 온 시각
 */
data class CardNotification(
    val packageName: String,
    val title: String?,
    val text: String?,
    val postedAt: Instant
) {
    override fun toString(): String =
        "CardNotification(packageName=$packageName, postedAt=$postedAt)"

    companion object {
        /** 카드사 알림톡을 받는 카카오톡 */
        const val KAKAO_TALK_PACKAGE = "com.kakao.talk"

        /** 카드사 문자를 알림으로 보여 주는 기본 문자 앱. 문자는 READ_SMS 없이 알림으로만 읽는다 */
        val SMS_PACKAGES: Set<String> = setOf(
            "com.samsung.android.messaging", // 삼성 메시지
            "com.google.android.apps.messaging" // Google 메시지
        )

        /** 카드 결제 알림이 올 수 있는 앱인지. 아니면 알림 내용을 읽지 않고 버린다 */
        fun isCandidatePackage(packageName: String): Boolean = packageName == KAKAO_TALK_PACKAGE ||
            packageName in SMS_PACKAGES ||
            CardCompany.entries.any { packageName in it.appPackages }
    }
}
