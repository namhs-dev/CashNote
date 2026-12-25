package com.namhs.cashnote.data.repository.mapper

import com.namhs.cashnote.data.backup.BackupContent
import com.namhs.cashnote.data.backup.BackupSettings
import com.namhs.cashnote.data.backup.BudgetBackupDto
import com.namhs.cashnote.data.backup.CategoryBackupDto
import com.namhs.cashnote.data.backup.ForeignAmountBackupDto
import com.namhs.cashnote.data.backup.InstallmentBackupDto
import com.namhs.cashnote.data.backup.RecurringPendingPaymentBackupDto
import com.namhs.cashnote.data.backup.RecurringTransactionBackupDto
import com.namhs.cashnote.data.backup.SettingsBackupDto
import com.namhs.cashnote.data.backup.TransactionBackupDto
import com.namhs.cashnote.data.local.entity.BudgetEntity
import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.data.local.entity.InstallmentEntity
import com.namhs.cashnote.data.local.entity.RecurringPendingPaymentEntity
import com.namhs.cashnote.data.local.entity.RecurringTransactionEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.domain.model.TransactionType
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

// 백업 DTO ↔ Entity·설정 변환 (#124).
// DTO → Entity에서 형식이 틀린 값(날짜, 숫자, 모르는 거래 유형)은 예외를 던지고, BackupFormat이 잡아 결과로 바꾼다.

fun CategoryEntity.toBackupDto(): CategoryBackupDto = CategoryBackupDto(
    id = id,
    name = name,
    type = type.name,
    icon = icon,
    color = color,
    sortOrder = sortOrder
)

fun CategoryBackupDto.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    name = name,
    type = TransactionType.valueOf(type),
    icon = icon,
    color = color,
    sortOrder = sortOrder
)

fun TransactionEntity.toBackupDto(): TransactionBackupDto = TransactionBackupDto(
    id = id,
    amount = amount,
    type = type.name,
    categoryId = categoryId,
    memo = memo,
    date = date.toString(),
    createdAt = createdAt.toString(),
    paymentMethod = paymentMethod.name,
    foreign = toForeignBackupDto(),
    installmentId = installmentId,
    installmentRound = installmentRound
)

/** 통화·원금액·환율이 모두 있을 때만 외화 거래로 쓴다 (TransactionMapper와 같은 기준) */
private fun TransactionEntity.toForeignBackupDto(): ForeignAmountBackupDto? {
    val code = currencyCode ?: return null
    val foreignAmount = foreignAmount ?: return null
    val rate = appliedRate ?: return null
    return ForeignAmountBackupDto(
        currencyCode = code,
        amount = foreignAmount.toPlainString(),
        appliedRate = rate.toPlainString()
    )
}

fun TransactionBackupDto.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    amount = amount,
    type = TransactionType.valueOf(type),
    categoryId = categoryId,
    memo = memo,
    date = LocalDate.parse(date),
    createdAt = Instant.parse(createdAt),
    currencyCode = foreign?.currencyCode,
    foreignAmount = foreign?.amount?.let(::BigDecimal),
    appliedRate = foreign?.appliedRate?.let(::BigDecimal),
    // 나중 버전에서 추가한 결제수단은 OTHER로 읽는다 (Converters와 같은 정책)
    paymentMethod = PaymentMethod.entries.firstOrNull { it.name == paymentMethod }
        ?: PaymentMethod.OTHER,
    installmentId = installmentId,
    installmentRound = installmentRound
)

fun InstallmentEntity.toBackupDto(): InstallmentBackupDto = InstallmentBackupDto(
    id = id,
    totalAmount = totalAmount,
    months = months,
    interestRate = interestRate?.toPlainString(),
    firstDate = firstDate.toString(),
    createdAt = createdAt.toString()
)

fun InstallmentBackupDto.toEntity(): InstallmentEntity = InstallmentEntity(
    id = id,
    totalAmount = totalAmount,
    months = months,
    interestRate = interestRate?.let(::BigDecimal),
    firstDate = LocalDate.parse(firstDate),
    createdAt = Instant.parse(createdAt)
)

