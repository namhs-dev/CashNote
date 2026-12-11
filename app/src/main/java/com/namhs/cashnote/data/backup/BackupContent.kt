package com.namhs.cashnote.data.backup

import com.namhs.cashnote.data.local.entity.BudgetEntity
import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.data.local.entity.RecurringTransactionEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.ThemeMode

/**
 * 백업 파일에 담는 내용. 파일 형식과 상관없이 DB 행과 설정 값 그대로다.
 *
 * 환율은 다시 받으면 되는 캐시라 넣지 않는다. 거래에 저장된 외화 금액·적용 환율은 거래와 함께 들어간다.
 */
data class BackupContent(
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val budgets: List<BudgetEntity>,
    val settings: BackupSettings,
    val recurringTransactions: List<RecurringTransactionEntity> = emptyList()
)

/** 백업에 담는 설정 */
data class BackupSettings(
    /** 원화면 null */
    val defaultCurrency: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notification: NotificationSettings = NotificationSettings()
)
