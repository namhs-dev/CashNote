package com.namhs.cashnote.data.local.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.namhs.cashnote.data.local.converter.Converters
import com.namhs.cashnote.data.local.dao.BackupDao
import com.namhs.cashnote.data.local.dao.BudgetDao
import com.namhs.cashnote.data.local.dao.CardNotificationDao
import com.namhs.cashnote.data.local.dao.CategoryDao
import com.namhs.cashnote.data.local.dao.ExchangeRateDao
import com.namhs.cashnote.data.local.dao.InstallmentDao
import com.namhs.cashnote.data.local.dao.RecurringTransactionDao
import com.namhs.cashnote.data.local.dao.TransactionDao
import com.namhs.cashnote.data.local.entity.BudgetEntity
import com.namhs.cashnote.data.local.entity.CardCancelNoticeEntity
import com.namhs.cashnote.data.local.entity.CardPaymentPendingEntity
import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.data.local.entity.ExchangeRateEntity
import com.namhs.cashnote.data.local.entity.InstallmentEntity
import com.namhs.cashnote.data.local.entity.RecurringPendingPaymentEntity
import com.namhs.cashnote.data.local.entity.RecurringTransactionEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity

/**
 * 앱의 유일한 데이터 소스인 Room 데이터베이스.
 *
 * 스키마가 바뀌면 version을 올리고 migration을 추가한다.
 */
@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        ExchangeRateEntity::class,
        RecurringTransactionEntity::class,
        RecurringPendingPaymentEntity::class,
        CardPaymentPendingEntity::class,
        CardCancelNoticeEntity::class,
        InstallmentEntity::class
    ],
    version = CashNoteDatabase.VERSION,
    exportSchema = true,
    autoMigrations = [
        // 2: budgets 테이블 추가. 테이블만 늘어나므로 자동 migration으로 충분하다
        AutoMigration(from = 1, to = 2),
        // 3: exchange_rates 테이블 추가. 마찬가지로 테이블만 늘어난다
        AutoMigration(from = 2, to = 3),
        // 4: transactions에 외화 컬럼 3개 추가. nullable 컬럼 추가라 기존 행은 null(원화 거래)이 된다
        AutoMigration(from = 3, to = 4),
        // 5: transactions에 payment_method 추가. NOT NULL이지만 기본값('OTHER')이 있어 기존 행이 채워진다
        AutoMigration(from = 4, to = 5),
        // 6: categories에 sort_order 추가. 기존 카테고리는 지금 보이는 순서(id)를 그대로 넣는다
        AutoMigration(from = 5, to = 6, spec = CategorySortOrderMigration::class),
        // 7: recurring_transactions 테이블 추가(#104). 테이블만 늘어나므로 자동 migration으로 충분하다
        AutoMigration(from = 6, to = 7),
        // 8: recurring_transactions에 amount_varies 추가. 기본값(0)이 있어 기존 행은 금액 고정이 된다
        AutoMigration(from = 7, to = 8),
        // 9: recurring_pending_payments 테이블 추가(#187). 테이블만 늘어나고, 이미 지나간 결제는 소급해 넣지 않는다
        AutoMigration(from = 8, to = 9),
        // 10: card_payment_pending·card_cancel_notices 테이블 추가(#130). 테이블만 늘어나므로 자동 migration으로 충분하다
        AutoMigration(from = 9, to = 10),
        // 11: installments 테이블과 transactions의 할부 컬럼 2개 추가(#307). nullable 컬럼이라 기존 행은 null(할부 아님)이 된다.
        // 외래 키가 붙어 Room이 transactions를 새로 만들어 옮기지만, 옮길 때 정할 값이 없어 spec은 필요 없다
        AutoMigration(from = 10, to = 11)
    ]
)
@TypeConverters(Converters::class)
abstract class CashNoteDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao

    abstract fun categoryDao(): CategoryDao

    abstract fun budgetDao(): BudgetDao

    abstract fun exchangeRateDao(): ExchangeRateDao

    abstract fun backupDao(): BackupDao

    abstract fun recurringTransactionDao(): RecurringTransactionDao

    abstract fun cardNotificationDao(): CardNotificationDao

    abstract fun installmentDao(): InstallmentDao

    companion object {
        /** DB 파일 이름 */
        const val NAME = "cashnote.db"

        /** DB 스키마 버전. 백업 파일에 참고용으로도 남긴다(#124) */
        const val VERSION = 11
    }
}
