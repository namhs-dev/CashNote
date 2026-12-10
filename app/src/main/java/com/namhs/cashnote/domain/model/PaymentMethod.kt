package com.namhs.cashnote.domain.model

/**
 * 거래의 결제수단. 수입 거래에서는 입금 방법을 뜻한다.
 *
 * 이름(name)이 DB에 그대로 저장되므로 항목 이름을 바꾸면 migration이 필요하다.
 * 항목을 추가하는 것은 migration 없이 된다. 모르는 이름은 [OTHER]로 읽는다(Converters).
 */
enum class PaymentMethod {
    CASH,
    CARD,

    /** 월급·지원금 입금, 송금, 공과금 자동이체 등 계좌에서 바로 주고받는 거래 (1.1부터) */
    BANK_TRANSFER,

    /** 상품권·포인트·기프티콘 등. 결제수단을 기록하기 전에 저장한 거래도 여기에 든다 */
    OTHER
}
