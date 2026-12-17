package com.namhs.cashnote.domain.model

/**
 * 결제 알림을 읽는 카드사 (#130).
 *
 * 이름(name)을 감지한 결제와 함께 저장하므로 항목 이름을 바꾸면 migration이 필요하다.
 * 화면에 보이는 카드사 이름은 앱 이름(예: 모니모)이 아니라 strings.xml에 따로 정한다.
 *
 * @property appPackages 이 카드사의 결제 알림을 보내는 앱 패키지. 이 앱의 알림은 내용을 보지 않고 출처로 인정한다
 * @property names 카카오톡 알림톡 채널 이름이나 문자 보낸 사람·첫머리에 쓰이는 카드사 이름
 */
enum class CardCompany(val appPackages: Set<String>, val names: Set<String>) {
    SAMSUNG(
        appPackages = setOf(
            "kr.co.samsungcard.mpocket", // 삼성카드
            "net.ib.android.smcard" // 모니모
        ),
        names = setOf("삼성카드")
    ),
    SHINHAN(
        appPackages = setOf("com.shcard.smartpay"), // 신한 SOL페이
        names = setOf("신한카드")
    ),
    HYUNDAI(
        appPackages = setOf("com.hyundaicard.appcard"), // 현대카드
        names = setOf("현대카드")
    ),
    KB(
        appPackages = setOf(
            "com.kbcard.cxh.appcard", // KB Pay
            "com.kbcard.kbkookmincard" // KB국민카드
        ),
        names = setOf("KB국민카드", "국민카드")
    ),
    LOTTE(
        appPackages = setOf("com.lcacApp"), // 디지로카. 대소문자를 그대로 비교한다
        names = setOf("롯데카드")
    ),
    WOORI(
        appPackages = setOf("com.wooricard.smartapp"), // 우리WON카드
        names = setOf("우리카드")
    ),
    HANA(
        appPackages = setOf(
            "com.hanaskcard.paycla", // 하나Pay
            "com.hanaskcard.rocomo.potal" // 하나카드
        ),
        names = setOf("하나카드")
    ),
    BC(
        appPackages = setOf("kvp.jjy.MispAndroid320"), // 페이북
        names = setOf("BC카드", "비씨카드")
    ),
    NH(
        appPackages = setOf("nh.smart.nhallonepay"), // NH pay
        names = setOf("NH농협카드", "농협카드")
    )
}
