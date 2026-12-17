package com.namhs.cashnote.domain.model

/**
 * 카드 결제 알림이 온 곳 (#130). 같은 결제가 여러 곳으로 함께 올 수 있어 중복을 가릴 때 쓴다.
 *
 * 이름(name)을 감지한 결제와 함께 저장하므로 항목 이름을 바꾸면 migration이 필요하다.
 */
enum class CardNotificationSource {
    /** 카드사 앱 푸시 */
    CARD_APP,

    /** 카카오톡 알림톡 */
    KAKAO_TALK,

    /** 문자 */
    SMS
}
