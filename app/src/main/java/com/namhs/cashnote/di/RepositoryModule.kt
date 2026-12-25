package com.namhs.cashnote.di

import com.namhs.cashnote.data.file.BackupFileRepositoryImpl
import com.namhs.cashnote.data.file.ExportFileRepositoryImpl
import com.namhs.cashnote.data.network.ConnectivityNetworkMonitor
import com.namhs.cashnote.data.notification.AndroidNotifier
import com.namhs.cashnote.data.repository.AppLockRepositoryImpl
import com.namhs.cashnote.data.repository.AppVersionRepositoryImpl
import com.namhs.cashnote.data.repository.BackupRepositoryImpl
import com.namhs.cashnote.data.repository.BudgetRepositoryImpl
import com.namhs.cashnote.data.repository.CardPaymentRepositoryImpl
import com.namhs.cashnote.data.repository.CategoryRepositoryImpl
import com.namhs.cashnote.data.repository.ExchangeRateRepositoryImpl
import com.namhs.cashnote.data.repository.InstallmentRepositoryImpl
import com.namhs.cashnote.data.repository.RecurringTransactionRepositoryImpl
import com.namhs.cashnote.data.repository.SettingsRepositoryImpl
import com.namhs.cashnote.data.repository.TransactionRepositoryImpl
import com.namhs.cashnote.data.worker.WorkManagerReminderScheduler
import com.namhs.cashnote.domain.repository.AppLockRepository
import com.namhs.cashnote.domain.repository.AppVersionRepository
import com.namhs.cashnote.domain.repository.BackupFileRepository
import com.namhs.cashnote.domain.repository.BackupRepository
import com.namhs.cashnote.domain.repository.BudgetRepository
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import com.namhs.cashnote.domain.repository.CategoryRepository
import com.namhs.cashnote.domain.repository.ExchangeRateRepository
import com.namhs.cashnote.domain.repository.ExportFileRepository
import com.namhs.cashnote.domain.repository.InstallmentRepository
import com.namhs.cashnote.domain.repository.NetworkMonitor
import com.namhs.cashnote.domain.repository.Notifier
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import com.namhs.cashnote.domain.repository.ReminderScheduler
import com.namhs.cashnote.domain.repository.SettingsRepository
import com.namhs.cashnote.domain.repository.TransactionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * domain의 Repository 인터페이스에 data의 구현체를 연결한다.
 *
 * 구현체는 상태가 없어 싱글턴으로 두지 않는다. DB·DAO는 DatabaseModule에서 싱글턴으로 제공한다.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    abstract fun bindTransactionRepository(impl: TransactionRepositoryImpl): TransactionRepository

    @Binds
    abstract fun bindInstallmentRepository(impl: InstallmentRepositoryImpl): InstallmentRepository

    @Binds
    abstract fun bindCategoryRepository(impl: CategoryRepositoryImpl): CategoryRepository

    @Binds
    abstract fun bindBudgetRepository(impl: BudgetRepositoryImpl): BudgetRepository

    @Binds
    abstract fun bindExchangeRateRepository(
        impl: ExchangeRateRepositoryImpl
    ): ExchangeRateRepository

    @Binds
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    abstract fun bindAppLockRepository(impl: AppLockRepositoryImpl): AppLockRepository

    @Binds
    abstract fun bindExportFileRepository(impl: ExportFileRepositoryImpl): ExportFileRepository

    @Binds
    abstract fun bindNotifier(impl: AndroidNotifier): Notifier

    @Binds
    abstract fun bindReminderScheduler(impl: WorkManagerReminderScheduler): ReminderScheduler

    @Binds
    abstract fun bindNetworkMonitor(impl: ConnectivityNetworkMonitor): NetworkMonitor

    @Binds
    abstract fun bindAppVersionRepository(impl: AppVersionRepositoryImpl): AppVersionRepository

    @Binds
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository

    @Binds
    abstract fun bindCardPaymentRepository(impl: CardPaymentRepositoryImpl): CardPaymentRepository

    @Binds
    abstract fun bindBackupFileRepository(impl: BackupFileRepositoryImpl): BackupFileRepository

    @Binds
    abstract fun bindRecurringTransactionRepository(
        impl: RecurringTransactionRepositoryImpl
    ): RecurringTransactionRepository
}
