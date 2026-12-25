package com.namhs.cashnote.data.backup

import kotlinx.serialization.Serializable

// 백업 파일(JSON) 형식 1의 직렬화 클래스 (#124).
// Room Entity와 따로 두어 DB 구조가 바뀌어도 파일 형식이 함께 바뀌지 않게 한다. 변환은 BackupMapper에서 한다.
// 앞으로 필드를 추가하면 기본값을 두어, 그 필드가 없는 예전 파일도 읽히게 한다.

/** 백업 파일 최상위. [app]·[formatVersion]은 BackupFormat이 먼저 따로 확인한다 */
@Serializable
data class BackupFileV1Dto(
    /** 이 앱의 백업 파일인지 확인하는 값. [BackupFormat.APP_ID] */
    val app: String,
    /** 백업 파일 형식 버전. DB 스키마 버전과 별개다 */
    val formatVersion: Int,
    /** 만든 앱의 versionName·versionCode. 참고용 */
    val appVersionName: String = "",
    val appVersionCode: Int = 0,
    /** 만든 앱의 DB 스키마 버전. 참고용이며 복원 검증에는 쓰지 않는다 */
    val databaseVersion: Int = 0,
    /** 만든 시각. ISO-8601 UTC (예: 2026-12-11T03:15:30.123Z) */
    val createdAt: String = "",
    val settings: SettingsBackupDto = SettingsBackupDto(),
    val categories: List<CategoryBackupDto> = emptyList(),
    val transactions: List<TransactionBackupDto> = emptyList(),
    val budgets: List<BudgetBackupDto> = emptyList(),
    /** 반복 거래(#104). 1.2 출시 전에 형식 1에 더했으므로, 이 필드가 없는 파일은 빈 목록으로 읽는다 */
    val recurringTransactions: List<RecurringTransactionBackupDto> = emptyList(),
    /** 금액 입력 대기 결제(#187). 1.2 출시 뒤 형식 1에 더했으므로, 이 필드가 없는 파일은 빈 목록으로 읽는다 */
    val recurringPendingPayments: List<RecurringPendingPaymentBackupDto> = emptyList(),
    /** 카드 할부(#307). 1.8에서 형식 1에 더했으므로, 이 필드가 없는 파일은 빈 목록으로 읽는다 */
    val installments: List<InstallmentBackupDto> = emptyList()
)

/** 설정 중 옮길 값만 담는다. 온보딩 완료·예산 알림 보낸 기록은 기기 상태라 넣지 않는다 */
@Serializable
data class SettingsBackupDto(
    /** 거래 입력의 기본 통화. 원화면 null */
    val defaultCurrency: String? = null,
    /** ThemeMode 이름 */
    val themeMode: String = "SYSTEM",
    val reminderEnabled: Boolean = false,
    /** 기록 알림 시각. HH:mm */
    val reminderTime: String = "21:00",
    val budgetAlertEnabled: Boolean = false,
    /** 알림창 지출 요약(#261). 1.6에서 형식 1에 더했으므로, 이 필드가 없는 파일은 꺼짐으로 읽는다 */
    val statusBarEnabled: Boolean = false
)

@Serializable
data class CategoryBackupDto(
    val id: Long,
    val name: String,
    /** TransactionType 이름 */
    val type: String,
    val icon: String,
    /** 0xAARRGGBB */
    val color: Long,
    val sortOrder: Int = 0
)

@Serializable
data class TransactionBackupDto(
    val id: Long,
    /** 원 단위 금액 */
    val amount: Long,
    /** TransactionType 이름 */
    val type: String,
    val categoryId: Long,
    val memo: String = "",
    /** 거래일. yyyy-MM-dd */
    val date: String,
    /** 생성 시각. ISO-8601 UTC */
    val createdAt: String,
    /** PaymentMethod 이름 */
    val paymentMethod: String = "OTHER",
    /** 외화 거래면 통화·원금액·적용 환율, 원화 거래면 null */
    val foreign: ForeignAmountBackupDto? = null,
    /** 할부 회차면 할부 id와 회차(1부터), 아니면 둘 다 null (#307). 1.8에서 더했다 */
    val installmentId: Long? = null,
    val installmentRound: Int? = null
)

/** 카드 할부 하나 (#307). 회차별 금액은 이 할부를 가리키는 거래에 있다 */
@Serializable
data class InstallmentBackupDto(
    val id: Long,
    /** 산 금액. 원 단위이고 이자는 포함하지 않는다 */
    val totalAmount: Long,
    val months: Int,
    /** 연 이자율(%). BigDecimal 문자열, 무이자면 null */
    val interestRate: String? = null,
    /** 산 날. yyyy-MM-dd */
    val firstDate: String,
    /** 생성 시각. ISO-8601 UTC */
    val createdAt: String
)

/** BigDecimal은 정밀도를 지키려고 문자열(toPlainString)로 쓴다 */
@Serializable
data class ForeignAmountBackupDto(
    val currencyCode: String,
    val amount: String,
    val appliedRate: String
)

@Serializable
data class RecurringTransactionBackupDto(
    val id: Long,
    val name: String,
    /** 원 단위 금액 */
    val amount: Long,
    /** TransactionType 이름 */
    val type: String,
    val categoryId: Long,
    /** PaymentMethod 이름 */
    val paymentMethod: String = "OTHER",
    /** 결제일. 1~31 */
    val dayOfMonth: Int,
    /** 시작일. yyyy-MM-dd */
    val startDate: String,
    val enabled: Boolean = true,
    /** 처리한 마지막 결제일. yyyy-MM-dd, 없으면 null. 복원 뒤 같은 달이 다시 기록되지 않게 그대로 옮긴다 */
    val lastRecordedDate: String? = null,
    /** 금액이 매달 바뀌는지(#104). 이 필드가 없는 예전 파일은 false(금액 고정)로 읽는다 */
    val amountVaries: Boolean = false
)

/**
 * 금액 입력 대기 결제 하나 (#187). (반복 거래, 결제일)로 구분하므로 행 id는 쓰지 않고 복원 때 새로 만든다.
 * 반복 거래 id는 복원 때 파일 값 그대로 들어가므로 [recurringId]도 같은 반복 거래를 가리킨다
 */
@Serializable
data class RecurringPendingPaymentBackupDto(
    val recurringId: Long,
    /** 결제일. yyyy-MM-dd */
    val dueDate: String
)

@Serializable
data class BudgetBackupDto(
    /** 적용 시작 월. yyyy-MM */
    val startMonth: String,
    val amount: Long
)
