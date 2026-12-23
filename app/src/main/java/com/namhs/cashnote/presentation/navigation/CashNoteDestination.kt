package com.namhs.cashnote.presentation.navigation

import com.namhs.cashnote.presentation.applock.AppLockPinMode
import kotlinx.serialization.Serializable

// type-safe navigation 라우트. 화면 이동 인자는 이 객체의 프로퍼티로 넘긴다
sealed interface CashNoteDestination {
    // 하단 탭: 홈(월별 내역)
    @Serializable
    data object Home : CashNoteDestination

    // 하단 탭: 통계
    @Serializable
    data object Statistics : CashNoteDestination

    // 하단 탭: 설정
    @Serializable
    data object Settings : CashNoteDestination

    // 설정 > 카테고리 관리 화면 (탭 아님)
    @Serializable
    data object CategoryManage : CashNoteDestination

    // 설정 > 반복 거래 목록 화면 (탭 아님, #104)
    @Serializable
    data object RecurringList : CashNoteDestination

    // 반복 거래 추가·수정 화면 (탭 아님, #104). recurringId가 0이면 새 반복 거래
    // recurringId 이름을 바꾸면 RecurringEditViewModel.ARG_RECURRING_ID도 같이 바꾼다
    @Serializable
    data class RecurringEdit(val recurringId: Long = 0) : CashNoteDestination

    // 금액 입력 대기 목록 (탭 아님, #187). 홈 카드와 반복 거래 목록 맨 위 줄에서 연다
    @Serializable
    data object PendingPaymentList : CashNoteDestination

    // 설정 > 앱 잠금 켜기·PIN 변경·잠금 끄기의 PIN 입력 화면 (탭 아님, #150)
    // mode 이름을 바꾸면 AppLockPinViewModel.ARG_MODE도 같이 바꾼다
    @Serializable
    data class AppLockPin(val mode: AppLockPinMode) : CashNoteDestination

    // 카드 결제 기록 대기 목록 (탭 아님, #130). 홈 카드에서 연다
    @Serializable
    data object CardPaymentList : CashNoteDestination

    // 설정 > 카드 결제 알림으로 입력 켜기·끄기 (탭 아님, #130)
    @Serializable
    data object CardNotificationSettings : CashNoteDestination

    // 설정 > 빠른 기록 방법 안내 화면 (탭 아님, #247)
    @Serializable
    data object QuickRecord : CashNoteDestination

    // 설정 > 오픈소스 라이선스 화면 (탭 아님)
    @Serializable
    data object OssLicenses : CashNoteDestination

    // 설정 > 사용법 보기 (탭 아님). 처음 실행 때의 안내는 NavHost 밖에서 그린다
    @Serializable
    data object Onboarding : CashNoteDestination

    // 내역 입력·수정 화면 (탭 아님). transactionId가 0이면 새 거래, 아니면 그 거래를 수정한다.
    // 새 거래에서 recurringId가 0이 아니면 그 반복 거래 내용과 recurringDueDate(epochDay) 날짜로 채운다 (#104)
    // 이름을 바꾸면 TransactionEditViewModel의 ARG_ 상수도 같이 바꾼다
    @Serializable
    data class TransactionEdit(
        val transactionId: Long = 0,
        val recurringId: Long = 0,
        val recurringDueDate: Long = 0,
        // 새 거래에서 0이 아니면 그 카드 결제 대기(알림의 금액·날짜·카드사)로 채운다 (#130)
        val cardPaymentId: Long = 0
    ) : CashNoteDestination
}
