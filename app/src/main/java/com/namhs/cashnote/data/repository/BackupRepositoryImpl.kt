package com.namhs.cashnote.data.repository

import com.namhs.cashnote.BuildConfig
import com.namhs.cashnote.data.backup.BackupContent
import com.namhs.cashnote.data.backup.BackupDecodeResult
import com.namhs.cashnote.data.backup.BackupFormat
import com.namhs.cashnote.data.backup.BackupSettings
import com.namhs.cashnote.data.local.dao.BackupDao
import com.namhs.cashnote.data.local.database.CashNoteDatabase
import com.namhs.cashnote.domain.model.BackupFile
import com.namhs.cashnote.domain.model.BackupSummary
import com.namhs.cashnote.domain.model.InspectBackupResult
import com.namhs.cashnote.domain.model.RestoreBackupResult
import com.namhs.cashnote.domain.repository.BackupRepository
import com.namhs.cashnote.domain.repository.SettingsRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Room의 거래·카테고리·예산·반복 거래·입력 대기·할부와 DataStore의 설정 일부를 백업 파일 내용으로 만들고 복원한다 (#124).
 *
 * 복원은 [BackupFormat.decode]가 검증까지 통과한 뒤에만 기존 데이터를 지운다.
 * DB는 한 트랜잭션에서 교체하고, 그다음 설정을 쓴다. DataStore는 Room 트랜잭션에 묶을 수 없어서
 * 설정 저장이 실패하면 거래 데이터는 이미 바뀐 상태로 [RestoreBackupResult.Failed]를 돌려준다.
 */
class BackupRepositoryImpl @Inject constructor(
    private val backupDao: BackupDao,
    private val settingsRepository: SettingsRepository,
    private val clock: Clock
) : BackupRepository {
    override suspend fun createBackup(): BackupFile {
        val snapshot = backupDao.snapshot()
        val content = BackupContent(
            categories = snapshot.categories,
            transactions = snapshot.transactions,
            budgets = snapshot.budgets,
            recurringTransactions = snapshot.recurringTransactions,
            recurringPendingPayments = snapshot.recurringPendingPayments,
            installments = snapshot.installments,
            settings = BackupSettings(
                defaultCurrency = settingsRepository.observeDefaultCurrency().first(),
                themeMode = settingsRepository.observeThemeMode().first(),
                notification = settingsRepository.observeNotificationSettings().first()
            )
        )
        val json = withContext(Dispatchers.Default) {
            BackupFormat.encode(
                content = content,
                appVersionName = BuildConfig.VERSION_NAME,
                appVersionCode = BuildConfig.VERSION_CODE,
                databaseVersion = CashNoteDatabase.VERSION,
                createdAt = clock.instant()
            )
        }
        val fileName = "pocketjangbu-backup-${LocalDate.now(clock)}.json"
        return BackupFile(fileName = fileName, content = json)
    }

    override suspend fun inspectBackup(content: String): InspectBackupResult {
        // 큰 파일도 있을 수 있어 JSON 해석은 메인 스레드 밖에서 한다
        val decoded = withContext(Dispatchers.Default) { BackupFormat.decode(content) }
        return when (decoded) {
            is BackupDecodeResult.Success -> InspectBackupResult.Valid(
                BackupSummary(
                    createdAt = decoded.createdAt,
                    transactionCount = decoded.content.transactions.size,
                    categoryCount = decoded.content.categories.size
                )
            )

            BackupDecodeResult.NotBackupFile -> InspectBackupResult.NotBackupFile

            is BackupDecodeResult.NewerFormat -> InspectBackupResult.NewerFormat

            is BackupDecodeResult.InvalidData -> InspectBackupResult.InvalidData
        }
    }

    override suspend fun restoreBackup(content: String): RestoreBackupResult {
        val decoded = withContext(Dispatchers.Default) { BackupFormat.decode(content) }
        val backup = when (decoded) {
            is BackupDecodeResult.Success -> decoded.content
            BackupDecodeResult.NotBackupFile -> return RestoreBackupResult.NotBackupFile
            is BackupDecodeResult.NewerFormat -> return RestoreBackupResult.NewerFormat
            is BackupDecodeResult.InvalidData -> return RestoreBackupResult.InvalidData
        }
        return try {
            backupDao.replaceAll(
                categories = backup.categories,
                transactions = backup.transactions,
                budgets = backup.budgets,
                recurringTransactions = backup.recurringTransactions,
                recurringPendingPayments = backup.recurringPendingPayments,
                installments = backup.installments
            )
            writeSettings(backup.settings)
            RestoreBackupResult.Restored(
                transactionCount = backup.transactions.size,
                categoryCount = backup.categories.size
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            RestoreBackupResult.Failed
        }
    }

    private suspend fun writeSettings(settings: BackupSettings) {
        settingsRepository.setDefaultCurrency(settings.defaultCurrency)
        settingsRepository.setThemeMode(settings.themeMode)
        settingsRepository.setReminderTime(settings.notification.reminderTime)
        settingsRepository.setReminderEnabled(settings.notification.reminderEnabled)
        settingsRepository.setBudgetAlertEnabled(settings.notification.budgetAlertEnabled)
        settingsRepository.setStatusBarEnabled(settings.notification.statusBarEnabled)
    }
}