/**
 * 1회차부터 끝까지 회차가 다 있는 할부만 남긴다 (#307).
 * 할부가 없거나 회차가 빠진 거래는 할부 연결을 떼어 일반 거래로 둔다. 금액은 그대로라 합계는 바뀌지 않는다.
 * 앱에서 만든 파일에서는 생기지 않고, 그대로 넣으면 외래 키 오류가 나거나 할부 전체를 고칠 수 없다
 */
fun BackupContent.keepCompleteInstallments(): BackupContent {
    val roundsById = transactions.groupBy({ it.installmentId }, { it.installmentRound })
    val complete = installments.filter { installment ->
        val rounds = roundsById[installment.id].orEmpty()
        rounds.size == installment.months && rounds.toSet() == (1..installment.months).toSet()
    }
    val completeIds = complete.map { it.id }.toSet()
    return copy(
        transactions = transactions.map { transaction ->
            if (transaction.installmentId in completeIds) {
                transaction
            } else {
                transaction.copy(installmentId = null, installmentRound = null)
            }
        },
        installments = complete
    )
}

fun RecurringTransactionEntity.toBackupDto(): RecurringTransactionBackupDto =
    RecurringTransactionBackupDto(
        id = id,
        name = name,
        amount = amount,
        type = type.name,
        categoryId = categoryId,
        paymentMethod = paymentMethod.name,
        dayOfMonth = dayOfMonth,
        startDate = startDate.toString(),
        enabled = enabled,
        lastRecordedDate = lastRecordedDate?.toString(),
        amountVaries = amountVaries
    )

fun RecurringTransactionBackupDto.toEntity(): RecurringTransactionEntity =
    RecurringTransactionEntity(
        id = id,
        name = name,
        amount = amount,
        type = TransactionType.valueOf(type),
        categoryId = categoryId,
        // 나중 버전에서 추가한 결제수단은 OTHER로 읽는다 (거래와 같은 정책)
        paymentMethod = PaymentMethod.entries.firstOrNull { it.name == paymentMethod }
            ?: PaymentMethod.OTHER,
        dayOfMonth = dayOfMonth,
        startDate = LocalDate.parse(startDate),
        enabled = enabled,
        lastRecordedDate = lastRecordedDate?.let(LocalDate::parse),
        amountVaries = amountVaries
    )

fun RecurringPendingPaymentEntity.toBackupDto(): RecurringPendingPaymentBackupDto =
    RecurringPendingPaymentBackupDto(recurringId = recurringId, dueDate = dueDate.toString())

/** 행 id는 파일에 없으므로 0으로 두어 복원 때 새로 만든다 */
fun RecurringPendingPaymentBackupDto.toEntity(): RecurringPendingPaymentEntity =
    RecurringPendingPaymentEntity(recurringId = recurringId, dueDate = LocalDate.parse(dueDate))

fun BudgetEntity.toBackupDto(): BudgetBackupDto =
    BudgetBackupDto(startMonth = startMonth.toString(), amount = amount)

fun BudgetBackupDto.toEntity(): BudgetEntity =
    BudgetEntity(startMonth = YearMonth.parse(startMonth), amount = amount)

fun BackupSettings.toBackupDto(): SettingsBackupDto = SettingsBackupDto(
    defaultCurrency = defaultCurrency,
    themeMode = themeMode.name,
    reminderEnabled = notification.reminderEnabled,
    // SettingsRepository와 같이 초는 쓰지 않는다 ("21:00")
    reminderTime = notification.reminderTime.withSecond(0).withNano(0).toString(),
    budgetAlertEnabled = notification.budgetAlertEnabled,
    statusBarEnabled = notification.statusBarEnabled
)

fun SettingsBackupDto.toBackupSettings(): BackupSettings = BackupSettings(
    defaultCurrency = defaultCurrency,
    // 나중 버전에서 추가한 테마는 기본값으로 본다 (SettingsRepository와 같은 정책)
    themeMode = ThemeMode.entries.firstOrNull { it.name == themeMode } ?: ThemeMode.SYSTEM,
    notification = NotificationSettings(
        reminderEnabled = reminderEnabled,
        reminderTime = LocalTime.parse(reminderTime),
        budgetAlertEnabled = budgetAlertEnabled,
        statusBarEnabled = statusBarEnabled
    )
)
